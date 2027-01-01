package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.log.CoWorldLog;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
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
import java.util.Optional;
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
	/** How many identities one diagnostic line names, which keeps the line readable in a log. */
	private static final int LOGGED_IDS = 8;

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
		/**
		 * The level knows a member's identity and its lookup cannot find the copy, so the snapshot's copy was refused
		 * rather than added beside it. The chunk is past its removal step, so the caller drops it; the unit stays
		 * offerable, because the manager registers a move on a later tick than the one that made it.
		 */
		REFUSED_IDENTITY_UNREACHABLE,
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

		/**
		 * A refusal: this restore created none of the members, so none of them is part of the chunk. The level may still
		 * hold a copy of its own under one of those identities - that is what {@code REFUSED_IDENTITY_UNREACHABLE}
		 * means - and that copy is not this restore's to claim or to remove.
		 */
		public Result(Outcome outcome, String detail) {
			this(outcome, detail, List.of());
		}

		public boolean replaced() {
			return outcome == Outcome.REPLACED;
		}
	}

	/**
	 * Which boundary this level installed a chunk at, so a copy held there can be compared with the snapshot that would
	 * replace it.
	 *
	 * <p>A caller that installs into a level whose installed boundaries it does not track passes {@link #NONE}: nothing is
	 * provably older then, so every held copy refuses exactly as it did before this seam existed.
	 */
	public interface Anchors {
		Anchors NONE = new Anchors() {
			@Override
			public Optional<Boundary> installedAt(ChunkPos position) {
				return Optional.empty();
			}
		};

		Optional<Boundary> installedAt(ChunkPos position);

		/**
		 * Whether this level owns the chunk, so a copy held there is the level's own state rather than a leftover of a
		 * chunk it gave back. A caller that tracks no ownership answers true, which keeps the anchor comparison as the
		 * only way a copy is taken out.
		 */
		default boolean owns(ChunkPos position) {
			return true;
		}
	}

	/** One chunk's boundary: the completed tick it reached and the version that tick produced. */
	public record Boundary(long completedTick, long version) {
		public Boundary {
			if (completedTick < 0 || version < 0) throw new IllegalArgumentException("negative chunk boundary");
		}
	}

	/**
	 * What to do with a member whose identity this level holds in another chunk: take that copy out for this snapshot,
	 * or refuse the replacement as a duplicate.
	 */
	enum HeldCopy {
		/** The held copy is provably older than this snapshot, so it leaves the level before this snapshot's copy is added. */
		RELOCATE,
		/** Nothing proves the held copy older, so it stays and the replacement refuses. */
		REFUSE
	}

	/** One copy that is planned to leave another chunk, kept so the line is written only once the move has happened. */
	private record Moved(UUID identity, Identifier type, ChunkPos from, String fromTick, String fromVersion,
			boolean owned) {
	}

	/**
	 * Why a copy held in another chunk was not taken out for this snapshot: the two boundaries the comparison had, and the
	 * state of the copy. The refusal line names the identity and where the level holds it; this names the reason the
	 * comparison answered no, which is the one fact a later run needs to tell "no anchor" from "not newer".
	 */
	static String heldCopyDetail(boolean removedThere, boolean linked, Optional<Boundary> installedThere,
			Boundary incoming, boolean ownedThere) {
		var copy = removedThere ? "removed" : linked ? "linked" : "live";
		return "copy=" + copy + " owned=" + ownedThere
			+ " anchor=" + installedThere.map(one -> one.completedTick() + "." + one.version()).orElse("none")
			+ " incoming=" + (incoming == null ? "none" : incoming.completedTick() + "." + incoming.version());
	}

	/**
	 * Whether a copy held in another chunk may be taken out for this snapshot.
	 *
	 * <p>Only a boundary that is provably newer may move a live entity, and only for a copy whose links are all in this
	 * snapshot: the level installed the copy it holds at some boundary, and this snapshot is the source's state at a later
	 * one, so the source wins and the held copy leaves. A copy that is not provably older is refused rather than removed,
	 * because removing it would delete an entity nothing has replaced. Three cases stay refusals whatever the boundaries
	 * say: a copy already removed there, which is a removal the engine still has registered rather than an entity to move;
	 * a copy carrying passengers, or riding a vehicle this snapshot does not carry, which is not taken out from under the
	 * entity it is tied to; and a snapshot whose own boundary cannot be stated, which proves nothing.
	 *
	 * <p>A chunk this level does not own is the source's, and there is no anchor to compare because a release drops it.
	 * The copy the level still holds there is what it had before it gave the chunk back, so the source is the authority in
	 * that chunk and the snapshot is the newer state there by authority rather than by boundary. That is a deliberate
	 * answer and not an oversight: nothing else can order the two, and refusing leaves a unit that can never commit.
	 */
	static HeldCopy decideHeldCopy(boolean removedThere, boolean linked, Optional<Boundary> installedThere,
			Boundary incoming, boolean ownedThere) {
		Objects.requireNonNull(installedThere, "installedThere");
		if (incoming == null || removedThere || linked) return HeldCopy.REFUSE;
		// A chunk this level does not own is the source's: the copy here is what the level held before it gave the chunk
		// back, so the snapshot is the authority there whatever the two boundaries say, and there is no anchor to compare
		// because a release drops it.
		if (!ownedThere) return HeldCopy.RELOCATE;
		if (installedThere.isEmpty()) return HeldCopy.REFUSE;
		var installed = installedThere.get();
		boolean newer = incoming.completedTick() != installed.completedTick()
			? incoming.completedTick() > installed.completedTick()
			: incoming.version() > installed.version();
		return newer ? HeldCopy.RELOCATE : HeldCopy.REFUSE;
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

	/**
	 * What one identity refusal can say about where the level holds that identity: the uuid, the entity's type, the
	 * chunk it is in, that chunk's status, and whether the copy there is a live entity.
	 *
	 * <p>Those answer the only question a refusal leaves open. A live entity in another chunk is a member this level
	 * holds twice over, which is a transfer to resolve between the two chunks; an entity that is already removed there
	 * is a copy a removal left registered, which is a different fault with a different fix.
	 */
	private static String refusalDetail(ServerLevel level, UUID refused, Entity elsewhere) {
		if (elsewhere == null) return refused.toString();
		var chunk = elsewhere.chunkPosition();
		var held = level.getChunkSource().getChunkNow(chunk.x(), chunk.z());
		return refusalDetail(refused, String.valueOf(BuiltInRegistries.ENTITY_TYPE.getKey(elsewhere.getType())),
			chunk.x(), chunk.z(), held == null ? "not loaded" : held.getFullStatus().toString(),
			elsewhere.isRemoved() ? "removed=" + elsewhere.getRemovalReason() : "live");
	}

	/** The refusal detail as one line: identity, type, holding chunk, that chunk's status, and the held copy's state. */
	static String refusalDetail(UUID refused, String type, int chunkX, int chunkZ, String visibility, String state) {
		return refused + " " + type + " held in " + chunkX + "," + chunkZ + " " + visibility + " " + state;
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
		return replaceAtPausedTickTail(level, position, batch, current, Anchors.NONE);
	}

	/**
	 * Replaces the chunk's entities with the snapshot's, vehicle first.
	 *
	 * @param anchors the boundary this level installed each chunk at, so a member the level holds in another chunk can be
	 *                compared with this snapshot rather than refused as a duplicate on sight
	 * @param current the entities the destination chunk holds now, which leave the level before the snapshot's arrive
	 */
	public static Result replaceAtPausedTickTail(ServerLevel level, ChunkPos position, SnapshotEnvelopeBatch batch,
			List<? extends Entity> current, Anchors anchors) {
		return replaceAtPausedTickTail(level, position, batch, current, anchors, new java.util.HashSet<>());
	}

	/**
	 * Replaces the chunk's entities with the snapshot's, reporting the identities it took out of the level.
	 *
	 * @param removed collects every identity the removal step discarded, so a caller that compares the chunk afterwards
	 *                can say whether an entity it still sees was one this restore removed
	 */
	public static Result replaceAtPausedTickTail(ServerLevel level, ChunkPos position, SnapshotEnvelopeBatch batch,
			List<? extends Entity> current, Anchors anchors, java.util.Set<java.util.UUID> removed) {
		Objects.requireNonNull(removed, "removed");
		Objects.requireNonNull(level, "level");
		Objects.requireNonNull(position, "position");
		Objects.requireNonNull(batch, "batch");
		Objects.requireNonNull(current, "current");
		Objects.requireNonNull(anchors, "anchors");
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
		var held = new LinkedHashMap<UUID, Entity>();
		var playersElsewhere = new HashSet<UUID>();
		for (var member : members) {
			memberIds.add(member.uuid());
			var elsewhere = level.getEntity(member.uuid());
			if (elsewhere == null) continue;
			held.put(member.uuid(), elsewhere);
			if (elsewhere instanceof ServerPlayer) playersElsewhere.add(member.uuid());
		}
		var heldElsewhere = new HashSet<UUID>(held.keySet());
		// A member this level holds live in another chunk is not always a duplicate. When that chunk was installed at a
		// boundary this snapshot is provably newer than, the copy there is the older one: it leaves the level in the same
		// removal step the destination's own entities leave in, so the engine's identity guard is released before this
		// snapshot's copy is added, and the member moves to where the source says it is instead of the whole chunk being
		// refused. Run 53059787030 is the case: a cow installed in 1,-1 at tick 2719 was refused when a later attempt
		// carried it in 1,0 at tick 2852, the retry was refused every 20 ticks, and the unit never committed.
		var incoming = batch.copyRecord(position).map(record -> new Boundary(record.completedTick(), record.version()))
			.orElse(null);
		var relocating = new LinkedHashMap<UUID, Entity>();
		var moves = new ArrayList<Moved>();
		var heldCopy = new LinkedHashMap<UUID, String>();
		for (var entry : held.entrySet()) {
			var elsewhere = entry.getValue();
			if (playersElsewhere.contains(entry.getKey())) continue;
			// This chunk's own copy is not held elsewhere: it is one of the entities that leave with `current` below.
			if (elsewhere.chunkPosition().equals(position)) continue;
			var installed = anchors.installedAt(elsewhere.chunkPosition());
			// A copy that is tied to an entity staying behind is not moved: a passenger whose vehicle this snapshot does not
			// carry would be discarded out of a vehicle that stays, and a copy carrying passengers is not taken out from
			// under them. Only a copy whose links are all in this snapshot is moved whole.
			var vehicle = elsewhere.getVehicle();
			boolean linked = !elsewhere.getPassengers().isEmpty()
				|| (vehicle != null && !memberIds.contains(vehicle.getUUID()));
			boolean owned = anchors.owns(elsewhere.chunkPosition());
			if (decideHeldCopy(elsewhere.isRemoved(), linked, installed, incoming, owned) != HeldCopy.RELOCATE) {
				heldCopy.put(entry.getKey(), heldCopyDetail(elsewhere.isRemoved(), linked, installed, incoming, owned));
				continue;
			}
			relocating.put(entry.getKey(), elsewhere);
			// The line is written once the move has happened, not when it is planned: a copy is only moved when the removal
			// step and the add both succeed, and a refusal in either leaves the level as it was. The anchor is named as
			// "none" when there is none, which is the unowned branch, and `owned` says which branch decided it.
			moves.add(new Moved(entry.getKey(), BuiltInRegistries.ENTITY_TYPE.getKey(elsewhere.getType()),
				elsewhere.chunkPosition(), installed.map(one -> String.valueOf(one.completedTick())).orElse("none"),
				installed.map(one -> String.valueOf(one.version())).orElse("none"), owned));
		}
		if (!relocating.isEmpty()) heldElsewhere.removeAll(relocating.keySet());
		// What has to leave the level is not only what the caller listed: its list was taken before this attempt, and an
		// entity that arrived in the chunk since then is the destination's just as much. Without it a repeated attempt
		// adds the snapshot's entities beside copies of themselves - the level refuses each copy as a duplicate UUID and
		// the chunk keeps both (run 52891661537: `UUID of added entity already exists` for a Sheep, a Bat, a Creeper and
		// a Skeleton, then `entities refused chunk=-1,-3 detail=count expected=4 captured=70`) - and a group restored
		// beside its own copy leaves a follower whose leader is not the object it points at, which is the fish that
		// crashed the child on `AbstractSchoolingFish.removeFollower()` with a null leader and took the link with it.
		var present = new LinkedHashMap<UUID, Entity>();
		// The caller's list is filtered here as well as at its own callers: what leaves this level is decided in this
		// method, so the invariant belongs here rather than in every caller's list. A player is never one of the entities
		// a chunk's snapshot replaces, and discarding one would delete the player the destination is connected to.
		for (var entity : current) {
			if (entity instanceof net.minecraft.world.entity.player.Player) continue;
			present.putIfAbsent(entity.getUUID(), entity);
		}
		// A player is not part of a chunk's entity set, the same rule the capture side applies: vanilla saves no player
		// with a chunk, the adapter's graph declines player rows, and no snapshot carries one. The destination's own player
		// standing in this chunk is therefore not one of the entities that leave - listing it here discarded the player the
		// destination is connected to, which is worse than the refusal the same row causes in the comparison.
		for (var entity : level.getEntities(EntityTypeTest.forClass(Entity.class),
				candidate -> !candidate.isRemoved() && candidate.chunkPosition().equals(position)
					&& !(candidate instanceof net.minecraft.world.entity.player.Player))) {
			present.putIfAbsent(entity.getUUID(), entity);
		}
		var leaving = new ArrayList<Entity>(present.values());
		// A copy taken out of another chunk leaves in the same step, before any of this snapshot's entities is added.
		leaving.addAll(relocating.values());
		var currentIds = new HashSet<UUID>(present.keySet());
		var identities = decideIdentities(memberIds, heldElsewhere, playersElsewhere, currentIds);
		if (identities.hasRefusal()) {
			// Where the level holds that identity is the whole of what this refusal can say, and it is what decides
			// what the refusal means: the chunk it is in, its type, and whether it is a live entity there. A live one
			// in another chunk is a member this level holds twice over; a copy already removed there is one a removal
			// left registered. The uuid alone names neither the chunk nor which of the two it is.
			return new Result(Outcome.REFUSED_IDENTITY_IN_USE, refusalDetail(level, identities.refused(),
				held.get(identities.refused())) + " " + heldCopy.getOrDefault(identities.refused(), "copy=unknown"));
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
			var created = EntityRestoreCore.stage(level, member.uuid(), member.type(), data);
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
		// Every member is staged before any overlay is applied, so a saved reference resolves against the whole attempt:
		// a target naming a member created later, or two mobs that target each other, are ordinary cases. Applying each
		// overlay as its member was created made a forward reference unresolvable, and a decline there costs the chunk a
		// fresh offer every RESEND_TICKS for as long as the mobs keep their targets.
		for (var member : members) {
			var data = graph.copyData(member.uuid()).orElseThrow();
			try {
				EntityRestoreCore.applyOverlay(data, loaded.get(member.uuid()).entity(),
					id -> stagedTarget(level, leaving, loaded, id),
					id -> notCarried(level, position, member, memberIds, leaving, id));
			} catch (EntityCapture.UnresolvedTarget unresolved) {
				logUnresolvedTarget(level, position, member, memberIds, unresolved.identity());
				throw unresolved;
			}
		}
		// Diagnostic, temporary: three reads of the same lookup the removal set and the comparison read, plus the
		// status the chunk reports for itself. The removal set is read from that lookup above, a sweep would run at the
		// second point, and the adds are between the second and the third; a count that rises between two of them says
		// where the entities this snapshot does not carry became visible - the reconcile inside addVehiclesFirst, a
		// section the manager does not treat as accessible, or a chunk-load addition the manager has not drained. It is
		// written once per replace, at normal level only when something is uncarried, and it comes out once the source
		// of a surplus set is known.
		var statusAtRemoval = chunkStatus(level, position);
		var uncarriedAtRemoval = uncarried(level, position, memberIds);
		// The count refusal compares a count with a set, so the two sides cannot be told apart from the count alone:
		// the entities this chunk holds that the snapshot does not carry, and the identities the removal step is about
		// to take out, are both logged here. An uncarried identity that is not in the removal set was never removed; one
		// that is in both was handed to the removal and is still there, which is the level refusing to let go of it.
		var uncarriedIdsAtRemoval = uncarriedIds(level, position, memberIds);
		var removalIds = new ArrayList<String>();
		for (Entity member : leaving) {
			if (removalIds.size() == LOGGED_IDS) break;
			removalIds.add(String.valueOf(member.getUUID()));
		}
		var removalSize = leaving.size();
		try {
			for (Entity leaving_entity : leaving) removed.add(leaving_entity.getUUID());
			EntityRestoreCore.removeDeepestFirst(leaving);
			var uncarriedAtSweep = uncarried(level, position, memberIds);
			EntityRestoreCore.addVehiclesFirst(level, loaded);
			var uncarriedAfterAdds = uncarried(level, position, memberIds);
			var statusAfterAdds = chunkStatus(level, position);
			if (uncarriedAtRemoval > 0 || uncarriedAtSweep > 0 || uncarriedAfterAdds > 0) {
				CoWorldLog.info("[install] uncarried entities chunk={} removal_read={} sweep={} after_adds={}"
					+ " status={} status_after={} removal={} removal_ids={} uncarried_ids={}",
					position.x() + "," + position.z(), uncarriedAtRemoval, uncarriedAtSweep, uncarriedAfterAdds,
					statusAtRemoval, statusAfterAdds, removalSize, removalIds, uncarriedIdsAtRemoval);
			} else {
				CoWorldLog.debug("[install] uncarried entities chunk={} removal_read=0 sweep=0 after_adds=0 status={}"
					+ " status_after={}", position.x() + "," + position.z(), statusAtRemoval, statusAfterAdds);
			}
			var created = new ArrayList<Entity>();
			for (var member : loaded.values()) created.add(member.entity());
			// Both halves of every planned move are done: the copy left its chunk in the removal step above and the
			// snapshot's copy is in the level, so the line describes a move that happened.
			for (var move : moves) {
				CoWorldLog.info("[install] entity relocated uuid={} type={} from={},{} from_tick={} from_version={} to={},{}"
						+ " tick={} version={} owned={}", move.identity(), move.type(), move.from().x(), move.from().z(),
					move.fromTick(), move.fromVersion(), position.x(), position.z(), incoming.completedTick(),
					incoming.version(), move.owned());
			}
			return new Result(Outcome.REPLACED, loaded.size() + " entities", created);
		} catch (EntityRestoreCore.IdentityUnreachable unreachable) {
			// Named as itself rather than as a throw: the identity is known to the level and its lookup cannot see it,
			// which a later attempt can find once the move is registered.
			return new Result(Outcome.REFUSED_IDENTITY_UNREACHABLE, unreachable.getMessage());
		} catch (RuntimeException failure) {
			return new Result(Outcome.FAILED, String.valueOf(failure.getMessage()));
		}
	}


	/**
	 * Diagnostic only: what this restore knew about an identity a member's saved data named and the restore could not
	 * resolve.
	 *
	 * <p>The three ways a reference fails are told apart here rather than guessed at from a refusal. A target that is a
	 * member of this unit is this restore's own ordering problem - the member was not staged yet when the reference was
	 * applied, which is a different defect from a target that is not part of the unit at all. A target the level does
	 * not answer for is either in a chunk this level does not hold or one its manager does not track. A target that is
	 * a player is the third case: a player is never a snapshot member, so a mob chasing one can only be resolved
	 * through the level, and only while that level holds the player.
	 */
	private static void logUnresolvedTarget(ServerLevel level, ChunkPos position, SnapshotEntityGraph.Member member,
			java.util.Set<UUID> memberIds, UUID target) {
		var inLevel = level.getEntity(target);
		var server = level.getServer();
		var player = server == null ? null : server.getPlayerList().getPlayer(target);
		CoWorldLog.info("[install] unresolved target chunk={} member={} type={} target={} unit_member={} level={}"
				+ " player={}", position.x() + "," + position.z(), member.uuid(), member.type(), target,
			memberIds.contains(target),
			inLevel == null ? "absent" : inLevel.isRemoved() ? "removed" : "live " + inLevel.chunkPosition(),
			player == null ? "absent" : "present");
	}

	/**
	 * How many entities this chunk's own lookup holds that this snapshot does not carry. A player is not part of a
	 * chunk's entity set, the same rule the removal set and the comparison apply.
	 */
	/**
	 * One identity a member's saved state names, resolved the way the adapter requires: against the members this restore
	 * has already staged, and against destination entities that are staying.
	 *
	 * <p>Never a copy this install is about to remove. The level still holds those at this moment, so a plain level
	 * lookup would bind a reference to an entity that is gone one step later - the reason docs/adapter.md rules out a
	 * level lookup on its own. A member staged later in the batch is not resolvable yet either, and declines rather than
	 * binding to the copy that is leaving.
	 */
	/**
	 * Whether a reference this restore could not resolve is one the snapshot never carried.
	 *
	 * <p>docs/adapter.md: a missing referenced target declines the install. That stays for a target that is a member of
	 * this unit - the restore staged every member, so an unresolved one is this restore's own defect and must show -
	 * and for a copy this install is removing, because binding to a doomed copy is worse than no target at all.
	 *
	 * <p>A target that is neither is not a target of this snapshot: an entity outside the unit, or a player the
	 * destination does not hold, is something the snapshot never carried, so the member is restored without the
	 * reference and its own AI re-acquires one. Declining there made any unit that held a mob chasing something across
	 * its edge uncommittable - run 53213974524 refused chunk 6,-5 over a nautilus whose target was neither a member of
	 * the unit nor held by the destination, while the unit's other three chunks installed.
	 */
	private static boolean notCarried(ServerLevel level, ChunkPos position, SnapshotEntityGraph.Member member,
			java.util.Set<UUID> memberIds, List<Entity> leaving, UUID id) {
		var inRemoval = false;
		for (Entity removed : leaving) {
			if (removed.getUUID().equals(id)) {
				inRemoval = true;
				break;
			}
		}
		var notCarried = !memberIds.contains(id) && level.getEntity(id) == null && !inRemoval;
		if (notCarried) {
			CoWorldLog.info("[install] target not carried chunk={} member={} type={} target={} unit_member=false"
					+ " level=absent", position.x() + "," + position.z(), member.uuid(), member.type(), id);
		}
		return notCarried;
	}

	private static Entity stagedTarget(ServerLevel level, List<Entity> leaving,
			java.util.Map<UUID, EntityRestoreCore.Loaded> loaded, UUID id) {
		var staged = loaded.get(id);
		if (staged != null) return staged.entity();
		var inLevel = level.getEntity(id);
		if (inLevel == null || inLevel.isRemoved()) return null;
		for (var removed : leaving) {
			if (removed == inLevel) return null;
		}
		return inLevel;
	}

	private static int uncarried(ServerLevel level, ChunkPos position, java.util.Set<UUID> memberIds) {
		var count = 0;
		for (Entity candidate : level.getEntities(EntityTypeTest.forClass(Entity.class),
				entity -> !entity.isRemoved() && entity.chunkPosition().equals(position)
					&& !(entity instanceof net.minecraft.world.entity.player.Player))) {
			if (!memberIds.contains(candidate.getUUID())) count++;
		}
		return count;
	}

	/**
	 * The identities of the chunk's entities this snapshot does not carry, up to what one log line holds.
	 *
	 * <p>Diagnostic only: the count refusal names a count on one side and a set on the other, and which entities the
	 * uncarried count is made of is what decides whether the removal step ever held them.
	 */
	private static List<String> uncarriedIds(ServerLevel level, ChunkPos position, Set<UUID> memberIds) {
		var ids = new ArrayList<String>();
		for (Entity candidate : level.getEntities(EntityTypeTest.forClass(Entity.class),
				entity -> !entity.isRemoved() && entity.chunkPosition().equals(position)
					&& !(entity instanceof net.minecraft.world.entity.player.Player))) {
			if (memberIds.contains(candidate.getUUID())) continue;
			if (ids.size() == LOGGED_IDS) break;
			ids.add(String.valueOf(candidate.getUUID()));
		}
		return ids;
	}

	/** The status this chunk reports for itself, which is the value that leads the entity manager's own record of it. */
	private static String chunkStatus(ServerLevel level, ChunkPos position) {
		return level.getChunk(position.x(), position.z()).getFullStatus().toString();
	}
}
