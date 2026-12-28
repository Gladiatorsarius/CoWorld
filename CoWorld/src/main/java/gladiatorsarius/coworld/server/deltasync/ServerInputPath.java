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

	/** One unacknowledged action: when it is next due, and how many times it has been sent. */
	private record Retry(long dueAt, int attempts) {
		private Retry resent(long now) {
			int next = Math.min(attempts + 1, 4);
			return new Retry(now + Math.min(RESEND_TIMEOUT_TICKS << (next - 1), RESEND_BACKOFF_CAP_TICKS), next);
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

	/** One write a client predicted locally because its action was forwarded. */
	private record Predicted(Identifier dimension, BlockPos position, long recordedAt) {
	}

	private final Map<UUID, Map<Sent, Retry>> retries = new java.util.HashMap<>();
	private final Map<UUID, java.util.ArrayDeque<Predicted>> predicted = new java.util.HashMap<>();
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
			retries.computeIfAbsent(owner.get().ownerSession(), ignored -> new java.util.HashMap<>())
				.put(new Sent(chunk, delivery.sequence()), new Retry(now + RESEND_TIMEOUT_TICKS, 1));
			var writes = predicted.computeIfAbsent(owner.get().ownerSession(), ignored -> new java.util.ArrayDeque<>());
			if (writes.size() >= MAX_PREDICTED) writes.removeFirst();
			writes.addLast(new Predicted(dimension, position.immutable(), now));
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
		var pending = retries.get(session);
		if (pending == null || pending.isEmpty()) return java.util.List.of();
		boolean due = false;
		for (var retry : pending.values()) {
			if (retry.dueAt() <= now) {
				due = true;
				break;
			}
		}
		if (!due) return java.util.List.of();
		var routing = lanes.routing(session);
		if (routing.isEmpty()) return java.util.List.of();
		var deliveries = new java.util.ArrayList<InputPackets.Delivery>();
		for (var delivery : routing.get().replay(session)) {
			var key = new Sent(new ChunkHashComparer.ChunkKey(delivery.scope().dimension(),
				new net.minecraft.world.level.ChunkPos(delivery.scope().x(), delivery.scope().z())), delivery.sequence());
			var retry = pending.get(key);
			if (retry == null || retry.dueAt() > now) continue;
			deliveries.add(delivery);
			pending.put(key, retry.resent(now));
		}
		return deliveries;
	}

	/** Take one acknowledgement from an owner; only its own route can accept it. */
	public boolean acknowledge(UUID session, InputPackets.Watermark watermark) {
		boolean acknowledged = lanes.acknowledge(session, watermark);
		if (acknowledged) forgetAcknowledged(session, watermark);
		return acknowledged;
	}

	/** Nothing below the watermark can still be waiting for an answer. */
	private void forgetAcknowledged(UUID session, InputPackets.Watermark watermark) {
		var pending = retries.get(session);
		if (pending == null) return;
		var chunk = new ChunkHashComparer.ChunkKey(watermark.scope().dimension(),
			new net.minecraft.world.level.ChunkPos(watermark.scope().x(), watermark.scope().z()));
		pending.keySet().removeIf(sent -> sent.chunk().equals(chunk)
			&& sent.sequence() <= watermark.lastAppliedSequence());
		if (pending.isEmpty()) retries.remove(session);
	}

	/** The floor each chunk of one cycle has to carry, from the sequences its owner acknowledged. */
	public Map<Chunk, Long> floors(UUID session, Map<History, Frontier> installed) {
		return lanes.floors(session, installed);
	}
}
