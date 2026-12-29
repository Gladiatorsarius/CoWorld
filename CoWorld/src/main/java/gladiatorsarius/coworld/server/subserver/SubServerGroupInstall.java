package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.handover.HandoverRelay;
import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.protocol.GroupPackets;
import gladiatorsarius.coworld.common.protocol.SubServerLink;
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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.function.Function;

/**
 * The child's side of an entity group transfer: install the whole group at the paused tail, answer, and offer it back
 * when its lead leaves the chunks this child owns.
 *
 * <p>{@code docs/entity-handover.md} has the destination install the final state before any member starts the next
 * tick, and the source keep its authoritative instances until the destination answers. So a group that arrives waits
 * for this child's next tail, exactly like a relayed snapshot, and the answer is only an accepted one once
 * {@link EntityGroupInstall} reports the whole group installed: a group that half-arrived is answered as refused, so
 * the source releases its hold and keeps its instances instead of both sides believing they own it.
 *
 * <p>A group this child installed is one it is the authority for. When its lead leaves every chunk this child owns,
 * the group is offered back through the real server, which installs it, passes it to the session that owns the lead's
 * chunk, or refuses it. The child keeps its instances until an accepted answer arrives, and drops them then; a refused
 * answer, or no answer within {@link #RETURN_WAIT_TICKS}, leaves the group here and offers it again after the wait, so
 * a return can never leave a group waiting on an answer that will not come.
 *
 * <p>The link reader thread queues the groups that arrive and the answers that come back; the server thread installs
 * and answers at the tail. The two share this object's intake lock and nothing else, and the level is only ever
 * touched on the server thread.
 */
public final class SubServerGroupInstall {
	/** Return attempts are numbered from a high base so they cannot be taken for the real server's own attempts. */
	static final long RETURN_ATTEMPT_BASE = 1L << 40;
	/** How long a return waits for an answer before the group is offered again. */
	static final int RETURN_WAIT_TICKS = 200;

	/** The answer and the offered state go back the way every other child message does. */
	@FunctionalInterface
	public interface Sink {
		void send(CustomPacketPayload payload);
	}

	/**
	 * One group this child holds: where it is, at which boundary it arrived, and the return it is waiting on. A
	 * {@code returnAttempt} of zero means no return is outstanding.
	 */
	private record Installed(Identifier dimension, UUID lead, long generation, long completedTick, Set<UUID> members,
			long returnAttempt, long returnDeadline) {
		boolean returning() {
			return returnAttempt != 0L;
		}

		Installed settled() {
			return new Installed(dimension, lead, generation, completedTick, members, 0L, 0L);
		}

		Installed offered(long attempt, long deadline) {
			return new Installed(dimension, lead, generation, completedTick, members, attempt, deadline);
		}
	}

	/** A group is one lead in one dimension: the same lead in another dimension is another group. */
	private record Key(Identifier dimension, UUID lead) {
	}

	private final Function<Identifier, ServerLevel> levels;
	private final Sink sink;
	private final CanonicalReader.Limits limits;
	private final int capacity;
	/** Guards the two queues below, which the link reader thread writes and the server thread takes. */
	private final Object intake = new Object();
	private final ArrayDeque<GroupPackets.EntityGroupState> waiting = new ArrayDeque<>();
	private final List<GroupPackets.EntityGroupInstalled> answers = new ArrayList<>();
	/** The groups this child is the authority for. Server thread only. */
	private final Map<Key, Installed> roster = new HashMap<>();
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
	 * Queue one group for this child's next paused tail. Called from the link reader thread.
	 *
	 * @return false when the intake is full, which refuses the group rather than dropping an older one
	 */
	public boolean accept(GroupPackets.EntityGroupState state) {
		Objects.requireNonNull(state, "state");
		synchronized (intake) {
			if (waiting.size() >= capacity) return false;
			waiting.add(state);
			return true;
		}
	}

	/** How many groups wait for a tail, for a log or a test. */
	public int waiting() {
		synchronized (intake) {
			return waiting.size();
		}
	}

	/** How many groups this child holds, for a log or a test. */
	public int held() {
		return roster.size();
	}

	/**
	 * One answer from the real server, queued for the next tail. Called from the link reader thread, which must not
	 * touch the level: the instances a refusal or an acceptance removes leave at the tail.
	 */
	public void confirmed(GroupPackets.EntityGroupInstalled installed) {
		Objects.requireNonNull(installed, "installed");
		synchronized (intake) {
			answers.add(installed);
		}
	}

	/** Apply the answers that came back and install the groups that arrived. Call from the tick tail. */
	public void drain() {
		List<GroupPackets.EntityGroupInstalled> received;
		ArrayDeque<GroupPackets.EntityGroupState> arrived;
		synchronized (intake) {
			received = List.copyOf(answers);
			answers.clear();
			arrived = new ArrayDeque<>(waiting);
			waiting.clear();
		}
		for (var answer : received) apply(answer);
		while (!arrived.isEmpty()) install(arrived.poll());
	}

