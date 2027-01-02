package gladiatorsarius.coworld.server.deltasync;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles;
import gladiatorsarius.coworld.common.hash.CanonicalChunkDelta;
import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.PlainSlotState;
import gladiatorsarius.coworld.common.hash.ResidentChangeRecord;
import gladiatorsarius.coworld.common.protocol.CyclePackets;
import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The relay's own decision: a tick it can state as one record per chunk becomes a cycle, and a tick it cannot becomes a
 * request for that chunk's fresh snapshot instead of half a cycle.
 *
 * <p>The difference walk is injected, so these tests put a two-slot tick in front of the relay without building a chunk
 * the adapter can decode; {@link CanonicalChunkDelta}'s own tests prove the walk. The bytes here are opaque handles: the
 * relay never reads them, it only hands them to the walk and to the record it builds.
 */
class SourceCycleRelayTest {
	private static final LevelHeightAccessor LEVEL = LevelHeightAccessor.create(-64, 384);
	private static final Identifier DIMENSION = Identifier.tryParse("minecraft:overworld");
	private static final ChunkPos CHUNK = new ChunkPos(3, -7);
	private static final ChunkPos OTHER_CHUNK = new ChunkPos(4, -7);
	private static final TransferUnit UNIT = new TransferUnit(DIMENSION, Set.of(CHUNK));
	private static final byte[] SENT = {1};
	private static final byte[] CHANGED = {2};
	private static final PlainSlotState STONE = new PlainSlotState("minecraft:stone");
	private static final PlainSlotState ANDESITE = new PlainSlotState("minecraft:andesite");

	@Test
	void aTickThatChangesOneSlotTravelsAsACycle() {
		var sent = new ArrayList<CyclePackets.Cycle>();
		var resends = new ArrayList<String>();
		var relay = relay(oneSlot(), captured(), sent, resends);

		assertEquals(SourceCycleRelay.Outcome.SENT, relay.tick(11L));
		assertEquals(1, sent.size(), "one cycle for the one tick");
		assertEquals(11L, relay.frontierTick());
		assertTrue(resends.isEmpty(), "a tick that is stated as a record needs no snapshot");
	}

	@Test
	void aTickThatChangesSeveralSlotsTravelsAsOneRecordCarryingAllOfThem() {
		var sent = new ArrayList<CyclePackets.Cycle>();
		var resends = new ArrayList<String>();
		var relay = relay((level, chunk, before, after, dimension, limits) -> List.of(
			slot(1, STONE, ANDESITE), slot(2, ANDESITE, STONE)), captured(), sent, resends);

		assertEquals(SourceCycleRelay.Outcome.SENT, relay.tick(11L));
		assertEquals(1, sent.size(), "one cycle, because one record per chunk per tick is what gives it one version");
		assertTrue(resends.isEmpty(), "a tick the record can express needs no snapshot");
		var payload = ResidentChangeRecord.decode(sent.getFirst().records().values().iterator().next().encoded())
			.orElseThrow();
		assertEquals(2, payload.slots().size(), "both slots of the tick travel in the one record");
	}

	@Test
	void aTickBeyondTheRecordBoundAsksForAFreshSnapshot() {
		var sent = new ArrayList<CyclePackets.Cycle>();
		var resends = new ArrayList<String>();
		var tooMany = new ArrayList<CanonicalChunkDelta.Slot>();
		for (int index = 0; index <= ResidentChangeRecord.MAX_SLOTS; index++) {
			tooMany.add(slot(index, STONE, ANDESITE));
		}
		var relay = relay((level, chunk, before, after, dimension, limits) -> tooMany, captured(), sent, resends);

		assertEquals(SourceCycleRelay.Outcome.SNAPSHOT_ASKED, relay.tick(11L), "a set the record cannot carry sends no cycle");
		assertTrue(sent.isEmpty(), "half of the tick is worse than none of it");
		assertEquals(List.of("3,-7@11"), resends,
			"the recovery delta-sync.md names is a fresh snapshot of that chunk at the tick it could not state");
		assertEquals(10L, relay.frontierTick(), "a tick nothing was sent for does not move the frontier");
	}

	@Test
	void aChunkTheSourceNoLongerHoldsSendsNothingAndKeepsTheRelayRunning() {
		var sent = new ArrayList<CyclePackets.Cycle>();
		var resends = new ArrayList<String>();
		var relay = relay(oneSlot(), (dimension, x, z, completedTick) -> null, sent, resends);

		// A snapshot cannot be captured for a chunk nobody holds, so asking for one would wait for something that can
		// never arrive; the tick sends nothing and the next one tries again.
		assertEquals(SourceCycleRelay.Outcome.NOTHING, relay.tick(12L));
		assertTrue(sent.isEmpty());
		assertTrue(resends.isEmpty(), "an unheld chunk is not a reason to ask for a snapshot");
	}

