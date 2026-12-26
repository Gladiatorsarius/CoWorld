package gladiatorsarius.coworld.common.sync;

import java.util.UUID;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import static gladiatorsarius.coworld.common.sync.ChunkCatchUp.Decision.ALREADY_REPRESENTED;
import static gladiatorsarius.coworld.common.sync.ChunkCatchUp.Decision.GAP;
import static gladiatorsarius.coworld.common.sync.ChunkCatchUp.Decision.INVALID_BOUNDARY;
import static gladiatorsarius.coworld.common.sync.ChunkCatchUp.Decision.NEXT;
import static gladiatorsarius.coworld.common.sync.ChunkCatchUp.Decision.WRONG_SCOPE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChunkCatchUpTest {
	private static final UUID BASELINE = new UUID(0, 1);
	private static final Identifier WORLD = Identifier.withDefaultNamespace("overworld");
	private static final ChunkPos CHUNK = new ChunkPos(-1, 2);
	private static final ChunkCatchUp.Scope SCOPE = new ChunkCatchUp.Scope(BASELINE, WORLD, CHUNK, 3);
	private static final ChunkCatchUp.Boundary SNAPSHOT = new ChunkCatchUp.Boundary(20, 4);

	@Test
	void receivingNextDoesNotAdvanceUntilItIsInstalled() {
		var cursor = new ChunkCatchUp(SCOPE, SNAPSHOT);
		var delta = delta(26, 4, 5);

		assertEquals(NEXT, cursor.classify(delta));
		assertEquals(SNAPSHOT, cursor.installed());
		assertTrue(cursor.noteInstalled(delta));
		assertEquals(new ChunkCatchUp.Boundary(26, 5), cursor.installed());
	}

	@Test
	void laterVersionWaitsForItsPredecessors() {
		var cursor = new ChunkCatchUp(SCOPE, SNAPSHOT);
		var later = delta(28, 6, 7);

		assertEquals(GAP, cursor.classify(later));
		assertFalse(cursor.noteInstalled(later));
		assertEquals(SNAPSHOT, cursor.installed());
		assertTrue(cursor.noteInstalled(delta(22, 4, 5)));
		assertTrue(cursor.noteInstalled(delta(24, 5, 6)));
		assertEquals(NEXT, cursor.classify(later));
	}

	@Test
	void ignoresVersionsAlreadyRepresentedByTheSnapshotOrLaterInstall() {
		var cursor = new ChunkCatchUp(SCOPE, SNAPSHOT);
		var old = delta(19, 3, 4);
		var current = delta(23, 4, 5);

		assertEquals(ALREADY_REPRESENTED, cursor.classify(old));
		assertTrue(cursor.noteInstalled(current));
		assertEquals(ALREADY_REPRESENTED, cursor.classify(current));
		assertFalse(cursor.noteInstalled(current));
		assertEquals(new ChunkCatchUp.Boundary(23, 5), cursor.installed());
	}

	@Test
	void equalVersionsFromAnotherBaselineDimensionChunkOrGenerationDoNotMatch() {
		var cursor = new ChunkCatchUp(SCOPE, SNAPSHOT);
		var differentBaseline = new ChunkCatchUp.Scope(new UUID(0, 2), WORLD, CHUNK, 3);
		var differentDimension = new ChunkCatchUp.Scope(BASELINE, Identifier.withDefaultNamespace("the_nether"), CHUNK, 3);
		var differentChunk = new ChunkCatchUp.Scope(BASELINE, WORLD, new ChunkPos(0, 2), 3);
		var oldGeneration = new ChunkCatchUp.Scope(BASELINE, WORLD, CHUNK, 2);
		var futureGeneration = new ChunkCatchUp.Scope(BASELINE, WORLD, CHUNK, 4);

		assertEquals(WRONG_SCOPE, cursor.classify(nextIn(differentBaseline)));
		assertEquals(WRONG_SCOPE, cursor.classify(nextIn(differentDimension)));
		assertEquals(WRONG_SCOPE, cursor.classify(nextIn(differentChunk)));
		assertEquals(WRONG_SCOPE, cursor.classify(nextIn(oldGeneration)));
		assertEquals(WRONG_SCOPE, cursor.classify(nextIn(futureGeneration)));
		assertEquals(SNAPSHOT, cursor.installed());
	}

	@Test
	void rejectsChangedDeltasThatSkipVersionsOrDoNotAdvanceTheTick() {
		var cursor = new ChunkCatchUp(SCOPE, SNAPSHOT);

		assertEquals(INVALID_BOUNDARY, cursor.classify(delta(25, 4, 6)));
		assertEquals(INVALID_BOUNDARY, cursor.classify(delta(25, 4, 4)));
		assertEquals(INVALID_BOUNDARY, cursor.classify(delta(20, 4, 5)));
		assertEquals(INVALID_BOUNDARY, cursor.classify(delta(19, 5, 6)));
		assertEquals(INVALID_BOUNDARY, cursor.classify(delta(21, 3, 4)));
		assertEquals(SNAPSHOT, cursor.installed());
	}

	@Test
	void constructorRejectsMissingIdentityAndNegativeCounters() {
		assertThrows(NullPointerException.class, () -> new ChunkCatchUp.Scope(null, WORLD, CHUNK, 3));
		assertThrows(NullPointerException.class, () -> new ChunkCatchUp.Scope(BASELINE, null, CHUNK, 3));
		assertThrows(NullPointerException.class, () -> new ChunkCatchUp.Scope(BASELINE, WORLD, null, 3));
		assertThrows(IllegalArgumentException.class, () -> new ChunkCatchUp.Scope(BASELINE, WORLD, CHUNK, -1));
		assertThrows(IllegalArgumentException.class, () -> new ChunkCatchUp.Boundary(-1, 0));
		assertThrows(IllegalArgumentException.class, () -> new ChunkCatchUp.Boundary(0, -1));
		assertThrows(NullPointerException.class, () -> new ChunkCatchUp.Delta(null, 0, SNAPSHOT));
		assertThrows(NullPointerException.class, () -> new ChunkCatchUp.Delta(SCOPE, 0, null));
		assertThrows(IllegalArgumentException.class, () -> new ChunkCatchUp.Delta(SCOPE, -1, SNAPSHOT));
		assertThrows(NullPointerException.class, () -> new ChunkCatchUp(null, SNAPSHOT));
		assertThrows(NullPointerException.class, () -> new ChunkCatchUp(SCOPE, null));
	}

	@Test
	void firstChangedTickCanFollowAnInstalledZeroTickAndVersion() {
		var initialScope = new ChunkCatchUp.Scope(BASELINE, WORLD, CHUNK, 0);
		var origin = new ChunkCatchUp.Boundary(0, 0);
		var first = new ChunkCatchUp.Boundary(1, 1);
		var cursor = new ChunkCatchUp(initialScope, origin);

		assertTrue(cursor.noteInstalled(new ChunkCatchUp.Delta(initialScope, 0, first)));
		assertEquals(first, cursor.installed());
	}

	@Test
	void anOlderVersionAtTheInstalledTickDoesNotReplaceTheBaseline() {
		var cursor = new ChunkCatchUp(SCOPE, SNAPSHOT);
		var older = delta(20, 2, 3);

		assertEquals(ALREADY_REPRESENTED, cursor.classify(older));
		assertFalse(cursor.noteInstalled(older));
		assertEquals(SNAPSHOT, cursor.installed());
	}

	@Test
	void finalRepresentableVersionCanInstallButCannotWrap() {
		var cursor = new ChunkCatchUp(SCOPE, new ChunkCatchUp.Boundary(20, Long.MAX_VALUE - 1));

		assertTrue(cursor.noteInstalled(delta(21, Long.MAX_VALUE - 1, Long.MAX_VALUE)));
		assertEquals(INVALID_BOUNDARY, cursor.classify(delta(22, Long.MAX_VALUE, 0)));
		assertEquals(new ChunkCatchUp.Boundary(21, Long.MAX_VALUE), cursor.installed());
	}

	private static ChunkCatchUp.Delta nextIn(ChunkCatchUp.Scope scope) {
		return new ChunkCatchUp.Delta(scope, 4, new ChunkCatchUp.Boundary(26, 5));
	}

	private static ChunkCatchUp.Delta delta(long completedTick, long baseVersion, long version) {
		return new ChunkCatchUp.Delta(SCOPE, baseVersion, new ChunkCatchUp.Boundary(completedTick, version));
	}
}
