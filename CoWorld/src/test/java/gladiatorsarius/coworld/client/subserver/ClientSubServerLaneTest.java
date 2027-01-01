package gladiatorsarius.coworld.client.subserver;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets;
import gladiatorsarius.coworld.common.protocol.SubServerLink;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncManifest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ClientSubServerLaneTest {
	private static final byte[] TOKEN = new byte[SubServerLink.TOKEN_BYTES];

	static {
		java.util.Arrays.fill(TOKEN, (byte) 5);
	}

	@TempDir
	Path temp;

	private final List<String> log = new CopyOnWriteArrayList<>();
	private final ByteArrayOutputStream outbound = new ByteArrayOutputStream();
	private final AtomicReference<SubServerHandoverRelay.Link> installed = new AtomicReference<>();
	private final AtomicInteger installs = new AtomicInteger();
	private final AtomicInteger staged = new AtomicInteger();

	@Test
	void startsTheChildForTheAcceptedRevisionAndInstallsItsLink() throws IOException {
		ClientSubServerLane lane = lane();

		assertTrue(lane.start(manifest(), CoWorldPackets.ModStateVerdict.COMPATIBLE));

		awaitStage(lane.host(), SubServerLifecycle.Stage.STARTUP_WITHOUT_OWNERSHIP);
		assertNotNull(installed.get(), "the link must be installed once the child is up");
		installed.get().send(new byte[]{4, 5, 6});
		byte[] written = outbound.toByteArray();
		assertArrayEquals(new byte[]{4, 5, 6},
			java.util.Arrays.copyOfRange(written, written.length - 3, written.length));
		lane.close();
	}

	@Test
	void aSecondAcceptedRevisionDoesNotReplaceARunningChild() throws IOException {
		ClientSubServerLane lane = lane();
		lane.start(manifest(), CoWorldPackets.ModStateVerdict.COMPATIBLE);
		awaitStage(lane.host(), SubServerLifecycle.Stage.STARTUP_WITHOUT_OWNERSHIP);
		int installsAfterFirst = installs.get();

		assertFalse(lane.start(manifest(), CoWorldPackets.ModStateVerdict.COMPATIBLE));

		assertEquals(installsAfterFirst, installs.get(), "a refused start must not reinstall the link");
		lane.close();
	}

	@Test
	void refusesToLaunchWithoutPositiveModStateEvidence() throws IOException {
		for (var verdict : List.of(CoWorldPackets.ModStateVerdict.UNVERIFIED, CoWorldPackets.ModStateVerdict.VETOED)) {
			ClientSubServerLane lane = lane();

			assertFalse(lane.start(manifest(), verdict), "a launch is permitted only on positive evidence");

			assertTrue(lane.host().stage().isEmpty(), "no child may start on a verdict that does not permit it");
			assertNull(installed.get(), "no link may be installed for a refused launch");
		}
	}

	@Test
	void handingBackDropsTheLinkBeforeStoppingTheChild() throws IOException {
		ClientSubServerLane lane = lane();
		lane.start(manifest(), CoWorldPackets.ModStateVerdict.COMPATIBLE);
		awaitStage(lane.host(), SubServerLifecycle.Stage.STARTUP_WITHOUT_OWNERSHIP);

		lane.handBack();

		assertNull(installed.get(), "a hand-back must leave no link behind");
		assertEquals(SubServerLifecycle.Stage.CLOSED, lane.host().stage().orElseThrow());
	}

	@Test
	void aChildThatEndsByItselfDropsTheInstalledLink() throws IOException {
		ClientSubServerLane lane = lane();
		lane.start(manifest(), CoWorldPackets.ModStateVerdict.COMPATIBLE);
		awaitStage(lane.host(), SubServerLifecycle.Stage.STARTUP_WITHOUT_OWNERSHIP);
		assertNotNull(installed.get());

		// A child that ends on its own never passes through handBack or close, which used to be the only two places the
		// link was cleared: run 53124710495 asked a child that had died nineteen seconds earlier.
		lane.host().fail("the child ended by itself");

		assertNull(installed.get(), "a child that ends by itself must leave no link behind");
		lane.close();
	}

	@Test
	void aChildThatEndsWhileItsLinkIsInstalledLeavesNoLink() throws IOException {
		ClientSubServerHost host = host();
		var links = new CopyOnWriteArrayList<SubServerHandoverRelay.Link>();
		// The child ends in the window between the start returning and the install: its close is reported before the
		// install runs, so the install is what would put a dead link back into the relay.
		ClientSubServerLane lane = new ClientSubServerLane(host, link -> {
			links.add(link);
			if (link != null) {
				host.fail("the child ended while its link was installed");
			}
		}, (manifest, cacheRoot, heapMb) -> plan(), temp, 512, (manifest, plan) -> { });

		assertTrue(lane.start(manifest(), CoWorldPackets.ModStateVerdict.COMPATIBLE));
		assertTrue(links.size() >= 2, "the install is followed by the clear that takes it back");
		assertNull(links.get(links.size() - 1), "a dead link must not stay installed");
		// And the link the relay held before the clear refuses rather than writing into a child that is gone: the
		// installed send is the lane's own, and it names the same reason the lifecycle does.
		java.io.IOException refused = assertThrows(java.io.IOException.class,
			() -> links.getFirst().send(new byte[]{1, 2, 3}));
		assertEquals("no child link", refused.getMessage());
		lane.close();
	}


	@Test
	void closingDropsTheLinkAndStopsTheChild() throws IOException {
		ClientSubServerLane lane = lane();
		lane.start(manifest(), CoWorldPackets.ModStateVerdict.COMPATIBLE);

		lane.close();

		assertNull(installed.get());
		assertFalse(lane.host().running());
	}

	@Test
	void aRefusedWorldStagingDoesNotStartTheChild() {
		ClientSubServerHost host = host();
		host.session(new java.util.UUID(0L, 0xAA));
		ClientSubServerLane lane = new ClientSubServerLane(host, link -> installed.set(link),
			(manifest, cacheRoot, heapMb) -> plan(), temp, 512, (manifest, plan) -> {
				throw new IOException("no world to stage");
			});

		assertThrows(IOException.class, () -> lane.start(manifest(), CoWorldPackets.ModStateVerdict.COMPATIBLE));

		assertFalse(host.running());
		assertEquals(0, installs.get());
	}

	@Test
	void theWorldIsStagedBeforeTheChildStarts() throws IOException {
		ClientSubServerLane lane = lane();

		assertTrue(lane.start(manifest(), CoWorldPackets.ModStateVerdict.COMPATIBLE));

		assertEquals(1, staged.get());
	}

	private ClientSubServerHost host() {
		AtomicReference<FakeChild> child = new AtomicReference<>(FakeChild.announcing(1));
		ClientSubServerHost host = new ClientSubServerHost(
			plan -> new SubServerProcess(plan, (command, directory) -> child.get(), log::add,
				new SubServerProcess.Limits(2_000, 20), (condition, timeoutMillis) -> {
					long deadline = System.nanoTime() + timeoutMillis * 1_000_000L;
					while (System.nanoTime() < deadline) {
						if (condition.getAsBoolean()) {
							return true;
						}
						Thread.onSpinWait();
					}
					return condition.getAsBoolean();
				}),
			(port, token, timeout) -> SubServerTransport.over(openLink(), outbound, token),
			log::add, 1_000);
		host.session(new java.util.UUID(0L, 0xAA));
		return host;
	}

	private ClientSubServerLane lane() {
		ClientSubServerHost host = host();
		return new ClientSubServerLane(host, link -> {
			installs.incrementAndGet();
			installed.set(link);
		}, (manifest, cacheRoot, heapMb) -> plan(), temp, 512, (manifest, plan) -> staged.incrementAndGet());
	}

	private static InputStream openLink() {
		byte[] accept = SubServerTransport.acceptBytes();
		return new InputStream() {
			private int index;

			@Override
			public int read() {
				if (index < accept.length) {
					return accept[index++] & 0xFF;
				}
				java.util.concurrent.locks.LockSupport.park();
				return -1;
			}
		};
	}

	private static SyncManifest manifest() throws IOException {
		try {
			byte[] digest = java.security.MessageDigest.getInstance("SHA-256").digest(TOKEN);
			return new SyncManifest(java.util.UUID.randomUUID(), java.util.UUID.randomUUID(),
				java.util.UUID.randomUUID(), "0.117.0-alpha", "26.3", 1, 1,
				gladiatorsarius.coworld.common.protocol.ProtocolVersion.V1_SCHEMA_ID,
				gladiatorsarius.coworld.common.protocol.ProtocolVersion.V1_SCHEMA_VERSION,
				new gladiatorsarius.coworld.common.protocol.SyncPackets.RuntimeArtifact("server.jar", 7, digest),
				List.of());
		} catch (java.security.NoSuchAlgorithmException exception) {
			throw new IOException(exception);
		}
	}

	@Test
	void aChildHeapMustBePositive() {
		var host = host();
		assertThrows(IllegalArgumentException.class, () -> new ClientSubServerLane(host, link -> { },
			(manifest, cacheRoot, heapMb) -> plan(), temp, 0, (manifest, plan) -> { }));
	}

	@Test
	void aRefusedStagingReleasesThePlanItPrepared() {
		var closes = new AtomicInteger();
		var host = host();
		var lane = new ClientSubServerLane(host, link -> installed.set(link),
			(manifest, cacheRoot, heapMb) -> new SubServerRuntime.Plan(temp, List.of("java", "Main"),
				temp.resolve("token"), TOKEN, temp, closes::incrementAndGet),
			temp, 512, (manifest, plan) -> {
				throw new IOException("no world to stage");
			});

		assertThrows(IOException.class, () -> lane.start(manifest(), CoWorldPackets.ModStateVerdict.COMPATIBLE));

		assertEquals(1, closes.get(), "a staging that fails releases the revision the plan pinned");
	}

	@Test
	void aRefusedLaunchAndAPreparedPlanBothSaySo() throws IOException {
		var lane = lane();
		gladiatorsarius.coworld.client.log.CoWorldLog.configure("debug");
		try (var log = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldClient")) {
			assertFalse(lane.start(manifest(), CoWorldPackets.ModStateVerdict.VETOED));
			assertEquals("INFO", log.only("[subserver] launch refused verdict="));

			assertTrue(lane.start(manifest(), CoWorldPackets.ModStateVerdict.COMPATIBLE));
			assertEquals("INFO", log.only("[subserver] child plan prepared"));
		} finally {
			gladiatorsarius.coworld.client.log.CoWorldLog.configure("info");
			lane.close();
		}
	}

	private SubServerRuntime.Plan plan() {
		return new SubServerRuntime.Plan(temp, List.of("java", "Main"), temp.resolve("token"), TOKEN, temp,
			() -> { });
	}

	private static void awaitStage(ClientSubServerHost host, SubServerLifecycle.Stage expected) {
		long deadline = System.nanoTime() + 5_000_000_000L;
		while (System.nanoTime() < deadline && host.stage().orElse(null) != expected) {
			Thread.onSpinWait();
		}
		assertEquals(expected, host.stage().orElse(null));
	}
}
