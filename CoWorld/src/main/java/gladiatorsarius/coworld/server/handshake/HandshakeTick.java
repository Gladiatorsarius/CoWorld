package gladiatorsarius.coworld.server.handshake;

import java.util.Objects;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets;
import gladiatorsarius.coworld.common.protocol.ProtocolVersion;

/**
 * One tick of the handshake loop, and the result it produced with the peer facts an accept has to carry.
 *
 * <p>The only {@link CoWorldPackets.Accept} a session gets is decided on the tick the last probe echo lands, not in the
 * Hello receiver: a Hello only starts the probes. That accept carries two facts of the peer's own, the cache it
 * declared, which the sync start hands on, and the wire version it announced, which gates the world manifest, and both
 * are read from the handler here, on the tick that produced the result. A loop that dispatched the tick's result
 * without them sent every accept as a peer that announced nothing, so no world manifest was ever offered from this
 * path.
 *
 * <p>{@link Result#offersWorldManifest()} is the same question the accept path asks, so a test of a tick's result
 * covers the gate the send applies. The handler itself is built on a joined connection, which is why the loop's work is
 * expressed against {@link Peer}.
 */
public final class HandshakeTick {
	/** The handler facts one tick of the loop needs. */
	public interface Peer {
		/** Whether this peer is still negotiating, so this tick has work to do for it. */
		boolean negotiating();

		void tick(long serverTick);

		Object pollKeepAlive();

		Object expiredResult();

		CoWorldPackets.CacheDeclaration declaredCache();

		int peerProtocolVersion();
	}

	/** One handshake result to send, with the peer facts an accept carries. */
	public record Result(Object payload, CoWorldPackets.CacheDeclaration declared, int peerProtocolVersion) {
		public Result {
			Objects.requireNonNull(payload, "handshake result");
		}

		/**
		 * Whether this result is the accept the world manifest follows.
		 *
		 * <p>The manifest and the parts behind it are a V3 payload, so a peer that announced an older version is
		 * offered none at all rather than one whose parts it could not read.
		 */
		public boolean offersWorldManifest() {
			return payload instanceof CoWorldPackets.Accept && peerProtocolVersion >= ProtocolVersion.V3;
		}
	}

	/**
	 * The result of the probes this tick answered, or null when it answered none.
	 *
	 * <p>A peer that is no longer negotiating is not ticked: its windows have expired and its handler is done with the
	 * handshake.
	 */
	public static Result poll(Peer peer, long serverTick) {
		Objects.requireNonNull(peer, "peer");
		if (!peer.negotiating()) return null;
		peer.tick(serverTick);
		return of(peer, peer.pollKeepAlive());
	}

	/** The result of a negotiation window that ran out on this tick, or null when none did. */
	public static Result expired(Peer peer) {
		Objects.requireNonNull(peer, "peer");
		if (!peer.negotiating()) return null;
		return of(peer, peer.expiredResult());
	}

	/** One result of this peer's negotiation, with the facts its accept has to carry. */
	public static Result of(Peer peer, Object payload) {
		Objects.requireNonNull(peer, "peer");
		return payload == null ? null : new Result(payload, peer.declaredCache(), peer.peerProtocolVersion());
	}

	private HandshakeTick() {
	}
}
