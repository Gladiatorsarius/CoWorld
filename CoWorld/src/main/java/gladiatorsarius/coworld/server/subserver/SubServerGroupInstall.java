package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.protocol.GroupPackets;
import gladiatorsarius.coworld.server.entity.EntityGroupInstall;
import gladiatorsarius.coworld.server.entity.EntityGroupStateProducer;
import gladiatorsarius.coworld.server.entity.ServerEntityGroupSlots;
import gladiatorsarius.coworld.server.entity.ServerEntityStates;
import gladiatorsarius.coworld.server.entity.ServerEntityTopology;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.function.Function;

/**
 * The child's side of an entity group transfer: install the whole group at the paused tail, confirm it, and send it
 * back when its lead leaves the chunks this child owns.
 *
 * <p>{@code docs/entity-handover.md} has the destination install the final state before any member starts the next
 * tick, and the source keep its authoritative instances until the destination confirms. So a group that arrives waits
 * for this child's next tail, exactly like a relayed snapshot, and the confirmation is only sent once
 * {@link EntityGroupInstall} reports the whole group installed: a group that half-arrived is not confirmed, and the
 * source abandons the transfer and keeps its instances instead of both sides believing they own it.
 *
 * <p>A group this child installed is one it is the authority for. When its lead leaves every chunk this child owns,
 * the group is sent back through the real server, which installs it or passes it to the session that owns the lead's
 * chunk; the child keeps its instances until the real server answers, and drops them then. A group is sent back once
 * per answer, never once per tick.
 *
 * <p>A member the destination already holds is removed first, so a redelivered group replaces its copy rather than
 * failing on a duplicate identity. The intake is bounded like the snapshot intake: a full queue refuses the extra
 * instead of growing without a bound.
 */
public final class SubServerGroupInstall {
	/** Return attempts are numbered from a high base so they cannot be taken for the real server's own attempts. */
	static final long RETURN_ATTEMPT_BASE = 1L << 40;

	/** The confirmation and the returned state go back the way every other child message does. */
	@FunctionalInterface
	public interface Sink {
		void send(CustomPacketPayload payload);
	}

	/** One group this child installed and still holds, at the attempt it arrived or was last sent back under. */
	private record Installed(Identifier dimension, UUID lead, long generation, long completedTick, Set<UUID> members,
			long returnAttempt, boolean returning) {
	}

	private final Function<Identifier, ServerLevel> levels;
	private final Sink sink;
	private final CanonicalReader.Limits limits;
	private final int capacity;
	private final ArrayDeque<GroupPackets.EntityGroupState> waiting = new ArrayDeque<>();
	/** The groups this child is the authority for, keyed by their lead. */
	private final Map<UUID, Installed> roster = new HashMap<>();
	private long nextReturn = RETURN_ATTEMPT_BASE;

	public SubServerGroupInstall(Function<Identifier, ServerLevel> levels, Sink sink, CanonicalReader.Limits limits,
			int capacity) {
		this.levels = Objects.requireNonNull(levels, "levels");
		this.sink = Objects.requireNonNull(sink, "sink");
		this.limits = Objects.requireNonNull(limits, "limits");
		if (capacity <= 0) throw new IllegalArgumentException("non-positive group intake capacity");
		this.capacity = capacity;
	}

	/**
	 * Queue one group for this child's next paused tail.
	 *
	 * @return false when the intake is full, which refuses the group rather than dropping an older one
	 */
	public boolean accept(GroupPackets.EntityGroupState state) {
		Objects.requireNonNull(state, "state");
		if (waiting.size() >= capacity) return false;
		waiting.add(state);
		return true;
	}

	/** How many groups wait for a tail, for a log or a test. */
	public int waiting() {
		return waiting.size();
	}

	/** How many groups this child holds, for a log or a test. */
	public int held() {
		return roster.size();
	}

