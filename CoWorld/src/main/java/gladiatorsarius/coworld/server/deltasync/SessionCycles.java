package gladiatorsarius.coworld.server.deltasync;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Admission;
import gladiatorsarius.coworld.common.protocol.CyclePackets;
import gladiatorsarius.coworld.server.handover.HandoverCoordinator;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * One accepted session's completed-cycle lane on the real server: it admits the cycles the owner reports, installs
 * the ones that are complete, and ages the liveness timer into a reclaim.
 *
 * <p>Admission is {@link CompletedCycles}': the strictly newer sequence, the non-regressing frontiers, current
 * membership, generations and paused units are all its rules, and this class adds none. A cycle arrives as one
 * message whose record inventory is its own record key set, so a decoded cycle is complete by construction and its
 * arrival is the final marker; there is no separate marker step to forget.
 *
 * <p>The timer starts at the first ownership commit, not at construction and not at the first heartbeat, which is
 * the rule in docs/delta-sync.md. {@link CompletedCycles#timedOut} already turns it off once the last unit leaves,
 * because a session that owns nothing has nothing to reclaim. Only a cycle that advances the sequence resets it, so
 * a replay, a stale generation or a duplicate never keeps a stuck simulator alive.
 *
 * <p>Dormant on purpose: nothing constructs this yet. A live timer with no heartbeat to reset it would reclaim a
 * healthy session, so the lane goes into the server only together with the client that emits these cycles.
 *
 * <p>Server thread only, like the ledger, the coordinator and the installer it drives.
 */
public final class SessionCycles {
	/** What one inbound cycle did. A refusal stops the whole message: no record of a refused cycle is kept. */
	public record Received(Admission admission, int admittedRecords) {
		public Received {
			Objects.requireNonNull(admission, "admission");
		}

		/** Whether the cycle was taken far enough to be installed later. */
		public boolean taken() {
			return admission == Admission.ADVANCED || admission == Admission.BUFFERED;
		}
	}

	private final OwnershipLedger.SubServer session;
	private final CompletedCycles cycles;
	private final CycleInstaller installer;
	private final OwnershipLedger ledger;
	private final HandoverCoordinator handovers;
	private boolean started;
	private boolean retired;

	public SessionCycles(OwnershipLedger.SubServer session, CompletedCycles cycles, CycleInstaller installer,
						 OwnershipLedger ledger, HandoverCoordinator handovers) {
		this.session = Objects.requireNonNull(session, "session");
		this.cycles = Objects.requireNonNull(cycles, "cycles");
		this.installer = Objects.requireNonNull(installer, "installer");
		this.ledger = Objects.requireNonNull(ledger, "ledger");
		this.handovers = Objects.requireNonNull(handovers, "handovers");
	}

	/** The admission book behind this lane. */
	public CompletedCycles cycles() {
		return cycles;
	}

	/** The installed scope this lane can attest, or empty while it has none to attest. */
	public java.util.Optional<CompletedCycles.InstalledScope> installedScope() {
		return cycles.installedScope(session.sessionId());
	}

	public OwnershipLedger.SubServer session() {
		return session;
	}

	/** The first ownership commit starts the reclaim timer. Later commits do not move it. */
	public void ownershipCommitted() {
		started = true;
	}

	/**
	 * Admits one reported cycle. {@code accountedBytes} is what the receiver measured on the envelope, never a size
	 * the message declares. The header is offered first and a header the lane will not take stops the message
	 * there; every record is offered in turn and the first refusal is the answer, so a cycle is never half kept.
	 */
	public Received receive(CyclePackets.Cycle cycle, long accountedBytes, long now) {
		Objects.requireNonNull(cycle, "cycle");
		if (retired) {
			return new Received(Admission.STALE, 0);
		}
		var header = cycles.offerHeader(session.sessionId(), cycle.header(accountedBytes), now);
		if (!advances(header)) {
			return new Received(header, 0);
		}
		for (var change : cycle.records().values()) {
			var record = cycles.offerRecord(session.sessionId(), cycle.sequence(), change);
			if (record != Admission.BUFFERED && record != Admission.DUPLICATE) {
				return new Received(record, 0);
			}
		}
		// The message is the whole cycle, so its arrival is the final marker the installer waits for.
		return new Received(cycles.offerFinalMarker(session.sessionId(), cycle.sequence()), cycle.records().size());
	}

	/**
	 * Installs the next complete cycle, if one is ready. The payload validator, the input floors and the transaction
	 * stay the caller's, exactly as {@link CycleInstaller} requires: this lane decides when, not how.
	 */
	public CycleInstaller.Outcome installNext(java.util.function.Predicate<CompletedCycles.Change> payloadValid,
											  java.util.Map<CompletedCycles.Chunk, Long> inputFloors,
											  Runnable transaction) {
		if (retired) {
			return CycleInstaller.Outcome.NOTHING_READY;
		}
		return installer.installNext(payloadValid, inputFloors, transaction);
	}

	/**
	 * The same install, handing the admitted cycle to the transaction so the caller installs exactly what was
	 * validated. The candidate is only reachable from inside the install, so a caller that has to write a world cannot
	 * ask for it separately without racing the admission.
	 */
	public CycleInstaller.Outcome installNext(java.util.function.Predicate<CompletedCycles.Change> payloadValid,
											  java.util.Map<CompletedCycles.Chunk, Long> inputFloors,
											  java.util.function.Consumer<CompletedCycles.Candidate> transaction) {
		if (retired) {
			return CycleInstaller.Outcome.NOTHING_READY;
		}
		return installer.installNext(payloadValid, inputFloors, transaction);
	}

	/** The frontier this session has installed, which is the baseline a rebuilt lane has to carry forward. */
	public java.util.Map<CompletedCycles.History, CompletedCycles.Frontier> installed() {
		return cycles.installed();
	}

	/** The sequence of the last cycle this session installed, which a rebuilt lane continues from. */
	public long installedSequence() {
		return cycles.installedSequence();
	}

	/**
	 * Ages the session by one server tick. Returns the reclaim when the liveness timer expired, so the caller can
	 * unbind the session and report it; empty means the session is alive, has not committed ownership, or was
	 * already retired by an earlier tick.
	 *
	 * <p>The reclaim is the ledger's own: this class does not invent ownership, and the session's in-flight
	 * attempts are abandoned first because a fenced member is never reclaimed.
	 */
	public Optional<OwnershipLedger.Reclaimed> tick(long now) {
		if (!started || retired || !cycles.timedOut(now)) {
			return Optional.empty();
		}
		retired = true;
		handovers.abandon(session, now);
		var reclaimed = ledger.reclaim(session);
		cycles.retireOwnership(now);
		CoWorldLog.debug("[disconnect] session timed out session={} reclaimed={} kept={}",
			session.sessionId(), reclaimed.reclaimed().size(), reclaimed.kept().size());
		return Optional.of(reclaimed);
	}

	/** Whether the timer is running for this session. */
	public boolean timerStarted() {
		return started;
	}

	/** Whether the session already timed out, so a later message from it is stale. */
	public boolean retired() {
		return retired;
	}

	private static boolean advances(Admission admission) {
		return admission == Admission.ADVANCED || admission == Admission.ADVANCED_UNBUFFERED
			|| admission == Admission.BUFFERED || admission == Admission.DUPLICATE;
	}
}
