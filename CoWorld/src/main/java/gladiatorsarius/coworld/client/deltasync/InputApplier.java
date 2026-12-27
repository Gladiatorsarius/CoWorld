package gladiatorsarius.coworld.client.deltasync;

import gladiatorsarius.coworld.common.inputsync.InputDelivery;
import gladiatorsarius.coworld.common.inputsync.InputReplayWindow;
import gladiatorsarius.coworld.common.inputsync.InputWatermark;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * One committed owner's outside inputs, applied at the simulation tick boundary. Use on the sub-server's simulation
 * thread; the caller authenticates each delivery, owns the tick loop and publishes the returned watermark with the
 * completed cycle it belongs to.
 *
 * <p>{@link InputReplayWindow} holds the ordered buffer, the exact cause deduplication and the snapshot. This class
 * adds the rule that makes a completed tick the unit of application: one apply per completed tick, ticks strictly
 * increasing, and the watermark that comes out of a tick is the one to publish with that cycle's frontier. A buffered
 * input behind a gap is not applied and no sequence is skipped, so a missing predecessor waits instead of being
 * stepped over. A repeated or earlier completed tick is refused without touching the buffer, because applying the
 * same boundary twice would either replay inputs or hide a lost tick.
 *
 * <p>An action that throws leaves this applier retired rather than retried: it may already have changed the world, so
 * the caller recovers from an installed state instead. Nothing here installs a snapshot, acknowledges an input
 * sequence to the real server, or proves the applied inputs match the world.
 */
public final class InputApplier<T, P> {
	/** What one tick boundary did. Nothing else is applied until the next completed tick. */
	public enum Outcome {
		/** The contiguous prefix was applied and the watermark now covers it. */
		APPLIED,
		/** This applier is retired, after a throwing action or an explicit retirement. */
		RETIRED,
		/** The completed tick does not advance, so nothing was applied and nothing changed. */
		TICK_NOT_ADVANCING
	}

	private final InputReplayWindow<T, P> window;
	private InputWatermark<T> watermark;
	private long completedTick = -1;
	private boolean retired;

	public InputApplier(InputReplayWindow<T, P> window) {
		this.window = Objects.requireNonNull(window, "window");
	}

	/** Buffer one authenticated delivery. The caller has already established its source and ownership. */
	public InputReplayWindow.Offer offer(InputDelivery<T, P> input) {
		if (retired) return InputReplayWindow.Offer.RETIRED;
		return window.offer(input);
	}

	/**
	 * Apply the available prefix at one completed tick boundary. {@code completedTick} must be later than the last
	 * tick this applier applied. A throwing action propagates and leaves this applier retired.
	 */
	public Outcome applyAtTick(long completedTick, Consumer<? super InputDelivery<T, P>> apply) {
		if (completedTick < 0) throw new IllegalArgumentException("negative completed tick");
		if (retired) return Outcome.RETIRED;
		if (completedTick <= this.completedTick) return Outcome.TICK_NOT_ADVANCING;
		try {
			watermark = window.applyTick(apply);
		} catch (RuntimeException failed) {
			retired = true;
			throw failed;
		}
		this.completedTick = completedTick;
		return Outcome.APPLIED;
	}

	/** The last watermark this applier published, or empty before its first completed tick. */
	public Optional<InputWatermark<T>> watermark() {
		return Optional.ofNullable(watermark);
	}

	/** The completed tick whose boundary produced the current watermark, or -1 before the first one. */
	public long completedTick() {
		return completedTick;
	}

	/** The continuation state to carry into a snapshot or final handover, captured with the world state. */
	public InputReplayWindow.Snapshot<T, P> snapshot() {
		return window.snapshot();
	}

	/** Stop applying. The caller then recovers from an installed state rather than reusing this applier. */
	public void retire() {
		retired = true;
		window.retire();
	}
}