	/**
	 * Offer back every group whose lead left the chunks this child owns. A group already offered waits for the
	 * real server's answer, so this is one offer per crossing; a group whose answer never came is offered again after
	 * {@link #RETURN_WAIT_TICKS}.
	 */
	public void returning(BiPredicate<Identifier, ChunkPos> owned, long tick) {
		Objects.requireNonNull(owned, "owned");
		for (var held : List.copyOf(roster.values())) {
			var key = new Key(held.dimension(), held.lead());
			var current = held;
			if (current.returning()) {
				if (tick < current.returnDeadline()) continue;
				// No answer came. Keep the group and offer it again rather than waiting on an answer nobody sends.
				current = current.settled();
				roster.put(key, current);
				CoWorldLog.debug("[subserver] group return unanswered lead={} dimension={} attempt={}",
					current.lead(), current.dimension(), held.returnAttempt());
			}
			var level = levels.apply(current.dimension());
			if (level == null) continue;
			var lead = level.getEntity(current.lead());
			if (lead == null || lead.isRemoved()) {
				roster.remove(key);
				continue;
			}
			var at = lead.blockPosition();
			if (owned.test(current.dimension(), new ChunkPos(at.getX() >> 4, at.getZ() >> 4))) continue;
			var topology = ServerEntityTopology.of(level, List.of(lead));
			if (topology == null) continue;
			var group = topology.groups().get(current.lead());
			if (group == null) continue;
			var produced = EntityGroupStateProducer.produce(group, topology.riding(), topology.leashes(),
				new ServerEntityStates(level)).orElse(null);
			if (produced == null) continue;
			var attempt = nextReturn++;
			var payload = new GroupPackets.EntityGroupState(attempt, current.dimension(), current.lead(),
				current.generation(), current.completedTick(), produced.members());
			if (!fits(payload, "return")) continue;
			roster.put(key, current.offered(attempt, tick + RETURN_WAIT_TICKS));
			sink.send(payload);
			CoWorldLog.debug("[subserver] group sent back lead={} dimension={} attempt={} members={}", current.lead(),
				current.dimension(), attempt, produced.members().size());
		}
	}

	/** The real server's answer to one group: accepted means its instances leave, refused means it stays here. */
	private void apply(GroupPackets.EntityGroupInstalled answer) {
		var key = new Key(answer.dimension(), answer.lead());
		var held = roster.get(key);
		if (held == null || !held.returning() || held.returnAttempt() != answer.attemptId()) return;
		if (!answer.accepted()) {
			roster.put(key, held.settled());
			CoWorldLog.debug("[subserver] group return refused lead={} dimension={} attempt={}", answer.lead(),
				answer.dimension(), answer.attemptId());
			return;
		}
		var level = levels.apply(held.dimension());
		if (level != null) {
			var slots = new ServerEntityGroupSlots(level, limits);
			for (var member : held.members()) slots.remove(member);
		}
		roster.remove(key);
		CoWorldLog.debug("[subserver] group handed over lead={} dimension={} attempt={}", answer.lead(),
			answer.dimension(), answer.attemptId());
	}

	private void install(GroupPackets.EntityGroupState state) {
		var level = levels.apply(state.dimension());
		if (level == null) {
			refuse(state, "no-level");
			return;
		}
		var slots = new ServerEntityGroupSlots(level, limits);
		for (var member : state.members()) slots.remove(member.uuid());
		var outcome = EntityGroupInstall.install(slots, state.members(), Set.of());
		if (outcome != EntityGroupInstall.Outcome.INSTALLED) {
			refuse(state, outcome.toString());
			return;
		}
		var members = new HashSet<UUID>();
		for (var member : state.members()) members.add(member.uuid());
		roster.put(new Key(state.dimension(), state.lead()),
			new Installed(state.dimension(), state.lead(), state.generation(), state.completedTick(),
				Set.copyOf(members), 0L, 0L));
		sink.send(new GroupPackets.EntityGroupInstalled(state.attemptId(), state.dimension(), state.lead(),
			state.generation(), state.completedTick(), true));
		CoWorldLog.debug("[subserver] group installed lead={} dimension={} attempt={} generation={} tick={} members={}",
			state.lead(), state.dimension(), state.attemptId(), state.generation(), state.completedTick(),
			state.members().size());
	}

	/** A group this child could not install: the source is told at once, so it releases its hold instead of waiting. */
	private void refuse(GroupPackets.EntityGroupState state, String reason) {
		sink.send(new GroupPackets.EntityGroupInstalled(state.attemptId(), state.dimension(), state.lead(),
			state.generation(), state.completedTick(), false));
		CoWorldLog.debug("[subserver] group not installed lead={} dimension={} reason={}", state.lead(),
			state.dimension(), reason);
	}

	/** Whether this payload crosses the sub-server link whole, which is the only way it can arrive at all. */
	private static boolean fits(CustomPacketPayload payload, String what) {
		int bytes = HandoverRelay.frame(payload).length;
		if (bytes <= SubServerLink.MAX_FRAME_BYTES) return true;
		CoWorldLog.debug("[subserver] group {} refused bytes={} limit={}", what, bytes,
			SubServerLink.MAX_FRAME_BYTES);
		return false;
	}
}
