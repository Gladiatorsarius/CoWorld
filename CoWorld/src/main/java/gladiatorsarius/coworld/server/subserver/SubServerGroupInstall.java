package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.protocol.GroupPackets.EntityGroupState;
import gladiatorsarius.coworld.server.log.CoWorldLog;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * The entity groups the client relayed, waiting for this child's next paused tail.
 *
 * <p>[Entity handover](../../../../../docs/entity-handover.md) has the destination install the whole group before any
 * member ticks, and the install reads and writes a level that must not be handling a tick. So a group arriving on the
 * link's reader thread is queued here and drained at the end-of-tick event, in arrival order: every group that arrived
 * since the last tail installs at the next one, each as its own attempt - the same shape
 * {@link SubServerSnapshotInstall.Intake} gives a chunk snapshot.
 *
 * <p>The intake owns only the queue: whether a group may be installed here, and what installing it means, is the
 * caller's seam. A full intake refuses the extra group rather than growing without a bound, because a group that
 * cannot be queued is one the real server will retry.
 *
 * <p>Two threads meet here: the link's reader thread offers groups, and the server thread drains them at a paused
 * tail. The queue is guarded by this intake's own monitor, and the drain takes the whole queue and empties it under
 * that monitor before installing anything, so a group that arrives mid-drain waits for the next tail instead of
 * racing the install - the same shape {@link SubServerSnapshotInstall.Intake} gives a chunk snapshot.
 */
public final class SubServerGroupInstall {
	/** How one group's install ended. */
	public enum Outcome {
		/** The group is in this level now. */
		INSTALLED,
		/** This child does not own the lead chunk at the generation the group names, so it must not install it. */
		REFUSED_NOT_OWNED,
		/** The level is missing, or is handling a tick, so there is no paused tail to install at. */
		REFUSED_NOT_PAUSED,
		/** The install itself failed; the destination holds neither the old nor the new state. */
		FAILED
	}

	/** Where one group's install actually happens, at the tail the caller established. */
	public interface Install {
		Outcome install(EntityGroupState group);
	}

	private final ArrayDeque<EntityGroupState> waiting = new ArrayDeque<>();
	private final int capacity;

	public SubServerGroupInstall(int capacity) {
		if (capacity < 1) throw new IllegalArgumentException("capacity must be positive");
		this.capacity = capacity;
	}

	/** Take one relayed group, or refuse it when the intake is full. */
	public synchronized boolean accept(EntityGroupState group) {
		Objects.requireNonNull(group, "group");
		if (waiting.size() >= capacity) return false;
		waiting.addLast(group);
		return true;
	}

	/** How many groups are waiting for a tail. */
	public synchronized int waiting() {
		return waiting.size();
	}

	/** Install every group that arrived since the last tail, in arrival order. */
	public List<Outcome> drainAtTickTail(Install install) {
		Objects.requireNonNull(install, "install");
		var taken = new ArrayList<EntityGroupState>();
		synchronized (this) {
			taken.addAll(waiting);
			waiting.clear();
		}
		var outcomes = new ArrayList<Outcome>(taken.size());
		for (EntityGroupState group : taken) {
			Outcome outcome;
			try {
				outcome = install.install(group);
			} catch (RuntimeException failure) {
				CoWorldLog.debug("[subserver] entity group install failed lead={} reason={}", group.lead(),
					failure.getMessage());
				outcome = Outcome.FAILED;
			}
			outcomes.add(outcome);
		}
		return List.copyOf(outcomes);
	}
}
