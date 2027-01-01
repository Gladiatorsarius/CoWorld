package gladiatorsarius.coworld.server.rejoin;

import gladiatorsarius.coworld.common.protocol.RejoinPackets;
import gladiatorsarius.coworld.common.protocol.RejoinPackets.ChunkHashes;
import gladiatorsarius.coworld.common.protocol.RejoinPackets.Decision;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * The real server's side of the rejoin hash exchange: it keeps what a session declared and answers the capture the
 * snapshot path is about to send.
 *
 * <p>{@code docs/rejoin.md} fixes the comparison: "The real server compares against a consistent completed-tick
 * snapshot of its authoritative stored chunk state. A matching hash confirms that snapshot/version without resending
 * its payload. A differing hash makes the server send the full chunk; missing chunks use the same initial-sync
 * snapshot path." The capture the snapshot chain already takes for that session is exactly that consistent
 * completed-tick snapshot, so this class never captures anything of its own: the caller hashes the capture it holds,
 * asks here, and either skips the send or sends that same capture. One capture per chunk, and no second capture on a
 * mismatch.
 *
 * <p>What a session declares is untrusted and unbounded in intent, so the work is bounded: a message is capped at
 * {@link RejoinPackets#MAX_CHUNKS}, one session may hold at most {@link #MAX_PENDING} declared chunks, an entry is
 * consumed by the one capture it settles, and a declaration more than {@link #DECLARATION_WINDOW_TICKS} after the
 * session joined is ignored - the join's hashes belong to the join, and a late one would only ask about chunks already
 * sent. The held limit is a whole view square, so the area a client declares on a rejoin fits without a cutoff, and a
 * declaration that would go past it keeps the entries that still fit instead of being refused whole: a dropped message
 * would cost the client a full send for chunks it does hold while gaining nothing.
 *
 * <p>Only the real server's own chunk may be compared. A chunk a sub-server owns has its authoritative completed state
 * with that owner, so a copy here may lag; the caller answers that chunk {@code REPLACEMENT} and sends it without
 * asking this class, and a client therefore never keeps a cached copy on the strength of a stale digest.
 *
 * <p>Server thread only. It captures nothing, sends nothing and installs nothing.
 */
public final class RejoinHashExchange {
	/**
	 * The widest view distance a client can run, in chunks. Vanilla caps a client's view distance at 32, and the active
	 * area is one square of {@code 2 * radius + 1} chunks on a side.
	 */
	public static final int MAX_VIEW_RADIUS = 32;
	/**
	 * How many declared chunks one session may hold waiting for their capture: one whole view square at the widest view
	 * distance, which is the most a client's active area can name for one dimension. A full square of digests is a few
	 * hundred kilobytes, and entries are consumed as their captures go out, so the memory is short-lived.
	 */
	public static final int MAX_PENDING = (2 * MAX_VIEW_RADIUS + 1) * (2 * MAX_VIEW_RADIUS + 1);
	/**
	 * How long after a session joins its declaration still counts, in ticks.
	 *
	 * <p>Five seconds is too short for the path that produces a declaration: the client's child is launched after the
	 * accept, its loopback link has an accept timeout of two minutes and its handshake one of ten seconds before it
	 * runs at all, and only then can it name a chunk. A window that closed before the child existed would make the
	 * whole exchange a no-op. Two minutes is that launch budget; a declaration inside it is harmless whenever it
	 * arrives, because it only settles captures still to come, and one that arrives after it is ignored as before.
	 */
	public static final int DECLARATION_WINDOW_TICKS = 2400;

	private record Key(Identifier dimension, int x, int z) {
		private Key {
			Objects.requireNonNull(dimension, "dimension");
		}
	}

	private final Map<UUID, Long> joined = new HashMap<>();
	private final Map<UUID, Map<Key, byte[]>> declared = new HashMap<>();

	/** A session that may declare hashes, from this tick on. */
	public void join(UUID session, long tick) {
		Objects.requireNonNull(session, "session");
		joined.put(session, tick);
		declared.computeIfAbsent(session, ignored -> new HashMap<>());
	}

	/** Its connection ended: nothing it declared is kept or answered any more. */
	public void forget(UUID session) {
		joined.remove(Objects.requireNonNull(session, "session"));
		declared.remove(session);
	}

	/**
	 * Take one declaration from a session, keeping as many of its chunks as still fit.
	 *
	 * @return how many new chunks were kept; zero when the session is unknown, the declaration came after the window,
	 * 	the session already holds as many declared chunks as it may, or every chunk it named is already held
	 */
	public int accept(UUID session, ChunkHashes hashes, long tick) {
		Objects.requireNonNull(hashes, "hashes");
		Long joinedAt = joined.get(session);
		if (joinedAt == null || !hashes.sessionId().equals(session)) return 0;
		if (tick - joinedAt > DECLARATION_WINDOW_TICKS) return 0;
		Map<Key, byte[]> held = declared.get(session);
		if (held == null) return 0;
		int before = held.size();
		for (RejoinPackets.Entry entry : hashes.entries()) {
			if (held.size() >= MAX_PENDING) break;
			held.put(new Key(hashes.dimension(), entry.x(), entry.z()), entry.digest());
		}
		int kept = held.size() - before;
		if (kept < hashes.entries().size()) {
			CoWorldLog.debug("[rejoin] declared hashes trimmed session={} held={} declared={}", session,
				held.size(), hashes.entries().size());
		}
		return kept;
	}

	/**
	 * Settle one capture this server is about to send for a session.
	 *
	 * <p>The caller hashes the capture it already holds and passes that digest. A declared hash that matches answers
	 * {@code REUSE} and the caller must not send the capture; a declared hash that differs answers
	 * {@code REPLACEMENT} and the caller sends that same capture. Nothing declared answers empty: the chunk is sent as
	 * it is today and nothing is said about it.
	 *
	 * @param captureDigest the format-1 digest of the capture about to be sent, exactly {@link RejoinPackets#HASH_BYTES}
	 * @param authoritative whether this server is the chunk's authoritative holder. A chunk a sub-server owns is not:
	 * 	its declared hash is consumed and answered {@code REPLACEMENT} without being compared, so a client never keeps
	 * 	a copy on the strength of a digest that may lag behind that owner
	 */
	public Optional<Decision> settle(UUID session, Identifier dimension, ChunkPos position, byte[] captureDigest,
			boolean authoritative) {
		Objects.requireNonNull(dimension, "dimension");
		Objects.requireNonNull(position, "position");
		if (captureDigest == null || captureDigest.length != RejoinPackets.HASH_BYTES) {
			throw new IllegalArgumentException("a capture digest is exactly " + RejoinPackets.HASH_BYTES + " bytes");
		}
		Map<Key, byte[]> held = declared.get(session);
		if (held == null) return Optional.empty();
		byte[] declaredDigest = held.remove(new Key(dimension, position.x(), position.z()));
		if (declaredDigest == null) return Optional.empty();
		if (!authoritative) return Optional.of(Decision.REPLACEMENT);
		return Optional.of(Arrays.equals(declaredDigest, captureDigest) ? Decision.REUSE : Decision.REPLACEMENT);
	}

	/**
	 * The chunks one session declared in this dimension and this server has not settled yet.
	 *
	 * <p>They are the session's pending work: a declared chunk is answered only from a capture this server sends for it,
	 * so the plan has to reach it before the client can stop waiting. The snapshot chain takes them ahead of the view
	 * square for that reason, beside the unit the session is preparing.
	 */
	public java.util.List<net.minecraft.world.level.ChunkPos> declared(UUID session, Identifier dimension) {
		Objects.requireNonNull(dimension, "dimension");
		Map<Key, byte[]> held = declared.get(session);
		if (held == null || held.isEmpty()) return java.util.List.of();
		var positions = new java.util.ArrayList<net.minecraft.world.level.ChunkPos>(held.size());
		for (Key key : held.keySet()) {
			if (key.dimension().equals(dimension)) {
				positions.add(new net.minecraft.world.level.ChunkPos(key.x(), key.z()));
			}
		}
		return java.util.List.copyOf(positions);
	}

	/** How many declared chunks one session is still holding for a capture. */
	public int pending(UUID session) {		Map<Key, byte[]> held = declared.get(Objects.requireNonNull(session, "session"));
		return held == null ? 0 : held.size();
	}
}
