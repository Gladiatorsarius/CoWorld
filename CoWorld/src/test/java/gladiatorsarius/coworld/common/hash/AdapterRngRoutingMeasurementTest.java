package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.log.CoWorldLog;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.lang.management.ManagementFactory;

/**
 * Before/after harness for the routing counters the {@code [adapter] rng routing} line adds to the scheduled-dispatch
 * path, with debug off.
 *
 * <p>Not part of CI. Run it with {@code COWORLD_PERF=true ./gradlew test --tests '*AdapterRngRoutingMeasurementTest*'}.
 * The before figure is the same call site with no counter at all, which is what the path did before this line existed;
 * the after figure is the guarded call. Allocation comes from {@code ThreadMXBean.getCurrentThreadAllocatedBytes} around
 * the loop, so a counter that allocated per dispatch would show up as bytes per operation.
 *
 * <p>One operation is one scheduled-dispatch draw.
 */
@EnabledIfEnvironmentVariable(named = "COWORLD_PERF", matches = "true")
class AdapterRngRoutingMeasurementTest {
	private static final int OPERATIONS = 20_000_000;
	private static final int ROUNDS = 5;
	private static final com.sun.management.ThreadMXBean BEAN =
		(com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();

	@Test
	void theGuardedCounterOnTheScheduledDispatchPath() {
		CoWorldLog.configure("info");
		AdapterRngRouting.reset();
		// Warm both paths, so the first round's interpretation and inlining do not land in the reported figures.
		for (int round = 0; round < 3; round++) {
			before();
			emptyCall();
			after();
		}
		double before = measure(AdapterRngRoutingMeasurementTest::before);
		double emptyCall = measure(AdapterRngRoutingMeasurementTest::emptyCall);
		double after = measure(AdapterRngRoutingMeasurementTest::after);
		long beforeBytes = allocated(AdapterRngRoutingMeasurementTest::before);
		long afterBytes = allocated(AdapterRngRoutingMeasurementTest::after);
		System.out.printf("rng routing counter: no counter %.2f ns/op, empty call %.2f ns/op, guarded call %.2f ns/op%n",
			before, emptyCall, after);
		System.out.printf("rng routing counter: the guard costs %.2f ns/op over an empty call%n", after - emptyCall);
		System.out.printf("rng routing counter: no counter %d B/op, guarded call %d B/op%n",
			beforeBytes / OPERATIONS, afterBytes / OPERATIONS);
	}

	/** The dispatch path before the line existed: the draw, and no counter. */
	private static void before() {
		for (int operation = 0; operation < OPERATIONS; operation++) {
			sink += operation & 1;
		}
	}

	/** The same call with no guard behind it, so the guard's own cost is separated from the call's. */
	private static void emptyCall() {
		for (int operation = 0; operation < OPERATIONS; operation++) {
			noOp();
			sink += operation & 1;
		}
	}

	private static void noOp() {
	}

	/** The dispatch path with the guarded counter: one volatile read and, with debug off, nothing else. */
	private static void after() {
		for (int operation = 0; operation < OPERATIONS; operation++) {
			AdapterRngRouting.unscoped();
			sink += operation & 1;
		}
	}

	private static long sink;

	private static double measure(Runnable loop) {
		double best = Double.MAX_VALUE;
		for (int round = 0; round < ROUNDS; round++) {
			long started = System.nanoTime();
			loop.run();
			best = Math.min(best, (System.nanoTime() - started) / (double) OPERATIONS);
		}
		return best;
	}

	private static long allocated(Runnable loop) {
		long before = BEAN.getCurrentThreadAllocatedBytes();
		loop.run();
		return BEAN.getCurrentThreadAllocatedBytes() - before;
	}
}
