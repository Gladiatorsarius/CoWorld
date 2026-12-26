package gladiatorsarius.coworld.common.inputsync;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Boundary;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;

import java.io.IOException;
import java.util.Objects;

/** Detached pairing for one source chunk's completed state. No live state is read or changed. */
public final class InputFrontierBinding {
	private InputFrontierBinding() {}

	/** Caller-supplied observation of the source chunk state, not a heartbeat or installed-state receipt. */
	public record CompletedState(InputScope<Chunk> scope, long completedTick, Boundary boundary) {
		public CompletedState {
			Objects.requireNonNull(scope);
			Objects.requireNonNull(boundary);
			if (completedTick < 0) throw new IllegalArgumentException("negative completed tick");
		}
	}

	/** The exact supplied observation paired with detached bookkeeping, without installation or replay authority. */
	public static final class Candidate<P> {
		private final CompletedState completedState;
		private final InputSnapshotCodec.Decoded<Chunk, P> bookkeeping;

		private Candidate(CompletedState completedState, InputSnapshotCodec.Decoded<Chunk, P> bookkeeping) {
			this.completedState = completedState;
			this.bookkeeping = bookkeeping;
		}

		public CompletedState completedState() { return completedState; }
		public InputSnapshotCodec.Decoded<Chunk, P> bookkeeping() { return bookkeeping; }
	}

	/**
	 * The caller must independently obtain the completed-state observation and certify that it and these
	 * exact bytes describe the same source capture at the same completed tick and chunk version. The caller
	 * must keep the bytes stable during decoding. The bytes carry neither tick nor version, and matching
	 * scope and applied sequence cannot prove provenance, latest installed state, or authority to replay.
	 * A mismatch or invalid snapshot fails without returning either a partial candidate or a live object.
	 */
	public static <P> Candidate<P> bind(InputSnapshotCodec<Chunk, P> codec, byte[] bytes, CompletedState state)
			throws IOException {
		var expected = new InputWatermark<>(state.scope(), state.boundary().lastAppliedInput());
		return new Candidate<>(state, codec.decodeExact(bytes, expected));
	}
}
