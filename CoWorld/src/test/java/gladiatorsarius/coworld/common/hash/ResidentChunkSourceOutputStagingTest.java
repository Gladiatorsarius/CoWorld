package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.hash.ResidentChunkSourceDriver.Attempt;
import gladiatorsarius.coworld.common.hash.ResidentChunkSourceDriver.Baseline;
import gladiatorsarius.coworld.common.hash.ResidentChunkSourceDriver.Changed;
import gladiatorsarius.coworld.common.hash.ResidentChunkSourceDriver.CheckedUnchanged;
import gladiatorsarius.coworld.common.hash.ResidentChunkSourceDriver.Sink;
import gladiatorsarius.coworld.common.hash.ResidentChunkSourceOutputStaging.Stage;
import gladiatorsarius.coworld.common.sync.ChunkCatchUp;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResidentChunkSourceOutputStagingTest {
	private static final ChunkCatchUp.Scope SCOPE = scope(1);
	private static final ChunkCatchUp.Boundary FIRST = new ChunkCatchUp.Boundary(10, 3);
	private static final ChunkCatchUp.Boundary NEXT = new ChunkCatchUp.Boundary(11, 3);

	@Test
	void returnsOneBaselineThenConsecutiveUnchangedAndChanged() throws ReflectiveOperationException {
		Attempt attempt = token();
		Stage stage = stage(attempt, SCOPE);
		Sink sink = stage;
		Baseline baseline = baseline(SCOPE);
		var unchanged = new CheckedUnchanged(SCOPE, NEXT);
		var changed = new Changed(new ResidentChunkDeltaInstall.Change(
			new ChunkCatchUp.Delta(SCOPE, 3, new ChunkCatchUp.Boundary(12, 4)), new BlockPos(1, 1, 1),
			ResidentChunkDeltaInstall.SlotState.STONE, ResidentChunkDeltaInstall.SlotState.ANDESITE, "0".repeat(64)));

		assertSame(baseline, stage.run(() -> sink.accept(attempt, baseline)).orElseThrow());
		assertSame(unchanged, stage.run(() -> sink.accept(attempt, unchanged)).orElseThrow());
		assertSame(changed, stage.run(() -> sink.accept(attempt, changed)).orElseThrow());
	}

	@Test
	void discardsStagedOutputWhenDriverRejectsAfterSinkAcceptance() throws ReflectiveOperationException {
		Attempt attempt = token();
		Stage stage = stage(attempt, SCOPE);
		Baseline baseline = baseline(SCOPE);

		assertTrue(stage.run(() -> {
			assertTrue(stage.accept(attempt, baseline));
			return false;
		}).isEmpty());
		assertTrue(stage.run(() -> true).isEmpty());
	}

	@Test
	void aPublicationInProgressKeepsTheAttemptForTheNextTail() throws ReflectiveOperationException {
		Attempt attempt = token();
		Stage stage = stage(attempt, SCOPE);
		Baseline baseline = baseline(SCOPE);
		var busy = new PublishedLightGate.Busy();

		assertSame(busy, assertThrows(PublishedLightGate.Busy.class, () -> stage.run(() -> {
			throw busy;
		})));

		// The tail could not be read because the engine is publishing, not because the attempt failed: the attempt is
		// still this stage's, and the next tail's output is the one it accepts.
		assertSame(baseline, stage.run(() -> stage.accept(attempt, baseline)).orElseThrow());
	}

	@Test
	void discardsStagedOutputWhenDriverThrowsAndAllowsCleanRestart() throws ReflectiveOperationException {
		Attempt attempt = token();
		Stage stage = stage(attempt, SCOPE);
		Baseline baseline = baseline(SCOPE);
		var failure = new IllegalStateException("after staging");

		assertSame(failure, assertThrows(IllegalStateException.class, () -> stage.run(() -> {
			assertTrue(stage.accept(attempt, baseline));
			throw failure;
		})));
		assertTrue(stage.run(() -> true).isEmpty());

		Attempt replacement = token();
		var freshScope = scope(2);
		Stage fresh = stage(replacement, freshScope);
		Baseline freshBaseline = baseline(freshScope);
		assertSame(freshBaseline, fresh.run(() -> fresh.accept(replacement, freshBaseline)).orElseThrow());
	}

	@Test
	void replacementDeclinesStaleHandleWithoutConsumingItsSlot() throws ReflectiveOperationException {
		Attempt stale = token();
		Attempt current = token();
		Stage fresh = stage(current, SCOPE);
		Baseline baseline = baseline(SCOPE);

		assertFalse(fresh.accept(current, baseline));
		assertSame(baseline, fresh.run(() -> {
			assertFalse(fresh.accept(stale, baseline));
			return fresh.accept(current, baseline);
		}).orElseThrow());
	}

	@Test
	void secondOfferClearsFirstEvenIfDriverReportsSuccess() throws ReflectiveOperationException {
		Attempt attempt = token();
		Stage stage = stage(attempt, SCOPE);
		Baseline baseline = baseline(SCOPE);

		assertTrue(stage.run(() -> {
			assertTrue(stage.accept(attempt, baseline));
			assertFalse(stage.accept(attempt, baseline));
			return true;
		}).isEmpty());
	}

	@Test
	void retirementDuringCallbackClearsTheStagedResult() throws ReflectiveOperationException {
		Attempt attempt = token();
		Stage stage = stage(attempt, SCOPE);
		Baseline baseline = baseline(SCOPE);

		assertTrue(stage.run(() -> {
			assertTrue(stage.accept(attempt, baseline));
			stage.retire();
			return true;
		}).isEmpty());
	}

	@Test
	void refusesCheckedOutputBeforeBaseline() throws ReflectiveOperationException {
		Attempt attempt = token();
		Stage stage = stage(attempt, SCOPE);

		assertTrue(stage.run(() -> stage.accept(attempt, new CheckedUnchanged(SCOPE, FIRST))).isEmpty());
	}

	@Test
	void refusesBaselineForDifferentScope() throws ReflectiveOperationException {
		Attempt attempt = token();
		Stage stage = stage(attempt, SCOPE);
		Baseline foreign = baseline(scope(2));

		assertTrue(stage.run(() -> stage.accept(attempt, foreign)).isEmpty());
	}

	@Test
	void refusesSkippedTickAfterBaseline() throws ReflectiveOperationException {
		Attempt attempt = token();
		Stage stage = stage(attempt, SCOPE);
		Baseline baseline = baseline(SCOPE);
		var skipped = new CheckedUnchanged(SCOPE, new ChunkCatchUp.Boundary(12, 3));
		stage.run(() -> stage.accept(attempt, baseline)).orElseThrow();

		assertTrue(stage.run(() -> stage.accept(attempt, skipped)).isEmpty());
	}

	@Test
	void refusesChangedOutputWithWrongBaseVersion() throws ReflectiveOperationException {
		Attempt attempt = token();
		Stage stage = stage(attempt, SCOPE);
		Baseline baseline = baseline(SCOPE);
		var changed = new Changed(new ResidentChunkDeltaInstall.Change(
			new ChunkCatchUp.Delta(SCOPE, 2, new ChunkCatchUp.Boundary(11, 4)), new BlockPos(1, 1, 1),
			ResidentChunkDeltaInstall.SlotState.STONE, ResidentChunkDeltaInstall.SlotState.ANDESITE, "0".repeat(64)));
		stage.run(() -> stage.accept(attempt, baseline)).orElseThrow();

		assertTrue(stage.run(() -> stage.accept(attempt, changed)).isEmpty());
	}

	@Test
	void refusesReentrantTailEvenIfTheOuterCallbackCatchesTheError() throws ReflectiveOperationException {
		Attempt attempt = token();
		Stage stage = stage(attempt, SCOPE);
		Baseline baseline = baseline(SCOPE);

		assertTrue(stage.run(() -> {
			assertTrue(stage.accept(attempt, baseline));
			assertThrows(IllegalStateException.class, () -> stage.run(() -> true));
			return true;
		}).isEmpty());
	}

	private static Stage stage(Attempt attempt, ChunkCatchUp.Scope scope) {
		Stage stage = new Stage(scope, FIRST);
		stage.bind(attempt);
		return stage;
	}

	private static ChunkCatchUp.Scope scope(long baselineId) {
		return new ChunkCatchUp.Scope(new UUID(0, baselineId), Identifier.withDefaultNamespace("overworld"),
			new ChunkPos(0, 0), 1);
	}

	// Construct only the driver's opaque callback values. A native tail itself requires a running server.
	private static Attempt token() throws ReflectiveOperationException {
		var constructor = Attempt.class.getDeclaredConstructor();
		constructor.setAccessible(true);
		return constructor.newInstance();
	}

	private static Baseline baseline(ChunkCatchUp.Scope scope) throws ReflectiveOperationException {
		var constructor = Baseline.class.getDeclaredConstructor(ChunkCatchUp.Scope.class,
			ResidentChunkSourceTrack.Started.class);
		constructor.setAccessible(true);
		// The Started value requires a track, so instantiate a detached fixture using the test seam below.
		return constructor.newInstance(scope, capturedFixture());
	}

	private static ResidentChunkSourceTrack.Started capturedFixture() throws ReflectiveOperationException {
		var constructor = ResidentChunkSourceTrack.class.getDeclaredConstructors()[0];
		constructor.setAccessible(true);
		var track = (ResidentChunkSourceTrack) constructor.newInstance(null, null, SCOPE, null, null, null, null,
			new byte[] {1}, FIRST, FIRST.completedTick(), 0L);
		return new ResidentChunkSourceTrack.Started(track, FIRST, new byte[] {1});
	}
}
