package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CrossUnitIdentitiesTest {
	private static final Identifier OVERWORLD = Identifier.parse("minecraft:overworld");
	private static final UUID SESSION = UUID.randomUUID();

	private static ChunkHashComparer.ChunkKey at(int x, int z) {
		return new ChunkHashComparer.ChunkKey(OVERWORLD, new ChunkPos(x, z));
	}

	private static ChunkSnapshotSender.Boundary boundary(long tick, long version) {
		return new ChunkSnapshotSender.Boundary(tick, version, 0L);
	}

	@Test
	void oneIdentityInTwoUnitsOfOneSessionIsAnsweredWithBothBoundaries() {
		UUID bat = UUID.randomUUID();
		var identities = new CrossUnitIdentities();
		assertTrue(identities.report(SESSION, at(0, -1), boundary(1937, 0), List.of(bat)).isEmpty());
		var shared = identities.report(SESSION, at(-1, -1), boundary(1939, 0), List.of(bat));

		assertTrue(shared.isPresent(), "the bat is in both units, so the second one is answered");
		assertEquals(bat, shared.get().identity());
		assertEquals(at(-1, -1), shared.get().key());
		assertEquals(at(0, -1), shared.get().other().key());
		assertEquals(1937, shared.get().other().tick());
		assertEquals(0, shared.get().other().version());
	}

	@Test
	void anotherSessionIsNotAComparison() {
		UUID bat = UUID.randomUUID();
		var identities = new CrossUnitIdentities();
		identities.report(SESSION, at(0, -1), boundary(1937, 0), List.of(bat));

		assertTrue(identities.report(UUID.randomUUID(), at(-1, -1), boundary(1939, 0), List.of(bat)).isEmpty(),
			"two sessions send their own snapshots; an identity in both is not one attempt");
	}

	@Test
	void aRecaptureOfTheSameChunkIsNotACollisionWithItself() {
		UUID bat = UUID.randomUUID();
		var identities = new CrossUnitIdentities();
		identities.report(SESSION, at(0, -1), boundary(1937, 0), List.of(bat));

		assertTrue(identities.report(SESSION, at(0, -1), boundary(2000, 4), List.of(bat)).isEmpty());
	}

	@Test
	void unitsThatCarryNothingAreNotCompared() {
		var identities = new CrossUnitIdentities();
		identities.report(SESSION, at(0, -1), boundary(1937, 0), List.of());

		assertEquals(0, identities.size(SESSION));
	}

	@Test
	void theIndexStaysBounded() {
		var identities = new CrossUnitIdentities();
		identities.report(SESSION, at(0, 0), boundary(1, 0),
			java.util.stream.IntStream.range(0, CrossUnitIdentities.MAX_IDENTITIES)
				.mapToObj(i -> UUID.randomUUID()).toList());
		assertEquals(CrossUnitIdentities.MAX_IDENTITIES, identities.size(SESSION));

		identities.report(SESSION, at(1, 0), boundary(2, 0), List.of(UUID.randomUUID()));

		assertEquals(1, identities.size(SESSION), "the index is emptied and refilled rather than grown");
	}

	@Test
	void aRetiredSessionIsForgotten() {
		UUID bat = UUID.randomUUID();
		var identities = new CrossUnitIdentities();
		identities.report(SESSION, at(0, -1), boundary(1937, 0), List.of(bat));
		identities.forget(SESSION);

		assertEquals(0, identities.size(SESSION));
	}

	@Test
	void anIndexThatReachesItsBoundExactlyIsNotEmptied() {
		var identities = new CrossUnitIdentities();
		var first = new java.util.ArrayList<UUID>();
		for (int index = 0; index < CrossUnitIdentities.MAX_IDENTITIES - 1; index++) first.add(new UUID(0, index));
		identities.report(SESSION, at(0, -1), boundary(1937, 0), first);
		assertEquals(CrossUnitIdentities.MAX_IDENTITIES - 1, identities.size(SESSION));

		identities.report(SESSION, at(1, -1), boundary(1939, 0), List.of(new UUID(0, 99_999)));

		assertEquals(CrossUnitIdentities.MAX_IDENTITIES, identities.size(SESSION),
			"an index that reached its bound exactly was emptied");
	}

}
