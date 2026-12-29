package gladiatorsarius.coworld.client.subserver;

/**
 * The client's side of a coordinated clean shutdown (docs/disconnect.md): the connection close a voluntary leave ends
 * in is held while the real server takes this session's chunks back, and runs anyway once the wait is over.
 *
 * <p>Plain on purpose. What a leave must do is a sequence of decisions, not a Minecraft call, so it is decided here and
 * tested without a client.
 */
public final class CleanShutdown {
	private final int timeoutTicks;
	private Runnable close;
	/** Written on the client thread, read by the listener's thread through {@link #waiting()}, so it is volatile. */
	private volatile boolean waiting;
	private boolean releasing;
	private int ticks;

	public CleanShutdown(int timeoutTicks) {
		this.timeoutTicks = timeoutTicks;
	}

	/**
	 * Offers the close to the wait: true when the caller must not run it now, because it runs when the wait ends. A
	 * close asked for while the held one runs is the caller's to run, so a resumed close cannot start a second wait.
	 */
	public boolean hold(Runnable close) {
		if (releasing) return false;
		this.close = close;
		if (!waiting) {
			waiting = true;
			ticks = 0;
		}
		return true;
	}

	/** One client tick of the wait: true when the timeout has run out and the close should be resumed. */
	public boolean tick() {
		if (!waiting) return false;
		return ++ticks >= timeoutTicks;
	}

	/** Whether a close is held right now, so a reply would end a wait. */
	public boolean waiting() {
		return waiting;
	}

	/** Runs the held close now. */
	public void release() {
		if (!waiting) return;
		waiting = false;
		releasing = true;
		var held = close;
		close = null;
		try {
			if (held != null) held.run();
		} finally {
			releasing = false;
		}
	}
}
