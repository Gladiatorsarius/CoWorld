package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.Map;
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
		assertEquals(0, offers.activeCount());
		assertFalse(offers.retire(ATTEMPT));
	}

	@Test
	void anOfferAddressedToAnotherSessionIsNotHeld() {
		var offers = new SubServerOffers();

		assertFalse(offers.offer(offer(THIRD_SESSION, SOURCE_GENERATION, CHUNK), SESSION));

		assertEquals(0, offers.activeCount());
		assertEquals(Verdict.UNKNOWN_ATTEMPT, offers.authorize(SESSION, ATTEMPT, CHUNK, SOURCE_GENERATION));
		assertEquals(Verdict.UNKNOWN_ATTEMPT, offers.authorize(THIRD_SESSION, ATTEMPT, CHUNK, SOURCE_GENERATION));
	}

	@Test
	void aRetiredAttemptCannotBeOfferedAgain() {
		var offers = new SubServerOffers();
		offers.offer(offer(SESSION, SOURCE_GENERATION, CHUNK), SESSION);
		offers.retire(ATTEMPT);

		assertFalse(offers.offer(offer(SESSION, SOURCE_GENERATION, CHUNK), SESSION));

		assertEquals(0, offers.activeCount());
		assertEquals(Verdict.UNKNOWN_ATTEMPT, offers.authorize(SESSION, ATTEMPT, CHUNK, SOURCE_GENERATION));
	}

	@Test
	void theSameAttemptIsNotOfferedTwice() {
		var offers = new SubServerOffers();
		assertTrue(offers.offer(offer(SESSION, SOURCE_GENERATION, CHUNK), SESSION));

		assertFalse(offers.offer(offer(SESSION, SOURCE_GENERATION, CHUNK), SESSION));
		assertEquals(1, offers.activeCount());
	}

	@Test
	void anOfferWithoutASessionIsRefused() {
		var offers = new SubServerOffers();

		assertFalse(offers.offer(offer(SESSION, SOURCE_GENERATION, CHUNK), null));
		assertEquals(0, offers.activeCount());
	}

	@Test
	void theActiveOfferIsReadable() {
		var offers = new SubServerOffers();
		offers.offer(offer(SESSION, SOURCE_GENERATION, CHUNK, OTHER), SESSION);

		var active = offers.active(ATTEMPT).orElseThrow();

		assertEquals(ATTEMPT, active.attemptId());
		assertEquals(SESSION, active.destinationSession());
		assertEquals(Map.of(CHUNK, SOURCE_GENERATION, OTHER, SOURCE_GENERATION), active.sourceGenerations());
		assertTrue(offers.active(ATTEMPT + 1).isEmpty());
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
	void anOfferForAnotherChunkDoesNotMakeTheAttemptAmbiguous() {
		var offers = new SubServerOffers();
		offers.offer(offer(SESSION, SOURCE_GENERATION, OTHER), SESSION);
		offers.offer(offer(ATTEMPT + 1, SESSION, SOURCE_GENERATION, CHUNK), SESSION);

		assertEquals(ATTEMPT + 1, offers.authorizedAttempt(SESSION, CHUNK, SOURCE_GENERATION).orElseThrow());
	}

}
