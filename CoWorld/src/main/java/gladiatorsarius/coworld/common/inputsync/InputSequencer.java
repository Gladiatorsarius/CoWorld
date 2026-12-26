package gladiatorsarius.coworld.common.inputsync;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * One target's authoritative input history. Keep the same instance across owner generations. The caller
 * serializes calls with ownership decisions and validates source causes, ownership and completed-state installation.
 * A cause can be retried for the lifetime of the target history; only its ID and sequence survive acknowledgement.
 */
public final class InputSequencer<T, P> {
	private record Action<P>(UUID cause, P payload) {}

	private final HashMap<UUID, Long> sequencesByCause = new HashMap<>();
	private final LinkedHashMap<Long, Action<P>> unacknowledged = new LinkedHashMap<>();
	private InputScope<T> scope;
	private long lastAssigned;
	private long lastAcknowledged;
	private boolean paused;

	public InputSequencer(InputScope<T> scope) {
		this.scope = Objects.requireNonNull(scope, "scope");
	}

	/** Enqueue even during the final pause. An existing cause keeps its original sequence and payload. */
	public long submit(UUID cause, P payload) {
		Objects.requireNonNull(cause, "cause");
		Objects.requireNonNull(payload, "payload");
		Long original = sequencesByCause.get(cause);
		if (original != null) return original;
		long sequence = Math.incrementExact(lastAssigned);
		unacknowledged.put(sequence, new Action<>(cause, payload));
		sequencesByCause.put(cause, sequence);
		lastAssigned = sequence;
		return sequence;
	}

	/** Look up a newly submitted or explicitly retried delivery; acknowledged work no longer has a payload. */
	public Optional<InputDelivery<T, P>> delivery(InputScope<T> expected, long sequence) {
		if (paused || !scope.equals(expected)) return Optional.empty();
		Action<P> action = unacknowledged.get(sequence);
		return action == null ? Optional.empty() : Optional.of(delivery(sequence, action));
	}

	/** Resend all retained deliveries in target-local order, to the active committed owner only. */
	public List<InputDelivery<T, P>> replay(InputScope<T> expected) {
		if (paused || !scope.equals(expected)) return List.of();
		return unacknowledged.entrySet().stream().map(e -> delivery(e.getKey(), e.getValue())).toList();
	}

	/** Call only after the matching completed state is installed, including a valid final paused state. */
	public boolean acknowledge(InputWatermark<T> installed) {
		long sequence = installed.lastAppliedSequence();
		if (!scope.equals(installed.scope()) || sequence < lastAcknowledged || sequence > lastAssigned) return false;
		if (sequence > lastAcknowledged) {
			var entries = unacknowledged.keySet().iterator();
			while (entries.hasNext() && entries.next() <= sequence) entries.remove();
			lastAcknowledged = sequence;
		}
		return true;
	}

	/** Per-target floor for baseline validation, read under the serialized ownership transition. */
	public InputWatermark<T> acknowledged() {
		return new InputWatermark<>(scope, lastAcknowledged);
	}

	public boolean pause(InputScope<T> expected) {
		if (!scope.equals(expected)) return false;
		paused = true;
		return true;
	}

	/** Abort the pause without reassigning the target. */
	public boolean resume(InputScope<T> expected) {
		if (!scope.equals(expected)) return false;
		paused = false;
		return true;
	}

	/**
	 * Commit handover or failure recovery using the exact installed snapshot's watermark. A snapshot can be
	 * from an earlier generation after repeated recovery, but must cover all discarded payloads. Refusal leaves
	 * routing and retained inputs unchanged. The caller validates the snapshot and serializes its installation.
	 */
	public boolean commit(InputScope<T> expected, InputScope<T> next, InputWatermark<T> installed) {
		if (!scope.equals(expected) || !next.follows(scope)) return false;
		InputScope<T> baseline = installed.scope();
		long sequence = installed.lastAppliedSequence();
		if ((!scope.equals(baseline) && !scope.follows(baseline))
				|| sequence < lastAcknowledged || sequence > lastAssigned) return false;
		scope = next;
		paused = false;
		return true;
	}

	private InputDelivery<T, P> delivery(long sequence, Action<P> action) {
		return new InputDelivery<>(scope, sequence, action.cause(), action.payload());
	}
}
