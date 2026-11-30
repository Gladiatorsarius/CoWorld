package gladiatorsarius.coworld.common.protocol;

import org.junit.jupiter.api.function.Executable;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

final class Check {
	private Check() {
	}

	static void accepts(Executable action) {
		assertDoesNotThrow(action);
	}

	static void rejects(Executable action) {
		assertThrows(IllegalArgumentException.class, action);
	}
}
