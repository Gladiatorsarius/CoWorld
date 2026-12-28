package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Frontier;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.common.hash.ResidentChunkSourceDriver.Baseline;
import gladiatorsarius.coworld.common.hash.ResidentChunkSourceDriver.Changed;
import gladiatorsarius.coworld.common.hash.ResidentChunkSourceDriver.CheckedUnchanged;
import gladiatorsarius.coworld.common.hash.ResidentChunkSourceDriver.Output;
import gladiatorsarius.coworld.common.sync.ChunkCatchUp;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResidentOutputCycleFactsTest {
	private static final Identifier DIMENSION = Identifier.withDefaultNamespace("overworld");
	private static final ChunkCatchUp.Scope SCOPE = scope(1, DIMENSION, new ChunkPos(-2, 3), 9);
	private static final Chunk CHUNK = new Chunk(DIMENSION.toString(), -2, 3);
	private static final Chunk OTHER = new Chunk(DIMENSION.toString(), 2, 3);
	private static final History HISTORY = new History(DIMENSION.toString(), new UUID(0, 11));
	private static final BlockPos SLOT = new BlockPos(-31, 70, 49);
	private static final ChunkCatchUp.Boundary PRIOR = new ChunkCatchUp.Boundary(40, 7);
	private static final Frontier FRONTIER = frontier(9, 40, 7, 4);
	private static final OptionalLong INPUT = OptionalLong.of(6);

	@Test
	void reportsOneUnchangedChunkWithoutAnInventoryEntry() {
		var facts = project(unchanged(SCOPE, 41, 7)).orElseThrow();

		assertEquals(HISTORY, facts.history());
		assertEquals(CHUNK, facts.chunk());
		assertEquals(9, facts.generation());
		assertEquals(41, facts.tick());
		assertEquals(new CompletedCycles.Boundary(7, 6), facts.boundary());
		assertTrue(facts.inventoryEntry().isEmpty());
	}

	@Test
	void reportsOnlyTheChangedChunkAsAnInventoryEntry() {
		var facts = project(changed(SCOPE, 7, 41, 8, SLOT)).orElseThrow();

		assertEquals(new CompletedCycles.Boundary(8, 6), facts.boundary());
		assertEquals(41, facts.tick());
		assertEquals(Optional.of(CHUNK), facts.inventoryEntry());
	}

	@Test
	void refusesBaselineEvenWhenItsBoundaryWouldBeConsecutive() throws ReflectiveOperationException {
		assertTrue(project(baselineAt(new ChunkCatchUp.Boundary(41, 7))).isEmpty());
	}

	@Test
	void refusesAReplacedBaselineId() {
		var replaced = scope(2, DIMENSION, SCOPE.position(), 9);

		assertTrue(project(unchanged(replaced, 41, 7)).isEmpty());
	}

	@Test
	void refusesAChangedOutputFromAnOlderGeneration() {
		var stale = scope(1, DIMENSION, SCOPE.position(), 8);

		assertTrue(project(changed(stale, 7, 41, 8, SLOT)).isEmpty());
	}

	@Test
	void refusesOutputFromTheSameCoordinatesInAnotherDimension() {
		var foreign = scope(1, Identifier.withDefaultNamespace("the_nether"), SCOPE.position(), 9);

		assertTrue(project(unchanged(foreign, 41, 7)).isEmpty());
	}

	@Test
	void refusesForeignOutputCoordinates() {
		var foreign = scope(1, DIMENSION, new ChunkPos(2, 3), 9);

		assertTrue(project(unchanged(foreign, 41, 7)).isEmpty());
	}

	@Test
	void refusesAChangedSlotOutsideItsDeclaredChunk() {
		assertTrue(project(changed(SCOPE, 7, 41, 8, new BlockPos(-33, 70, 49))).isEmpty());
	}

	@Test
	void refusesLabelingTheOutputWithAnotherChunkInTheSameFrontier() {
		assertTrue(ResidentOutputCycleFacts.projectAccepted(unchanged(SCOPE, 41, 7), SCOPE, HISTORY, OTHER,
			Map.of(HISTORY, FRONTIER), INPUT).isEmpty());
	}

	@Test
	void refusesAHistoryWithoutAPriorFrontier() {
		var foreign = new History(DIMENSION.toString(), new UUID(0, 12));

		assertTrue(ResidentOutputCycleFacts.projectAccepted(unchanged(SCOPE, 41, 7), SCOPE, foreign, CHUNK,
			Map.of(HISTORY, FRONTIER), INPUT).isEmpty());
	}

	@Test
	void refusesAHistoryFromTheWrongDimension() {
		var foreign = new History("minecraft:the_nether", HISTORY.id());

		assertTrue(ResidentOutputCycleFacts.projectAccepted(unchanged(SCOPE, 41, 7), SCOPE, foreign, CHUNK,
			Map.of(foreign, FRONTIER), INPUT).isEmpty());
	}

	@Test
	void refusesAChunkMissingFromThePriorFrontier() {
		var prior = new Frontier(9, 40, Map.of(OTHER, new CompletedCycles.Boundary(7, 4)), Set.of());

		assertTrue(project(unchanged(SCOPE, 41, 7), prior, INPUT).isEmpty());
	}

	@Test
	void refusesWhenPriorFrontierBelongsToAnOlderGeneration() {
		assertTrue(project(unchanged(SCOPE, 41, 7), frontier(8, 40, 7, 4), INPUT).isEmpty());
	}

	@Test
	void refusesRepeatedTick() {
		assertTrue(project(unchanged(SCOPE, 40, 7)).isEmpty());
	}

	@Test
	void refusesRegressingTick() {
		assertTrue(project(unchanged(SCOPE, 39, 7)).isEmpty());
	}

	@Test
	void refusesSkippedTickForAChangedOutput() {
		assertTrue(project(changed(SCOPE, 7, 42, 8, SLOT)).isEmpty());
	}

	@Test
	void refusesUnchangedOutputWithADifferentVersion() {
		assertTrue(project(unchanged(SCOPE, 41, 8)).isEmpty());
	}

	@Test
	void refusesChangedOutputWithWrongBaseVersion() {
		assertTrue(project(changed(SCOPE, 6, 41, 7, SLOT)).isEmpty());
	}

	@Test
	void refusesChangedOutputWithNoVersionStep() {
		assertTrue(project(changed(SCOPE, 7, 41, 7, SLOT)).isEmpty());
	}

	@Test
	void refusesChangedOutputWithAVersionGap() {
		assertTrue(project(changed(SCOPE, 7, 41, 9, SLOT)).isEmpty());
	}

	@Test
	void refusesTickWrap() {
		assertTrue(project(unchanged(SCOPE, 0, 7), frontier(9, Long.MAX_VALUE, 7, 4), INPUT).isEmpty());
	}

	@Test
	void refusesVersionWrap() {
		assertTrue(project(changed(SCOPE, Long.MAX_VALUE, 41, 0, SLOT),
			frontier(9, 40, Long.MAX_VALUE, 4), INPUT).isEmpty());
	}

	@Test
	void refusesMissingAppliedInputWatermark() {
		assertTrue(project(unchanged(SCOPE, 41, 7), FRONTIER, OptionalLong.empty()).isEmpty());
	}

	@Test
	void refusesNegativeAppliedInputWatermark() {
		assertTrue(project(unchanged(SCOPE, 41, 7), FRONTIER, OptionalLong.of(-1)).isEmpty());
	}

	@Test
	void refusesRegressingAppliedInputWatermark() {
		assertTrue(project(unchanged(SCOPE, 41, 7), FRONTIER, OptionalLong.of(3)).isEmpty());
	}

	@Test
	void allowsExplicitZeroAppliedInputWatermark() {
		var facts = project(unchanged(SCOPE, 41, 7), frontier(9, 40, 7, 0), OptionalLong.of(0)).orElseThrow();

		assertEquals(0, facts.boundary().lastAppliedInput());
	}

	@Test
	void refusesAnAbsentChangedPayload() {
		assertTrue(project(new Changed(null)).isEmpty());
	}

	@Test
	void refusesAnAbsentUnchangedBoundary() {
		assertTrue(project(new CheckedUnchanged(SCOPE, null)).isEmpty());
	}

	private static Optional<ResidentOutputCycleFacts.Facts> project(Output output) {
		return project(output, FRONTIER, INPUT);
	}

	private static Optional<ResidentOutputCycleFacts.Facts> project(Output output, Frontier prior, OptionalLong input) {
		return ResidentOutputCycleFacts.projectAccepted(output, SCOPE, HISTORY, CHUNK, Map.of(HISTORY, prior), input);
	}

	private static Frontier frontier(long generation, long tick, long version, long input) {
		return new Frontier(generation, tick, Map.of(CHUNK, new CompletedCycles.Boundary(version, input),
			OTHER, new CompletedCycles.Boundary(1, 0)), Set.of(new UUID(0, 42)));
	}

	private static ChunkCatchUp.Scope scope(long id, Identifier dimension, ChunkPos pos, long generation) {
		return new ChunkCatchUp.Scope(new UUID(0, id), dimension, pos, generation);
	}

	private static Output unchanged(ChunkCatchUp.Scope scope, long tick, long version) {
		return new CheckedUnchanged(scope, new ChunkCatchUp.Boundary(tick, version));
	}

	private static Output changed(ChunkCatchUp.Scope scope, long base, long tick, long version, BlockPos slot) {
		return new Changed(new ResidentChunkDeltaInstall.Change(
			new ChunkCatchUp.Delta(scope, base, new ChunkCatchUp.Boundary(tick, version)), slot,
			ResidentChunkDeltaInstall.SlotState.STONE, ResidentChunkDeltaInstall.SlotState.ANDESITE, "0".repeat(64)));
	}

	// Construct only the opaque Baseline value, never a native tail or an accepted-attempt claim.
	private static Baseline baselineAt(ChunkCatchUp.Boundary boundary) throws ReflectiveOperationException {
		var constructor = Baseline.class.getDeclaredConstructor(ChunkCatchUp.Scope.class, ResidentChunkSourceTrack.Started.class);
		constructor.setAccessible(true);
		var trackConstructor = ResidentChunkSourceTrack.class.getDeclaredConstructors()[0];
		trackConstructor.setAccessible(true);
		var track = (ResidentChunkSourceTrack) trackConstructor.newInstance(null, null, SCOPE, null, null, null, null,
			new byte[] {1}, PRIOR, PRIOR.completedTick(), 0L);
		return constructor.newInstance(SCOPE, new ResidentChunkSourceTrack.Started(track, boundary, new byte[] {1}));
	}
}
