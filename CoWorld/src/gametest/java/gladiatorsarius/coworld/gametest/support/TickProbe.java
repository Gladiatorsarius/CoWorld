package gladiatorsarius.coworld.gametest.support;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;

/**
 * The one end-of-tick hook every game test shares.
 *
 * <p>Fabric offers no way to unregister a server tick listener, so a test that registered its own left it running for
 * the rest of the run: every later test paid for it on every tick, and it kept that test's helper, its capture buffers
 * and its result references alive. This keeps a single registration for the whole run and one step per running test,
 * and a step removes itself when it is done, when it throws, or when its lifetime is over. Nothing a finished test
 * owned is reachable from a later one.
 *
 * <p>The steps run concurrently because the game test server runs a batch of tests at the same time, so this is a list
 * rather than one active slot: two tests in the same batch must both see their own step.
 *
 * <p>The step does the work that only the tick boundary can do; the assertions stay in the test, in a check that waits
 * for the condition rather than for a tick count. A step that throws is not retried: its failure is recorded and
 * reported by the check that was waiting on it.
 */
public final class TickProbe {
	/** A test's work at the tick boundary. Returns true once the step has nothing left to do. */
	public interface Step {
		boolean tick(MinecraftServer server);
	}

	/**
	 * How long a step may stay registered. Twice the longest budget any game test asks for, so a test that fails
	 * without closing its step still leaves nothing behind for the rest of the run.
	 */
	private static final long LIFETIME_TICKS = 400;

	private static final List<TickProbe> OPEN = new CopyOnWriteArrayList<>();
	private static boolean installed;

	private final Step step;
	private final AtomicReference<Throwable> thrown = new AtomicReference<>();
	private volatile long deadline;

	private TickProbe(Step step) {
		this.step = step;
	}

	/** Registers a step for the running test. It is removed the moment it has nothing left to do. */
	public static TickProbe open(Step step) {
		synchronized (TickProbe.class) {
			if (!installed) {
				ServerTickEvents.END_SERVER_TICK.register(TickProbe::dispatch);
				installed = true;
			}
		}
		var probe = new TickProbe(step);
		OPEN.add(probe);
		return probe;
	}

	private static void dispatch(MinecraftServer server) {
		if (OPEN.isEmpty()) return;
		long now = server.getTickCount();
		for (var probe : OPEN) {
			if (probe.deadline == 0L) probe.deadline = now + LIFETIME_TICKS;
			if (now > probe.deadline) {
				probe.close();
				continue;
			}
			try {
				if (probe.step.tick(server)) probe.close();
			} catch (Throwable failed) {
				probe.thrown.compareAndSet(null, failed);
				probe.close();
			}
		}
	}

	void close() {
		OPEN.remove(this);
	}

	/**
	 * Fails the check that waits on this step when the step itself threw. A step never retries after a throw, so this
	 * is the only place its failure is reported.
	 */
	public void assertNoFailure(GameTestHelper helper) {
		var failed = thrown.get();
		helper.assertTrue(failed == null, "the tick step threw " + failed);
	}
}
