package gladiatorsarius.coworld.common.inputsync;

import java.util.Objects;
import java.util.UUID;

/** The target and sequence form the stable action ID. Owner and generation only route that action. */
public record InputDelivery<T, P>(InputScope<T> scope, long sequence, UUID cause, P payload) {
	public InputDelivery {
		Objects.requireNonNull(scope, "scope");
		Objects.requireNonNull(cause, "cause");
		// The caller must supply immutable payload values with content equality.
		Objects.requireNonNull(payload, "payload");
		if (sequence <= 0) throw new IllegalArgumentException("nonpositive input sequence");
	}
}
