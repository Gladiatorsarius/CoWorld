package gladiatorsarius.coworld.common.hash;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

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
}
