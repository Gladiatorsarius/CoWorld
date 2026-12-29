package gladiatorsarius.coworld.common.hash;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.storage.TagValueInput;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Replaces one chunk's entity set with the snapshot's.
 *
 * <p>A general install must also make the chunk's entities the source's: the entities the snapshot does not carry
 * have to leave the level, and the ones it does have to be created from their saved data with their own identities.
 * This does exactly that and nothing else - it does not move entities between chunks, decide that a transfer is
 * complete, or prove that the result is the source's state; the install's recapturing verification does that.
 *
 * <p>Order is part of the contract in both directions. Removal takes passengers before their vehicles, because an
 * entity that still has a passenger cannot leave the level cleanly. Creation adds a vehicle before its passengers, so
 * a passenger is never attached to a vehicle that does not exist yet. A snapshot whose member list names a vehicle or
 * a passenger the same chunk does not carry is refused rather than half-created.
 *
 * <p>Fail closed: an unknown entity type, a member whose saved data cannot be loaded, a group that is incomplete, and
 * an entity that already exists elsewhere in the level all refuse the whole replacement before anything is removed.
 *
 * <p>Server thread only, at a paused tail.
 */
public final class SnapshotEntityRestore {
	/** What one entity replacement did. Only {@link #REPLACED} means the chunk's entity set is the snapshot's. */
	public enum Outcome {
		REPLACED,
		/** The snapshot names an entity type this game does not have. */
		REFUSED_UNKNOWN_TYPE,
		/** A member's saved data could not be loaded as its own type. */
		REFUSED_UNLOADABLE,
		/** A member rides or is ridden by something the same chunk does not carry. */
		REFUSED_INCOMPLETE_GROUP,
		/** A member's identity already exists somewhere else in this level. */
		REFUSED_IDENTITY_IN_USE,
		/** The level refused an entity it was asked to hold. */
		FAILED
	}

	/**
	 * What one replacement did, with the detail a log needs: which type, identity or group refused.
	 */
	public record Result(Outcome outcome, String detail, List<Entity> installed) {
		public Result {
			Objects.requireNonNull(outcome, "outcome");
			Objects.requireNonNull(detail, "detail");
			installed = installed == null ? List.of() : List.copyOf(installed);
		}

		/** A refusal: nothing was created, so nothing is part of the chunk from this restore. */
		public Result(Outcome outcome, String detail) {
			this(outcome, detail, List.of());
		}

		public boolean replaced() {
			return outcome == Outcome.REPLACED;
		}
	}

	private SnapshotEntityRestore() {
	}

	/**
	 * Replaces the chunk's entities with the snapshot's, vehicle first.
	 *
	 * @param current the entities the destination chunk holds now, which leave the level before the snapshot's arrive
	 */
	public static Result replaceAtPausedTickTail(ServerLevel level, ChunkPos position, SnapshotEnvelopeBatch batch,
			List<? extends Entity> current) {
		Objects.requireNonNull(level, "level");
		Objects.requireNonNull(position, "position");
		Objects.requireNonNull(batch, "batch");
		Objects.requireNonNull(current, "current");
		if (!level.getServer().isSameThread() || level.isHandlingTick()) {
			throw new IllegalStateException("entity restore is not on the destination server thread outside level handling");
		}
		var graph = SnapshotEntityGraph.stage(batch);
		var members = graph.members(position);
		var byId = new LinkedHashMap<UUID, SnapshotEntityGraph.Member>();
		for (var member : members) {
			byId.put(member.uuid(), member);
		}
		// Everything is loaded and checked before the first entity leaves the level.
		var loaded = new LinkedHashMap<UUID, EntityRestoreCore.Loaded>();
		for (var member : members) {
			var type = BuiltInRegistries.ENTITY_TYPE.getOptional(member.type()).orElse(null);
			if (type == null) return new Result(Outcome.REFUSED_UNKNOWN_TYPE, member.type().toString());
			var data = graph.copyData(member.uuid()).orElseThrow();
			var created = EntityRestoreCore.create(level, member.uuid(), member.type(), data);
			if (created.isEmpty()) {
				return new Result(Outcome.REFUSED_UNLOADABLE, member.type() + " " + member.uuid());
			}
			var entity = created.get();
			for (var passenger : member.passengers()) {
				if (!byId.containsKey(passenger)) {
					return new Result(Outcome.REFUSED_INCOMPLETE_GROUP, "passenger " + passenger + " of " + member.uuid());
				}
			}
			if (member.vehicle().isPresent() && !byId.containsKey(member.vehicle().get())) {
				return new Result(Outcome.REFUSED_INCOMPLETE_GROUP, "vehicle " + member.vehicle().get() + " of "
					+ member.uuid());
			}
			loaded.put(member.uuid(), new EntityRestoreCore.Loaded(entity, member.vehicle().orElse(null),
				member.passengers()));
		}
		for (var member : members) {
			var elsewhere = level.getEntity(member.uuid());
			if (elsewhere != null && !current.contains(elsewhere)) {
				return new Result(Outcome.REFUSED_IDENTITY_IN_USE, member.uuid().toString());
			}
		}
		try {
			EntityRestoreCore.removeDeepestFirst(current);
			EntityRestoreCore.addVehiclesFirst(level, loaded);
			var created = new ArrayList<Entity>();
			for (var member : loaded.values()) created.add(member.entity());
			return new Result(Outcome.REPLACED, loaded.size() + " entities", created);
		} catch (RuntimeException failure) {
			return new Result(Outcome.FAILED, String.valueOf(failure.getMessage()));
		}
	}

}
