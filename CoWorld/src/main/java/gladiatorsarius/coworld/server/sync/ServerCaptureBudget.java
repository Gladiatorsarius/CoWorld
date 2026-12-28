package gladiatorsarius.coworld.server.sync;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.UUID;

/**
 * The server-wide limit on full chunk captures: at most one per server tick, however many sessions want one.
 *
 * <p>A full capture of one chunk measured at 35.7 ms on #230's gametest log, about 70% of a tick. One per tick is
 * already most of a tick, so two sessions capturing in the same tick would stall the server. The budget is the gate the
 * sender consults before it captures: the first taker in a tick gets it, every later taker is refused and its snapshot
 * waits for the next tick.
 *
 * <p>Fairness is part of the limit: a session refused in a tick joins the front of a queue, and a later tick is only
 * granted to the session at the head of that queue. First come, first served would let one session capture every tick
 * and starve every other session forever, so a refused session waits at most as many ticks as there are sessions
 * waiting ahead of it.
 *
 * <p>Server thread only. It holds no reference to a level or a session and decides nothing about whether a snapshot may
 * be sent.
 */
public final class ServerCaptureBudget {
	private long budgetedTick = -1L;
	private boolean spent;
	private final Deque<UUID> waiting = new ArrayDeque<>();

	/**
	 * Ask for this tick's capture.
	 *
	 * @return true when the caller may capture, which spends the tick's budget
	 */
	public boolean tryTake(long serverTick) {
		if (serverTick < 0L) throw new IllegalArgumentException("negative server tick");
		rollTo(serverTick);
		if (spent) return false;
		spent = true;
		return true;
	}

	/**
	 * Ask for this tick's capture on behalf of one session.
	 *
	 * <p>A session refused while another is granted joins the waiting queue, and a session that is not at the head of
	 * that queue is refused even when the tick's budget is free, so the sessions that have waited longest go first.
	 *
	 * @return true when the caller may capture, which spends the tick's budget
	 */
	public boolean tryTake(long serverTick, UUID session) {
		if (serverTick < 0L) throw new IllegalArgumentException("negative server tick");
		if (session == null) throw new IllegalArgumentException("session is required");
		rollTo(serverTick);
		if (spent) {
			enqueue(session);
			return false;
		}
		if (!waiting.isEmpty() && !waiting.peekFirst().equals(session)) {
			enqueue(session);
			return false;
		}
		spent = true;
		waiting.remove(session);
		return true;
	}

	private void enqueue(UUID session) {
		if (!waiting.contains(session)) waiting.addLast(session);
	}

	private void rollTo(long serverTick) {
		if (serverTick != budgetedTick) {
			budgetedTick = serverTick;
			spent = false;
		}
	}

	/** How many sessions are waiting for a capture. */
	public int waitingCount() {
		return waiting.size();
	}

	/** Whether this tick's budget is already spent. */
	public boolean spent(long serverTick) {
		return serverTick == budgetedTick && spent;
	}

	/** Forget everything, so a restarted server does not inherit a spent budget. */
	public void reset() {
		budgetedTick = -1L;
		spent = false;
		waiting.clear();
	}
}
