package gladiatorsarius.coworld.client.subserver;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SubServerProcessTest {
	// The waiter is spin-based, so this bound only decides how long a launch that will never announce is given; a
	// short one keeps the mutation check's per-mutant test run inside its budget.
	private static final long START_TIMEOUT_MILLIS = 500;
	/** A log line can take longer than a launch bound to appear, so waits for one keep their own budget. */
	private static final long LOG_TIMEOUT_MILLIS = 2_000;
	private static final long STOP_GRACE_MILLIS = 20;
	private static final SubServerProcess.Waiter SPIN = (condition, timeoutMillis) -> {
		long deadline = System.nanoTime() + timeoutMillis * 1_000_000L;
		while (System.nanoTime() < deadline) {
			if (condition.getAsBoolean()) {
				return true;
			}
			Thread.onSpinWait();
		}
		return condition.getAsBoolean();
	};

	@TempDir
	Path temp;

	private final List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();

	@Test
	void readsTheAnnouncedLinkPort() throws Exception {
		SubServerProcess process = process(FakeChild.announcing(43210));

		process.start();

		assertEquals(43210, process.linkPort().orElseThrow());
	}

	@Test
	void writesEveryChildLineUnderTheSubserverTag() throws Exception {
		SubServerProcess process = process(new FakeChild("coworld-link port=1\nDone (1.2s)!\n", "", true, true));

		process.start();

		awaitLog("[subserver] Done (1.2s)!");
		assertTrue(log.contains("[subserver] coworld-link port=1"));
	}

	@Test
	void pumpsStandardErrorToo() throws Exception {
		SubServerProcess process = process(new FakeChild("coworld-link port=1\n", "boom\n", true, true));

		process.start();

		awaitLog("[subserver] boom");
	}

	@Test
	void failsAndStopsAChildThatNeverAnnounces() {
		FakeChild child = new FakeChild("starting\n", "", true, true);
		SubServerProcess process = process(child);

		assertThrows(IOException.class, process::start);

		assertTrue(child.stdinClosed());
		assertTrue(log.contains("[subserver] launch timed out after " + START_TIMEOUT_MILLIS + " ms"));
	}

	@Test
	void failsAtOnceWhenTheChildExitsBeforeItsLink() {
		FakeChild child = new FakeChild("", "", true, true);
		child.exitNow(3);
		SubServerProcess process = process(child);

		IOException failure = assertThrows(IOException.class, process::start);

		assertTrue(failure.getMessage().contains("3"));
		assertTrue(log.contains("[subserver] child exited before its link was ready code=3"));
		assertTrue(log.contains("[subserver] child exited"), "the process is stopped on that path too: " + log);
	}

	@Test
	void keepsEveryLineOfABurst() {
		StringBuilder burst = new StringBuilder("coworld-link port=1\n");
		for (int line = 0; line < 200; line++) {
			burst.append("line ").append(line).append('\n');
		}
		SubServerProcess process = process(new FakeChild(burst.toString(), "", true, true));
		start(process);

		awaitLog("[subserver] line 199");
	}

	@Test
	void reportsTheLinesTheFullPumpDropped() {
		int overflow = 7;
		String announcement = "coworld-link port=1\n";
		StringBuilder burst = new StringBuilder(announcement);
		for (int line = 0; line < SubServerProcess.PUMP_CAPACITY + overflow; line++) {
			burst.append("line ").append(line).append('\n');
		}
		CountDownLatch gate = new CountDownLatch(1);
		CountDownLatch outputEnded = new CountDownLatch(1);
		CountDownLatch writerHoldsALine = new CountDownLatch(1);
		CountDownLatch release = new CountDownLatch(1);
		FakeChild child = new FakeChild(
			new GatedStream(burst.toString().getBytes(StandardCharsets.UTF_8), announcement.length(), gate, outputEnded),
			new ByteArrayInputStream(new byte[0]), true, true);
		SubServerProcess process = new SubServerProcess(plan(), (command, directory) -> child, line -> {
			writerHoldsALine.countDown();
			await(release);
			log.add(line);
		}, new SubServerProcess.Limits(START_TIMEOUT_MILLIS, STOP_GRACE_MILLIS), SPIN);
		start(process);

		// One line is out of the queue and stuck in the log, so the rest of the burst overflows it.
		assertTrue(await(writerHoldsALine), "the log writer never took a line");
		gate.countDown();
		assertTrue(await(outputEnded), "the pump never read the whole burst");
		release.countDown();

		awaitLog("[subserver] dropped " + overflow + " child lines");
	}

	@Test
	void refusesToStartAfterAStop() {
		SubServerProcess process = process(FakeChild.announcing(1));

		process.stop();

		assertThrows(IllegalStateException.class, process::start);
	}

	@Test
	void refusesToStartTwice() throws Exception {
		SubServerProcess process = process(FakeChild.announcing(1));
		process.start();

		assertThrows(IllegalStateException.class, process::start);
	}

	@Test
	void closesStdinSoTheChildCanExitWithoutAKill() {
		FakeChild child = FakeChild.announcing(1);
		SubServerProcess process = process(child);
		start(process);

		process.stop();

		assertTrue(child.stdinClosed());
		assertFalse(child.wasDestroyed());
		assertFalse(process.isAlive());
	}

	@Test
	void killsAChildThatIgnoresStdinClose() {
		FakeChild child = new FakeChild("coworld-link port=1\n", "", false, true);
		SubServerProcess process = process(child);
		start(process);

		process.stop();

		assertTrue(child.stdinClosed());
		assertTrue(child.wasDestroyed());
	}

	@Test
	void killsForciblyWhenTheChildIgnoresDestroy() {
		FakeChild child = new FakeChild("coworld-link port=1\n", "", false, false);
		SubServerProcess process = process(child);
		start(process);

		process.stop();

		assertTrue(child.wasDestroyedForcibly());
	}

	@Test
	void theShutdownHookStopsTheChild() {
		FakeChild child = FakeChild.announcing(1);
		SubServerProcess process = process(child);
		start(process);

		process.shutdownHook().run();

		assertTrue(child.stdinClosed());
	}

	@Test
	void stoppingTwiceStopsOnce() {
		FakeChild child = FakeChild.announcing(1);
		SubServerProcess process = process(child);
		start(process);

		process.stop();
		process.close();

		assertTrue(child.stdinClosed());
		assertEquals(1, log.stream().filter(line -> line.equals("[subserver] child exited")).count());
	}

	@Test
	void closingTheProcessStopsTheChildItStarted() {
		FakeChild child = FakeChild.announcing(1);
		SubServerProcess process = process(child);
		start(process);

		process.close();

		assertTrue(child.stdinClosed(), "close is the stop the player's quit runs");
		assertFalse(process.isAlive());
	}

	@Test
	void aChildThatSurvivesAForcedKillIsReported() {
		FakeChild stubborn = new FakeChild("coworld-link port=1\n", "", false, false);
		// A child that does not go away even when it is killed: the process has to say so rather than claim it exited.
		stubborn.staysAliveWhenForced();
		SubServerProcess process = process(stubborn);
		start(process);

		process.stop();

		assertTrue(stubborn.wasDestroyedForcibly());
		assertTrue(log.contains("[subserver] child still running after a forced kill"), log.toString());
		assertFalse(log.contains("[subserver] child exited"), log.toString());
	}

	@Test
	void aStopDuringTheLaunchClosesTheChildTheLauncherReturned() {
		FakeChild child = FakeChild.announcing(1);
		SubServerProcess[] holder = new SubServerProcess[1];
		SubServerProcess process = new SubServerProcess(plan(), (command, directory) -> {
			// The shutdown hook runs while the launch is still inside the launcher.
			holder[0].stop();
			return child;
		}, log::add, new SubServerProcess.Limits(START_TIMEOUT_MILLIS, STOP_GRACE_MILLIS), SPIN);
		holder[0] = process;

		IOException failure = assertThrows(IOException.class, process::start);

		assertTrue(failure.getMessage().contains("stopped during launch"), failure.getMessage());
		assertTrue(child.stdinClosed(), "the child the launcher returned is closed rather than left running");
		assertTrue(child.wasDestroyedForcibly());
	}

	@Test
	void aZeroStopGraceIsAccepted() {
		// A child that exits on its stdin close needs no grace at all, so zero is a legal limit.
		new SubServerProcess.Limits(1, 0);
	}

	@Test
	void aProcessThatNeverAnnouncedHasNoLinkPort() {
		SubServerProcess process = process(new FakeChild("starting\n", "", true, true));

		assertThrows(IOException.class, process::start);

		assertTrue(process.linkPort().isEmpty(), "a port that was never announced is not a port");
	}

	@Test
	void aChildThatAnnouncesPortZeroAnnouncedNothing() {
		SubServerProcess process = process(new FakeChild("coworld-link port=0\n", "", true, true));

		assertThrows(IOException.class, process::start);

		assertTrue(process.linkPort().isEmpty(), "zero is not a port to connect to");
	}

	@Test
	void aStartedProcessIsAliveAndAStoppedOneIsNot() {
		SubServerProcess process = process(FakeChild.announcing(1));
		assertFalse(process.isAlive(), "a process that has not started is not alive");

		start(process);

		assertTrue(process.isAlive(), "a started process is alive until it is stopped");
		process.stop();
		assertFalse(process.isAlive());
	}

	@Test
	void aLineThatIsNotAnAnnouncementDoesNotTakeThePort() {
		SubServerProcess process = process(new FakeChild("starting\ncoworld-link port=4321\n", "", true, true));

		start(process);

		assertEquals(4321, process.linkPort().orElseThrow(),
			"a line before the announcement leaves the port unknown");
	}

	@Test
	void theLogThreadsAreDaemonAndTheWriterEndsWithTheChild() {
		// Earlier tests in this JVM may have left their own log threads, so this test looks only at the ones its own
		// process starts. The child announces and then keeps its output open, so both threads are still alive.
		var writersBefore = named("coworld-subserver-log-writer");
		var pumpsBefore = named("coworld-subserver-log");
		var open = new java.io.InputStream() {
			private final byte[] announcement = "coworld-link port=1\n".getBytes(java.nio.charset.StandardCharsets.UTF_8);
			private int index;

			@Override
			public int read() {
				byte[] one = new byte[1];
				return read(one, 0, 1) <= 0 ? -1 : one[0] & 0xFF;
			}

			@Override
			public int read(byte[] buffer, int offset, int length) {
				if (index < announcement.length) {
					int count = Math.min(length, announcement.length - index);
					System.arraycopy(announcement, index, buffer, offset, count);
					index += count;
					return count;
				}
				java.util.concurrent.locks.LockSupport.park();
				return -1;
			}
		};
		SubServerProcess process = process(new FakeChild(open, java.io.InputStream.nullInputStream(), true, true));
		start(process);

		var writers = new java.util.ArrayList<>(named("coworld-subserver-log-writer"));
		writers.removeAll(writersBefore);
		var pumps = new java.util.ArrayList<>(named("coworld-subserver-log"));
		pumps.removeAll(pumpsBefore);
		assertFalse(writers.isEmpty(), "one writer drains the child's lines");
		assertFalse(pumps.isEmpty(), "the child's output is pumped by a named thread");
		assertTrue(writers.getFirst().isDaemon(), "the writer must not keep the JVM alive");
		assertTrue(pumps.stream().allMatch(Thread::isDaemon), "a log thread must not keep the JVM alive");

		process.stop();

		await(() -> writers.stream().noneMatch(Thread::isAlive), "the writer ends when the child stops");
	}

	@Test
	void nothingIsReportedDroppedWhenThePumpKeptEveryLine() throws Exception {
		SubServerProcess process = process(new FakeChild("coworld-link port=1\nhello\n", "", true, true));
		start(process);
		awaitLog("[subserver] hello");

		process.stop();

		assertTrue(log.stream().noneMatch(line -> line.contains(" dropped ")), log.toString());
		// The writer reports losses before it takes its first line, so a report that fires on zero losses would be
		// the first thing in the log rather than the child's own line.
		assertFalse(log.getFirst().contains(" dropped "), log.toString());
	}

	@Test
	void aClosedOutputIsReportedAsALine() {
		var broken = new java.io.InputStream() {
			@Override
			public int read() throws java.io.IOException {
				throw new java.io.IOException("pipe gone");
			}
		};
		SubServerProcess process = process(new FakeChild(broken, java.io.InputStream.nullInputStream(), true, true));

		assertThrows(IOException.class, process::start);

		awaitLog("[subserver] output closed: pipe gone");
		assertTrue(log.stream().noneMatch(line -> line.contains(" dropped ")),
			"a line the pump accepted is not a loss: " + log);
	}

	private static java.util.List<Thread> named(String name) {
		return Thread.getAllStackTraces().keySet().stream().filter(thread -> thread.getName().equals(name)).toList();
	}

	private static void await(BooleanSupplier condition, String message) {
		assertTrue(SPIN.await(condition, LOG_TIMEOUT_MILLIS), message);
	}

	@Test
	void rejectsInvalidLimits() {
		assertThrows(IllegalArgumentException.class, () -> new SubServerProcess.Limits(0, 1));
		assertThrows(IllegalArgumentException.class, () -> new SubServerProcess.Limits(1, -1));
	}

	private void start(SubServerProcess process) {
		try {
			process.start();
		} catch (IOException exception) {
			throw new AssertionError(exception);
		}
	}

	private SubServerProcess process(FakeChild child) {
		return new SubServerProcess(plan(), (command, directory) -> child, log::add,
			new SubServerProcess.Limits(START_TIMEOUT_MILLIS, STOP_GRACE_MILLIS), SPIN);
	}

	private SubServerRuntime.Plan plan() {
		return new SubServerRuntime.Plan(temp, List.of("java", "-cp", "cp", "Main", "nogui"),
			temp.resolve("token"), new byte[32], temp, () -> { });
	}

	private void awaitLog(String expected) {
		BooleanSupplier seen = () -> log.contains(expected);
		assertTrue(SPIN.await(seen, LOG_TIMEOUT_MILLIS), () -> "missing log line " + expected + " in " + log);
	}

	private static boolean await(CountDownLatch latch) {
		try {
			return latch.await(START_TIMEOUT_MILLIS, java.util.concurrent.TimeUnit.MILLISECONDS);
		} catch (InterruptedException exception) {
			Thread.currentThread().interrupt();
			return false;
		}
	}

	/**
	 * A child's output that holds everything after its announcement until the test opens the gate, so
	 * the overflow cannot race the log writer.
	 */
	private static final class GatedStream extends java.io.InputStream {
		private final byte[] bytes;
		private final int gateAt;
		private final CountDownLatch gate;
		private final CountDownLatch ended;
		private int position;

		GatedStream(byte[] bytes, int gateAt, CountDownLatch gate, CountDownLatch ended) {
			this.bytes = bytes;
			this.gateAt = gateAt;
			this.gate = gate;
			this.ended = ended;
		}

		@Override
		public int read() {
			byte[] single = new byte[1];
			int count = read(single, 0, 1);
			return count < 0 ? -1 : single[0] & 0xFF;
		}

		@Override
		public int read(byte[] target, int offset, int length) {
			if (length == 0) {
				return 0;
			}
			if (position >= gateAt) {
				try {
					gate.await();
				} catch (InterruptedException exception) {
					Thread.currentThread().interrupt();
					return -1;
				}
			}
			if (position == bytes.length) {
				ended.countDown();
				return -1;
			}
			int limit = position < gateAt ? gateAt : bytes.length;
			int count = Math.min(length, limit - position);
			System.arraycopy(bytes, position, target, offset, count);
			position += count;
			return count;
		}
	}
}
