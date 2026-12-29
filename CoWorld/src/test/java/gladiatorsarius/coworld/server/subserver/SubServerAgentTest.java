package gladiatorsarius.coworld.server.subserver;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles;
import gladiatorsarius.coworld.common.protocol.SubServerLink;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SubServerAgentTest {
	private static final String WORLD = "minecraft:overworld";
	private static final net.minecraft.resources.Identifier WORLD_ID =
		net.minecraft.resources.Identifier.parse(WORLD);

	private static CompletedCycles.Frontier frontier(CompletedCycles.Chunk chunk, long tick, long version) {
		return new CompletedCycles.Frontier(1L, tick, Map.of(chunk, new CompletedCycles.Boundary(version, 0L)),
			Set.of());
	}

	private static CompletedCycles.Change change(CompletedCycles.Chunk chunk, long tick, long version) {
		return new CompletedCycles.Change(chunk, 1L, tick, OptionalLong.of(version), new byte[] {1});
	}

	@Test
	void aCompletedTickMovesTheBoundaryAStopReports() {
		var versions = new SubServerChunkVersions();
		assertTrue(versions.anchor(WORLD_ID, new net.minecraft.world.level.ChunkPos(2, 3), 40L, 3L),
			"the install anchored the chunk at tick 40");
		var chunk = new CompletedCycles.Chunk(WORLD, 2, 3);

		SubServerAgent.recordCompletedTick(versions, new SubServerCycleDriver.Produced(1L,
			Map.of(new CompletedCycles.History(WORLD, new UUID(0L, 1L)), frontier(chunk, 41L, 3L)),
			Map.of(chunk, change(chunk, 41L, 3L))));

		var changed = versions.boundary(WORLD_ID, new net.minecraft.world.level.ChunkPos(2, 3)).orElseThrow();
		assertEquals(41L, changed.completedTick(), "a cycle that carried the chunk's change completes its next tick");
		assertEquals(4L, changed.version(), "and the version advances by exactly one for that tick");

		SubServerAgent.recordCompletedTick(versions, new SubServerCycleDriver.Produced(2L,
			Map.of(new CompletedCycles.History(WORLD, new UUID(0L, 1L)), frontier(chunk, 42L, 4L)), Map.of()));

		var unchanged = versions.boundary(WORLD_ID, new net.minecraft.world.level.ChunkPos(2, 3)).orElseThrow();
		assertEquals(42L, unchanged.completedTick(), "a heartbeat still completes the tick");
		assertEquals(4L, unchanged.version(), "but a tick that changed nothing keeps the version");
	}

	@Test
	void stopsWhenItsParentClosesStdin() throws Exception {
		AtomicInteger stops = new AtomicInteger();

		Thread lifeline = SubServerAgent.lifeline(new ByteArrayInputStream(new byte[0]), stops::incrementAndGet);
		lifeline.join(5_000);

		assertFalse(lifeline.isAlive());
		assertEquals(1, stops.get());
	}

	@Test
	void discardsInputBeforeStopping() throws Exception {
		AtomicInteger stops = new AtomicInteger();
		ByteArrayInputStream input = new ByteArrayInputStream("say hello\n".getBytes(StandardCharsets.UTF_8));

		SubServerAgent.lifeline(input, stops::incrementAndGet).join(5_000);

		assertEquals(0, input.available());
		assertEquals(1, stops.get());
	}

	@Test
	void dropsASilentStrayConnectionAndAcceptsTheRealClient() throws Exception {
		byte[] token = new byte[SubServerLink.TOKEN_BYTES];
		AtomicReference<Socket> accepted = new AtomicReference<>();
		try (ServerSocket listener = new ServerSocket(0, 4, InetAddress.getLoopbackAddress())) {
			Thread acceptor = new Thread(() -> {
				try {
					accepted.set(SubServerAgent.awaitLink(listener, token, 5_000, 100));
				} catch (Exception exception) {
					throw new AssertionError(exception);
				}
			});
			acceptor.start();
			try (Socket stray = new Socket(InetAddress.getLoopbackAddress(), listener.getLocalPort())) {
				stray.setSoTimeout(2_000);
				try (Socket client = new Socket(InetAddress.getLoopbackAddress(), listener.getLocalPort())) {
					client.setSoTimeout(2_000);
					OutputStream out = client.getOutputStream();
					SubServerLink.writeHello(out, token);
					SubServerLink.awaitAccept(client.getInputStream());
				}
				assertEquals(-1, stray.getInputStream().read());
			}
			acceptor.join(5_000);
			assertFalse(acceptor.isAlive());
			assertNotNull(accepted.get());
		}
	}

	@Test
	void givesUpWhenNobodyConnectsInTime() throws Exception {
		byte[] token = new byte[SubServerLink.TOKEN_BYTES];
		try (ServerSocket listener = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
			assertNull(SubServerAgent.awaitLink(listener, token, 50, 50));
		}
	}

	@Test
	void clearsTheHandshakeTimeoutOnTheAcceptedLink() throws Exception {
		byte[] token = new byte[SubServerLink.TOKEN_BYTES];
		try (ServerSocket listener = new ServerSocket(0, 2, InetAddress.getLoopbackAddress())) {
			Thread acceptor = new Thread(() -> {
				try (Socket accepted = SubServerAgent.awaitLink(listener, token, 5_000, 200)) {
					assertNotNull(accepted);
					assertEquals(0, accepted.getSoTimeout());
				} catch (Exception exception) {
					throw new AssertionError(exception);
				}
			});
			acceptor.start();
			try (Socket client = new Socket(InetAddress.getLoopbackAddress(), listener.getLocalPort())) {
				client.setSoTimeout(2_000);
				SubServerLink.writeHello(client.getOutputStream(), token);
				SubServerLink.awaitAccept(client.getInputStream());
			}
			acceptor.join(5_000);
			assertFalse(acceptor.isAlive());
		}
	}

	@Test
	void survivesAStrayThatConnectsAndClosesAtOnce() throws Exception {
		byte[] token = new byte[SubServerLink.TOKEN_BYTES];
		AtomicReference<Socket> accepted = new AtomicReference<>();
		try (ServerSocket listener = new ServerSocket(0, 4, InetAddress.getLoopbackAddress())) {
			Thread acceptor = new Thread(() -> {
				try {
					accepted.set(SubServerAgent.awaitLink(listener, token, 5_000, 200));
				} catch (Exception exception) {
					throw new AssertionError(exception);
				}
			});
			acceptor.start();
			new Socket(InetAddress.getLoopbackAddress(), listener.getLocalPort()).close();
			try (Socket client = new Socket(InetAddress.getLoopbackAddress(), listener.getLocalPort())) {
				client.setSoTimeout(2_000);
				SubServerLink.writeHello(client.getOutputStream(), token);
				SubServerLink.awaitAccept(client.getInputStream());
			}
			acceptor.join(5_000);
			assertFalse(acceptor.isAlive());
			assertNotNull(accepted.get());
		}
	}

	@Test
	void reportsNoTimeLeftAfterItsDeadline() {
		assertEquals(0, SubServerAgent.remainingMillis(1_000L, 1_000L));
		assertEquals(0, SubServerAgent.remainingMillis(1_000L, 2_000L));
		assertEquals(2, SubServerAgent.remainingMillis(1_500_000L, 1_000L));
		assertEquals(2_000, SubServerAgent.remainingMillis(2_000_000_000L, 0L));
	}

	@Test
	void onlyTheLaunchedChildTakesTheSubServerRole() {
		String previous = System.getProperty("coworld.role");
		try {
			System.clearProperty("coworld.role");
			assertFalse(SubServerAgent.isSubServerRole());

			System.setProperty("coworld.role", "subserver");
			assertTrue(SubServerAgent.isSubServerRole());
		} finally {
			if (previous == null) {
				System.clearProperty("coworld.role");
			} else {
				System.setProperty("coworld.role", previous);
			}
		}
	}

}
