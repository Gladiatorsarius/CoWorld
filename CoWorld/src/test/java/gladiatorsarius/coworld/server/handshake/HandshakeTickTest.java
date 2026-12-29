package gladiatorsarius.coworld.server.handshake;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets.Accept;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets.CacheDeclaration;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets.Decline;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets.ModStateVerdict;
import gladiatorsarius.coworld.common.protocol.ProtocolVersion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What the handshake tick loop dispatches, and the peer facts the accept it dispatches has to carry.
 *
 * <p>The accept of a session is decided on the tick the last probe echo lands, so this is the path every accepted
 * session takes; a unit test reaches it with the handler replaced, because the handler itself is built on a joined
 * connection.
 */
class HandshakeTickTest {
	private static final UUID SESSION = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
	private static final UUID SERVER = UUID.fromString("00000000-0000-0000-0000-0000000000a2");
	private static final UUID WORLD = UUID.fromString("00000000-0000-0000-0000-0000000000a3");

	private static Accept accept() {
		return new Accept(ProtocolVersion.ANNOUNCED, 4, 1_000_000L, SESSION, ModStateVerdict.UNVERIFIED);
	}

	private static CacheDeclaration declaration() {
		return new CacheDeclaration(SERVER, WORLD, "2.1.0", "26.3", 1, 1, ProtocolVersion.V1_SCHEMA_ID,
			ProtocolVersion.V1_SCHEMA_VERSION, List.of());
	}

	/** A peer whose negotiation answers with what the test gives it, and which records that it was ticked. */
	private static final class Peer implements HandshakeTick.Peer {
		private final Object keepAlive;
		private final Object expired;
		private final CacheDeclaration declared;
		private final int version;
		private boolean negotiating = true;
		private int ticks;

		private Peer(Object keepAlive, Object expired, CacheDeclaration declared, int version) {
			this.keepAlive = keepAlive;
			this.expired = expired;
			this.declared = declared;
			this.version = version;
		}

		@Override public boolean negotiating() {
			return negotiating;
		}

		@Override public void tick(long serverTick) {
			ticks++;
		}

		@Override public Object pollKeepAlive() {
			return keepAlive;
		}

		@Override public Object expiredResult() {
			return expired;
		}

		@Override public CacheDeclaration declaredCache() {
			return declared;
		}

		@Override public int peerProtocolVersion() {
			return version;
		}
	}

	/**
	 * The accept the tick loop sends carries the version the peer announced, which is what offers it a world manifest.
	 * The loop used to dispatch this result with no version at all, and every accept read as a peer that announced
	 * nothing.
	 */
	@Test
	void theAcceptTheLoopSendsCarriesTheVersionThePeerAnnounced() {
		Accept accept = accept();
		Peer peer = new Peer(accept, null, null, ProtocolVersion.V3);

		HandshakeTick.Result result = HandshakeTick.poll(peer, 7L);

		assertSame(accept, result.payload());
		assertEquals(ProtocolVersion.V3, result.peerProtocolVersion());
		assertEquals(1, peer.ticks, "the tick the loop is on is what the handler is ticked with");
		assertTrue(result.offersWorldManifest(), "a peer at V3 is offered the world manifest");
	}

	@Test
	void theAcceptCarriesTheCacheTheClientDeclared() {
		CacheDeclaration declared = declaration();
		Peer peer = new Peer(accept(), null, declared, ProtocolVersion.V3);

		HandshakeTick.Result result = HandshakeTick.poll(peer, 1L);

		assertSame(declared, result.declared(), "the sync start is handed the cache the client declared");
	}

	@Test
	void anAcceptToAPeerBelowTheVersionOffersNoManifest() {
		Peer peer = new Peer(accept(), null, null, ProtocolVersion.V2);

		HandshakeTick.Result result = HandshakeTick.poll(peer, 1L);

		assertEquals(ProtocolVersion.V2, result.peerProtocolVersion());
		assertFalse(result.offersWorldManifest(), "a peer that cannot read the parts is offered no manifest");
	}

	@Test
	void aProbeIsDispatchedWithTheSameFactsSoTheAnswerIsAddressedTheSame() {
		Peer peer = new Peer(new Object(), null, null, ProtocolVersion.V3);

		HandshakeTick.Result result = HandshakeTick.poll(peer, 1L);

		assertEquals(ProtocolVersion.V3, result.peerProtocolVersion());
		assertFalse(result.offersWorldManifest(), "a probe is not an accept");
	}

	@Test
	void aTickThatAnswersNoProbeDispatchesNothing() {
		Peer peer = new Peer(null, null, null, ProtocolVersion.V3);

		assertNull(HandshakeTick.poll(peer, 3L));
		assertEquals(1, peer.ticks, "the handler is still ticked on a tick that answers nothing");
	}

	@Test
	void aPeerThatIsNoLongerNegotiatingIsNotTicked() {
		Peer peer = new Peer(accept(), null, null, ProtocolVersion.V3);
		peer.negotiating = false;

		assertNull(HandshakeTick.poll(peer, 3L));
		assertNull(HandshakeTick.expired(peer));
		assertEquals(0, peer.ticks);
	}

	@Test
	void anExpiredWindowIsDispatchedWithThePeerFacts() {
		Peer peer = new Peer(null, new Decline(Decline.FAILED_NEGOTIATION), null, ProtocolVersion.V3);

		HandshakeTick.Result result = HandshakeTick.expired(peer);

		assertTrue(result.payload() instanceof Decline);
		assertEquals(ProtocolVersion.V3, result.peerProtocolVersion());
	}
}
