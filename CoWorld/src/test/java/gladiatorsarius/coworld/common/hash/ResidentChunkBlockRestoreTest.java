package gladiatorsarius.coworld.common.hash;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;

class ResidentChunkBlockRestoreTest {
	@Test
	void aRefusedLightReadStaysARefusalAfterTheRollback() {
		var busy = new PublishedLightGate.Busy();

		// The install defers on this refusal, so it must reach the caller as itself and not wrapped: wrapped, it is a
		// failed replacement, and a failed replacement costs the chunk.
		assertSame(busy, ResidentChunkBlockRestore.afterRollback(busy));
	}

	@Test
	void anyOtherFailureIsReportedAsAFailedReplacementWithItsCause() {
		var failure = new IllegalStateException("native installed block state differs");

		var thrown = ResidentChunkBlockRestore.afterRollback(failure);

		assertInstanceOf(IllegalStateException.class, thrown);
		assertSame(failure, thrown.getCause());
	}
}
