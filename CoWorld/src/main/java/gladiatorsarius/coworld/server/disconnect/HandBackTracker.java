package gladiatorsarius.coworld.server.disconnect;

import java.util.Objects;
import java.util.Set;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;

/**
 * Clean hand-back progress for one accepted session. Use on the real-server thread, serialized with
 * ownership changes and connection loss. The caller enforces the input cutoff, drives transfers and
 * sends the final confirmation. This tracker does not age heartbeats or perform recovery.
 */
public final class HandBackTracker {
	public enum Phase { ACTIVE, GRACE, RETURNING, COMPLETE, RECOVERY }

	private final SubServer session;
	private final long graceTicks;
	private Phase phase = Phase.ACTIVE;
	private long cutoffAt;
	private long lastObservedAt;
	private Set<TransferUnit> remaining = Set.of();

	public HandBackTracker(SubServer session, long graceTicks) {
		this.session = Objects.requireNonNull(session, "session");
		if (graceTicks <= 0) throw new IllegalArgumentException("non-positive disconnect grace");
		this.graceTicks = graceTicks;
	}

	/** Close input admission at this real-server tick. Repeated requests do not restart grace. */
	public void requestDisconnect(SubServer requester, long now) {
		if (!session.equals(requester) || phase != Phase.ACTIVE) return;
		if (now < 0) throw new IllegalArgumentException("negative server tick");
		cutoffAt = now;
		lastObservedAt = now;
		phase = Phase.GRACE;
	}

	/**
	 * Supply the current, complete authoritative set of transfer units with any member still
	 * committed to this session, including units with in-flight, stopped or expired attempts.
	 * Read it synchronously, never from a peer claim, offer roster, cached snapshot or partial view.
	 * An individual timeout does not change this set or start a shutdown deadline. The transfer
	 * coordinator handles retries.
	 * Before publishing an empty set, the caller must also fence new ownership into this session,
	 * including in-flight transfers, so the session cannot gain authority after confirmation.
	 */
	public void observeCommittedUnits(SubServer owner, long now, Set<TransferUnit> owned) {
		if (!session.equals(owner) || (phase != Phase.GRACE && phase != Phase.RETURNING) || now < lastObservedAt) return;
		if (now - cutoffAt < graceTicks) return;
		remaining = Set.copyOf(owned);
		lastObservedAt = now;
		phase = remaining.isEmpty() ? Phase.COMPLETE : Phase.RETURNING;
	}

	/** Loss before confirmation takes the recovery path, even during grace. */
	public void connectionLost(SubServer owner) {
		if (session.equals(owner) && phase != Phase.COMPLETE) phase = Phase.RECOVERY;
	}

	public Phase phase() { return phase; }
	public boolean inputsCutOff() { return phase != Phase.ACTIVE; }

	/** Last observed work. Use it to plan clean transfers only while RETURNING. */
	public Set<TransferUnit> remainingUnits() { return remaining; }
}
