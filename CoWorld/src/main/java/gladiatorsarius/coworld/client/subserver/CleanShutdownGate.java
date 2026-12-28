package gladiatorsarius.coworld.client.subserver;

import gladiatorsarius.coworld.client.log.CoWorldLog;
import java.util.function.BooleanSupplier;

/**
 * The one place a client close asks whether it may happen now. Installed once the client is up, and inert until then, so
 * a client that never installs it keeps today's path.
 */
public final class CleanShutdownGate {
	private static CleanShutdown shutdown;
	private static BooleanSupplier handBackPending = () -> false;
	private static Runnable sendLeaving = () -> { };

	private CleanShutdownGate() {
	}

	public static void install(CleanShutdown gate, BooleanSupplier pending, Runnable leaving) {
		shutdown = gate;
		handBackPending = pending;
		sendLeaving = leaving;
	}

	/**
	 * True when the caller must not run its own close now: either the wait was just armed and the real server was told
	 * this client is leaving, or a second request ended the wait and the held closes are running.
	 */
	public static boolean hold(Runnable close) {
		var gate = shutdown;
		if (gate == null || !handBackPending.getAsBoolean()) return false;
		switch (gate.hold(close)) {
			case PASS -> {
				return false;
			}
			case HOLD -> {
				CoWorldLog.debug("[disconnect] holding the close until the real server answers");
				sendLeaving.run();
				return true;
			}
			case RELEASE_NOW -> {
				CoWorldLog.debug("[disconnect] closing now, the wait was ended by another request");
				gate.release();
				return true;
			}
		}
		return false;
	}

	/** One client tick of the wait. */
	public static void tick() {
		var gate = shutdown;
		if (gate != null && gate.tick()) gate.release();
	}

	/** The real server answered: true when that ended the wait and the held closes ran. */
	public static boolean replied() {
		var gate = shutdown;
		if (gate == null || !gate.replied()) return false;
		gate.release();
		return true;
	}

	public static boolean waiting() {
		var gate = shutdown;
		return gate != null && gate.waiting();
	}
}
