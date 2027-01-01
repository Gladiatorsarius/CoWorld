package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static gladiatorsarius.coworld.server.subserver.SubServerOffers.Verdict;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SubServerOffersTest {
	private static final Identifier DIMENSION = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final ChunkPos CHUNK = new ChunkPos(2, 2);
	private static final ChunkPos OTHER = new ChunkPos(3, 2);
	private static final UUID SESSION = new UUID(0L, 131L);
	private static final UUID OTHER_SESSION = new UUID(0L, 132L);
	private static final UUID THIRD_SESSION = new UUID(0L, 133L);
	private static final long ATTEMPT = 5L;
	private static final long SOURCE_GENERATION = 3L;

	private static HandoverPackets.Offer offer(long attempt, UUID destination, long sourceGeneration,
			ChunkPos... chunks) {
		var generations = new java.util.HashMap<ChunkPos, Long>();
		for (ChunkPos chunk : chunks) generations.put(chunk, sourceGeneration);
		return new HandoverPackets.Offer(attempt, new TransferUnit(DIMENSION, Set.of(chunks)),
			new HandoverPackets.OwnerRef(OTHER_SESSION), new HandoverPackets.OwnerRef(destination), generations);
	}

	private static HandoverPackets.Offer offer(UUID destination, long sourceGeneration, ChunkPos... chunks) {
		var source = new HandoverPackets.OwnerRef(OTHER_SESSION);
		var target = new HandoverPackets.OwnerRef(destination);
		var generations = new java.util.HashMap<ChunkPos, Long>();
		for (ChunkPos chunk : chunks) generations.put(chunk, sourceGeneration);
		return new HandoverPackets.Offer(ATTEMPT, new TransferUnit(DIMENSION, Set.of(chunks)), source, target,
			generations);
	}

	@Test
	void anOfferedChunkAtItsOfferedGenerationIsAuthorized() {
		var offers = new SubServerOffers();
		assertTrue(offers.offer(offer(SESSION, SOURCE_GENERATION, CHUNK), SESSION));

		assertEquals(Verdict.AUTHORIZED, offers.authorize(SESSION, ATTEMPT, CHUNK, SOURCE_GENERATION));
	}

	@Test
	void anUnknownAttemptAuthorizesNothing() {
		var offers = new SubServerOffers();

		assertEquals(Verdict.UNKNOWN_ATTEMPT, offers.authorize(SESSION, ATTEMPT, CHUNK, SOURCE_GENERATION));
	}

	@Test
	void anOfferForAnotherSessionAuthorizesNothing() {
		var offers = new SubServerOffers();
		offers.offer(offer(SESSION, SOURCE_GENERATION, CHUNK), SESSION);

		assertEquals(Verdict.WRONG_SESSION, offers.authorize(OTHER_SESSION, ATTEMPT, CHUNK, SOURCE_GENERATION));
		assertEquals(Verdict.WRONG_SESSION, offers.authorize(null, ATTEMPT, CHUNK, SOURCE_GENERATION));
	}

	@Test
	void aChunkOutsideTheOfferedUnitAuthorizesNothing() {
		var offers = new SubServerOffers();
		offers.offer(offer(SESSION, SOURCE_GENERATION, CHUNK), SESSION);

		assertEquals(Verdict.NOT_IN_UNIT, offers.authorize(SESSION, ATTEMPT, OTHER, SOURCE_GENERATION));
	}

	@Test
	void anotherGenerationAuthorizesNothing() {
		var offers = new SubServerOffers();
		offers.offer(offer(SESSION, SOURCE_GENERATION, CHUNK), SESSION);

		assertEquals(Verdict.GENERATION_MISMATCH, offers.authorize(SESSION, ATTEMPT, CHUNK, SOURCE_GENERATION + 1));
		assertEquals(Verdict.GENERATION_MISMATCH, offers.authorize(SESSION, ATTEMPT, CHUNK, 0L));
	}

	@Test
	void aRetiredAttemptAuthorizesNothingAfterwards() {
		var offers = new SubServerOffers();
		offers.offer(offer(SESSION, SOURCE_GENERATION, CHUNK), SESSION);

		assertTrue(offers.retire(ATTEMPT));

		assertEquals(Verdict.UNKNOWN_ATTEMPT, offers.authorize(SESSION, ATTEMPT, CHUNK, SOURCE_GENERATION));
		assertFalse(offers.retire(ATTEMPT));
	}

	@Test
	void anOfferAddressedToAnotherSessionIsNotHeld() {
		var offers = new SubServerOffers();

		assertFalse(offers.offer(offer(THIRD_SESSION, SOURCE_GENERATION, CHUNK), SESSION));

		assertEquals(Verdict.UNKNOWN_ATTEMPT, offers.authorize(SESSION, ATTEMPT, CHUNK, SOURCE_GENERATION));
		assertEquals(Verdict.UNKNOWN_ATTEMPT, offers.authorize(THIRD_SESSION, ATTEMPT, CHUNK, SOURCE_GENERATION));
	}

	@Test
	void aRetiredAttemptCannotBeOfferedAgain() {
		var offers = new SubServerOffers();
		offers.offer(offer(SESSION, SOURCE_GENERATION, CHUNK), SESSION);
		offers.retire(ATTEMPT);

		assertFalse(offers.offer(offer(SESSION, SOURCE_GENERATION, CHUNK), SESSION));

		assertEquals(Verdict.UNKNOWN_ATTEMPT, offers.authorize(SESSION, ATTEMPT, CHUNK, SOURCE_GENERATION));
	}

	@Test
	void theSameAttemptIsNotOfferedTwice() {
		var offers = new SubServerOffers();
		assertTrue(offers.offer(offer(SESSION, SOURCE_GENERATION, CHUNK), SESSION));

		assertFalse(offers.offer(offer(SESSION, SOURCE_GENERATION, CHUNK), SESSION));
	}

	@Test
	void anOfferWithoutASessionIsRefused() {
		var offers = new SubServerOffers();

		assertFalse(offers.offer(offer(SESSION, SOURCE_GENERATION, CHUNK), null));
	}

	@Test
	void refusesToWorkWithoutItsInputs() {
		var offers = new SubServerOffers();
		assertThrows(NullPointerException.class, () -> offers.offer(null, SESSION));
	}

	@Test
	void theAttemptOfAnOfferedChunkAtItsGenerationIsFound() {
		var offers = new SubServerOffers();
		offers.offer(offer(SESSION, SOURCE_GENERATION, CHUNK), SESSION);

		assertEquals(ATTEMPT, offers.authorizedAttempt(SESSION, CHUNK, SOURCE_GENERATION).orElseThrow());
	}

	@Test
	void anAttemptIsNotFoundForAnotherSessionChunkOrGeneration() {
		var offers = new SubServerOffers();
		offers.offer(offer(SESSION, SOURCE_GENERATION, CHUNK), SESSION);

		assertTrue(offers.authorizedAttempt(OTHER_SESSION, CHUNK, SOURCE_GENERATION).isEmpty());
		assertTrue(offers.authorizedAttempt(SESSION, OTHER, SOURCE_GENERATION).isEmpty());
		assertTrue(offers.authorizedAttempt(SESSION, CHUNK, SOURCE_GENERATION + 1).isEmpty());
		assertTrue(offers.authorizedAttempt(null, CHUNK, SOURCE_GENERATION).isEmpty());
		assertTrue(offers.authorizedAttempt(SESSION, null, SOURCE_GENERATION).isEmpty());
	}

	@Test
	void aRetiredOfferFindsNoAttempt() {
		var offers = new SubServerOffers();
		offers.offer(offer(SESSION, SOURCE_GENERATION, CHUNK), SESSION);
		offers.retire(ATTEMPT);

		assertTrue(offers.authorizedAttempt(SESSION, CHUNK, SOURCE_GENERATION).isEmpty());
	}

	@Test
	void twoOffersForTheSameChunkAtOneGenerationMakeNoAttemptCertain() {
		var offers = new SubServerOffers();
		offers.offer(offer(SESSION, SOURCE_GENERATION, CHUNK), SESSION);
		offers.offer(offer(ATTEMPT + 1, SESSION, SOURCE_GENERATION, CHUNK), SESSION);

		assertTrue(offers.authorizedAttempt(SESSION, CHUNK, SOURCE_GENERATION).isEmpty());
	}

	@Test
	void theGenerationAnOfferRecordsIsReadBackForTheRefusalLine() {
		var offers = new SubServerOffers();
		offers.offer(offer(SESSION, SOURCE_GENERATION, CHUNK), SESSION);

		assertEquals(SOURCE_GENERATION, offers.offeredGeneration(SESSION, CHUNK).orElseThrow());
	}

	@Test
	void noRecordedGenerationIsReadBackForAChunkNoOfferCovers() {
		var offers = new SubServerOffers();
		offers.offer(offer(SESSION, SOURCE_GENERATION, CHUNK), SESSION);

		assertTrue(offers.offeredGeneration(SESSION, OTHER).isEmpty());
		assertTrue(offers.offeredGeneration(OTHER_SESSION, CHUNK).isEmpty());
		assertTrue(offers.offeredGeneration(null, CHUNK).isEmpty());
		assertTrue(offers.offeredGeneration(SESSION, null).isEmpty());
		offers.retire(ATTEMPT);
		assertTrue(offers.offeredGeneration(SESSION, CHUNK).isEmpty());
	}

	@Test
	void anOfferForAnotherChunkDoesNotMakeTheAttemptAmbiguous() {
		var offers = new SubServerOffers();
		offers.offer(offer(SESSION, SOURCE_GENERATION, OTHER), SESSION);
		offers.offer(offer(ATTEMPT + 1, SESSION, SOURCE_GENERATION, CHUNK), SESSION);

		assertEquals(ATTEMPT + 1, offers.authorizedAttempt(SESSION, CHUNK, SOURCE_GENERATION).orElseThrow());
	}


	@Test
	void twoOffersOfOneChunkAtDifferentGenerationsAreNotAnAnswer() {
		var offers = new SubServerOffers();
		assertTrue(offers.offer(offer(ATTEMPT, SESSION, SOURCE_GENERATION, CHUNK), SESSION));
		assertTrue(offers.offer(offer(ATTEMPT + 1, SESSION, SOURCE_GENERATION + 1, CHUNK), SESSION));

		assertTrue(offers.offeredGeneration(SESSION, CHUNK).isEmpty(),
			"two offers that name different generations for one chunk answered one of them");
	}

}
