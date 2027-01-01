package gladiatorsarius.coworld.client.subserver;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;

import gladiatorsarius.coworld.common.protocol.SubServerLink;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SubServerTransportTest {
	private static final byte[] TOKEN = new byte[SubServerLink.TOKEN_BYTES];

	@Test
	void completesTheTokenHandshakeAndCarriesFrames() throws Exception {
		ByteArrayOutputStream childIn = new ByteArrayOutputStream();
		ByteArrayOutputStream frame = new ByteArrayOutputStream();
		SubServerLink.writeFrame(frame, new byte[]{4, 5});
		ByteArrayInputStream childOut = new ByteArrayInputStream(concat(SubServerTransport.acceptBytes(),
			frame.toByteArray()));

		SubServerTransport transport = SubServerTransport.over(childOut, childIn, TOKEN);
		transport.send(new byte[]{9});

		ByteArrayInputStream sent = new ByteArrayInputStream(childIn.toByteArray());
		assertArrayEquals(TOKEN, SubServerLink.readHello(sent).token());
		assertArrayEquals(new byte[]{9}, SubServerLink.readFrame(sent));
		assertArrayEquals(new byte[]{4, 5}, transport.receive());
		assertNull(transport.receive());
	}

	@Test
	void readsBackToBackFrames() throws Exception {
		ByteArrayOutputStream frames = new ByteArrayOutputStream();
		SubServerLink.writeFrame(frames, new byte[]{1});
		SubServerLink.writeFrame(frames, new byte[]{2, 3});

		SubServerTransport transport = SubServerTransport.over(
			new ByteArrayInputStream(concat(SubServerTransport.acceptBytes(), frames.toByteArray())),
			new ByteArrayOutputStream(), TOKEN);

		assertArrayEquals(new byte[]{1}, transport.receive());
		assertArrayEquals(new byte[]{2, 3}, transport.receive());
		assertNull(transport.receive());
	}

	@Test
	void rejectsARefusedHandshake() {
		ByteArrayOutputStream childOut = new ByteArrayOutputStream();
		try {
			SubServerLink.writeRefuse(childOut, SubServerLink.REFUSE_TOKEN);
		} catch (Exception exception) {
			throw new AssertionError(exception);
		}

		SubServerLink.LinkException failure = assertThrows(SubServerLink.LinkException.class,
			() -> SubServerTransport.over(new ByteArrayInputStream(childOut.toByteArray()),
				new ByteArrayOutputStream(), TOKEN));

		assertEquals(SubServerLink.REFUSE_TOKEN, failure.reason());
	}

	@Test
	void aTransportWithoutASocketHasNoTimeoutToReport() throws Exception {
		ByteArrayOutputStream childIn = new ByteArrayOutputStream();
		ByteArrayInputStream childOut = new ByteArrayInputStream(SubServerTransport.acceptBytes());

		SubServerTransport transport = SubServerTransport.over(childOut, childIn, TOKEN);

		assertEquals(-1, transport.socketTimeoutMillis());
		transport.close();
	}

	@Test
	void aRefusedHandshakeClosesTheSocketItOpened() throws Exception {
		try (var server = new java.net.ServerSocket(0, 1, java.net.InetAddress.getLoopbackAddress())) {
			var closed = new java.util.concurrent.CompletableFuture<Boolean>();
			var child = Thread.ofVirtual().start(() -> {
				try (var accepted = server.accept()) {
					accepted.setSoTimeout(3_000);
					SubServerLink.readHello(accepted.getInputStream());
					SubServerLink.writeRefuse(accepted.getOutputStream(), SubServerLink.REFUSE_TOKEN);
					closed.complete(accepted.getInputStream().read() == -1);
				} catch (Exception ignored) {
					// The assertion below reports what happened.
				}
			});

			assertThrows(SubServerLink.LinkException.class,
				() -> SubServerTransport.connect(server.getLocalPort(), TOKEN, 3_000));

			assertTrue(closed.get(2, java.util.concurrent.TimeUnit.SECONDS).booleanValue(),
				"a refused handshake closes the socket it opened");
			child.join();
		}
	}

	@Test
	void rejectsAnImpossiblePort() {
		assertThrows(IllegalArgumentException.class, () -> SubServerTransport.connect(0, TOKEN, 1));
		assertThrows(IllegalArgumentException.class, () -> SubServerTransport.connect(70_000, TOKEN, 1));
		// The highest port is a real port, so it is not refused before the connect is even tried.
		assertThrows(java.io.IOException.class, () -> SubServerTransport.connect(0xFFFF, TOKEN, 1));
	}

	@Test
	void closingTheLinkClosesTheSocketTheChildIsOn() throws Exception {
		try (var server = new java.net.ServerSocket(0, 1, java.net.InetAddress.getLoopbackAddress())) {
			var closed = new java.util.concurrent.CompletableFuture<Boolean>();
			var child = Thread.ofVirtual().start(() -> {
				try (var accepted = server.accept()) {
					accepted.setSoTimeout(2_000);
					SubServerLink.readHello(accepted.getInputStream());
					SubServerLink.writeAccept(accepted.getOutputStream());
					closed.complete(accepted.getInputStream().read() == -1);
				} catch (Exception ignored) {
					// The assertion below reports what happened.
				}
			});
			SubServerTransport transport = SubServerTransport.connect(server.getLocalPort(), TOKEN, 2_000);

			transport.close();

			assertTrue(closed.get(2, java.util.concurrent.TimeUnit.SECONDS).booleanValue(),
				"closing the link closes the socket the child is on");
			child.join();
		}
	}

	@Test
	void theHandshakeTimeoutIsNotTheLinksReadTimeout() throws Exception {
		try (var server = new java.net.ServerSocket(0, 1, java.net.InetAddress.getLoopbackAddress())) {
			// The child holds its frame on a latch that the test only opens at the end, so the frame cannot arrive
			// before the client's handshake budget has run out.
			var release = new java.util.concurrent.CountDownLatch(1);
			var child = Thread.ofVirtual().start(() -> {
				try (var accepted = server.accept()) {
					SubServerLink.writeAccept(accepted.getOutputStream());
					release.await(400, java.util.concurrent.TimeUnit.MILLISECONDS);
					SubServerLink.writeFrame(accepted.getOutputStream(), new byte[]{4, 5, 6});
					release.await(2, java.util.concurrent.TimeUnit.SECONDS);
				} catch (Exception ignored) {
					// The test is over either way.
				}
			});
			// The budget covers the handshake only: a frame that arrives after it still comes through the link.
			SubServerTransport transport = SubServerTransport.connect(server.getLocalPort(), TOKEN, 200);

			assertArrayEquals(new byte[]{4, 5, 6}, transport.receive(),
				"the handshake's timeout does not outlive the handshake");
			release.countDown();
			transport.close();
			child.join();
		}
	}

	@Test
	void aConnectedLinkHasNoReadTimeoutAndClosesItsSocket() throws Exception {
		try (var server = new java.net.ServerSocket(0, 1, java.net.InetAddress.getLoopbackAddress())) {
			// The child keeps its end open until the test lets it go, so the link stays readable for as long as the
			// test needs it rather than for a fixed time.
			var release = new java.util.concurrent.CountDownLatch(1);
			var child = Thread.ofVirtual().start(() -> {
				try (var accepted = server.accept()) {
					SubServerLink.writeAccept(accepted.getOutputStream());
					release.await(2, java.util.concurrent.TimeUnit.SECONDS);
				} catch (Exception ignored) {
					// The test is over either way.
				}
			});
			SubServerTransport transport = SubServerTransport.connect(server.getLocalPort(), TOKEN, 2_000);
			// The handshake timeout is not the link's timeout: a connected link waits indefinitely.
			assertEquals(0, transport.socketTimeoutMillis());

			transport.close();

			assertEquals(-1, transport.socketTimeoutMillis(), "a closed link has no socket left to report on");
			release.countDown();
			child.join();
		}
	}

	private static byte[] concat(byte[] first, byte[] second) {
		byte[] joined = new byte[first.length + second.length];
		System.arraycopy(first, 0, joined, 0, first.length);
		System.arraycopy(second, 0, joined, first.length, second.length);
		return joined;
	}
}
