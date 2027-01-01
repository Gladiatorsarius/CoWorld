package gladiatorsarius.coworld.client.subserver;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;

import gladiatorsarius.coworld.common.protocol.SubServerLink;

/**
 * Launches and supervises one sub-server process ({@code docs/client-server-bootstrap.md}).
 *
 * <p>The child's stdout and stderr are pumped into the {@code [subserver]} debug log so the player's
 * console never carries the child's output. The child announces its loopback port on its own stdout;
 * until that line arrives the launch is not ready. A child that dies first fails the launch at once
 * with its exit code instead of waiting out the start timeout.
 *
 * <p>The pump is bounded: a chatty child cannot fill its own pipe and stall, and the log loses lines
 * rather than memory.
 *
 * <p>Parent death is signalled by closing the child's stdin: the child halts on stdin EOF. A normal
 * stop closes stdin first and only kills the child if it does not exit within the stop grace, so a
 * clean shutdown is never a kill. A parent shutdown hook does the same as {@link #stop()}.
 *
 * <p>Production starts the child through {@link SubServerLauncher}; the {@link Launcher} seam exists so
 * a test can supervise a fake child without starting a JVM.
 */
public final class SubServerProcess implements AutoCloseable {
	public static final String TAG = "[subserver]";
	static final int PUMP_CAPACITY = 1024;

	private enum State { NEW, LAUNCHING, STARTED, STOPPED }

	/**
	 * Starts the child process. {@link SubServerLauncher} is the production implementation; tests
	 * replace it to supervise a fake child without a JVM.
	 */
	public interface Launcher {
		Process launch(List<String> command, java.nio.file.Path workingDirectory) throws IOException;
	}

	/** Where every child line goes. The launch never writes to the player's console directly. */
	public interface Log {
		void line(String text);
	}

	/** Bounded waits, injectable so a test never sleeps. */
	public interface Waiter {
		boolean await(BooleanSupplier condition, long timeoutMillis);
	}

	public record Limits(long startTimeoutMillis, long stopGraceMillis) {
		public Limits {
			if (startTimeoutMillis <= 0 || stopGraceMillis < 0) {
				throw new IllegalArgumentException("invalid process limits");
			}
		}
	}

	private final SubServerRuntime.Plan plan;
	private final Launcher launcher;
	private final Log log;
	private final Limits limits;
	private final Waiter waiter;
	private final AtomicInteger linkPort = new AtomicInteger();
	private final BlockingQueue<String> pump = new ArrayBlockingQueue<>(PUMP_CAPACITY);
	private final AtomicInteger dropped = new AtomicInteger();
	private volatile Process process;
	private State state = State.NEW;
	private Thread writer;

	public SubServerProcess(SubServerRuntime.Plan plan, Launcher launcher, Log log, Limits limits, Waiter waiter) {
		this.plan = Objects.requireNonNull(plan, "plan");
		this.launcher = Objects.requireNonNull(launcher, "launcher");
		this.log = Objects.requireNonNull(log, "log");
		this.limits = Objects.requireNonNull(limits, "limits");
		this.waiter = Objects.requireNonNull(waiter, "waiter");
	}

