package gladiatorsarius.coworld.client.subserver;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import gladiatorsarius.coworld.common.protocol.SubServerLink;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
		long deadline = System.nanoTime() + 5_000_000_000L;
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
		long deadline = System.nanoTime() + 5_000_000_000L;
		while (System.nanoTime() < deadline && log.stream().noneMatch(line -> line.contains(expected))) {
			Thread.onSpinWait();
		}
		assertTrue(log.stream().anyMatch(line -> line.contains(expected)), () -> log.toString());
	}

	private static void awaitChildStopped(FakeChild child) {
		long deadline = System.nanoTime() + 5_000_000_000L;
		while (System.nanoTime() < deadline && !child.stdinClosed()) {
			Thread.onSpinWait();
		}
		assertTrue(child.stdinClosed(), "the failure did not stop the child");
	}

	private static void awaitStage(SubServerLifecycle lifecycle, SubServerLifecycle.Stage expected) {
		long deadline = System.nanoTime() + 5_000_000_000L;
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
