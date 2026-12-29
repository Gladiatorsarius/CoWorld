package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.client.deltasync.DeltaProducer;
import gladiatorsarius.coworld.client.deltasync.HeartbeatEmitter;
import gladiatorsarius.coworld.client.deltasync.ResendHistory;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.common.cyclesync.CycleEnvelopeCodec;
import gladiatorsarius.coworld.common.hash.PublishedLightGate;
import gladiatorsarius.coworld.common.hash.ResidentChangeRecord;
import gladiatorsarius.coworld.common.hash.ResidentChunkDeltaInstall;
import gladiatorsarius.coworld.common.hash.ResidentChunkSourceDriver;
import gladiatorsarius.coworld.common.hash.ResidentChunkSourceTrack;
import gladiatorsarius.coworld.common.sync.ChunkCatchUp;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SubServerCycleDriverTest {
	private static final Identifier DIMENSION = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final ChunkPos CHUNK = new ChunkPos(4, 5);
	private static final ChunkPos OTHER_CHUNK = new ChunkPos(6, 5);
	private static final UUID ATTEMPT = new UUID(0L, 0xCC);
	private static final UUID HISTORY_ID = new UUID(0L, 0xDD);
	private static final long GENERATION = 3L;
	private static final long TICK = 100L;
	private static final long VERSION = 2L;
	private static final long WATERMARK = 3L;
	private static final BlockPos SELECTED = new BlockPos(CHUNK.getMinBlockX() + 8, 0, CHUNK.getMinBlockZ() + 8);
	private static final History HISTORY = new History(DIMENSION.toString(), HISTORY_ID);

	private final FakeSource source = new FakeSource();
	private final SubServerCycleDriver driver = new SubServerCycleDriver(source,
		new HeartbeatEmitter(new DeltaProducer(new CycleEnvelopeCodec(), new ResendHistory(600, 1_000_000))),
		chunk -> OptionalLong.of(WATERMARK));

	private static ChunkCatchUp.Scope scope(ChunkPos chunk) {
		return new ChunkCatchUp.Scope(ATTEMPT, DIMENSION, chunk, GENERATION);
	}

	private static ChunkCatchUp.Boundary boundary(long tick, long version) {
		return new ChunkCatchUp.Boundary(tick, version);
	}

	/**
	 * The refusal the capture path throws when the engine's worker holds the publication gate. The gate refuses a read
	 * from a thread that already holds it, which is how a caller outside the gate's package gets the refusal itself.
	 */
	private static PublishedLightGate.Busy busy() {
		var gate = new PublishedLightGate();
		return assertThrows(PublishedLightGate.Busy.class, () -> gate.read(() -> gate.read(() -> null)));
	}

	private static ResidentChunkSourceDriver.Output unchanged(ChunkPos chunk, long tick, long version) {
		return new ResidentChunkSourceDriver.CheckedUnchanged(scope(chunk), boundary(tick, version));
	}

	private static ResidentChunkSourceDriver.Output changed(ChunkPos chunk, long tick, long baseVersion,
			BlockPos selected) {
		var metadata = new ChunkCatchUp.Delta(scope(chunk), baseVersion, boundary(tick, baseVersion + 1));
		var change = new ResidentChunkDeltaInstall.Change(metadata, selected,
			ResidentChunkDeltaInstall.SlotState.STONE, ResidentChunkDeltaInstall.SlotState.ANDESITE,
			"0".repeat(64));
		return new ResidentChunkSourceDriver.Changed(change);
	}

	private void track(ChunkPos chunk) {
		assertTrue(driver.track(null, scope(chunk), SELECTED, boundary(TICK, VERSION), HISTORY, List.of()),
			"the baseline is accepted");
	}

	private static java.util.function.Function<ChunkPos, List<? extends Entity>> noEntities() {
		return chunk -> List.of();
	}

	@Test
	void aTrackedChunkEmitsOneCyclePerCompletedTick() {
		source.answer(CHUNK, new ResidentChunkSourceDriver.Baseline(scope(CHUNK), boundary(TICK, VERSION),
			new byte[] {1}));
		track(CHUNK);
		source.answer(CHUNK, unchanged(CHUNK, TICK + 1, VERSION));

		var first = driver.tail(noEntities(), TICK + 1).orElseThrow();

		assertEquals(1, first.sequence());
		assertEquals(TICK + 1, first.frontiers().get(HISTORY).tick());
		assertEquals(VERSION, first.frontiers().get(HISTORY).chunks().get(new Chunk(DIMENSION.toString(), 4, 5))
			.version());
		assertTrue(first.records().isEmpty(), "an unchanged tick carries the heartbeat alone");
	}

	@Test
	void aChangedTickCarriesItsRecordAndAdvancesTheVersion() {
		source.answer(CHUNK, new ResidentChunkSourceDriver.Baseline(scope(CHUNK), boundary(TICK, VERSION),
			new byte[] {1}));
		track(CHUNK);
		source.answer(CHUNK, changed(CHUNK, TICK + 1, VERSION, SELECTED));

		var produced = driver.tail(noEntities(), TICK + 1).orElseThrow();

		var target = new Chunk(DIMENSION.toString(), 4, 5);
		assertEquals(1, produced.records().size());
		var record = produced.records().get(target);
		assertEquals(GENERATION, record.generation());
		assertEquals(TICK + 1, record.tick());
		assertEquals(VERSION, record.baseVersion().orElseThrow());
		assertEquals(VERSION + 1, produced.frontiers().get(HISTORY).chunks().get(target).version());
		assertTrue(ResidentChangeRecord.decode(record.encoded()).isPresent(), "the record carries a payload");
	}

	@Test
	void theSequenceIncreasesOncePerEmittedCycle() {
		source.answer(CHUNK, new ResidentChunkSourceDriver.Baseline(scope(CHUNK), boundary(TICK, VERSION),
			new byte[] {1}));
		track(CHUNK);
		source.answer(CHUNK, unchanged(CHUNK, TICK + 1, VERSION));
		source.answer(CHUNK, unchanged(CHUNK, TICK + 2, VERSION));

		assertEquals(1, driver.tail(noEntities(), TICK + 1).orElseThrow().sequence());
		assertEquals(2, driver.tail(noEntities(), TICK + 2).orElseThrow().sequence());
		assertEquals(List.of(TICK, TICK + 1, TICK + 2), source.asked,
			"the baseline is read at its own boundary and each tail asks for the next logical tick");
	}

	@Test
	void aChunkTheChildNeverInstalledIsNeverReported() {
		// A chunk is tracked only from the anchor an install gave it, so the driver's universe is the tracked set. A
		// chunk this child generated for itself - a neighbour, the spawn area - has no anchor and cannot ride along.
		source.answer(CHUNK, new ResidentChunkSourceDriver.Baseline(scope(CHUNK), boundary(TICK, VERSION),
			new byte[] {1}));
		track(CHUNK);
		source.answer(CHUNK, unchanged(CHUNK, TICK + 1, VERSION));

		// No baseline is answered for the other chunk, which is what an unverified install leaves behind.
		assertFalse(driver.track(null, scope(OTHER_CHUNK), SELECTED, boundary(TICK, VERSION), HISTORY, List.of()),
			"a chunk whose baseline was never verified is not tracked");

		var produced = driver.tail(noEntities(), TICK + 1).orElseThrow();

		assertEquals(java.util.Set.of(new Chunk(DIMENSION.toString(), CHUNK.x(), CHUNK.z())),
			produced.frontiers().get(HISTORY).chunks().keySet(),
			"a cycle names only the chunks an install anchored, so nothing the child generated can be published");
		assertTrue(produced.records().isEmpty());
	}

	@Test
	void aChunkThatCannotProduceItsRowStopsTheDriverFromEmitting() {
		source.answer(CHUNK, new ResidentChunkSourceDriver.Baseline(scope(CHUNK), boundary(TICK, VERSION),
			new byte[] {1}));
		track(CHUNK);

		assertTrue(driver.tail(noEntities(), TICK + 1).isEmpty(), "no row means no heartbeat");
		assertEquals(0, driver.trackedCount());
		assertTrue(source.calls.contains("retire"), "the track that could not produce is retired");
		assertTrue(driver.tail(noEntities(), TICK + 2).isEmpty());
	}

	@Test
	void aPublicationInProgressSkipsTheTickWithoutLosingTheChunk() {
		source.answer(CHUNK, new ResidentChunkSourceDriver.Baseline(scope(CHUNK), boundary(TICK, VERSION),
			new byte[] {1}));
		track(CHUNK);
		source.answer(CHUNK, unchanged(CHUNK, TICK + 1, VERSION));
		source.publishInProgress(CHUNK);

		assertTrue(driver.tail(noEntities(), TICK + 1).isEmpty(),
			"a tail whose capture could not be read emits nothing rather than a frontier that skips the chunk");
		assertEquals(1, driver.trackedCount(), "the chunk is still producing");
		assertFalse(source.calls.contains("retire"), "nothing was captured or written, so the track stands");

		var produced = driver.tail(noEntities(), TICK + 1).orElseThrow();

		assertEquals(TICK + 1, produced.frontiers().get(HISTORY).tick(), "the skipped tick is the one produced next");
		assertEquals(List.of(TICK, TICK + 1, TICK + 1), source.asked,
			"the skipped tail asks for the same logical tick again instead of skipping it");
	}

	@Test
	void aBaselineThatCannotReadItsCaptureIsNotTracked() {
		source.publishInProgress(CHUNK);

		assertThrows(PublishedLightGate.Busy.class, () -> driver.track(null, scope(CHUNK), SELECTED,
			boundary(TICK, VERSION), HISTORY, List.of()));

		assertEquals(0, driver.trackedCount());
		assertTrue(source.calls.contains("retire"), "the attempt is retired so the retry starts a fresh one");
	}

	@Test
	void aTrackedChunkIsNotTrackedWhenItsBaselineIsRefused() {
		source.answer(CHUNK, unchanged(CHUNK, TICK, VERSION));

		assertFalse(driver.track(null, scope(CHUNK), SELECTED, boundary(TICK, VERSION), HISTORY, List.of()));
		assertEquals(0, driver.trackedCount());
		assertEquals(List.of("begin", "tail", "retire"), source.calls);
	}

	@Test
	void theBaselineIsConsumedAtTheInstallAndNotOnTheFirstTick() {
		source.answer(CHUNK, new ResidentChunkSourceDriver.Baseline(scope(CHUNK), boundary(TICK, VERSION),
			new byte[] {1}));

		track(CHUNK);

		assertEquals(List.of("begin", "tail"), source.calls);
		assertEquals(TICK, source.asked.getFirst(), "the baseline is verified at the boundary it states");
	}

	@Test
	void trackingTheSameChunkAgainReplacesItsBaseline() {
		source.answer(CHUNK, new ResidentChunkSourceDriver.Baseline(scope(CHUNK), boundary(TICK, VERSION),
			new byte[] {1}));
		source.answer(CHUNK, new ResidentChunkSourceDriver.Baseline(scope(CHUNK), boundary(TICK + 5, VERSION + 4),
			new byte[] {1}));

		track(CHUNK);
		assertTrue(driver.track(null, scope(CHUNK), SELECTED, boundary(TICK + 5, VERSION + 4), HISTORY, List.of()));

		assertEquals(1, driver.trackedCount());
		assertEquals(List.of("begin", "tail", "retire", "begin", "tail"), source.calls,
			"the replaced track is retired before its replacement starts");
		assertEquals(TICK + 5, driver.frontiers().get(HISTORY).tick());
	}

	@Test
	void retiringAChunkDropsItAndItsHistory() {
		source.answer(CHUNK, new ResidentChunkSourceDriver.Baseline(scope(CHUNK), boundary(TICK, VERSION),
			new byte[] {1}));
		track(CHUNK);

		driver.retire(CHUNK);

		assertEquals(0, driver.trackedCount());
		assertTrue(source.calls.contains("retire"), "the source track is retired with the chunk");
		assertTrue(driver.frontiers().isEmpty());
		assertTrue(driver.tail(noEntities(), TICK + 1).isEmpty());
	}

	@Test
	void retiringAChunkItDoesNotTrackChangesNothing() {
		driver.retire(CHUNK);

		assertEquals(0, driver.trackedCount());
		assertTrue(source.calls.isEmpty());
	}

	@Test
	void eachTrackedChunkIsAskedForItsOwnEntities() {
		source.answer(CHUNK, new ResidentChunkSourceDriver.Baseline(scope(CHUNK), boundary(TICK, VERSION),
			new byte[] {1}));
		source.answer(OTHER_CHUNK, new ResidentChunkSourceDriver.Baseline(scope(OTHER_CHUNK),
			boundary(TICK, VERSION), new byte[] {1}));
		track(CHUNK);
		driver.track(null, scope(OTHER_CHUNK), SELECTED, boundary(TICK, VERSION),
			new History(DIMENSION.toString(), new UUID(0L, 0xEE)), List.of());
		source.answer(CHUNK, unchanged(CHUNK, TICK + 1, VERSION));
		source.answer(OTHER_CHUNK, unchanged(OTHER_CHUNK, TICK + 1, VERSION));
		var asked = new ArrayList<ChunkPos>();

		driver.tail(chunk -> {
			asked.add(chunk);
			return List.of();
		}, TICK + 1);

		assertEquals(List.of(CHUNK, OTHER_CHUNK), asked);
	}

	@Test
	void theFrontiersAreReadOnly() {
		assertThrows(UnsupportedOperationException.class, () -> driver.frontiers().put(null, null));
	}

	@Test
	void refusesToWorkWithoutItsInputs() {
		assertThrows(NullPointerException.class, () -> new SubServerCycleDriver(null, null, null));
		assertThrows(NullPointerException.class, () -> driver.tail(null, TICK));
		assertThrows(NullPointerException.class, () -> driver.retire(null));
		assertThrows(NullPointerException.class,
			() -> driver.track(null, scope(CHUNK), SELECTED, boundary(TICK, VERSION), HISTORY, null));
		assertThrows(NullPointerException.class,
			() -> SubServerCycleDriver.forLevel(null, null, null, null, chunk -> OptionalLong.empty()));
		assertThrows(IllegalArgumentException.class,
			() -> new SubServerCycleDriver.Produced(0, Map.of(), Map.of()));
	}

	/** A source the test answers by hand, so the driver's own decisions are what is measured. */
	private static final class FakeSource implements SubServerCycleDriver.Source {
		private final Map<ChunkPos, Deque<ResidentChunkSourceDriver.Output>> answers = new HashMap<>();
		private final List<String> calls = new ArrayList<>();
		private final List<Long> asked = new ArrayList<>();
		/** The chunk whose next tail meets a publication in progress, as the engine's worker makes it. */
		private ChunkPos publishInProgress;

		void publishInProgress(ChunkPos chunk) {
			publishInProgress = chunk;
		}

		void answer(ChunkPos chunk, ResidentChunkSourceDriver.Output output) {
			answers.computeIfAbsent(chunk, key -> new ArrayDeque<>()).addLast(output);
		}

		@Override
		public Object begin(LevelChunk chunk, ChunkCatchUp.Scope scope, BlockPos selected, ChunkCatchUp.Boundary first,
				java.util.function.BooleanSupplier current) {
			calls.add("begin");
			return scope.position();
		}

		@Override
		public Optional<ResidentChunkSourceDriver.Output> onTail(Object attempt, long logical,
				List<? extends Entity> entities) {
			calls.add("tail");
			asked.add(logical);
			if (attempt.equals(publishInProgress)) {
				publishInProgress = null;
				throw busy();
			}
			var queue = answers.get((ChunkPos) attempt);
			return queue == null || queue.isEmpty() ? Optional.empty() : Optional.of(queue.removeFirst());
		}

		@Override
		public void retire(Object attempt) {
			calls.add("retire");
		}
	}

	/** The frontier a seeded track starts from, which the first projection is checked against. */
	@Test
	void aSeededFrontierStartsAtTheBoundaryTheInstallAnchored() {
		source.answer(CHUNK, new ResidentChunkSourceDriver.Baseline(scope(CHUNK), boundary(TICK, VERSION),
			new byte[] {1}));

		track(CHUNK);

		var frontier = driver.frontiers().get(HISTORY);
		assertEquals(GENERATION, frontier.generation());
		assertEquals(TICK, frontier.tick());
		assertEquals(new CompletedCycles.Boundary(VERSION, WATERMARK),
			frontier.chunks().get(new Chunk(DIMENSION.toString(), 4, 5)));
		assertTrue(frontier.entityGroups().isEmpty());
		assertNotEquals(0L, HISTORY_ID.getLeastSignificantBits() ^ HISTORY_ID.getMostSignificantBits());
	}
}