	/** Install everything that arrived since the last tail. Call from the tick tail, where the level is not ticking. */
	public void drain() {
		while (!waiting.isEmpty()) install(waiting.poll());
	}

	/**
	 * Send back every group whose lead left the chunks this child owns. A group already sent waits for the real
	 * server's answer, so this is one send per crossing rather than one per tail.
	 */
	public void returning(BiPredicate<Identifier, ChunkPos> owned) {
		Objects.requireNonNull(owned, "owned");
		for (var installed : List.copyOf(roster.values())) {
			if (installed.returning()) continue;
			var level = levels.apply(installed.dimension());
			if (level == null) continue;
			var lead = level.getEntity(installed.lead());
			if (lead == null || lead.isRemoved()) {
				roster.remove(installed.lead());
				continue;
			}
			var at = lead.blockPosition();
			if (owned.test(installed.dimension(), new ChunkPos(at.getX() >> 4, at.getZ() >> 4))) continue;
			var topology = ServerEntityTopology.of(level, List.of(lead));
			if (topology == null) continue;
			var group = topology.groups().get(installed.lead());
			if (group == null) continue;
			var produced = EntityGroupStateProducer.produce(group, topology.riding(), topology.leashes(),
				new ServerEntityStates(level)).orElse(null);
			if (produced == null) continue;
			var attempt = nextReturn++;
			roster.put(installed.lead(), new Installed(installed.dimension(), installed.lead(),
				installed.generation(), installed.completedTick(), installed.members(), attempt, true));
			sink.send(new GroupPackets.EntityGroupState(attempt, installed.dimension(), installed.lead(),
				installed.generation(), installed.completedTick(), produced.members()));
			CoWorldLog.debug("[entity] group sent back lead={} dimension={} attempt={} members={}", installed.lead(),
				installed.dimension(), attempt, produced.members().size());
		}
	}

	/** The real server's answer to a group this child sent back: its instances leave. */
	public void confirmed(GroupPackets.EntityGroupInstalled installed) {
		Objects.requireNonNull(installed, "installed");
		var held = roster.get(installed.lead());
		if (held == null || !held.returning()) return;
		if (!held.dimension().equals(installed.dimension())) return;
		if (held.returnAttempt() != installed.attemptId()) return;
		var level = levels.apply(installed.dimension());
		if (level != null) {
			var slots = new ServerEntityGroupSlots(level, limits);
			for (var member : held.members()) slots.remove(member);
		}
		roster.remove(installed.lead());
		CoWorldLog.debug("[entity] group handed over lead={} dimension={} attempt={}", installed.lead(),
			installed.dimension(), installed.attemptId());
	}

	private void install(GroupPackets.EntityGroupState state) {
		var level = levels.apply(state.dimension());
		if (level == null) {
			CoWorldLog.debug("[entity] group not installed lead={} dimension={} reason=no-level", state.lead(),
				state.dimension());
			return;
		}
		var slots = new ServerEntityGroupSlots(level, limits);
		for (var member : state.members()) slots.remove(member.uuid());
		var outcome = EntityGroupInstall.install(slots, state.members(), Set.of());
		if (outcome != EntityGroupInstall.Outcome.INSTALLED) {
			CoWorldLog.debug("[entity] group not installed lead={} dimension={} reason={}", state.lead(),
				state.dimension(), outcome);
			return;
		}
		var members = new java.util.HashSet<UUID>();
		for (var member : state.members()) members.add(member.uuid());
		roster.put(state.lead(), new Installed(state.dimension(), state.lead(), state.generation(),
			state.completedTick(), members, 0L, false));
		sink.send(new GroupPackets.EntityGroupInstalled(state.attemptId(), state.dimension(), state.lead(),
			state.generation(), state.completedTick()));
		CoWorldLog.debug("[entity] group installed lead={} dimension={} attempt={} generation={} tick={} members={}",
			state.lead(), state.dimension(), state.attemptId(), state.generation(), state.completedTick(),
			state.members().size());
	}
}
