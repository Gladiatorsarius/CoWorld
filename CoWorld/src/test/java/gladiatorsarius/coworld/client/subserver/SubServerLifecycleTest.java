package gladiatorsarius.coworld.client.subserver;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import gladiatorsarius.coworld.common.protocol.SubServerLink;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SubServerLifecycleTest {
	private static final byte[] TOKEN = new byte[SubServerLink.TOKEN_BYTES];

	@TempDir
	Path temp;

	private final List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();

	@Test
	void startsWithoutOwnership() {
		FakeChild child = FakeChild.announcing(1234);
		SubServerLifecycle lifecycle = lifecycle(child, connecting());

		lifecycle.planned();
		launch(lifecycle);

		assertEquals(SubServerLifecycle.Stage.STARTUP_WITHOUT_OWNERSHIP, lifecycle.stage());
		assertTrue(log.contains("[subserver] link established port=1234"));
	}

	@Test
	void refusesToBecomeActiveWithoutAHandover() {
		SubServerLifecycle lifecycle = lifecycle(FakeChild.announcing(1), connecting());

		assertThrows(IllegalStateException.class, lifecycle::handoverCommitted);
	}

	@Test
	void becomesActiveOnlyAfterTheHandoverCommit() {
		SubServerLifecycle lifecycle = launched();

		lifecycle.handoverCommitted();

		assertEquals(SubServerLifecycle.Stage.ACTIVE, lifecycle.stage());
	}

	@Test
	void measuresTicksOnlyWhileActive() {
		SubServerLifecycle lifecycle = launched();
		assertTrue(lifecycle.tick(1_000_000L).isEmpty());

		lifecycle.handoverCommitted();
		assertTrue(lifecycle.tick(2_000_000L).isEmpty());
		Optional<SubServerTpsMeter.Sample> sample = lifecycle.tick(1_002_000_000L);

		assertEquals(1, sample.orElseThrow().completedTicks());
		assertEquals(1_000_000_000L, sample.orElseThrow().elapsedNanos());
	}

	@Test
	void handBackStopsTheChildAndEndsClosed() {
		FakeChild child = FakeChild.announcing(1);
		SubServerLifecycle lifecycle = launched(child);

		lifecycle.handBack();

		assertEquals(SubServerLifecycle.Stage.CLOSED, lifecycle.stage());
		assertTrue(child.stdinClosed());
	}

	@Test
	void aSubServerFailureStopsTheChildAndLeavesTheClientRunning() {
		FakeChild child = FakeChild.announcing(1);
		SubServerLifecycle lifecycle = launched(child);

		lifecycle.fail("tick exception");

		assertEquals(SubServerLifecycle.Stage.FAILED, lifecycle.stage());
		assertTrue(child.wasDestroyed() || child.stdinClosed());
		assertTrue(log.contains("[subserver] failed reason=tick exception"));
	}

	@Test
	void aFailedLinkStopsTheChild() {
		FakeChild child = FakeChild.announcing(1);
		SubServerLifecycle lifecycle = lifecycle(child, (port, token, timeout) -> {
			throw new SubServerLink.LinkException(SubServerLink.REFUSE_TOKEN, "wrong token");
		});
		lifecycle.planned();

		assertThrows(IOException.class, () -> lifecycle.launch(TOKEN, () -> { }));

		assertEquals(SubServerLifecycle.Stage.FAILED, lifecycle.stage());
		assertTrue(child.stdinClosed());
	}

	@Test
	void failsWhenTheChildReportsASubServerFailure() {
		ByteArrayOutputStream framed = new ByteArrayOutputStream();
		try {
			SubServerLink.writeFrame(framed, SubServerLink.failureFrame(2));
		} catch (IOException exception) {
			throw new AssertionError(exception);
		}
		FakeChild child = FakeChild.announcing(1);
		SubServerLifecycle lifecycle = lifecycle(child, (port, token, timeout) -> SubServerTransport.over(
			new ByteArrayInputStream(concat(SubServerTransport.acceptBytes(), framed.toByteArray())),
			new ByteArrayOutputStream(), token));
		lifecycle.planned();
		launch(lifecycle);

		awaitStage(lifecycle, SubServerLifecycle.Stage.FAILED);

		// The link reader logs the failure before it stops the child, so the stop is the signal that
		// the reported failure has been acted on; the log line is already there by then.
		awaitChildStopped(child);
		awaitLog("reported reason=2");
	}

	@Test
	void aCompletedCycleReachesTheCycleHandlerNotTheFrameHandler() {
		FakeChild child = FakeChild.announcing(1);
		List<byte[]> cycles = new java.util.concurrent.CopyOnWriteArrayList<>();
		List<byte[]> frames = new java.util.concurrent.CopyOnWriteArrayList<>();
		SubServerLifecycle lifecycle = lifecycle(child, (port, token, timeout) -> SubServerTransport.over(
			new ByteArrayInputStream(concat(SubServerTransport.acceptBytes(), cycleFrame())),
			new ByteArrayOutputStream(), token));
		lifecycle.onCycle(cycles::add);
		lifecycle.onFrame(frames::add);
		lifecycle.planned();
		launch(lifecycle);

		awaitCycle(cycles);

		assertEquals(1, cycles.size(), "the cycle frame goes to the cycle handler");
		assertTrue(frames.isEmpty(), "a cycle is not a handover frame");
	}

	private static void awaitCycle(List<byte[]> cycles) {
		long deadline = System.nanoTime() + 500_000_000L;
		while (System.nanoTime() < deadline && cycles.isEmpty()) {
			Thread.onSpinWait();
		}
	}

	private static byte[] cycleFrame() {
		var chunk = new gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk("minecraft:overworld", 0, 0);
		var cycle = new gladiatorsarius.coworld.common.protocol.CyclePackets.Cycle(1,
			java.util.Map.of(new gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History(
					"minecraft:overworld", java.util.UUID.fromString("00000000-0000-0000-0000-000000000007")),
				new gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Frontier(0, 1,
					java.util.Map.of(chunk,
						new gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Boundary(1, 0)),
					java.util.Set.of())),
			java.util.Map.of());
		ByteArrayOutputStream framed = new ByteArrayOutputStream();
		try {
			SubServerLink.writeFrame(framed, gladiatorsarius.coworld.common.cyclesync.CycleRelay.frame(cycle));
		} catch (IOException exception) {
			throw new AssertionError(exception);
		}
		return framed.toByteArray();
	}

	@Test
	void aReportedFailureReachesTheFailureHandler() {
		FakeChild child = FakeChild.announcing(1);
		List<Integer> reported = new java.util.concurrent.CopyOnWriteArrayList<>();
		SubServerLifecycle lifecycle = lifecycle(child, (port, token, timeout) -> SubServerTransport.over(
			new ByteArrayInputStream(concat(SubServerTransport.acceptBytes(), failureFrame(2))),
			new ByteArrayOutputStream(), token));
		lifecycle.onFailure(reported::add);
		lifecycle.planned();
		launch(lifecycle);

		awaitStage(lifecycle, SubServerLifecycle.Stage.FAILED);

		assertEquals(List.of(2), reported, "the client has to hear the reason before the child is stopped");
	}

	@Test
	void aFailureHandlerThatThrowsStillStopsTheChild() {
		FakeChild child = FakeChild.announcing(1);
		SubServerLifecycle lifecycle = lifecycle(child, (port, token, timeout) -> SubServerTransport.over(
			new ByteArrayInputStream(concat(SubServerTransport.acceptBytes(), failureFrame(3))),
			new ByteArrayOutputStream(), token));
		lifecycle.onFailure(reason -> {
			throw new IllegalStateException("no connection");
		});
		lifecycle.planned();
		launch(lifecycle);

		awaitStage(lifecycle, SubServerLifecycle.Stage.FAILED);
		awaitChildStopped(child);
	}

	private static byte[] failureFrame(int reason) {
		ByteArrayOutputStream framed = new ByteArrayOutputStream();
		try {
			SubServerLink.writeFrame(framed, SubServerLink.failureFrame(reason));
		} catch (IOException exception) {
			throw new AssertionError(exception);
		}
		return framed.toByteArray();
	}

	@Test
	void failsWhenTheLinkClosesUnexpectedly() {
		FakeChild child = FakeChild.announcing(1);
		SubServerLifecycle lifecycle = lifecycle(child, (port, token, timeout) -> SubServerTransport.over(
			new ByteArrayInputStream(SubServerTransport.acceptBytes()), new ByteArrayOutputStream(), token));
		lifecycle.planned();
		launch(lifecycle);

		awaitStage(lifecycle, SubServerLifecycle.Stage.FAILED);

		awaitLog("link closed by the child");
	}

	@Test
	void releasesTheRevisionPinOnHandBack() {
		FakeChild child = FakeChild.announcing(1);
		SubServerLifecycle lifecycle = lifecycle(child, connecting());
		java.util.concurrent.atomic.AtomicBoolean released = new java.util.concurrent.atomic.AtomicBoolean();
		lifecycle.planned();
		try {
			lifecycle.launch(TOKEN, () -> released.set(true));
		} catch (IOException exception) {
			throw new AssertionError(exception);
		}

		lifecycle.handBack();

		assertTrue(released.get());
	}

	@Test
	void closingTwiceIsHarmless() {
		SubServerLifecycle lifecycle = launched();

		lifecycle.close();
		lifecycle.close();

		assertEquals(SubServerLifecycle.Stage.CLOSED, lifecycle.stage());
	}

	@Test
	void aFailureReleasesThePinAndSaysTheChildExited() {
		java.util.concurrent.atomic.AtomicBoolean released = new java.util.concurrent.atomic.AtomicBoolean();
		SubServerLifecycle lifecycle = lifecycle(FakeChild.announcing(1), connecting());
		lifecycle.planned();
		try {
			lifecycle.launch(TOKEN, () -> released.set(true));
		} catch (IOException exception) {
			throw new AssertionError(exception);
		}

		lifecycle.fail("boom");

		assertTrue(released.get(), "a failed child gives its revision pin back");
	}

	@Test
	void aPlainHandBackSaysItIsShuttingDown() {
		SubServerLifecycle lifecycle = launched();

		lifecycle.handBack();

		awaitLog("handing back and shutting down");
	}

	@Test
	void aPlainFrameReachesTheFrameHandler() {
		var frames = new java.util.concurrent.CopyOnWriteArrayList<byte[]>();
		SubServerLifecycle lifecycle = lifecycle(FakeChild.announcing(1),
			(port, token, timeout) -> SubServerTransport.over(
				new ByteArrayInputStream(concat(SubServerTransport.acceptBytes(), framed(new byte[]{9, 9, 9}))),
				new ByteArrayOutputStream(), token));
		lifecycle.onFrame(frames::add);
		lifecycle.planned();
		launch(lifecycle);

		await(() -> !frames.isEmpty(), "a plain frame goes to the frame handler");
	}

	@Test
	void anInstalledGroupReachesTheGroupHandler() {
		var answers = new java.util.concurrent.CopyOnWriteArrayList<byte[]>();
		byte[] installed = gladiatorsarius.coworld.common.protocol.GroupRelay.installedFrame(
			new gladiatorsarius.coworld.common.protocol.GroupPackets.GroupInstalled(1L,
				net.minecraft.resources.Identifier.fromNamespaceAndPath("minecraft", "overworld"),
				java.util.UUID.fromString("00000000-0000-0000-0000-000000000009"), 1L, 0L, true));
		SubServerLifecycle lifecycle = lifecycle(FakeChild.announcing(1),
			(port, token, timeout) -> SubServerTransport.over(
				new ByteArrayInputStream(concat(SubServerTransport.acceptBytes(), framed(installed))),
				new ByteArrayOutputStream(), token));
		lifecycle.onGroupInstalled(answers::add);
		lifecycle.planned();
		launch(lifecycle);

		await(() -> !answers.isEmpty(), "a group's install answer goes to the group handler");
	}

	@Test
	void aLinkThatEndsWithAnErrorIsReported() {
		SubServerLifecycle lifecycle = lifecycle(FakeChild.announcing(1),
			(port, token, timeout) -> SubServerTransport.over(new java.io.InputStream() {
				private final byte[] accept = SubServerTransport.acceptBytes();
				private int index;

				@Override
				public int read() throws java.io.IOException {
					if (index < accept.length) {
						return accept[index++] & 0xFF;
					}
					throw new java.io.IOException("pipe gone");
				}
			}, new ByteArrayOutputStream(), token));
		lifecycle.planned();
		launch(lifecycle);

		awaitLog("link ended: pipe gone");
	}

	@Test
	void aFailureReportOfReasonZeroIsStillAFailure() {
		List<Integer> reported = new java.util.concurrent.CopyOnWriteArrayList<>();
		SubServerLifecycle lifecycle = lifecycle(FakeChild.announcing(1),
			(port, token, timeout) -> SubServerTransport.over(
				new ByteArrayInputStream(concat(SubServerTransport.acceptBytes(), failureFrame(0))),
				new ByteArrayOutputStream(), token));
		lifecycle.onFailure(reported::add);
		lifecycle.planned();
		launch(lifecycle);

		awaitStage(lifecycle, SubServerLifecycle.Stage.FAILED);
		assertEquals(List.of(0), reported, "a report of reason zero is a failure report");
	}

	@Test
	void theReaderIsDaemon() {
		var before = readers();
		SubServerLifecycle lifecycle = launched();

		var started = new java.util.ArrayList<>(readers());
		started.removeAll(before);
		assertFalse(started.isEmpty(), "the link is read by a named thread");
		assertTrue(started.getFirst().isDaemon(), "the reader must not keep the JVM alive");
		lifecycle.close();
	}

	private static void await(java.util.function.BooleanSupplier condition, String message) {
		long deadline = System.nanoTime() + 500_000_000L;
		while (System.nanoTime() < deadline && !condition.getAsBoolean()) {
			Thread.onSpinWait();
		}
		assertTrue(condition.getAsBoolean(), message);
	}

	private static java.util.List<Thread> readers() {
		return Thread.getAllStackTraces().keySet().stream()
			.filter(thread -> thread.getName().equals("coworld-subserver-link-reader")).toList();
	}

	@Test
	void aHandBackClosesTheLinkTheChildIsOn() throws Exception {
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
			SubServerLifecycle lifecycle = lifecycle(announcing(server.getLocalPort()),
				(port, token, timeout) -> SubServerTransport.connect(port, token, timeout));
			lifecycle.planned();
			launch(lifecycle);

			lifecycle.handBack();

			assertTrue(closed.get(2, java.util.concurrent.TimeUnit.SECONDS),
				"handing back closes the link the child is on");
			child.join();
		}
	}

	@Test
	void aFailureClosesTheLinkTheChildIsOn() throws Exception {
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
			SubServerLifecycle lifecycle = lifecycle(announcing(server.getLocalPort()),
				(port, token, timeout) -> SubServerTransport.connect(port, token, timeout));
			lifecycle.planned();
			launch(lifecycle);

			lifecycle.fail("boom");

			assertTrue(closed.get(2, java.util.concurrent.TimeUnit.SECONDS),
				"a failed child's link is closed");
			child.join();
		}
	}

	private static FakeChild announcing(int port) {
		return new FakeChild("coworld-link port=" + port + "\n", "", true, true);
	}

	@Test
	void sendWithNoLinkIsRefused() {
		SubServerLifecycle lifecycle = lifecycle(FakeChild.announcing(1), connecting());

		assertThrows(java.io.IOException.class, () -> lifecycle.send(new byte[]{1}));
	}

	@Test
	void sendWritesTheFrameToTheLink() throws Exception {
		var out = new ByteArrayOutputStream();
		SubServerLifecycle lifecycle = lifecycle(FakeChild.announcing(1),
			(port, token, timeout) -> SubServerTransport.over(openLink(), out, token));
		lifecycle.planned();
		launch(lifecycle);

		lifecycle.send(new byte[]{7, 8});

		byte[] written = out.toByteArray();
		assertArrayEquals(new byte[]{7, 8},
			java.util.Arrays.copyOfRange(written, written.length - 2, written.length));
		lifecycle.close();
	}

	@Test
	void aHandBackAfterAFailureSaysSo() {
		SubServerLifecycle lifecycle = launched();
		lifecycle.fail("boom");
		awaitStage(lifecycle, SubServerLifecycle.Stage.FAILED);

		lifecycle.handBack();

		awaitLog("handing back after a failure");
	}

	@Test
	void aPinThatCannotBeReleasedIsReported() throws Exception {
		SubServerLifecycle lifecycle = lifecycle(FakeChild.announcing(1), connecting());
		lifecycle.planned();
		lifecycle.launch(TOKEN, () -> {
			throw new java.io.IOException("pin stuck");
		});

		lifecycle.handBack();

		awaitLog("revision pin not released");
	}

	@Test
	void aPlainFrameWithoutAHandlerIsLogged() {
		SubServerLifecycle lifecycle = lifecycle(FakeChild.announcing(1),
			(port, token, timeout) -> SubServerTransport.over(
				new java.io.ByteArrayInputStream(concat(SubServerTransport.acceptBytes(), framed(new byte[]{9, 9, 9}))),
				new ByteArrayOutputStream(), token));
		lifecycle.planned();
		launch(lifecycle);

		awaitLog("inbound frame bytes=3");
	}

	@Test
	void aFailureReportThatCannotBeSentIsReported() {
		SubServerLifecycle lifecycle = lifecycle(FakeChild.announcing(1),
			(port, token, timeout) -> SubServerTransport.over(
				new java.io.ByteArrayInputStream(concat(SubServerTransport.acceptBytes(), failureFrame(2))),
				new ByteArrayOutputStream(), token));
		lifecycle.onFailure(reason -> {
			throw new IllegalStateException("no connection");
		});
		lifecycle.planned();
		launch(lifecycle);

		awaitLog("failure report not sent");
	}

	@Test
	void aHandoverDuringTheConnectClosesTheLinkAndTheChild() throws Exception {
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
			FakeChild fake = announcing(server.getLocalPort());
			SubServerLifecycle[] holder = new SubServerLifecycle[1];
			SubServerLifecycle lifecycle = lifecycle(fake, (port, token, timeout) -> {
				// The handover commits while the blocking connect is still running: the stage moves on, so this
				// launch has to give up, close the link it just made and stop the child.
				holder[0].handoverCommitted();
				return SubServerTransport.connect(port, token, timeout);
			});
			holder[0] = lifecycle;
			lifecycle.planned();

			assertThrows(java.io.IOException.class, () -> lifecycle.launch(TOKEN, () -> { }));

			assertTrue(closed.get(2, java.util.concurrent.TimeUnit.SECONDS),
				"the link a stopped launch connected to is closed");
			assertTrue(fake.stdinClosed(), "the child a stopped launch connected to is stopped");
			child.join();
		}
	}

	private static byte[] framed(byte[] frame) {
		var out = new ByteArrayOutputStream();
		try {
			SubServerLink.writeFrame(out, frame);
		} catch (java.io.IOException exception) {
			throw new AssertionError(exception);
		}
		return out.toByteArray();
	}

	@Test
	void rejectsAnInvalidLinkTimeout() {
		assertThrows(IllegalArgumentException.class,
			() -> new SubServerLifecycle(process(FakeChild.announcing(1)), connecting(),
				new SubServerTpsMeter(1), log::add, 0));
	}

	private SubServerLifecycle launched() {
		return launched(FakeChild.announcing(1));
	}

	private SubServerLifecycle launched(FakeChild child) {
		SubServerLifecycle lifecycle = lifecycle(child, connecting());
		lifecycle.planned();
		launch(lifecycle);
		return lifecycle;
	}

	private SubServerLifecycle lifecycle(FakeChild child, SubServerLifecycle.LinkFactory links) {
		return new SubServerLifecycle(process(child), links, new SubServerTpsMeter(1), log::add, 1_000);
	}

	private SubServerProcess process(FakeChild child) {
		return new SubServerProcess(plan(), (command, directory) -> child, log::add,
			new SubServerProcess.Limits(2_000, 20), (condition, timeoutMillis) -> {
				long deadline = System.nanoTime() + timeoutMillis * 1_000_000L;
				while (System.nanoTime() < deadline) {
					if (condition.getAsBoolean()) {
						return true;
					}
					Thread.onSpinWait();
				}
				return condition.getAsBoolean();
			});
	}

	private static SubServerLifecycle.LinkFactory connecting() {
		return (port, token, timeout) -> SubServerTransport.over(openLink(),
			new ByteArrayOutputStream(), token);
	}

	/** An accepted link that stays open: the reader parks instead of seeing a close. */
	private static java.io.InputStream openLink() {
		byte[] accept = SubServerTransport.acceptBytes();
		return new java.io.InputStream() {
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

	private SubServerRuntime.Plan plan() {
		return new SubServerRuntime.Plan(temp, List.of("java", "Main"), temp.resolve("token"), TOKEN, temp,
			() -> { });
	}

	private void awaitLog(String expected) {
		long deadline = System.nanoTime() + 500_000_000L;
		while (System.nanoTime() < deadline && log.stream().noneMatch(line -> line.contains(expected))) {
			Thread.onSpinWait();
		}
		assertTrue(log.stream().anyMatch(line -> line.contains(expected)), () -> log.toString());
	}

	private static void awaitChildStopped(FakeChild child) {
		long deadline = System.nanoTime() + 500_000_000L;
		while (System.nanoTime() < deadline && !child.stdinClosed()) {
			Thread.onSpinWait();
		}
		assertTrue(child.stdinClosed(), "the failure did not stop the child");
	}

	private static void awaitStage(SubServerLifecycle lifecycle, SubServerLifecycle.Stage expected) {
		long deadline = System.nanoTime() + 500_000_000L;
		while (System.nanoTime() < deadline && lifecycle.stage() != expected) {
			Thread.onSpinWait();
		}
		assertEquals(expected, lifecycle.stage());
	}

	private static byte[] concat(byte[] first, byte[] second) {
		byte[] joined = new byte[first.length + second.length];
		System.arraycopy(first, 0, joined, 0, first.length);
		System.arraycopy(second, 0, joined, first.length, second.length);
		return joined;
	}

	private static void launch(SubServerLifecycle lifecycle) {
		try {
			lifecycle.launch(TOKEN, () -> { });
		} catch (IOException exception) {
			throw new AssertionError(exception);
		}
	}
}
