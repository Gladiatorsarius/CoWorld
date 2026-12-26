package gladiatorsarius.coworld.common.inputsync;

import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * One committed owner's input bookkeeping for one target. Use on the serialized simulation thread.
 * The caller authenticates deliveries, controls tick boundaries and captures this bookkeeping with the
 * corresponding world state. This class neither edits the world itself nor installs a snapshot.
 * Exact deduplication retains an ID per applied cause for the target history. Snapshots share completed
 * pages; restoring rebuilds the active lookup once. A retired window drops its references to history.
 */
public final class InputReplayWindow<T, P> {
	private static final int CAUSES_PER_PAGE = 128;
	private static final UUID[] EMPTY_CAUSE_TAIL = new UUID[0];

	// Full pages never change, so snapshots share history and copy at most one incomplete page.
	private record CausePage(CausePage previous, UUID[] causes) {}

	public enum Offer { READY, BUFFERED, DUPLICATE, CONFLICT, WRONG_SCOPE, RETIRED }

	/** In-memory continuation state. Capture only alongside the world state this watermark describes. */
	public static final class Snapshot<T, P> {
		private final InputWatermark<T> watermark;
		private final List<InputDelivery<T, P>> pendingInputs;
		private final CausePage fullCausePages;
		private final UUID[] causeTail;

		private Snapshot(InputReplayWindow<T, P> window) {
			watermark = new InputWatermark<>(window.scope, window.lastApplied);
			pendingInputs = window.pending.isEmpty() ? List.of()
				: window.pending.values().stream().sorted(Comparator.comparingLong(InputDelivery::sequence)).toList();
			fullCausePages = window.fullCausePages;
			causeTail = window.causeTailLength == 0 ? EMPTY_CAUSE_TAIL
				: Arrays.copyOf(window.causeTail, window.causeTailLength);
		}

		public InputWatermark<T> watermark() { return watermark; }
		public List<InputDelivery<T, P>> pendingInputs() { return pendingInputs; }

		// The transfer codec checks both its entry and byte limits before allocating this detached prefix.
		UUID[] copyAppliedCauses() {
			var ordered = new UUID[Math.toIntExact(watermark.lastAppliedSequence())];
			int end = ordered.length - causeTail.length;
			System.arraycopy(causeTail, 0, ordered, end, causeTail.length);
			for (CausePage page = fullCausePages; page != null; page = page.previous()) {
				end -= CAUSES_PER_PAGE;
				System.arraycopy(page.causes(), 0, ordered, end, CAUSES_PER_PAGE);
			}
			return ordered;
		}
	}

	private final InputScope<T> scope;
	private LinkedHashMap<Long, InputDelivery<T, P>> pending = new LinkedHashMap<>();
	private HashMap<UUID, Long> sequencesByCause = new HashMap<>();
	private CausePage fullCausePages;
	private UUID[] causeTail = EMPTY_CAUSE_TAIL;
	private int causeTailLength;
	private long lastApplied;
	private boolean applying;
	private boolean retired;

	/** Start a new target history at zero. Use {@link #restore} after installing an existing baseline. */
	public InputReplayWindow(InputScope<T> scope) {
		this.scope = Objects.requireNonNull(scope, "scope");
	}

	/**
	 * Rebuild only from the snapshot the caller actually installed. Its trusted pending inputs are rebound to the
	 * committed scope. Pair the snapshot with the watermark accepted by the sequencer at commit; this method
	 * cannot see which payloads the sequencer has discarded. Never copy buffers from a lost or uninstalled window.
	 */
	public static <T, P> InputReplayWindow<T, P> restore(InputScope<T> scope, Snapshot<T, P> installed) {
		InputScope<T> previous = installed.watermark().scope();
		if (!scope.equals(previous) && !scope.follows(previous)) {
			throw new IllegalArgumentException("snapshot does not precede this scope");
		}
		var window = new InputReplayWindow<T, P>(scope);
		window.lastApplied = installed.watermark().lastAppliedSequence();
		window.restoreAppliedCauses(installed);
		boolean sameScope = scope.equals(previous);
		for (InputDelivery<T, P> input : installed.pendingInputs()) {
			window.pending.put(input.sequence(), sameScope ? input
				: new InputDelivery<>(scope, input.sequence(), input.cause(), input.payload()));
			window.sequencesByCause.put(input.cause(), input.sequence());
		}
		return window;
	}

