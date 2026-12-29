package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SubServerDestinationTest {
	private static final Identifier DIMENSION = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final Identifier OTHER_DIMENSION = Identifier.fromNamespaceAndPath("minecraft", "the_nether");
	private static final ChunkPos FIRST = new ChunkPos(2, 2);
	private static final ChunkPos SECOND = new ChunkPos(3, 2);
	private static final ChunkPos OUTSIDE = new ChunkPos(9, 9);
	private static final UUID SESSION = new UUID(0L, 141L);
	private static final UUID OTHER_SESSION = new UUID(0L, 142L);
	private static final UUID SOURCE_SESSION = new UUID(0L, 143L);
	private static final long ATTEMPT = 7L;
	private static final long SOURCE_GENERATION = 3L;

	private static HandoverPackets.Offer offer(long attempt, UUID destination, long generation, ChunkPos... chunks) {
		var generations = new HashMap<ChunkPos, Long>();
		for (ChunkPos chunk : chunks) {
			generations.put(chunk, generation);
		}
		return new HandoverPackets.Offer(attempt, new TransferUnit(DIMENSION, Set.of(chunks)),
			new HandoverPackets.OwnerRef(SOURCE_SESSION), new HandoverPackets.OwnerRef(destination), generations);
	}

	@Test
	void readinessWaitsForEveryMemberOfTheUnit() {
		var destination = new SubServerDestination();
		assertTrue(destination.offer(offer(ATTEMPT, SESSION, SOURCE_GENERATION, FIRST, SECOND), SESSION));

		assertTrue(destination.memberInstalled(ATTEMPT, DIMENSION, FIRST, SOURCE_GENERATION, 4L, 2L).isEmpty());
		assertFalse(destination.ready(ATTEMPT));

		var ready = destination.memberInstalled(ATTEMPT, DIMENSION, SECOND, SOURCE_GENERATION, 4L, 2L);

		assertTrue(ready.isPresent());
		assertEquals(ATTEMPT, ready.get().attemptId());
		assertEquals(Set.of(FIRST, SECOND), ready.get().installed().chunks().keySet());
		assertEquals(new HandoverPackets.Frontier(4L, 2L), ready.get().installed().chunks().get(SECOND));
		assertTrue(destination.ready(ATTEMPT));
	}

	@Test
	void aBoundaryNamesEachMemberAtTheTickItWasInstalledAt() {
		var destination = new SubServerDestination();
		destination.offer(offer(ATTEMPT, SESSION, SOURCE_GENERATION, FIRST, SECOND), SESSION);

		destination.memberInstalled(ATTEMPT, DIMENSION, SECOND, SOURCE_GENERATION, 6L, 1L);
		var ready = destination.memberInstalled(ATTEMPT, DIMENSION, FIRST, SOURCE_GENERATION, 4L, 3L);

		assertTrue(ready.isPresent());
		assertEquals(new HandoverPackets.Frontier(4L, 3L), ready.get().installed().chunks().get(FIRST));
		assertEquals(new HandoverPackets.Frontier(6L, 1L), ready.get().installed().chunks().get(SECOND));
	}

	@Test
	void readinessGoesOutOnce() {
		var destination = new SubServerDestination();
		destination.offer(offer(ATTEMPT, SESSION, SOURCE_GENERATION, FIRST, SECOND), SESSION);
		destination.memberInstalled(ATTEMPT, DIMENSION, FIRST, SOURCE_GENERATION, 4L, 2L);
		assertTrue(destination.memberInstalled(ATTEMPT, DIMENSION, SECOND, SOURCE_GENERATION, 4L, 2L).isPresent());

		assertTrue(destination.memberInstalled(ATTEMPT, DIMENSION, SECOND, SOURCE_GENERATION, 5L, 2L).isEmpty());
	}

	@Test
	void aChunkOutsideTheUnitAttestsNothing() {
		var destination = new SubServerDestination();
		destination.offer(offer(ATTEMPT, SESSION, SOURCE_GENERATION, FIRST, SECOND), SESSION);

		assertTrue(destination.memberInstalled(ATTEMPT, DIMENSION, OUTSIDE, SOURCE_GENERATION, 4L, 2L).isEmpty());
		assertFalse(destination.ready(ATTEMPT));
	}

	@Test
	void aMemberOfAnotherDimensionAttestsNothing() {
		var destination = new SubServerDestination();
		destination.offer(offer(ATTEMPT, SESSION, SOURCE_GENERATION, FIRST, SECOND), SESSION);

		assertTrue(destination.memberInstalled(ATTEMPT, OTHER_DIMENSION, FIRST, SOURCE_GENERATION, 4L, 2L).isEmpty());
		assertFalse(destination.ready(ATTEMPT));
	}

	@Test
	void aMemberAtAnotherGenerationAttestsNothing() {
		var destination = new SubServerDestination();
		destination.offer(offer(ATTEMPT, SESSION, SOURCE_GENERATION, FIRST), SESSION);

		assertTrue(destination.memberInstalled(ATTEMPT, DIMENSION, FIRST, SOURCE_GENERATION + 1, 4L, 2L).isEmpty());
		assertFalse(destination.ready(ATTEMPT));
		assertTrue(destination.memberInstalled(ATTEMPT, DIMENSION, FIRST, SOURCE_GENERATION, 4L, 2L).isPresent());
	}

	@Test
	void aBoundaryThatWouldMoveAMemberBackIsIgnored() {
		var destination = new SubServerDestination();
		destination.offer(offer(ATTEMPT, SESSION, SOURCE_GENERATION, FIRST, SECOND), SESSION);
		destination.memberInstalled(ATTEMPT, DIMENSION, FIRST, SOURCE_GENERATION, 4L, 2L);

		assertTrue(destination.memberInstalled(ATTEMPT, DIMENSION, FIRST, SOURCE_GENERATION, 3L, 2L).isEmpty());
		assertTrue(destination.memberInstalled(ATTEMPT, DIMENSION, FIRST, SOURCE_GENERATION, 4L, 1L).isEmpty());

		var ready = destination.memberInstalled(ATTEMPT, DIMENSION, SECOND, SOURCE_GENERATION, 4L, 2L);

		assertTrue(ready.isPresent());
		assertEquals(new HandoverPackets.Frontier(4L, 2L), ready.get().installed().chunks().get(FIRST));
	}

	@Test
	void anAbortedAttemptAttestsNothingAfterwards() {
		var destination = new SubServerDestination();
		destination.offer(offer(ATTEMPT, SESSION, SOURCE_GENERATION, FIRST, SECOND), SESSION);
		destination.memberInstalled(ATTEMPT, DIMENSION, FIRST, SOURCE_GENERATION, 4L, 2L);

		assertTrue(destination.forget(ATTEMPT));

		assertFalse(destination.holding(ATTEMPT));
		assertTrue(destination.memberInstalled(ATTEMPT, DIMENSION, SECOND, SOURCE_GENERATION, 4L, 2L).isEmpty());
		assertFalse(destination.forget(ATTEMPT));
	}

	@Test
	void anOfferForAnotherSessionIsNotHeld() {
		var destination = new SubServerDestination();

		assertFalse(destination.offer(offer(ATTEMPT, OTHER_SESSION, SOURCE_GENERATION, FIRST), SESSION));
		assertFalse(destination.offer(offer(ATTEMPT, SESSION, SOURCE_GENERATION, FIRST), null));
		assertFalse(destination.holding(ATTEMPT));
	}

	@Test
	void aSecondOfferForTheSameAttemptIsRefused() {
		var destination = new SubServerDestination();
		assertTrue(destination.offer(offer(ATTEMPT, SESSION, SOURCE_GENERATION, FIRST), SESSION));

		assertFalse(destination.offer(offer(ATTEMPT, SESSION, SOURCE_GENERATION, FIRST), SESSION));
		assertEquals(1, destination.heldAttempts());
	}
}