	/**
	 * Starts the child and waits for its link announcement or its exit. A child that never announces
	 * within the start timeout is stopped and the launch fails; the client keeps running.
	 */
	public void start() throws IOException {
		synchronized (this) {
			if (state != State.NEW) {
				throw new IllegalStateException("sub-server process already started");
			}
			state = State.LAUNCHING;
		}
		Process started = launcher.launch(plan.command(), plan.workingDirectory());
		Thread pumpWriter;
		synchronized (this) {
			if (state == State.STOPPED) {
				// A shutdown hook stopped the launch before it was published.
				closeQuietly(started.getOutputStream());
				started.destroyForcibly();
				throw new IOException("sub-server stopped during launch");
			}
			process = started;
			state = State.STARTED;
			// Published here, so a stop() that lands right after this block always interrupts it.
			pumpWriter = new Thread(this::drainQueue, "coworld-subserver-log-writer");
			pumpWriter.setDaemon(true);
			writer = pumpWriter;
		}
		pumpWriter.start();
		pump(started.getInputStream());
		pump(started.getErrorStream());
		boolean ready = waiter.await(() -> linkPort.get() > 0 || !started.isAlive(), limits.startTimeoutMillis());
		if (!ready) {
			log.line(TAG + " launch timed out after " + limits.startTimeoutMillis() + " ms");
			stop();
			throw new IOException("sub-server did not announce its link port");
		}
		if (linkPort.get() == 0) {
			// The wait only returns ready once the port is known or the child is gone, so the child is gone here and
			// its exit value is final: there is no live-process case to catch.
			int code = started.exitValue();
			stop();
			log.line(TAG + " child exited before its link was ready code=" + code);
			throw new IOException("sub-server exited with code " + code);
		}
	}

	public OptionalInt linkPort() {
		int port = linkPort.get();
		return port > 0 ? OptionalInt.of(port) : OptionalInt.empty();
	}

	public boolean isAlive() {
		Process current = process;
		return current != null && current.isAlive();
	}

	/** Closes the child's stdin, then kills it only if it has not exited within the stop grace. */
	public synchronized void stop() {
		if (state == State.STOPPED) {
			return;
		}
		state = State.STOPPED;
		Thread currentWriter = writer;
		if (currentWriter != null) {
			currentWriter.interrupt();
		}
		Process current = process;
		if (current == null) {
			return;
		}
		closeQuietly(current.getOutputStream());
		if (!waiter.await(() -> !current.isAlive(), limits.stopGraceMillis())) {
			current.destroy();
			if (!waiter.await(() -> !current.isAlive(), limits.stopGraceMillis())) {
				current.destroyForcibly();
				if (!waiter.await(() -> !current.isAlive(), limits.stopGraceMillis())) {
					log.line(TAG + " child still running after a forced kill");
					return;
				}
			}
		}
		log.line(TAG + " child exited");
	}

	/** The parent-death path: the same stop the player's quit runs. */
	public Runnable shutdownHook() {
		return this::stop;
	}

	@Override
	public void close() {
		stop();
	}

	private void pump(InputStream stream) {
		Thread thread = new Thread(() -> drain(stream), "coworld-subserver-log");
		thread.setDaemon(true);
		thread.start();
	}

	private void drain(InputStream stream) {
		try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
			String line;
			while ((line = reader.readLine()) != null) {
				// A line that is not an announcement parses to a value that is not a port, so it is clamped to the
				// value that means "still unknown" and the compare-and-set leaves the field alone.
				int announced = SubServerLink.parseAnnouncement(line);
				linkPort.compareAndSet(0, Math.max(0, announced));
				if (!pump.offer(line)) {
					dropped.incrementAndGet();
				}
			}
		} catch (IOException exception) {
			if (!pump.offer("output closed: " + exception.getMessage())) {
				dropped.incrementAndGet();
			}
		}
	}

	private void drainQueue() {
		while (true) {
			// Losses are reported once per turn, before the next line is taken: the pump is the only place they are
			// counted, so one report keeps the writer's work and its accounting in the same place, and it still names
			// them when the child has gone quiet after dropping them.
			reportDropped();
			String line;
			try {
				line = pump.poll(250, java.util.concurrent.TimeUnit.MILLISECONDS);
			} catch (InterruptedException exception) {
				// The writer is being stopped and returns here, so nothing is left to read its interrupt flag.
				return;
			}
			if (line == null) {
				continue;
			}
			log.line(TAG + " " + line);
		}
	}

	private void reportDropped() {
		int lost = dropped.getAndSet(0);
		if (lost > 0) {
			log.line(TAG + " dropped " + lost + " child lines");
		}
	}

	private static void closeQuietly(java.io.OutputStream stream) {
		try {
			stream.close();
		} catch (IOException ignored) {
			// A child that already closed its stdin needs no second close.
		}
	}
}
