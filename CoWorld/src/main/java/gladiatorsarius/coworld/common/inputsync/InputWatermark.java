package gladiatorsarius.coworld.common.inputsync;

import java.util.Objects;

/** Per-target applied sequence for a completed cycle or installed snapshot; zero means no inputs yet. */
public record InputWatermark<T>(InputScope<T> scope, long lastAppliedSequence) {
	public InputWatermark {
		Objects.requireNonNull(scope, "scope");
		if (lastAppliedSequence < 0) throw new IllegalArgumentException("negative input sequence");
	}
}