	@Test
	void aTickThatChangedAnEdgeCellAsksForAFreshSnapshot() {
		var sent = new ArrayList<CyclePackets.Cycle>();
		var resends = new ArrayList<String>();
		// Cell x=0 is the chunk's edge, which the border band's owner decides: a record carrying it is one the
		// destination's restore refuses, so the tick cannot travel at all.
		var relay = relay((level, chunk, before, after, dimension, limits) -> List.of(
			slot(1, STONE, ANDESITE), slot(0, STONE, ANDESITE)), captured(), sent, resends);

		assertEquals(SourceCycleRelay.Outcome.SNAPSHOT_ASKED, relay.tick(11L));
		assertTrue(sent.isEmpty());
		assertEquals(List.of("3,-7@11"), resends);
	}

	@Test
	void aRelaySeededFromAFreshSnapshotCarriesThatSnapshotVersionAsItsBase() {
		var sent = new ArrayList<CyclePackets.Cycle>();
		var resends = new ArrayList<String>();
		var relay = relay(oneSlot(), captured(), sent, resends, new SourceCycleRelay.Baseline(SENT, 9L), 10L);

		assertEquals(SourceCycleRelay.Outcome.SENT, relay.tick(11L));
		var change = sent.getFirst().records().values().iterator().next();
		// The destination anchored the chunk at the version the snapshot named, so a record built on the relay's own
		// count would be one it reads as older and refuses or drops.
		assertEquals(OptionalLong.of(9L), change.baseVersion());
	}

	@Test
	void theVersionAFrontierNamesIsTheOneTheRelayLastSent() {
		// A marker asks this relay what the destination was sent, so it has to be the number the frontier of the last
		// cycle carried and not the source's own version store: a change this relay never carried is a change the
		// destination cannot have, and a marker naming it refuses a destination that followed every cycle.
		var sent = new ArrayList<CyclePackets.Cycle>();
		var relay = relay(oneSlot(), captured(), sent, new ArrayList<>(), new SourceCycleRelay.Baseline(SENT, 9L), 10L);
		var member = new CompletedCycles.Chunk(DIMENSION.toString(), CHUNK.x(), CHUNK.z());

		assertEquals(OptionalLong.of(9L), relay.versionSent(member));
		assertEquals(SourceCycleRelay.Outcome.SENT, relay.tick(11L));
		assertEquals(OptionalLong.of(10L), relay.versionSent(member), "the tick that changed the chunk advanced it");
		assertEquals(OptionalLong.empty(),
			relay.versionSent(new CompletedCycles.Chunk(DIMENSION.toString(), CHUNK.x() + 1, CHUNK.z())));
	}

	@Test
	void aRebaselinedRelayContinuesFromTheNewBoundary() {
		var sent = new ArrayList<CyclePackets.Cycle>();
		var resends = new ArrayList<String>();
		var relay = relay(oneSlot(), captured(), sent, resends);

		assertTrue(relay.rebaseline(new CompletedCycles.Chunk(DIMENSION.toString(), CHUNK.x(), CHUNK.z()), SENT, 4L,
			20L));
		assertEquals(20L, relay.frontierTick());
		assertEquals(SourceCycleRelay.Outcome.SENT, relay.tick(21L));
		var change = sent.getFirst().records().values().iterator().next();
		assertEquals(OptionalLong.of(4L), change.baseVersion());
	}

	private static SourceCycleRelay.Diffs oneSlot() {
		return (level, chunk, before, after, dimension, limits) -> List.of(slot(1, STONE, ANDESITE));
	}

	@Test
	void aChunkThatNeverComesBackRetiresTheRelayAfterTheStallWindow() {
		var sent = new ArrayList<CyclePackets.Cycle>();
		var resends = new ArrayList<String>();
		var relay = relay(oneSlot(), (dimension, x, z, completedTick) -> null, sent, resends);

		for (int waited = 0; waited < SourceCycleRelay.MAX_STALLED_TICKS - 1; waited++) {
			assertEquals(SourceCycleRelay.Outcome.NOTHING, relay.tick(12L + waited),
				"a chunk the source cannot read this tick sends nothing and keeps the relay running");
		}
		assertEquals(SourceCycleRelay.Outcome.RETIRED,
			relay.tick(12L + SourceCycleRelay.MAX_STALLED_TICKS - 1),
			"a chunk that never comes back ends the relay instead of stalling the unit's deltas forever");
		assertEquals(SourceCycleRelay.MAX_STALLED_TICKS, relay.stalledTicks());
		assertEquals(CHUNK.x(), relay.stalledChunk().orElseThrow().x(),
			"the caller's line names the chunk that could not be read");
		assertEquals(CHUNK.z(), relay.stalledChunk().orElseThrow().z());
		assertTrue(sent.isEmpty(), "no half cycle goes out on the way");
		assertTrue(resends.isEmpty(), "the chain cannot capture this chunk either, so asking for a snapshot is doomed");
	}

