package gladiatorsarius.coworld.server;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.util.concurrent.TimeUnit;

import gladiatorsarius.coworld.server.log.CoWorldLog;

/**
 * Watches the server tick loop from a thread of its own, because the only thread that can notice a tick that never
 * returns is one that is not stuck inside it.
 *
 * <p>A tick that hangs leaves no evidence by itself: the sync heartbeat stops, the idle abort that would name the
 * stall never runs, and the client simply times out. What is needed at that moment is the stack of the thread that is
 * still inside the tick, which is what this writes, once when the stall passes the threshold and again at a slow
 * interval for as long as it lasts, so a long hang is bounded in log size.
 *
 * <p>Both shapes are covered: a tick that started and did not return, and a tick loop that stopped starting ticks at
 * all, which is what a hang outside the mod's own tick handlers looks like from here.
 */
public final class ServerTickWatchdog {
	/** How long a single tick, or the gap between two, may take before the stall is reported. */
	private static final long STALL_NANOS = TimeUnit.SECONDS.toNanos(5);
	/** How often a stall that is still going writes its stack again. */
	private static final long REPEAT_NANOS = TimeUnit.SECONDS.toNanos(15);
	private static final long POLL_MILLIS = 500;
	private static final int MAX_FRAMES = 40;

	private static volatile boolean armed;
	private static volatile long tickStartedNanos;
	private static volatile long tickSeenNanos = System.nanoTime();
	private static volatile Thread tickThread;
	private static volatile long lastReportNanos;
	private static Thread watcher;

	private ServerTickWatchdog() {
	}

	/** Starts watching. Called once the server is far enough along that its tick loop is about to run. */
	public static synchronized void arm() {
		armed = true;
		tickStartedNanos = 0L;
		tickSeenNanos = System.nanoTime();
		if (watcher != null && watcher.isAlive()) {
			return;
		}
		watcher = new Thread(ServerTickWatchdog::watch, "coworld-tick-watchdog");
		watcher.setDaemon(true);
		watcher.start();
	}

	public static void disarm() {
		armed = false;
		tickStartedNanos = 0L;
	}

	public static void tickStarted() {
		if (!armed) {
			return;
		}
		tickThread = Thread.currentThread();
		tickSeenNanos = System.nanoTime();
		tickStartedNanos = tickSeenNanos;
	}

	public static void tickEnded() {
		tickStartedNanos = 0L;
		tickSeenNanos = System.nanoTime();
	}

	private static void watch() {
		while (true) {
			try {
				Thread.sleep(POLL_MILLIS);
			} catch (InterruptedException interrupted) {
				Thread.currentThread().interrupt();
				return;
			}
			if (!armed) {
				continue;
			}
			long now = System.nanoTime();
			long started = tickStartedNanos;
			long stalledFor = started == 0L ? now - tickSeenNanos : now - started;
			if (stalledFor < STALL_NANOS || now - lastReportNanos < REPEAT_NANOS) {
				continue;
			}
			lastReportNanos = now;
			report(started != 0L, stalledFor);
		}
	}

	private static void report(boolean insideTick, long stalledFor) {
		Thread thread = tickThread;
		CoWorldLog.warn("[tick] {} for {} ms; the tick thread's stack follows",
			insideTick ? "server tick has not returned" : "no server tick has started",
			TimeUnit.NANOSECONDS.toMillis(stalledFor));
		if (thread == null) {
			CoWorldLog.warn("[tick] no tick thread has been seen yet");
			return;
		}
		ThreadMXBean bean = ManagementFactory.getThreadMXBean();
		ThreadInfo info = bean.getThreadInfo(thread.getId(), MAX_FRAMES);
		if (info == null) {
			CoWorldLog.warn("[tick] the tick thread {} is gone", thread.getName());
			return;
		}
		CoWorldLog.warn("[tick] thread={} state={} blockedMs={} waitingOn={} lockOwner={}",
			info.getThreadName(), info.getThreadState(), info.getBlockedTime(), info.getLockName(),
			info.getLockOwnerName());
		printFrames(info, "");
		long owner = info.getLockOwnerId();
		if (owner == -1L) {
			return;
		}
		// A tick thread waiting on a monitor is only half the story: the thread that holds it is where the work that
		// never finished actually sits, so its stack is written too.
		ThreadInfo holder = bean.getThreadInfo(owner, MAX_FRAMES);
		if (holder == null) {
			return;
		}
		CoWorldLog.warn("[tick] the lock owner is thread={} state={} waitingOn={} lockOwner={}",
			holder.getThreadName(), holder.getThreadState(), holder.getLockName(), holder.getLockOwnerName());
		printFrames(holder, "lock owner ");
	}

	private static void printFrames(ThreadInfo info, String who) {
		StackTraceElement[] frames = info.getStackTrace();
		int shown = Math.min(frames.length, MAX_FRAMES);
		for (int i = 0; i < shown; i++) {
			CoWorldLog.warn("[tick] {}at {}", who, frames[i]);
		}
		if (frames.length > shown) {
			CoWorldLog.warn("[tick] {}... {} more frames", who, frames.length - shown);
		}
	}
}
