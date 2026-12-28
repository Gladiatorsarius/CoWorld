package gladiatorsarius.coworld.server.deltasync;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Frontier;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.common.protocol.InputPackets;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * The real server's one input path: the gate an action goes through on its way to the chunk's owner, over the routes
 * that same owner acknowledges.
 *
 * <p>docs/delta-sync.md makes the question one of ownership only. This class answers it from one place: the chunk's
 * committed owner comes from the real server's own routing, and the sequencer that assigns the action's sequence is
 * the routing that session acknowledges on. A chunk nobody owns is left alone with nothing sequenced, so an unowned
 * chunk behaves exactly as it does today. A chunk whose owner has no routing is refused rather than handed back to
 * the real server, because an owned chunk is never the real server's to apply; the caller resolves that
 * disagreement.
 *
 * <p>Nothing here applies, suppresses or reorders anything, and no vanilla path reaches this class yet: which paths
 * are the external actions the docs list is a separate decision, and the caller that makes one is not built.
 * Server thread only.
 */
public final class ServerInputPath {
	private static final ServerInputForwarding.Forwarding LEFT_ALONE =
		new ServerInputForwarding.Forwarding(ServerInputForwarding.Decision.LEFT_ALONE, Optional.empty());
	private static final ServerInputForwarding.Forwarding REFUSED =
		new ServerInputForwarding.Forwarding(ServerInputForwarding.Decision.REFUSED, Optional.empty());

	/** How long an unacknowledged action waits before it is sent again, in server ticks. */
	public static final int RESEND_TIMEOUT_TICKS = 20;
	/** The longest a resend waits, so a session that stays silent is not retried forever at full rate. */
	public static final int RESEND_BACKOFF_CAP_TICKS = 200;
	/** How many times an action is sent before the server stops trying to deliver it. */
	public static final int MAX_RESEND_ATTEMPTS = 4;
	/** How long an action is retried before it is given up, which is when its prediction is corrected. */
	public static final int GIVE_UP_TICKS = 400;

	/**
	 * One unacknowledged action: when it is next due, how many times it was sent, when it was first sent, and whether
	 * its target was held for a handover at the last look. A held target is waiting for its routing rather than for an
	 * answer from an owner that is stopping, so the action's window does not run while it is held and starts again
	 * when the routing resumes.
	 */
	private record Retry(long dueAt, int attempts, long firstSentAt, boolean paused) {
		private Retry resent(long now) {
			int next = Math.min(attempts + 1, MAX_RESEND_ATTEMPTS);
			return new Retry(now + Math.min(RESEND_TIMEOUT_TICKS << (next - 1), RESEND_BACKOFF_CAP_TICKS),
				next, firstSentAt, paused);
		}

		private Retry held(boolean held) {
			return new Retry(dueAt, attempts, firstSentAt, held);
		}

		/** The routing came back: the action gets a whole window from here, so the pause costs it nothing. */
		private Retry resumed(long now) {
			return new Retry(now + RESEND_TIMEOUT_TICKS, attempts, now, false);
		}

		/** Whether this action has had its last attempt and waited long enough to be given up. */
		private boolean givenUp(long now) {
			return attempts >= MAX_RESEND_ATTEMPTS && now - firstSentAt >= GIVE_UP_TICKS;
		}
	}

	/** One write a client predicted and this server will never confirm: the position it has to give back. */
	public record GivenUp(Identifier dimension, BlockPos position) {
		public GivenUp {
			Objects.requireNonNull(dimension, "dimension");
			Objects.requireNonNull(position, "position");
		}
	}

	/** One target's sequence, which is the identity of an action across its resends. */
	private record Sent(ChunkHashComparer.ChunkKey chunk, long sequence) {
	}

	private final ServerInputForwarding.Owners owners;
	private final ServerInputLanes lanes;
	/** How many predicted writes one session may have outstanding, which bounds what a client can make the server hold. */
	public static final int MAX_PREDICTED = 64;
	/** How long a predicted write stays interesting: the client's own prediction is only worth correcting that long. */
	public static final long PREDICTED_TTL_TICKS = 200;

	/** One write a client predicted locally because its action was forwarded, and the action it belongs to. */
	private record Predicted(Identifier dimension, BlockPos position, long recordedAt, Sent action) {
	}

	private final Map<UUID, Map<Sent, Retry>> retries = new java.util.HashMap<>();
	private final Map<UUID, java.util.ArrayDeque<Predicted>> predicted = new java.util.HashMap<>();
	/**
	 * The actions this server has given up on, so the routing's retained copy is never delivered later. The action is
	 * the target's own history rather than the session's: a handover moves the target, retained copy included, to
	 * another session, and the owner that took it over owes the same silence the first one did.
	 */
	private final java.util.Set<Sent> abandoned = new java.util.HashSet<>();
	/** The predictions this server has stopped trying to deliver, waiting for the caller to correct them. */
	private final Map<UUID, java.util.List<GivenUp>> givenUp = new java.util.HashMap<>();
	private long now;