	/** Buffer only for this scope. A collision never overwrites the original. */
	public Offer offer(InputDelivery<T, P> input) {
		requireNotApplying();
		if (retired) return Offer.RETIRED;
		if (!scope.equals(input.scope())) return Offer.WRONG_SCOPE;
		long sequence = input.sequence();
		Long known = sequencesByCause.get(input.cause());
		if (known != null && known != sequence) return Offer.CONFLICT;
		if (sequence <= lastApplied) return known == null ? Offer.CONFLICT : Offer.DUPLICATE;
		InputDelivery<T, P> existing = pending.putIfAbsent(sequence, input);
		if (existing != null) return existing.equals(input) ? Offer.DUPLICATE : Offer.CONFLICT;
		sequencesByCause.put(input.cause(), sequence);
		return sequence - lastApplied == 1 ? Offer.READY : Offer.BUFFERED;
	}

	/**
	 * Apply the available contiguous prefix at a tick boundary. Publish the returned watermark only if the
	 * containing tick completes. A throwing action may already have changed the world, so retire this window
	 * rather than retrying it; the caller must recover from an installed state.
	 */
	public InputWatermark<T> applyTick(Consumer<? super InputDelivery<T, P>> apply) {
		requireActive();
		Objects.requireNonNull(apply, "apply");
		applying = true;
		boolean succeeded = false;
		try {
			while (!pending.isEmpty() && lastApplied < Long.MAX_VALUE) {
				InputDelivery<T, P> input = pending.remove(lastApplied + 1);
				if (input == null) break;
				apply.accept(input);
				appendAppliedCause(input.cause());
				lastApplied = input.sequence();
			}
			succeeded = true;
			return new InputWatermark<>(scope, lastApplied);
		} finally {
			applying = false;
			if (!succeeded) retire();
		}
	}

	public Snapshot<T, P> snapshot() {
		requireActive();
		return new Snapshot<>(this);
	}

	public void retire() {
		requireNotApplying();
		retired = true;
		pending = null;
		sequencesByCause = null;
		fullCausePages = null;
		causeTail = EMPTY_CAUSE_TAIL;
		causeTailLength = 0;
	}

	private void appendAppliedCause(UUID cause) {
		if (causeTail.length != CAUSES_PER_PAGE) causeTail = Arrays.copyOf(causeTail, CAUSES_PER_PAGE);
		causeTail[causeTailLength++] = cause;
		if (causeTailLength == CAUSES_PER_PAGE) {
			fullCausePages = new CausePage(fullCausePages, causeTail);
			causeTail = EMPTY_CAUSE_TAIL;
			causeTailLength = 0;
		}
	}

	private void restoreAppliedCauses(Snapshot<T, P> installed) {
		fullCausePages = installed.fullCausePages;
		// This exact-length tail is shared until the first append, which allocates a fresh writable page.
		causeTail = installed.causeTail;
		causeTailLength = causeTail.length;
		long sequence = lastApplied;
		for (int i = causeTailLength - 1; i >= 0; i--) sequencesByCause.put(causeTail[i], sequence--);
		for (CausePage page = fullCausePages; page != null; page = page.previous()) {
			for (int i = CAUSES_PER_PAGE - 1; i >= 0; i--) sequencesByCause.put(page.causes()[i], sequence--);
		}
	}

	private void requireActive() {
		requireNotApplying();
		if (retired) throw new IllegalStateException("input replay window is retired");
	}

	private void requireNotApplying() {
		if (applying) throw new IllegalStateException("input replay window is applying a tick");
	}
}
