package gladiatorsarius.coworld.client.subserver;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;

import gladiatorsarius.coworld.common.protocol.SubServerLink;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SubServerTransportSocketTest {
	private static final byte[] TOKEN = new byte[SubServerLink.TOKEN_BYTES];

	@Test
	void clearsTheHandshakeTimeoutOnTheLiveLink() throws Exception {
		try (ServerSocket listener = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
			Thread child = new Thread(() -> {
				try (Socket accepted = listener.accept()) {
					SubServerLink.serveHandshake(accepted.getInputStream(), accepted.getOutputStream(), TOKEN);
					accepted.getInputStream().read();
				} catch (IOException | SubServerLink.LinkException ignored) {
					// The client closing the link ends this helper.
				}
			});
			child.setDaemon(true);
			child.start();

			SubServerTransport transport = SubServerTransport.connect(listener.getLocalPort(), TOKEN, 200);

			assertEquals(0, transport.socketTimeoutMillis());
			transport.close();
		}
	}

	@Test
	void givesUpWhenTheChildNeverAnswersTheHandshake() throws Exception {
		try (ServerSocket listener = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
			Thread silentChild = new Thread(() -> {
				try (Socket accepted = listener.accept()) {
					accepted.getInputStream().read();
				} catch (IOException ignored) {
					// The client closing the socket ends this helper.
				}
			});
			silentChild.setDaemon(true);
			silentChild.start();

			long started = System.nanoTime();

			assertTrue(throwsLinkFailure(listener.getLocalPort()));
			assertTrue(System.nanoTime() - started < 5_000_000_000L);
		}
	}

	private static boolean throwsLinkFailure(int port) {
		try {
			SubServerTransport.connect(port, TOKEN, 200).close();
			return false;
		} catch (IOException | SubServerLink.LinkException expected) {
			return true;
		}
	}
}
