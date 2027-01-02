package gladiatorsarius.coworld.server.sync;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import gladiatorsarius.coworld.common.sync.TokenBucket;
import gladiatorsarius.coworld.common.sync.WorldManifest;

/**
 * The world manifest each live session was sent, so a have-list can be answered against the revision it names.
 *
 * <p>A session is remembered only once a manifest was actually sent for it, and it is answered only with a have-list
 * that names that same revision: a client that answered an older manifest gets nothing, rather than a plan built from
 * a world the server has since moved past. Forgetting a session is the disconnect path, and a new accept for the same
 * session simply replaces what was held.
 *
 * <p>This holds no bytes and reads no files. It is the fact the transfer needs, kept where the server thread can reach
 * it without a second manifest build.
 *
 * <p>It also paces the answers. Answering one have-list reads up to a bounded number of the save's bytes and writes
 * them into packets, on the server thread, so a client that asks again immediately after each answer would spend the
 * whole tick on its own transfer; {@link #allowAnswer} lets one session be answered at most once per
 * {@link #MIN_ANSWER_INTERVAL_MILLIS}. The client's own retry cadence is slower than that, so a transfer that is
 * progressing is not slowed by it.
 */
public final class WorldTransferHandoff {
	/**
	 * The shortest interval between two answers to one session. A client asks again one second apart, so this only
	 * refuses a client that asks faster than the transfer can be served.
	 */
	public static final long MIN_ANSWER_INTERVAL_MILLIS = 500L;
	/** One session's world manifest and the revision the client was told. */
	public record Held(WorldManifest manifest, byte[] revisionId) {
		public Held {
			Objects.requireNonNull(manifest, "manifest");
			Objects.requireNonNull(revisionId, "revision");
			if (revisionId.length != 32) throw new IllegalArgumentException("invalid world revision");
			revisionId = revisionId.clone();
		}

		@Override
		public byte[] revisionId() {
			return revisionId.clone();
		}
	}

	private final Map<UUID, Held> bySession = new HashMap<>();
	private final Map<UUID, Long> lastAnswerAt = new HashMap<>();
	/** What each session's world transfer may still put on the wire, at the limit its accept named. */
	private final Map<UUID, TokenBucket> budgets = new HashMap<>();

	/**
	 * Remember what one session was sent, and open the bucket its transfer pays.
	 *
	 * <p>The bucket is the session's {@code sync_speed_limit}, the same number the accept carried: an answer may
	 * carry no more than the session's limit has paid for, so the transfer is paced by that limit rather than by a
	 * fixed number of megabytes. A limit of zero disables throttling, as it does everywhere else.
	 */
	public void remember(UUID sessionId, WorldManifest manifest, byte[] revisionId, long syncSpeedLimit) {
		Objects.requireNonNull(sessionId, "session id");
		bySession.put(sessionId, new Held(manifest, revisionId));
		budgets.put(sessionId, new TokenBucket(syncSpeedLimit, System::nanoTime));
	}

	/**
	 * What this session's limit pays for one answer now, debited before anything is sent.
	 *
	 * @param ceiling the most one answer may carry whatever the limit is, so one answer cannot read the whole save
	 * 	on the server thread
	 * @return the bytes this answer may carry, or zero when the limit pays for none of it yet
	 */
	public int takeAnswerAllowance(UUID sessionId, int ceiling) {
		Objects.requireNonNull(sessionId, "session id");
		TokenBucket bucket = budgets.get(sessionId);
		return bucket == null ? 0 : bucket.take(ceiling);
	}

	/** Give back the allowance an answer did not use, so the bytes it left do not wait for the next second. */
	public void returnUnspent(UUID sessionId, int bytes) {
		Objects.requireNonNull(sessionId, "session id");
		TokenBucket bucket = budgets.get(sessionId);
		// Nothing is given back for a count that is zero or negative: the bucket refuses a negative refund and a zero
		// one would not change it, so clamping is the whole rule rather than a guard in front of it.
		if (bucket != null) bucket.refund(Math.max(0, bytes));
	}

	/**
	 * What this session was sent, if the answer names the same revision.
	 *
	 * @return empty for a session with no manifest, or for one whose answer names another revision
	 */
	public Optional<Held> answer(UUID sessionId, byte[] revisionId) {
		Objects.requireNonNull(sessionId, "session id");
		Objects.requireNonNull(revisionId, "revision");
		Held held = bySession.get(sessionId);
		if (held == null || !Arrays.equals(held.revisionId(), revisionId)) return Optional.empty();
		return Optional.of(held);
	}

	/**
	 * Whether this session may be answered now, and if so, that it has been.
	 *
	 * <p>The first answer to a session always passes: a session with no answer yet has nothing to wait for. A second
	 * answer inside {@link #MIN_ANSWER_INTERVAL_MILLIS} is refused, so a have-list repeated in a burst costs the server
	 * nothing instead of a save read per packet.
	 *
	 * @param nowMillis a monotonic millisecond clock, so the interval is not a wall-clock one
	 */
	public boolean allowAnswer(UUID sessionId, long nowMillis) {
		Objects.requireNonNull(sessionId, "session id");
		Long last = lastAnswerAt.get(sessionId);
		if (last != null && nowMillis - last < MIN_ANSWER_INTERVAL_MILLIS) return false;
		lastAnswerAt.put(sessionId, nowMillis);
		return true;
	}

	/** Forget a session, which is what a disconnect does. */
	public void forget(UUID sessionId) {
		bySession.remove(sessionId);
		lastAnswerAt.remove(sessionId);
		budgets.remove(sessionId);
	}

	/** How many sessions are held; a server that forgets on disconnect does not grow without bound. */
	public int size() {
		return bySession.size();
	}
}
