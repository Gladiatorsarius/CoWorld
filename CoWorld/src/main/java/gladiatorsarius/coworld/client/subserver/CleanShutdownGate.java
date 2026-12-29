package gladiatorsarius.coworld.client.subserver;

import gladiatorsarius.coworld.client.log.CoWorldLog;
import java.util.Objects;
import java.util.function.BooleanSupplier;

/**
 * The one place a client's leave asks whether its connection may close now (docs/disconnect.md). One gate is
 * installed for this client at a time: {@link #install} puts it in place when a connection joins, every close that
 * connection ends in asks it, and the next join replaces it after {@link #abandon} ends any wait the previous
 * connection left behind, so a gate never outlives its own wait.
 *
 * <p>The decisions are plain state, so a unit test can hold them to every rule; the static accessors are only the seam
 * the client's leave, its tick and its reply reach it through.
 */
public final class CleanShutdownGate {
	/** The gate of the connection this client is on, or null when this client never installed one. */
	private static volatile CleanShutdownGate installed;

	private final CleanShutdown shutdown;
	private final BooleanSupplier handBackPending;
	private final Runnable sendLeaving;
	/** Whether the real server was already told this client is leaving, for the wait that is running. */
	private boolean asked;

	public CleanShutdownGate(CleanShutdown shutdown, BooleanSupplier handBackPending, Runnable sendLeaving) {
		this.shutdown = Objects.requireNonNull(shutdown, "shutdown");
		this.handBackPending = Objects.requireNonNull(handBackPending, "hand-back pending");
		this.sendLeaving = Objects.requireNonNull(sendLeaving, "leaving");
	}

	/** Make this gate the one every close asks. */
	public static void install(CleanShutdownGate gate) {
		installed = gate;
	}

	/** Take the gate away, so every close goes straight through as it does on a client without one. */
	public static void uninstall() {
		installed = null;
	}

	/**
	 * True when the caller must not close the connection now: this client has a child to hand back, so the real server
	 * was told it is leaving and the close runs when the reply or the timeout ends the wait.
	 */
	public static boolean hold(Runnable close) {
		var gate = installed;
		return gate != null && gate.holdClose(close);
	}

	/** One client tick of the wait. */
	public static void tick() {
		var gate = installed;
		if (gate != null) gate.tickWait();
	}

	/** The real server answered: true when that ended the wait and the held close ran. */
	public static boolean replied() {
		var gate = installed;
		return gate != null && gate.endWait();
	}

	/**
	 * Whether a close is being held right now. This is the one window in which a listener that has already closed may
	 * still take a payload: the answer the wait is for arrives after the level's teardown closed the listener.
	 */
	public static boolean holding() {
		var gate = installed;
		return gate != null && gate.shutdown.waiting();
	}

	/**
	 * End a wait this connection left behind without waiting for an answer, which is what a join does to the wait of
	 * the connection before it. True when it ended one, so the caller can stop the child that wait belonged to.
	 */
	public static boolean abandon() {
		var gate = installed;
		return gate != null && gate.endWait();
	}

	/**
	 * Offer the close to the wait: true when the caller must not run it now, because it runs when the reply or the
	 * timeout ends the wait.
	 */
	public boolean holdClose(Runnable close) {
		if (!handBackPending.getAsBoolean()) return false;
		if (!shutdown.hold(close)) return false;
		if (asked) return true;
		asked = true;
		try {
			sendLeaving.run();
		} catch (RuntimeException failure) {
			// Nothing was asked of the real server, so nothing is waited for: the held close runs now.
			CoWorldLog.debug("[disconnect] leaving not sent reason={}", failure.getClass().getSimpleName());
			asked = false;
			shutdown.release();
			return true;
		}
		CoWorldLog.debug("[disconnect] holding the close until the real server answers");
		return true;
	}

	/** One tick of the wait: the timeout ends it, and the held close runs. */
	public void tickWait() {
		if (!shutdown.tick()) return;
		asked = false;
		shutdown.release();
	}

	/** The answer ended the wait: true when one was running, in which case the held close has run. */
	public boolean endWait() {
		if (!shutdown.waiting()) return false;
		asked = false;
		shutdown.release();
		return true;
	}
}
