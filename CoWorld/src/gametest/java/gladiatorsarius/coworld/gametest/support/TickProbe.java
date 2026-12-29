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
 * and a step removes itself when it is done, when it throws, or at its budget plus {@link #GRACE_TICKS} ticks. A
 * finished test's step therefore holds nothing beyond that window, and the window is the most a failed test can leak.
 *
 * <p>Several steps are open at once, because the game test server ticks a batch of tests in the same tick. They run one
 * after another on the server thread, so this is a list rather than one active slot: two tests in the same batch must
 * both see their own step.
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

	/** The framework's default budget for a game test, used when a test does not ask for a longer one. */
	private static final int DEFAULT_BUDGET_TICKS = 20;

	/** How far past its own budget a step may live, so a step that never finishes still ends shortly after its test. */
	private static final long GRACE_TICKS = 20;

	private static final List<TickProbe> OPEN = new CopyOnWriteArrayList<>();
	private static boolean installed;

	private final Step step;
	private final AtomicReference<Throwable> thrown = new AtomicReference<>();
	private long budget;
	private volatile long deadline;

	private TickProbe(Step step) {
		this.step = step;
	}

	/** Registers a step for a test that keeps the framework's default budget. */
	public static TickProbe open(Step step) {
		return open(DEFAULT_BUDGET_TICKS, step);
	}

	/**
	 * Registers a step for a test with its own {@code maxTicks}. The step is removed the moment it has nothing left to
	 * do, and otherwise at most its own budget plus {@link #GRACE_TICKS} after it first ran, so a step whose test
	 * failed cannot keep running into later tests for longer than that test would have run.
	 */
	public static TickProbe open(int budgetTicks, Step step) {
		synchronized (TickProbe.class) {
			if (!installed) {
				ServerTickEvents.END_SERVER_TICK.register(TickProbe::dispatch);
				installed = true;
			}
		}
		var probe = new TickProbe(step);
		probe.budget = budgetTicks + GRACE_TICKS;
		OPEN.add(probe);
		return probe;
	}

	private static void dispatch(MinecraftServer server) {
		if (OPEN.isEmpty()) return;
		long now = server.getTickCount();
		for (var probe : OPEN) {
			if (probe.deadline == 0L) probe.deadline = now + probe.budget;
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
		if (failed == null) return;
		// The stack, not just the class: a failure that only shows up on CI has nothing else to go on.
		var trace = new java.io.StringWriter();
		failed.printStackTrace(new java.io.PrintWriter(trace));
		helper.fail("the tick step threw: " + trace);
	}
}
