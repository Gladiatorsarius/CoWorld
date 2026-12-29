package gladiatorsarius.coworld.server.sync;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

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
 */
public final class WorldTransferHandoff {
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

	/** Remember what one session was sent. */
	public void remember(UUID sessionId, WorldManifest manifest, byte[] revisionId) {
		Objects.requireNonNull(sessionId, "session id");
		bySession.put(sessionId, new Held(manifest, revisionId));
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

	/** Forget a session, which is what a disconnect does. */
	public void forget(UUID sessionId) {
		bySession.remove(sessionId);
	}

	/** How many sessions are held; a server that forgets on disconnect does not grow without bound. */
	public int size() {
		return bySession.size();
	}
}
