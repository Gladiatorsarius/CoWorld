package gladiatorsarius.coworld.common.inputsync;

import java.util.Objects;
import java.util.UUID;

/** Caller-verified routing identity. The target must be immutable and dimension-qualified. */
public record InputScope<T>(T target, UUID ownerSession, long generation) {
	public InputScope {
		Objects.requireNonNull(target, "target");
		Objects.requireNonNull(ownerSession, "ownerSession");
		if (generation < 0) throw new IllegalArgumentException("negative owner generation");
	}

	boolean follows(InputScope<T> previous) {
		return target.equals(previous.target) && generation > previous.generation;
	}
}
