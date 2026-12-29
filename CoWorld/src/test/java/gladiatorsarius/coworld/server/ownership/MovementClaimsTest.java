package gladiatorsarius.coworld.server.ownership;

import gladiatorsarius.coworld.server.ownership.ClaimRounds.Seed;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MovementClaimsTest {
	private static final Identifier OVERWORLD = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final Identifier NETHER = Identifier.fromNamespaceAndPath("minecraft", "the_nether");
	private static final UUID PLAYER = new UUID(0L, 31L);

	private final MovementClaims claims = new MovementClaims();

	private static MovementClaims.Standing at(Identifier dimension, double x, double z) {
		return new MovementClaims.Standing(PLAYER, dimension, x, z);
	}

	@Test
	void aFirstSightingIsAJoinAndNotAMovement() {
		assertTrue(claims.entered(List.of(at(OVERWORLD, 8, 8))).isEmpty());
		assertEquals(1, claims.tracked());
	}

	@Test
	void aCrossingNamesTheChunkAheadBeforeTheChunkEntered() {
		claims.entered(List.of(at(OVERWORLD, 8, 8)));

		var seeds = claims.entered(List.of(at(OVERWORLD, 24, 8)));

		assertEquals(List.of(new Seed(OVERWORLD, new ChunkPos(2, 0)),
			new Seed(OVERWORLD, new ChunkPos(1, 0))), seeds);
	}

	@Test
	void aDiagonalCrossingStepsBothAxes() {
		claims.entered(List.of(at(OVERWORLD, 8, 8)));

		var seeds = claims.entered(List.of(at(OVERWORLD, 24, 24)));

		assertEquals(new Seed(OVERWORLD, new ChunkPos(2, 2)), seeds.getFirst());
		assertEquals(new Seed(OVERWORLD, new ChunkPos(1, 1)), seeds.get(1));
	}

	@Test
	void anEastwardCrossingInsideNegativeChunksNamesTheChunkAhead() {
		claims.entered(List.of(at(OVERWORLD, -17, 8)));

		var seeds = claims.entered(List.of(at(OVERWORLD, -1, 8)));

		assertEquals(List.of(new Seed(OVERWORLD, new ChunkPos(0, 0)),
			new Seed(OVERWORLD, new ChunkPos(-1, 0))), seeds);
	}

	@Test
	void aSouthwardCrossingInsideNegativeChunksNamesTheChunkAhead() {
		claims.entered(List.of(at(OVERWORLD, 8, -17)));

		var seeds = claims.entered(List.of(at(OVERWORLD, 8, -1)));

		assertEquals(List.of(new Seed(OVERWORLD, new ChunkPos(0, 0)),
			new Seed(OVERWORLD, new ChunkPos(0, -1))), seeds);
	}

	@Test
	void standingStillNamesNothing() {
		claims.entered(List.of(at(OVERWORLD, 8, 8)));

		assertTrue(claims.entered(List.of(at(OVERWORLD, 15.9, 15.9))).isEmpty());
	}

	@Test
	void aDimensionChangeIsNotAMovement() {
		claims.entered(List.of(at(OVERWORLD, 8, 8)));

		assertTrue(claims.entered(List.of(at(NETHER, 8, 8))).isEmpty());
	}

	@Test
	void forgettingAPlayerMakesTheirNextSightingAJoin() {
		claims.entered(List.of(at(OVERWORLD, 8, 8)));
		claims.forget(PLAYER);

		assertEquals(0, claims.tracked());
		assertTrue(claims.entered(List.of(at(OVERWORLD, 40, 40))).isEmpty());
	}

	@Test
	void movementSeedsRankBeforeTheCapturedOnesAndAreNotRepeated() {
		var captured = List.of(new Seed(OVERWORLD, new ChunkPos(5, 5)), new Seed(OVERWORLD, new ChunkPos(1, 0)));
		var moved = List.of(new Seed(OVERWORLD, new ChunkPos(2, 0)), new Seed(OVERWORLD, new ChunkPos(1, 0)));

		var seeds = MovementClaims.priority(captured, moved);

		assertEquals(List.of(new Seed(OVERWORLD, new ChunkPos(2, 0)), new Seed(OVERWORLD, new ChunkPos(1, 0)),
			new Seed(OVERWORLD, new ChunkPos(5, 5))), seeds);
	}

	@Test
	void withoutMovementTheCapturedSeedsAreUnchanged() {
		var captured = List.of(new Seed(OVERWORLD, new ChunkPos(5, 5)));

		assertEquals(captured, MovementClaims.priority(captured, List.of()));
	}
}
