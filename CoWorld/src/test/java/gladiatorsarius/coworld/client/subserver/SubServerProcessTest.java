package gladiatorsarius.coworld.client.subserver;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SubServerProcessTest {
	private static final long START_TIMEOUT_MILLIS = 2_000;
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
		assertTrue(SPIN.await(seen, START_TIMEOUT_MILLIS), () -> "missing log line " + expected + " in " + log);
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
