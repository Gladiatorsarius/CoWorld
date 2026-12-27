package gladiatorsarius.coworld.client.deltasync;

import gladiatorsarius.coworld.common.sync.ChunkCatchUp;
import gladiatorsarius.coworld.common.sync.ChunkDeltaReceiver;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RemoteChunkApplierTest {
	private static final UUID BASELINE = new UUID(0, 1);
	private static final Identifier WORLD = Identifier.withDefaultNamespace("overworld");
	private static final ChunkPos CHUNK = new ChunkPos(-1, 2);
	private static final ChunkCatchUp.Scope SCOPE = new ChunkCatchUp.Scope(BASELINE, WORLD, CHUNK, 3);
	private static final ChunkCatchUp.Boundary SNAPSHOT = new ChunkCatchUp.Boundary(20, 4);

	private static ChunkCatchUp.Delta delta(long completedTick, long baseVersion, long version) {
		return new ChunkCatchUp.Delta(SCOPE, baseVersion, new ChunkCatchUp.Boundary(completedTick, version));
	}

	private static RemoteChunkApplier applier() {
		return new RemoteChunkApplier(new ChunkDeltaReceiver(SCOPE, SNAPSHOT));
	}

	@Test
	void appliesTheNextRecordAndAcknowledgesIt() {
		var applier = applier();
		assertEquals(ChunkDeltaReceiver.Kind.READY, applier.offer(delta(21, 4, 5), 16).kind());
		assertEquals(RemoteChunkApplier.Outcome.APPLIED, applier.applyNext(() -> { }));
		assertEquals(5, applier.applied().version());
	}

	@Test
	void appliesNothingWhileThePredecessorIsMissing() {
		var applier = applier();
		assertEquals(ChunkDeltaReceiver.Kind.BUFFERED, applier.offer(delta(23, 6, 7), 16).kind());
		assertEquals(RemoteChunkApplier.Outcome.NOTHING_PENDING, applier.applyNext(() -> { }));
		assertEquals(4, applier.applied().version());
	}

	@Test
	void reportsNothingPendingForAFreshBaseline() {
		assertEquals(RemoteChunkApplier.Outcome.NOTHING_PENDING, applier().applyNext(() -> { }));
	}

	@Test
	void refusesEveryRecordOnceRetired() {
		var applier = applier();
		applier.retire();
		assertEquals(ChunkDeltaReceiver.Kind.BLOCKED, applier.offer(delta(21, 4, 5), 16).kind());
		assertEquals(RemoteChunkApplier.Outcome.RETIRED, applier.applyNext(() -> { }));
	}

	@Test
	void turnsTerminalWhenTheChangeThrows() {
		var applier = applier();
		applier.offer(delta(21, 4, 5), 16);
		assertThrows(IllegalStateException.class, () -> applier.applyNext(() -> {
			throw new IllegalStateException("cache write failed");
		}));
		assertEquals(RemoteChunkApplier.Outcome.FAILED, applier.applyNext(() -> { }));
	}

	@Test
	void doesNotApplyTheSameRecordTwice() {
		var applier = applier();
		applier.offer(delta(21, 4, 5), 16);
		applier.applyNext(() -> { });
		assertEquals(RemoteChunkApplier.Outcome.NOTHING_PENDING, applier.applyNext(() -> { }));
	}
}