	public ServerInputPath(ServerInputForwarding.Owners owners, ServerInputLanes lanes) {
		this.owners = Objects.requireNonNull(owners, "owners");
		this.lanes = Objects.requireNonNull(lanes, "lanes");
	}

	/**
	 * Decide one action at one position: left alone when no child owns the chunk, forwarded as this owner's next
	 * sequenced delivery when one does, and refused when the chunk has an owner this server has no route for.
	 */
	public ServerInputForwarding.Forwarding action(Identifier dimension, BlockPos position, UUID cause,
			InputPackets.BlockUpdate update) {
		var chunk = ServerInputForwarding.target(dimension, position);
		var owner = owners.ownerOf(chunk);
		if (owner.isEmpty()) return LEFT_ALONE;
		var routing = lanes.routing(owner.get().ownerSession());
		if (routing.isEmpty()) return REFUSED;
		var forwarding = new ServerInputForwarding(owners, routing.get()).action(dimension, position, cause, update);
		if (forwarding.decision() == ServerInputForwarding.Decision.FORWARDED) {
			var delivery = gladiatorsarius.coworld.common.protocol.InputRelay.delivery(forwarding.frame().orElseThrow());
			var sent = new Sent(chunk, delivery.sequence());
			retries.computeIfAbsent(owner.get().ownerSession(), ignored -> new java.util.HashMap<>())
				.put(sent, new Retry(now + RESEND_TIMEOUT_TICKS, 1, now, false));
			var writes = predicted.computeIfAbsent(owner.get().ownerSession(), ignored -> new java.util.ArrayDeque<>());
			if (writes.size() >= MAX_PREDICTED) writes.removeFirst();
			writes.addLast(new Predicted(dimension, position.immutable(), now, sent));
		}
		return forwarding;
	}

	/**
	 * Whether this session predicted a write at this position recently. The player's own action was drawn locally
	 * before the server answered, so a cycle carrying this position is the authoritative answer that client is owed,
	 * even though it is the one that produced it.
	 */
	public boolean predicted(UUID session, Identifier dimension, BlockPos position) {
		var writes = predicted.get(session);
		if (writes == null || writes.isEmpty()) return false;
		writes.removeIf(write -> now - write.recordedAt() > PREDICTED_TTL_TICKS);
		if (writes.isEmpty()) {
			predicted.remove(session);
			return false;
		}
		for (var write : writes) {
			if (write.dimension().equals(dimension) && write.position().equals(position)) return true;
		}
		return false;
	}

	/** Move this path's clock, which is what decides when an unacknowledged action is due again. */
	public void tick(long serverTick) {
		this.now = serverTick;
	}

	/** The sessions with a route, which are the ones a resend has to look at. */
	public java.util.Set<UUID> sessions() {
		return lanes.sessions();
	}

	/**
	 * What this session has not acknowledged yet: the actions that were sequenced for it and never came back. A
	 * delivery that was lost on the way is still here, with the sequence and cause it was given, so resending it cannot
	 * turn one action into two.
	 */
	public java.util.List<InputPackets.Delivery> replay(UUID session) {
		var pending = retries.computeIfAbsent(session, ignored -> new java.util.HashMap<>());
		sweepGivenUp(session, pending);
		boolean due = pending.isEmpty();
		for (var retry : pending.values()) {
			if (retry.dueAt() <= now) {
				due = true;
				break;
			}
		}
		if (!due) {
			if (pending.isEmpty()) retries.remove(session);
			return java.util.List.of();
		}
		var routing = lanes.routing(session);
		if (routing.isEmpty()) return java.util.List.of();
		var deliveries = new java.util.ArrayList<InputPackets.Delivery>();
		for (var delivery : routing.get().replay(session)) {
			var key = new Sent(new ChunkHashComparer.ChunkKey(delivery.scope().dimension(),
				new net.minecraft.world.level.ChunkPos(delivery.scope().x(), delivery.scope().z())), delivery.sequence());
			var retry = pending.get(key);
			if (retry == null && abandoned.contains(key)) continue;
			if (retry != null && retry.dueAt() > now) continue;
			// A target held for a handover has a sequence but nothing was ever sent, so it has no retry of its own:
			// its first send is the one that starts the clock, which is what keeps a long handover from giving up on
			// an action that was only waiting for the routing to resume.
			deliveries.add(delivery);
			pending.put(key, retry == null ? new Retry(now + RESEND_TIMEOUT_TICKS, 1, now, false)
				: retry.resent(now));
		}
		return deliveries;
	}

