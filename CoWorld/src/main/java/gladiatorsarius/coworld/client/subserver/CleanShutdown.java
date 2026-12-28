package gladiatorsarius.coworld.client.subserver;

import java.util.ArrayList;
import java.util.List;

/**
 * The client's side of a coordinated clean shutdown (docs/disconnect.md): the close a player asked for is held while the
 * real server takes this session's chunks back, and runs anyway once the wait is over.
 *
 * <p>Plain on purpose. What a quit must do is a sequence of decisions, not a Minecraft call, so it is decided here and
 * tested without a client.
 */
public final class CleanShutdown {
	/** What a call that is about to close the connection must do with itself. */
	public enum Hold {
		/** Run it: nothing is being coordinated, or the wait is already being resumed. */
		PASS,
		/** Do not run it now: it runs when the wait ends. */
		HOLD,
		/** Do not run it now: it runs at once, because a second request ends the wait. */
		RELEASE_NOW
	}

	private final int timeoutTicks;
	private final List<Runnable> deferred = new ArrayList<>();
	private boolean waiting;
	private boolean releasing;
	private int ticks;

	public CleanShutdown(int timeoutTicks) {
		this.timeoutTicks = timeoutTicks;
	}

	/**
	 * Offers a close to the wait. The first offer arms it; a second offer ends it at once, so a player who presses quit
	 * again is never held.
	 */
	public Hold hold(Runnable close) {
		if (releasing) return Hold.PASS;
		deferred.add(close);
		if (waiting) return Hold.RELEASE_NOW;
		waiting = true;
		ticks = 0;
		return Hold.HOLD;
	}

	public boolean waiting() {
		return waiting;
	}

	/** One client tick of the wait: true when the timeout has run out and the close should be resumed. */
	public boolean tick() {
		if (!waiting) return false;
		return ++ticks >= timeoutTicks;
	}

	/** The real server says this session owns nothing: true when that ended a wait. */
	public boolean replied() {
		return waiting;
	}

	/** Runs the held closes now, in the order they were asked for. */
	public void release() {
		if (!waiting) return;
		waiting = false;
		releasing = true;
		try {
			for (var close : List.copyOf(deferred)) close.run();
		} finally {
			deferred.clear();
			releasing = false;
		}
	}
}
