package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.client.deltasync.DeltaProducer;
import gladiatorsarius.coworld.client.deltasync.HeartbeatEmitter;
import gladiatorsarius.coworld.client.deltasync.ResendHistory;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.common.cyclesync.CycleEnvelopeCodec;
import gladiatorsarius.coworld.common.hash.ResidentChangeRecord;
import gladiatorsarius.coworld.common.hash.ResidentChunkDeltaInstall;
import gladiatorsarius.coworld.common.hash.ResidentChunkSourceDriver;
import gladiatorsarius.coworld.common.hash.ResidentChunkSourceTrack;
import gladiatorsarius.coworld.common.sync.ChunkCatchUp;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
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
	/** A second unit's history, which is what makes the second chunk of this test a separate stream. */
	private static final History OTHER_HISTORY = new History(DIMENSION.toString(),
		new UUID(0L, 0xB0B0L));

	private final FakeSource source = new FakeSource();
	private final SubServerChunkVersions versions = new SubServerChunkVersions();
	private final SubServerCycleDriver driver = new SubServerCycleDriver(source,
		new HeartbeatEmitter(new DeltaProducer(new CycleEnvelopeCodec(), new ResendHistory(600, 1_000_000))),
		chunk -> OptionalLong.of(WATERMARK), versions);

	private static ChunkCatchUp.Scope scope(ChunkPos chunk) {
		return new ChunkCatchUp.Scope(ATTEMPT, DIMENSION, chunk, GENERATION);
	}

	private static ChunkCatchUp.Boundary boundary(long tick, long version) {
		return new ChunkCatchUp.Boundary(tick, version);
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
		track(chunk, HISTORY);
	}

	private void track(ChunkPos chunk, History history) {
		assertTrue(driver.track(null, scope(chunk), SELECTED, boundary(TICK, VERSION), history, List.of()),
			"the baseline is accepted");
	}

	/** One delivery frame for {@link #CHUNK}, at the session and generation the tests' scopes name. */
	private static byte[] deliveryFrame(long sequence) {
		var action = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
		gladiatorsarius.coworld.common.protocol.InputPackets.BlockUpdate.CODEC.encode(action,
			new gladiatorsarius.coworld.common.protocol.InputPackets.BlockUpdate(SELECTED.getX(), SELECTED.getY(),
				SELECTED.getZ(), "minecraft:andesite"));
		byte[] bytes = new byte[action.readableBytes()];
		action.readBytes(bytes);
		action.release();
		return gladiatorsarius.coworld.common.protocol.InputRelay.deliveryFrame(
			new gladiatorsarius.coworld.common.protocol.InputPackets.Delivery(
				new gladiatorsarius.coworld.common.protocol.InputPackets.Scope(DIMENSION, CHUNK.x(), CHUNK.z(),
					ATTEMPT, GENERATION), sequence, new UUID(0L, 0xACEDL), bytes));
	}

	/**
	 * The chain a freeze sits in: the stop takes the lane, the driver asks the channel for the applied floor on every
	 * tail, and a chunk that stops answering is dropped as lost - which stops the whole dimension's cycle and leaves the
	 * stop reply without the frontier it names.
	 */
	@Test
	void aChunkWhoseLaneAFreezeTookStillProducesItsNextCycle() {
		var key = new ChunkHashComparer.ChunkKey(DIMENSION, CHUNK);
		var channel = new SubServerInputChannel(new SubServerInputChannel.Lanes() {
			@Override
			public Optional<SubServerInputLane> laneFor(ChunkHashComparer.ChunkKey chunk, UUID ownerSession,
					long generation) {
				return owns(chunk, ownerSession, generation)
					? Optional.of(new SubServerInputLane(chunk, ATTEMPT, GENERATION, (edited, update) -> { }))
					: Optional.empty();
			}

			@Override
			public boolean owns(ChunkHashComparer.ChunkKey chunk, UUID ownerSession, long generation) {
				return chunk.equals(key) && ATTEMPT.equals(ownerSession) && generation == GENERATION;
			}
		});
		channel.receive(deliveryFrame(1L));
		// Applied, so the floor this chunk answers is a number a dropped mark cannot imitate.
		channel.tick(1L);
		var frozenDriver = new SubServerCycleDriver(source,
			new HeartbeatEmitter(new DeltaProducer(new CycleEnvelopeCodec(), new ResendHistory(600, 1_000_000))),
			chunk -> OptionalLong.of(channel.appliedFloor(DIMENSION, chunk)), versions);
		source.answer(CHUNK, new ResidentChunkSourceDriver.Baseline(scope(CHUNK), boundary(TICK, VERSION),
			new byte[] {1}));
		assertTrue(frozenDriver.track(null, scope(CHUNK), SELECTED, boundary(TICK, VERSION), HISTORY, List.of()),
			"the chunk is tracked from its install anchor");
		source.answer(CHUNK, unchanged(CHUNK, TICK + 1, VERSION));

		channel.takeSnapshot(key).orElseThrow();

		var produced = frozenDriver.tail(noEntities(), TICK + 1);

		assertTrue(produced.isPresent(), "a chunk whose lane a freeze took still completes its tick");
		assertEquals(TICK + 1, produced.orElseThrow().frontiers().get(HISTORY).tick(),
			"so the stop reply has the tick past the stop that it names");

		// The reply goes out at that point, and the chunk has to go on producing afterwards: a mark that was dropped
		// when the marker was sent would answer a floor of zero one tail later, which reads as a regression and stops
		// the session's cycle stream.
		source.answer(CHUNK, unchanged(CHUNK, TICK + 2, VERSION));
		var afterReply = frozenDriver.tail(noEntities(), TICK + 2);

		assertTrue(afterReply.isPresent(), "the chunk still produces the tail after the reply");
		assertEquals(TICK + 2, afterReply.orElseThrow().frontiers().get(HISTORY).tick());
		assertEquals(1L, channel.appliedFloor(DIMENSION, CHUNK),
			"and it still answers the floor it applied: a mark that was dropped would answer zero, which is what the "
				+ "driver reads as a regression");
		assertTrue(channel.lane(key).isEmpty(), "with no live lane, so nothing applies behind the reply");
	}

	@Test
	void retiringOneChunkLeavesItsSiblingsProducing() {
		source.answer(CHUNK, new ResidentChunkSourceDriver.Baseline(scope(CHUNK), boundary(TICK, VERSION),
			new byte[] {1}));
		source.answer(OTHER_CHUNK, new ResidentChunkSourceDriver.Baseline(scope(OTHER_CHUNK), boundary(TICK, VERSION),
			new byte[] {1}));
		track(CHUNK);
		assertTrue(driver.track(null, scope(OTHER_CHUNK), SELECTED, boundary(TICK, VERSION), HISTORY, List.of()),
			"both chunks of the unit ride the same history");

		driver.retire(CHUNK);
		source.answer(OTHER_CHUNK, unchanged(OTHER_CHUNK, TICK + 1, VERSION));

		var produced = driver.tail(noEntities(), TICK + 1);

		assertTrue(produced.isPresent(), "the sibling keeps the history's frontier and goes on producing");
	}

	private static java.util.function.Function<ChunkPos, List<? extends Entity>> noEntities() {
		return chunk -> List.of();
	}

	@Test
	void aProducedCycleMovesTheRecordedBoundary() {
		source.answer(CHUNK, new ResidentChunkSourceDriver.Baseline(scope(CHUNK), boundary(TICK, VERSION),
			new byte[] {1}));
		assertTrue(driver.track(null, scope(CHUNK), SELECTED, boundary(TICK, VERSION), HISTORY, List.of()));
		assertTrue(versions.boundary(DIMENSION, CHUNK).isEmpty(), "tracking alone records no boundary");
		source.answer(CHUNK, unchanged(CHUNK, TICK + 1, VERSION));

		driver.tail(noEntities(), TICK + 1).orElseThrow();

		// The chunk has produced TICK + 1, so that is the boundary a stale check has to compare a snapshot against:
		// leaving it at the install anchor would let an older snapshot re-baseline the chunk backwards.
		var recorded = versions.boundary(DIMENSION, CHUNK).orElseThrow();
		assertEquals(TICK + 1, recorded.completedTick(), "the boundary moved with the produced frontier");
		assertEquals(VERSION, recorded.version());
	}

	@Test
	void aProducedCycleLeavesTheInstallAnchorWhereTheInstallPutIt() {
		assertTrue(versions.anchor(DIMENSION, CHUNK, TICK, VERSION), "the install anchored the chunk");
		source.answer(CHUNK, new ResidentChunkSourceDriver.Baseline(scope(CHUNK), boundary(TICK, VERSION),
			new byte[] {1}));
		assertTrue(driver.track(null, scope(CHUNK), SELECTED, boundary(TICK, VERSION), HISTORY, List.of()));
		source.answer(CHUNK, unchanged(CHUNK, TICK + 1, VERSION));

		driver.tail(noEntities(), TICK + 1).orElseThrow();

		// Production moves the boundary a stale check reads, and leaves the anchor a stop reply reads where the install
		// put it: an anchor that followed production would make every produced chunk read as anchored, and its reply
		// would be refused for a tick that has completed.
		assertEquals(new SubServerChunkVersions.Boundary(TICK + 1, VERSION),
			versions.boundary(DIMENSION, CHUNK).orElseThrow());
		assertEquals(new SubServerChunkVersions.Boundary(TICK, VERSION),
			versions.installedAnchor(DIMENSION, CHUNK).orElseThrow(), "the install anchor moved with production");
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
	void aCaptureTheSourceRefusesDropsTheChunkInsteadOfEndingTheTick() {
		source.answer(CHUNK, new ResidentChunkSourceDriver.Baseline(scope(CHUNK), boundary(TICK, VERSION),
			new byte[] {1}));
		track(CHUNK);
		source.refuseNext(CHUNK, "native source changed outside the supported slot");

		assertTrue(driver.tail(noEntities(), TICK + 1).isEmpty(),
			"a refused capture means no heartbeat for this tick, not a thrown tick");
		assertEquals(0, driver.trackedCount(), "the chunk whose capture was refused is no longer tracked");
		assertTrue(source.calls.contains("retire"), "the refused track is retired");
		assertTrue(driver.tail(noEntities(), TICK + 2).isEmpty());
	}

	@Test
	void aCaptureWhoseAuthorityExpiredDropsTheChunkInsteadOfEndingTheTick() {
		source.answer(CHUNK, new ResidentChunkSourceDriver.Baseline(scope(CHUNK), boundary(TICK, VERSION),
			new byte[] {1}));
		track(CHUNK);
		// The unit changed hands while this row was being produced: the track's own authority check refuses the
		// capture. Ending the child here is what left every later link failing with "no child link".
		source.expireNext(CHUNK, "native source authority or eligibility expired");

		assertTrue(driver.tail(noEntities(), TICK + 1).isEmpty(),
			"an expired authority means no heartbeat for this tick, not a thrown tick");
		assertEquals(0, driver.trackedCount(), "the chunk whose authority expired is no longer tracked");
		assertTrue(source.calls.contains("retire"), "the expired track is retired");
		assertTrue(driver.tail(noEntities(), TICK + 2).isEmpty());
	}

	/**
	 * A capture that cannot be read at all - the adapter meeting a composite brain behavior whose child it has no
	 * mapping for - is the one failure the source track does not own. The sync path contains the same throw as a
	 * warning and declines that capture, so the child contains it the same way: this chunk's row is refused instead of
	 * thrown through the child's tick loop, which ends the child and every link after it.
	 */
	@Test
	void aCaptureTheTrackCannotReadDropsTheChunkInsteadOfEndingTheTick() {
		source.answer(CHUNK, new ResidentChunkSourceDriver.Baseline(scope(CHUNK), boundary(TICK, VERSION),
			new byte[] {1}));
		track(CHUNK);
		source.unreadableNext(CHUNK);

		assertTrue(driver.tail(noEntities(), TICK + 1).isEmpty(),
			"an unreadable capture means no heartbeat for this tick, not a thrown tick");
		assertEquals(0, driver.trackedCount(), "the chunk whose capture could not be read is no longer tracked");
		assertTrue(source.calls.contains("retire"), "the track that could not be read is retired");
		assertEquals(List.of(new SubServerCycleDriver.Refused(CHUNK, GENERATION)), driver.takeContentRefusals(),
			"and it is named for a fresh baseline, which is the recovery a row that cannot be produced has");
		assertTrue(driver.tail(noEntities(), TICK + 2).isEmpty());
	}

	/**
	 * The same throw on the settle path, where the baseline is the first capture: nothing is tracked, so the unit
	 * advertises no frontier and the real server reclaims it on the documented timeout. What must not happen is the
	 * child ending its tick loop, which is what the live crash did at the capture of tick 3.
	 */
	@Test
	void aChunkWhoseBaselineCannotBeReadIsNotTrackedInsteadOfEndingTheTick() {
		source.unreadableNext(CHUNK);

		assertFalse(driver.track(null, scope(CHUNK), SELECTED, boundary(TICK, VERSION), HISTORY, List.of()),
			"an unreadable baseline is refused, not thrown");
		assertEquals(0, driver.trackedCount());
		assertEquals(List.of("begin", "tail", "retire"), source.calls);
		assertTrue(driver.tail(noEntities(), TICK + 1).isEmpty(), "nothing is tracked, so no cycle goes out");
	}

	@Test
	void aTailThatDropsOneChunkDoesNotStrandTheChunkItAlreadyCaptured() {
		// One history, two chunks, both anchored at the same tick. The first tail captures CHUNK and then loses
		// OTHER_CHUNK, so it emits nothing and the history frontier stays where it was. The track it captured has moved
		// on regardless, and asking it for the frontier's next tick again is the refusal that cascaded until the child
		// published no cycle at all.
		source.answer(CHUNK, new ResidentChunkSourceDriver.Baseline(scope(CHUNK), boundary(TICK, VERSION),
			new byte[] {1}));
		source.answer(OTHER_CHUNK, new ResidentChunkSourceDriver.Baseline(scope(OTHER_CHUNK), boundary(TICK, VERSION),
			new byte[] {1}));
		track(CHUNK, HISTORY);
		track(OTHER_CHUNK, OTHER_HISTORY);
		source.answer(CHUNK, unchanged(CHUNK, TICK + 1, VERSION));
		source.refuseNext(OTHER_CHUNK, "native source changed outside the supported slot");

		assertTrue(driver.tail(noEntities(), TICK + 1).isEmpty(), "a lost chunk stops the cycle");
		assertEquals(1, driver.trackedCount(), "only the refused chunk is dropped");

		source.answer(CHUNK, unchanged(CHUNK, TICK + 2, VERSION));
		assertEquals(1, driver.tail(noEntities(), TICK + 2).orElseThrow().sequence(),
			"the chunk that captured still produces its row on the next tail");
		assertEquals(java.util.List.of(TICK, TICK + 1, TICK + 2), source.askedBy.get(CHUNK),
			"the second tail asks for the tick after the capture, not for the one the frontier never reached");
	}

	/**
	 * A cycle that went out before an abandoned tick is what makes the producer's baseline matter: it holds the
	 * frontier it emitted, and every later cycle offered from a frontier the driver moved to on a tick that produced
	 * nothing is refused as a stale offer. The gametest saw exactly that - one cycle before the commit, then a child
	 * that held a committed unit and published nothing for five minutes.
	 */
	@Test
	void aCycleEmittedBeforeAnAbandonedTickDoesNotStrandEveryCycleAfterIt() {
		source.answer(CHUNK, new ResidentChunkSourceDriver.Baseline(scope(CHUNK), boundary(TICK, VERSION),
			new byte[] {1}));
		source.answer(OTHER_CHUNK, new ResidentChunkSourceDriver.Baseline(scope(OTHER_CHUNK), boundary(TICK, VERSION),
			new byte[] {1}));
		track(CHUNK, HISTORY);
		track(OTHER_CHUNK, OTHER_HISTORY);
		source.answer(CHUNK, unchanged(CHUNK, TICK + 1, VERSION));
		source.answer(OTHER_CHUNK, unchanged(OTHER_CHUNK, TICK + 1, VERSION));
		assertEquals(1, driver.tail(noEntities(), TICK + 1).orElseThrow().sequence(),
			"the first cycle goes out, so the producer holds the frontier it produced");

		// The next tick loses one chunk: the other one is captured and its frontier moves, and nothing is emitted.
		source.answer(CHUNK, unchanged(CHUNK, TICK + 2, VERSION));
		source.refuseNext(OTHER_CHUNK, "native source changed outside the supported slots");
		assertTrue(driver.tail(noEntities(), TICK + 2).isEmpty(), "a lost chunk stops this tick's cycle");

		// The tick after it is clean, and it has to produce the session's second cycle rather than being refused for
		// a frontier the producer never saw emitted.
		source.answer(CHUNK, unchanged(CHUNK, TICK + 3, VERSION));
		assertEquals(2, driver.tail(noEntities(), TICK + 3).orElseThrow().sequence(),
			"the tick after an abandoned one still produces a cycle");
	}

	@Test
	void aChunkTheLevelNoLongerHoldsIsDroppedInsteadOfStoppingTheCycle() {
		// A view chunk the player walks away from unloads, and a chunk the level does not hold cannot be captured.
		// Counting that as a lost row stopped every cycle of the unit the child owned, for as long as the chunk stayed
		// unloaded - a child that owns a unit and never simulates it.
		source.answer(CHUNK, new ResidentChunkSourceDriver.Baseline(scope(CHUNK), boundary(TICK, VERSION),
			new byte[] {1}));
		source.answer(OTHER_CHUNK, new ResidentChunkSourceDriver.Baseline(scope(OTHER_CHUNK),
			boundary(TICK, VERSION), new byte[] {1}));
		track(CHUNK, HISTORY);
		track(OTHER_CHUNK, OTHER_HISTORY);
		source.answer(CHUNK, unchanged(CHUNK, TICK + 1, VERSION));
		source.unload(OTHER_CHUNK);

		assertEquals(1, driver.tail(noEntities(), TICK + 1).orElseThrow().sequence(),
			"a chunk the level no longer holds is dropped, and the rest of the unit still produces its cycle");
		assertEquals(1, driver.trackedCount(), "only the unloaded chunk is dropped");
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
		assertThrows(NullPointerException.class, () -> new SubServerCycleDriver(null, null, null, null));
		assertThrows(NullPointerException.class, () -> driver.tail(null, TICK));
		assertThrows(NullPointerException.class, () -> driver.retire(null));
		assertThrows(NullPointerException.class,
			() -> driver.track(null, scope(CHUNK), SELECTED, boundary(TICK, VERSION), HISTORY, null));
		assertThrows(NullPointerException.class,
			() -> SubServerCycleDriver.forLevel(null, null, null, null, chunk -> OptionalLong.empty(), null));
		assertThrows(IllegalArgumentException.class,
			() -> new SubServerCycleDriver.Produced(0, Map.of(), Map.of()));
	}

	/** A source the test answers by hand, so the driver's own decisions are what is measured. */
	private static final class FakeSource implements SubServerCycleDriver.Source {
		private final Map<ChunkPos, Deque<ResidentChunkSourceDriver.Output>> answers = new HashMap<>();
		private final Map<ChunkPos, String> refusals = new HashMap<>();
		private final java.util.Set<ChunkPos> unloaded = new java.util.HashSet<>();
		private final java.util.Map<ChunkPos, java.util.List<Long>> askedBy = new java.util.HashMap<>();
		private final java.util.Map<ChunkPos, String> expiries = new java.util.HashMap<>();
		private final java.util.Set<ChunkPos> unreadable = new java.util.HashSet<>();
		private final List<String> calls = new ArrayList<>();
		private final List<Long> asked = new ArrayList<>();

		void answer(ChunkPos chunk, ResidentChunkSourceDriver.Output output) {
			answers.computeIfAbsent(chunk, key -> new ArrayDeque<>()).addLast(output);
		}

		/** The next capture for this chunk refuses the way the real track does when its preconditions fail. */
		void refuseNext(ChunkPos chunk, String reason) {
			refusals.put(chunk, reason);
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
			askedBy.computeIfAbsent((ChunkPos) attempt, key -> new java.util.ArrayList<>()).add(logical);
			if (unloaded.contains((ChunkPos) attempt)) {
				// The real track refuses a capture for a chunk the level no longer holds, and the driver tells that
				// apart from a row it could not produce.
				throw new ResidentChunkSourceTrack.SourceExpired("native source authority or eligibility expired");
			}
			var refusal = refusals.remove((ChunkPos) attempt);
			if (refusal != null) throw new IllegalArgumentException(refusal);
			var expired = expiries.remove((ChunkPos) attempt);
			if (expired != null) throw new ResidentChunkSourceTrack.SourceExpired(expired);
			if (unreadable.remove((ChunkPos) attempt)) {
				// The real track's capture cannot describe this chunk at all: an entity's brain holds a composite
				// behavior whose child the adapter has no mapping for.
				throw new ResidentChunkSourceTrack.CaptureUnavailable(
					"the chunk's state could not be captured: invalid or unmapped composite brain behavior",
					new IllegalStateException("invalid or unmapped composite brain behavior"));
			}
			var queue = answers.get((ChunkPos) attempt);
			return queue == null || queue.isEmpty() ? Optional.empty() : Optional.of(queue.removeFirst());
		}

		@Override
		public void retire(Object attempt) {
			calls.add("retire");
		}

		void expireNext(ChunkPos chunk, String reason) {
			expiries.put(chunk, reason);
		}

		/** The next capture for this chunk cannot be read at all, which is the adapter's own refusal of its state. */
		void unreadableNext(ChunkPos chunk) {
			unreadable.add(chunk);
		}

		@Override
		public boolean resident(ChunkPos chunk) {
			return !unloaded.contains(chunk);
		}

		void unload(ChunkPos chunk) {
			unloaded.add(chunk);
		}
	}

	/**
	 * A track's authority is the generation it was started under. A caller taking a unit over has to know whether the
	 * track it finds is the one it would start, or it keeps a track every capture is refused from - which is how a child
	 * came to own a unit it never simulated.
	 */
	@Test
	void aTrackReportsTheGenerationItRunsAt() {
		assertEquals(OptionalLong.empty(), driver.trackedGeneration(CHUNK),
			"a chunk nothing tracks runs at no generation");

		source.answer(CHUNK, new ResidentChunkSourceDriver.Baseline(scope(CHUNK), boundary(TICK, VERSION),
			new byte[] {1}));
		track(CHUNK);

		assertEquals(OptionalLong.of(GENERATION), driver.trackedGeneration(CHUNK),
			"a tracked chunk reports the generation its scope carries");
	}

	/**
	 * The commit hands the unit over at a newer generation than the preparation ran at, so the child has to start its
	 * track again there. The re-track replaces the preparation's track: two tracks for one chunk would each capture it
	 * and the frontier would name it twice.
	 */
	@Test
	void aChunkRetrackedAtANewerGenerationReplacesTheTrackItPrepared() {
		source.answer(CHUNK, new ResidentChunkSourceDriver.Baseline(scope(CHUNK), boundary(TICK, VERSION),
			new byte[] {1}));
		track(CHUNK);

		var committed = new ChunkCatchUp.Scope(ATTEMPT, DIMENSION, CHUNK, GENERATION + 1);
		source.answer(CHUNK, new ResidentChunkSourceDriver.Baseline(committed, boundary(TICK + 1, VERSION),
			new byte[] {1}));
		assertTrue(driver.track(null, committed, SELECTED, boundary(TICK + 1, VERSION), HISTORY, List.of()),
			"the committed unit's baseline is accepted");

		assertEquals(OptionalLong.of(GENERATION + 1), driver.trackedGeneration(CHUNK),
			"the track runs at the generation the unit was committed at");
		assertEquals(1, driver.trackedCount(),
			"the re-track replaced the preparation's track instead of adding a second one");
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
