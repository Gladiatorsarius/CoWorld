package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.protocol.GroupPackets;
import gladiatorsarius.coworld.server.entity.EntityGroupInstall;
import gladiatorsarius.coworld.server.entity.ServerEntityGroupSlots;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayDeque;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

/**
 * The child's side of an entity group transfer: install the whole group at the paused tail, then confirm it.
 *
 * <p>{@code docs/entity-handover.md} has the destination install the final state before any member starts the next
 * tick, and the source keep its authoritative instances until the destination confirms. So a group that arrives waits
 * for this child's next tail, exactly like a relayed snapshot, and the confirmation is only sent once
 * {@link EntityGroupInstall} reports the whole group installed: a group that half-arrived is not confirmed, and the
 * source abandons the transfer and keeps its instances instead of both sides believing they own it.
 *
 * <p>A member the destination already holds is removed first, so a redelivered group replaces its copy rather than
 * failing on a duplicate identity. The intake is bounded like the snapshot intake: a full queue refuses the extra
 * instead of growing without a bound.
 */
public final class SubServerGroupInstall {
	/** The confirmation goes back the way every other child message does. */
	@FunctionalInterface
	public interface Sink {
		void send(CustomPacketPayload payload);
	}

	private final Function<Identifier, ServerLevel> levels;
	private final Sink sink;
	private final CanonicalReader.Limits limits;
	private final int capacity;
	private final ArrayDeque<GroupPackets.EntityGroupState> waiting = new ArrayDeque<>();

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

	/** Install everything that arrived since the last tail. Call from the tick tail, where the level is not ticking. */
	public void drain() {
		while (!waiting.isEmpty()) install(waiting.poll());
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
		sink.send(new GroupPackets.EntityGroupInstalled(state.attemptId(), state.dimension(), state.lead(),
			state.generation(), state.completedTick()));
		CoWorldLog.debug("[entity] group installed lead={} dimension={} attempt={} generation={} tick={} members={}",
			state.lead(), state.dimension(), state.attemptId(), state.generation(), state.completedTick(),
			state.members().size());
	}
}
