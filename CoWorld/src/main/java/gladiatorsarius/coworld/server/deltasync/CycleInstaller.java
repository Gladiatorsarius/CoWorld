package gladiatorsarius.coworld.server.deltasync;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Candidate;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Change;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Frontier;

import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Installs one complete owner cycle into the real server's authoritative state, all of it or none of it. Run on the
 * same serialized thread as ownership commits and recovery; {@link CompletedCycles} keeps every admission decision
 * and this class only carries out the install it has already admitted.
 *
 * <p>The order is fixed and nothing is published between the steps: the caller's payload validator must accept every
 * record, every chunk's frontier input watermark must be at or above the floor the real server requires for it, the
 * caller's transaction installs the records and the complete frontier, and only then is the cycle acknowledged. A
 * refused payload, a frontier below its floor, a throwing transaction or a refused acknowledgement installs nothing,
 * leaves the installed boundary where it was and requires a fresh snapshot, because a cycle that affects several
 * owned chunks must never be partly visible as an accepted result.
 *
 * <p>The caller still owns the transaction's atomicity, ownership and generation authority, and every input
 * watermark it supplies. This class does not decode payloads, write a world, validate ownership or prove a frontier
 * complete beyond the admission {@link CompletedCycles} already granted.
 */
public final class CycleInstaller {
	/** What one install attempt did. */
	public enum Outcome {
		/** Every record and the complete frontier are installed and acknowledged. */
		INSTALLED,
		/** No complete cycle is ready; the next sequence is still missing records or its final marker. */
		NOTHING_READY,
		/** A record payload was rejected, so the whole cycle was refused. */
		REFUSED_PAYLOAD,
		/** A chunk's frontier input watermark is below the floor the real server requires. */
		REFUSED_INPUT_FLOOR,
		/** The transaction threw or the acknowledgement was refused; recovery needs a fresh snapshot. */
		FAILED
	}

	private final CompletedCycles cycles;

	public CycleInstaller(CompletedCycles cycles) {
		this.cycles = Objects.requireNonNull(cycles, "cycles");
	}

	/**
	 * Install the next complete cycle if one is ready. {@code payloadValid} decides each opaque record and must accept
	 * every one of them for the cycle to install; {@code inputFloors} names the minimum applied input sequence the
	 * real server requires for each chunk the cycle advances, and {@code transaction} performs the whole install.
	 */
	public Outcome installNext(Predicate<Change> payloadValid, Map<Chunk, Long> inputFloors, Runnable transaction) {
		Objects.requireNonNull(transaction, "transaction");
		return installNext(payloadValid, inputFloors, candidate -> transaction.run());
	}

	/**
	 * The same install, with the admitted candidate handed to the transaction so it installs exactly the cycle that
	 * was validated instead of asking for it a second time. The candidate is the same object {@link CompletedCycles}
	 * holds as outstanding, so a transaction cannot install a cycle it was not validated against.
	 */
	public Outcome installNext(Predicate<Change> payloadValid, Map<Chunk, Long> inputFloors,
			Consumer<Candidate> transaction) {
		Objects.requireNonNull(payloadValid, "payloadValid");
		Objects.requireNonNull(inputFloors, "inputFloors");
		Objects.requireNonNull(transaction, "transaction");
		var ready = cycles.ready();
		if (ready.isEmpty()) return Outcome.NOTHING_READY;
		var candidate = ready.get();
		for (Change change : candidate.records().values()) {
			if (!payloadValid.test(change)) return refuse(candidate, Outcome.REFUSED_PAYLOAD);
		}
		for (Frontier frontier : candidate.header().frontiers().values()) {
			for (var entry : frontier.chunks().entrySet()) {
				Long floor = inputFloors.get(entry.getKey());
				if (floor == null || entry.getValue().lastAppliedInput() < floor) {
					return refuse(candidate, Outcome.REFUSED_INPUT_FLOOR);
				}
			}
		}
		try {
			transaction.accept(candidate);
		} catch (RuntimeException thrown) {
			refuse(candidate, Outcome.FAILED);
			throw thrown;
		}
		if (cycles.noteInstalled(candidate)) return Outcome.INSTALLED;
		return refuse(candidate, Outcome.FAILED);
	}

	/** Refuse the whole cycle: install nothing, keep the installed boundary and require a fresh snapshot. */
	private Outcome refuse(CompletedCycles.Candidate candidate, Outcome outcome) {
		cycles.noteInstallFailed(candidate);
		return outcome;
	}
}
