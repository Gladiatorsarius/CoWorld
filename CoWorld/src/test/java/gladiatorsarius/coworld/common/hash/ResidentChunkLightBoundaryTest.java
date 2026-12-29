package gladiatorsarius.coworld.common.hash;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;

class ResidentChunkLightBoundaryTest {
	@Test
	void aQueuedPublicationIsRetryable() {
		assertInstanceOf(ResidentChunkLightBoundary.PublicationMoved.class,
			ResidentChunkLightBoundary.notPublished(ResidentChunkLightBoundary.Publication.QUEUED),
			"a layer the engine has not published yet is a tail to read again");
	}

	@Test
	void everyOtherPublicationStateIsARefusal() {
		for (var state : new ResidentChunkLightBoundary.Publication[] {
				ResidentChunkLightBoundary.Publication.BYTES_DIFFER,
				ResidentChunkLightBoundary.Publication.MISSING}) {
			var refusal = ResidentChunkLightBoundary.notPublished(state);
			assertInstanceOf(IllegalStateException.class, refusal);
			assertFalse(refusal instanceof ResidentChunkLightBoundary.PublicationMoved,
				state + " is not a publication that moved: no later tail changes it");
		}
	}

	@Test
	void aRolledBackPublicationThatMovedStaysRetryable() {
		var moved = new ResidentChunkLightBoundary.PublicationMoved("queued under the flag restore");

		var rethrown = ResidentChunkLightBoundary.afterRollback(moved);

		assertSame(moved, rethrown, "the install has to see the retryable type, not a wrapped refusal");
	}

	@Test
	void aRolledBackRefusalIsWrapped() {
		var refusal = new IllegalStateException("native light flag did not match");

		var rethrown = ResidentChunkLightBoundary.afterRollback(refusal);

		assertFalse(rethrown instanceof ResidentChunkLightBoundary.PublicationMoved,
			"a refusal the rollback could not fix is not a tail to read again");
		assertSame(refusal, rethrown.getCause());
	}
}
