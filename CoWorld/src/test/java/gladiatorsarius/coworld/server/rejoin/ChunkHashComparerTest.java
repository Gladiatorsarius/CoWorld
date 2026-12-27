package gladiatorsarius.coworld.server.rejoin;

import gladiatorsarius.coworld.common.hash.CanonicalChunkHasher;
import gladiatorsarius.coworld.common.sync.ChunkCatchUp.Boundary;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer.ChunkKey;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer.Decision;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer.Frontier;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer.VerifiedCacheHash;
import java.util.Optional;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ChunkHashComparerTest {
	private static final Identifier OVERWORLD = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final Identifier NETHER = Identifier.fromNamespaceAndPath("minecraft", "the_nether");
	private static final ChunkKey CHUNK = new ChunkKey(OVERWORLD, new ChunkPos(0, -1));
	private static final Boundary BOUNDARY = new Boundary(42, 7);

	@Test
	void equalHashReusesAtTheServerBoundaryAndStillRequiresCatchUp() {
		var frontier = new Frontier(CHUNK, BOUNDARY, hash((byte) 1));
		var cached = new VerifiedCacheHash(CHUNK, hash((byte) 1));

		var result = ChunkHashComparer.compare(frontier, Optional.of(cached));

		assertEquals(Decision.REUSE_WITH_CATCH_UP, result.decision());
		assertSame(frontier, result.frontier());
	}

	@Test
	void differentHashRequiresReplacementAtTheServerBoundary() {
		var frontier = new Frontier(CHUNK, BOUNDARY, hash((byte) 1));
		var cached = new VerifiedCacheHash(CHUNK, hash((byte) 2));

		var result = ChunkHashComparer.compare(frontier, Optional.of(cached));

		assertEquals(Decision.REPLACEMENT, result.decision());
		assertSame(frontier, result.frontier());
	}

	@Test
	void noEligibleCachedHashIsMissing() {
		var frontier = new Frontier(CHUNK, BOUNDARY, hash((byte) 1));

		var result = ChunkHashComparer.compare(frontier, Optional.empty());

		assertEquals(Decision.MISSING, result.decision());
		assertSame(frontier, result.frontier());
	}

	@Test
	void equalHashFromAnotherDimensionIsMissingForThisChunk() {
		var frontier = new Frontier(CHUNK, BOUNDARY, hash((byte) 1));
		var cached = new VerifiedCacheHash(new ChunkKey(NETHER, CHUNK.position()), hash((byte) 1));

		assertEquals(Decision.MISSING, ChunkHashComparer.compare(frontier, Optional.of(cached)).decision());
	}

	@Test
	void equalHashFromAnotherPositionIsMissingForThisChunk() {
		var frontier = new Frontier(CHUNK, BOUNDARY, hash((byte) 1));
		var cached = new VerifiedCacheHash(new ChunkKey(OVERWORLD, new ChunkPos(0, 0)), hash((byte) 1));

		assertEquals(Decision.MISSING, ChunkHashComparer.compare(frontier, Optional.of(cached)).decision());
	}

	@Test
	void frontierAndCachedDigestAreImmuneToArrayMutation() {
		byte[] serverDigest = hash((byte) 1);
		byte[] cacheDigest = hash((byte) 1);
		var frontier = new Frontier(CHUNK, BOUNDARY, serverDigest);
		var cached = new VerifiedCacheHash(CHUNK, cacheDigest);

		serverDigest[0] ^= 1;
		cacheDigest[0] ^= 2;
		frontier.digest()[0] ^= 4;
		cached.digest()[0] ^= 8;

		assertEquals(Decision.REUSE_WITH_CATCH_UP, ChunkHashComparer.compare(frontier, Optional.of(cached)).decision());
	}

	@Test
	void rejectsMalformedFormatOneDigests() {
		assertThrows(IllegalArgumentException.class, () -> new Frontier(CHUNK, BOUNDARY, new byte[31]));
		assertThrows(IllegalArgumentException.class, () -> new VerifiedCacheHash(CHUNK, new byte[33]));
	}

	private static byte[] hash(byte value) {
		return CanonicalChunkHasher.hash(new byte[] {1, value});
	}
}