	/**
	 * Stops trying to deliver the actions that have had their last attempt and waited out the give-up window, and
	 * keeps the positions their predictions left behind. A given-up action is never retried again: the client's copy
	 * is corrected instead, which is the only way it can be brought back to what the real server holds.
	 */
	private void sweepGivenUp(UUID session, Map<Sent, Retry> pending) {
		var writes = predicted.get(session);
		var routing = lanes.routing(session);
		for (var iterator = pending.entrySet().iterator(); iterator.hasNext(); ) {
			var entry = iterator.next();
			var retry = entry.getValue();
			boolean held = routing.isPresent() && routing.get().paused(entry.getKey().chunk());
			// A target held for a handover is waiting for its routing rather than for an owner that is stopping, so the
			// action's window does not run while it is held, and it starts again whole when the routing comes back.
			if (held && !retry.paused()) {
				entry.setValue(retry.held(true));
				continue;
			}
			if (!held && retry.paused()) {
				entry.setValue(retry.resumed(now));
				continue;
			}
			if (held) continue;
			if (!retry.givenUp(now)) {
				continue;
			}
			iterator.remove();
		abandoned.add(entry.getKey());
			if (writes == null || writes.isEmpty()) {
				continue;
			}
			for (var writeIterator = writes.iterator(); writeIterator.hasNext(); ) {
				var write = writeIterator.next();
				if (!write.action().equals(entry.getKey())) {
					continue;
				}
				writeIterator.remove();
				givenUp.computeIfAbsent(session, ignored -> new java.util.ArrayList<>())
					.add(new GivenUp(write.dimension(), write.position()));
			}
		}
		if (writes != null && writes.isEmpty()) {
			predicted.remove(session);
		}
	}

	/**
	 * The predictions this server has given up on since the last call: every position whose action will never be
	 * confirmed, which the caller corrects with the real server's own state. Taking them clears them.
	 */
	public java.util.List<GivenUp> takeGivenUp(UUID session) {
		var waiting = givenUp.remove(session);
		return waiting == null ? java.util.List.of() : java.util.List.copyOf(waiting);
	}

	/**
	 * Forget everything this path holds for a session that has ended: the actions it never answered, the predictions it
	 * made, and the corrections it was never sent. An abandonment is kept while another route still holds its target,
	 * because the retained copy it suppresses would otherwise be delivered to the owner that took the chunk over. Call
	 * it once the session's routes are gone, and pass the session that is ending either way: it is left out of the
	 * routes the decision is made from.
	 */
	public void forget(UUID session) {
		Objects.requireNonNull(session, "session");
		retries.remove(session);
		predicted.remove(session);
		givenUp.remove(session);
		if (abandoned.isEmpty()) return;
		abandoned.removeIf(sent -> !routedElsewhere(sent.chunk(), session));
	}

	/** Whether a route other than the ending session's still holds this target, which is what keeps an abandonment. */
	private boolean routedElsewhere(ChunkHashComparer.ChunkKey chunk, UUID ending) {
		for (var session : lanes.sessions()) {
			if (session.equals(ending)) continue;
			var routing = lanes.routing(session);
			if (routing.isPresent() && routing.get().route(chunk).isPresent()) return true;
		}
		return false;
	}

	/**
	 * How many writes this session still has queued as its own predictions, which is what a give-up takes its action
	 * out of: a prediction the server has stopped delivering is not an answer its client is still owed.
	 */
	int predictions(UUID session) {
		var writes = predicted.get(session);
		return writes == null ? 0 : writes.size();
	}

	/** How many given-up actions this path is keeping silent, which is the state a session's end has to leave bounded. */
	int abandoned() {
		return abandoned.size();
	}

	/** How many actions this session still has waiting for an answer. */
	int pending(UUID session) {
		var waiting = retries.get(session);
		return waiting == null ? 0 : waiting.size();
	}

	/** Whether this session still has a retry map at all, which an empty one is not. */
	boolean tracked(UUID session) {
		return retries.containsKey(session);
	}

	/** Take one acknowledgement from an owner; only its own route can accept it. */
	public boolean acknowledge(UUID session, InputPackets.Watermark watermark) {
		boolean acknowledged = lanes.acknowledge(session, watermark);
		if (acknowledged) forgetAcknowledged(session, watermark);
		return acknowledged;
	}

	/** Nothing below the watermark can still be waiting for an answer. */
	private void forgetAcknowledged(UUID session, InputPackets.Watermark watermark) {
		var chunk = new ChunkHashComparer.ChunkKey(watermark.scope().dimension(),
			new net.minecraft.world.level.ChunkPos(watermark.scope().x(), watermark.scope().z()));
		// The routing dropped every retained copy up to this sequence to accept the acknowledgement, so an abandonment
		// at or below it has nothing left to suppress.
		abandoned.removeIf(sent -> sent.chunk().equals(chunk) && sent.sequence() <= watermark.lastAppliedSequence());
		var pending = retries.get(session);
		if (pending == null) return;
		pending.keySet().removeIf(sent -> sent.chunk().equals(chunk)
			&& sent.sequence() <= watermark.lastAppliedSequence());
		if (pending.isEmpty()) retries.remove(session);
	}

	/** The floor each chunk of one cycle has to carry, from the sequences its owner acknowledged. */
	public Map<Chunk, Long> floors(UUID session, Map<History, Frontier> installed) {
		return lanes.floors(session, installed);
	}
}
