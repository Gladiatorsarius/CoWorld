package gladiatorsarius.coworld.client.subserver;

import java.util.Objects;
import java.util.function.Consumer;

import gladiatorsarius.coworld.client.log.CoWorldLog;

/**
 * The client's clean shutdown trigger: when the connection to the real server ends, the child is handed back once,
 * off the client thread.
 *
 * <p>The hand-back stops a process and closes a link, which is bounded but not instant, so it never runs inside the
 * disconnect event: the event runs on the client thread and a frozen client is exactly what {@code
 * docs/disconnect.md} says not to cause. The dispatch is the caller's, so this class decides only once-per-connection
 * and never twice.
 *
 * <p>A join arms the next hand-back. A hand-back that throws is logged and forgotten: a failure to stop the child
 * must not turn a disconnect into an exception on the client thread, and the child process's own shutdown hook is
 * the remaining guard.
 *
 * <p>Client thread only for {@link #onJoin} and {@link #onDisconnect}; the dispatched task runs on its own thread.
 */
public final class ClientHandBacks {
	private final Runnable handBack;
	private final Consumer<Runnable> dispatch;
	private boolean handedBack;

	public ClientHandBacks(Runnable handBack, Consumer<Runnable> dispatch) {
		this.handBack = Objects.requireNonNull(handBack, "hand-back");
		this.dispatch = Objects.requireNonNull(dispatch, "dispatch");
	}

	/** A connection started: the next disconnect may hand the child back again. */
	public void onJoin() {
		handedBack = false;
	}

	/**
	 * The connection ended. The child is handed back once, on the dispatcher's thread; a second call for the same
	 * connection does nothing.
	 *
	 * @return whether this call dispatched the hand-back
	 */
	public boolean onDisconnect() {
		if (handedBack) return false;
		handedBack = true;
		dispatch.accept(() -> {
			try {
				handBack.run();
			} catch (RuntimeException failure) {
				CoWorldLog.warn("[subserver] hand-back failed reason={}", failure.getMessage());
			}
		});
		return true;
	}

	/** Whether the current connection already handed its child back. */
	public boolean handedBack() {
		return handedBack;
	}
}