	@Test
	void aTickThatCapturesEveryChunkStartsTheStallWindowAgain() {
		var sent = new ArrayList<CyclePackets.Cycle>();
		var resends = new ArrayList<String>();
		var missing = new java.util.concurrent.atomic.AtomicBoolean(true);
		var relay = relay(oneSlot(), (dimension, x, z, completedTick) -> missing.get() ? null : CHANGED, sent,
			resends);
		for (int waited = 0; waited < SourceCycleRelay.MAX_STALLED_TICKS - 1; waited++) {
			assertEquals(SourceCycleRelay.Outcome.NOTHING, relay.tick(12L + waited));
		}

		missing.set(false);
		assertEquals(SourceCycleRelay.Outcome.SENT, relay.tick(100L));
		assertEquals(0, relay.stalledTicks(), "a tick that read every chunk ends the run of stalled ticks");
		missing.set(true);
		for (int waited = 0; waited < SourceCycleRelay.MAX_STALLED_TICKS - 1; waited++) {
			assertEquals(SourceCycleRelay.Outcome.NOTHING, relay.tick(101L + waited),
				"the count restarted, so the relay is not retired one tick after it last produced");
		}
	}

	/**
	 * The chunk the line names is the one failing now. A run can pass through several chunks - one recovers and another
	 * stalls - and naming the chunk that started the run sends a reader to a chunk the source holds again.
	 */
	@Test
	void theStalledChunkNamedIsTheOneFailingNowNotTheOneThatStartedTheRun() {
		var sent = new ArrayList<CyclePackets.Cycle>();
		var resends = new ArrayList<String>();
		var failing = new java.util.HashSet<ChunkPos>();
		failing.add(CHUNK);
		var pair = new TransferUnit(DIMENSION, Set.of(CHUNK, OTHER_CHUNK));
		var relay = SourceCycleRelay.opened(pair, 0L, LEVEL, CanonicalReader.SNAPSHOT_LIMITS, 10L,
			Map.of(CHUNK, new SourceCycleRelay.Baseline(SENT, 0L), OTHER_CHUNK,
				new SourceCycleRelay.Baseline(SENT, 0L)),
			(dimension, x, z, completedTick) -> failing.contains(new ChunkPos(x, z)) ? null : CHANGED,
			sent::add, (dimension, x, z, completedTick) -> resends.add(x + "," + z), oneSlot());

		for (int waited = 0; waited < 3; waited++) {
			assertEquals(SourceCycleRelay.Outcome.NOTHING, relay.tick(12L + waited));
		}
		assertEquals(CHUNK.x(), relay.stalledChunk().orElseThrow().x());

		failing.clear();
		failing.add(OTHER_CHUNK);
		assertEquals(SourceCycleRelay.Outcome.NOTHING, relay.tick(20L));

		assertEquals(OTHER_CHUNK.x(), relay.stalledChunk().orElseThrow().x(),
			"the chunk failing now, not the one that started the run");
		assertEquals(4, relay.stalledTicks(), "the run is still one run, so the count keeps going");
	}

	/** Every tick's capture differs from the one before it, so the walk is asked about every tick. */
	private static SourceCycleRelay.Captures captured() {
		return (dimension, x, z, completedTick) -> CHANGED;
	}

	private static SourceCycleRelay relay(SourceCycleRelay.Diffs diffs, SourceCycleRelay.Captures captures,
			List<CyclePackets.Cycle> sent, List<String> resends) {
		return relay(diffs, captures, sent, resends, new SourceCycleRelay.Baseline(SENT, 0L), 10L);
	}

	private static SourceCycleRelay relay(SourceCycleRelay.Diffs diffs, SourceCycleRelay.Captures captures,
			List<CyclePackets.Cycle> sent, List<String> resends, SourceCycleRelay.Baseline baseline,
			long installedTick) {
		return SourceCycleRelay.opened(UNIT, 0L, LEVEL, CanonicalReader.SNAPSHOT_LIMITS, installedTick,
			Map.of(CHUNK, baseline), captures, sent::add,
			(dimension, x, z, completedTick) -> resends.add(x + "," + z + "@" + completedTick), diffs);
	}

	/**
	 * One cell inside the chunk: z is kept off 0 and 15, because a cell on the chunk's edge is the border band's and
	 * the relay refuses a tick that changed one. The edge case has its own test, which passes x=0 on purpose.
	 */
	private static CanonicalChunkDelta.Slot slot(int x, PlainSlotState before, PlainSlotState after) {
		return new CanonicalChunkDelta.Slot(new BlockPos(x, 5, 5), before, after);
	}
}
