package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.log.CoWorldLog;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.entity.EntityTypeTest;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Set;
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
 * The one identity that does not refuse is the player this destination is connected to: the engine keeps players
 * outside the chunk's own entity set, so that identity is always held elsewhere, and it is the same player rather than
 * a duplicate. It stays where it is, the snapshot's copy of it is not created, and the line says which identity that
 * was.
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

	/**
	 * What the destination's held identities mean for one replacement: the members that stay where they are because
	 * they are the player this destination is connected to, or the first identity that still refuses.
	 */
	record IdentityDecision(Set<UUID> kept, UUID refused) {
		/** Whether an identity refused the replacement; {@code refused()} is the record's own accessor. */
		boolean hasRefusal() {
			return refused != null;
		}
	}

	/**
	 * Which members are the destination's own player, and which identity refuses the replacement.
	 *
	 * <p>An identity the level holds somewhere other than this chunk is a duplicate and refuses, with one exception:
	 * a player. The engine keeps players outside the chunk's own entity set, so a snapshot that carries the player
	 * connected to this destination always finds that identity held elsewhere, and refusing it would refuse every
	 * install of every chunk that player stands in. That player is the same player, not a duplicate, so it stays and
	 * the snapshot's copy of it is not created. Nothing else is exempt.
	 */
	static IdentityDecision decideIdentities(Set<UUID> memberIds, Set<UUID> heldElsewhere, Set<UUID> playersElsewhere,
			Set<UUID> currentIds) {
		Objects.requireNonNull(memberIds, "memberIds");
		Objects.requireNonNull(heldElsewhere, "heldElsewhere");
		Objects.requireNonNull(playersElsewhere, "playersElsewhere");
		Objects.requireNonNull(currentIds, "currentIds");
		var kept = new HashSet<UUID>();
		for (var id : memberIds) {
			if (!heldElsewhere.contains(id) || currentIds.contains(id)) continue;
			if (!playersElsewhere.contains(id)) return new IdentityDecision(Set.of(), id);
			kept.add(id);
		}
		return new IdentityDecision(Set.copyOf(kept), null);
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
		// Before anything is read: the manager has to agree with the status this chunk already reports, because every
		// set below - the identities held elsewhere, the members that leave, the set the caller recaptures - is read
		// through the level's lookup, and an entity the manager does not track is invisible to all of them while the
		// chunk still holds it. Reconciling after those reads instead would leave what it makes visible unremoved, and
		// the recapture would then count entities this replacement never decided about.
		EntityRestoreCore.reconcileVisibility(level, position);
		var graph = SnapshotEntityGraph.stage(batch);
		var members = graph.members(position);
		var memberIds = new HashSet<UUID>();
		var heldElsewhere = new HashSet<UUID>();
		var playersElsewhere = new HashSet<UUID>();
		for (var member : members) {
			memberIds.add(member.uuid());
			var elsewhere = level.getEntity(member.uuid());
			if (elsewhere == null) continue;
			heldElsewhere.add(member.uuid());
			if (elsewhere instanceof ServerPlayer) playersElsewhere.add(member.uuid());
		}
		// What has to leave the level is not only what the caller listed: its list was taken before this attempt, and an
		// entity that arrived in the chunk since then is the destination's just as much. Without it a repeated attempt
		// adds the snapshot's entities beside copies of themselves - the level refuses each copy as a duplicate UUID and
		// the chunk keeps both (run 52891661537: `UUID of added entity already exists` for a Sheep, a Bat, a Creeper and
		// a Skeleton, then `entities refused chunk=-1,-3 detail=count expected=4 captured=70`) - and a group restored
		// beside its own copy leaves a follower whose leader is not the object it points at, which is the fish that
		// crashed the child on `AbstractSchoolingFish.removeFollower()` with a null leader and took the link with it.
		var present = new LinkedHashMap<UUID, Entity>();
		for (var entity : current) present.putIfAbsent(entity.getUUID(), entity);
		for (var entity : level.getEntities(EntityTypeTest.forClass(Entity.class),
				candidate -> !candidate.isRemoved() && candidate.chunkPosition().equals(position))) {
			present.putIfAbsent(entity.getUUID(), entity);
		}
		// The query above reads the entity manager's tracked view, and a chunk can hold entities that view cannot
		// reach - the state the visibility reconcile exists for - while the capture that verifies the install reads
		// them back. An entity in that gap was never in the leaving set, so it survived the install and the
		// verification refused the chunk for holding it (run 53040810088: 729 item entities `from_install=false
		// findable=true`, `count expected=1 captured=24`). The level's own storage is the wider set, and it is still
		// this chunk's entities only: a player is never taken, whatever the chunk holds.
		for (var entity : level.getAllEntities()) {
			if (entity.isRemoved() || entity instanceof ServerPlayer) continue;
			if (!entity.chunkPosition().equals(position)) continue;
			present.putIfAbsent(entity.getUUID(), entity);
		}
		var leaving = List.copyOf(present.values());
		var currentIds = new HashSet<UUID>(present.keySet());
		var identities = decideIdentities(memberIds, heldElsewhere, playersElsewhere, currentIds);
		if (identities.hasRefusal()) {
			return new Result(Outcome.REFUSED_IDENTITY_IN_USE, identities.refused().toString());
		}
		if (!identities.kept().isEmpty()) {
			var kept = identities.kept();
			for (var member : members) {
				if (!kept.contains(member.uuid())) continue;
				CoWorldLog.info("[install] entity kept as the destination's own player uuid={} type={}",
					member.uuid(), member.type());
			}
			members = members.stream().filter(member -> !kept.contains(member.uuid())).toList();
		}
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
		try {
			EntityRestoreCore.removeDeepestFirst(leaving);
			EntityRestoreCore.addVehiclesFirst(level, loaded);
			// The add promotes the chunk, and a promotion is what makes the chunk load the entities it has on disk: the
			// destination's own saved members materialise here, after the leaving set was built, so they were never
			// removed and the verification counted them (run 53043957112: 510 item entities `from_install=false
			// findable=true`, `count expected=1 captured=16`, with the same items invisible to the scan a few statements
			// earlier). What the chunk holds after the add is the set that has to match the snapshot, so anything in it
			// the snapshot does not name leaves now. The snapshot's own members are named by `memberIds` and are never
			// taken, and a player is never taken whatever the chunk holds.
			var late = new ArrayList<Entity>();
			for (var entity : level.getEntities(EntityTypeTest.forClass(Entity.class),
					candidate -> !candidate.isRemoved() && candidate.chunkPosition().equals(position))) {
				if (entity instanceof ServerPlayer || memberIds.contains(entity.getUUID())) continue;
				late.add(entity);
			}
			if (!late.isEmpty()) {
				CoWorldLog.info("[install] entities loaded after the add chunk={} count={}", position.x() + "," + position.z(),
					late.size());
				EntityRestoreCore.removeDeepestFirst(late);
			}
			var created = new ArrayList<Entity>();
			for (var member : loaded.values()) created.add(member.entity());
			return new Result(Outcome.REPLACED, loaded.size() + " entities", created);
		} catch (RuntimeException failure) {
			return new Result(Outcome.FAILED, String.valueOf(failure.getMessage()));
		}
	}

}
