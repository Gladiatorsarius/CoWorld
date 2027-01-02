package gladiatorsarius.coworld.server.deltasync;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Which relays a session's seeded snapshots open. A destination can be preparing several units at once - a claim round
 * offers each resolved unit of the player's set separately - and each one needs its own relay, because the child has to
 * follow every member of every unit it prepares before it can attest any of them.
 *
 * <p>The coordinator is replaced by the preparing seam, so these tests put two units in flight to one session without
 * building an ownership spine; the baselines and the captures are opaque handles, exactly as in
 * {@link SourceCycleRelayTest}.
 */
class SourceCycleRelaysTest {
	private static final LevelHeightAccessor LEVEL = LevelHeightAccessor.create(-64, 384);
	private static final Identifier DIMENSION = Identifier.tryParse("minecraft:overworld");
	private static final ChunkPos WEST = new ChunkPos(3, -7);
	private static final ChunkPos EAST = new ChunkPos(4, -7);
	private static final UUID SESSION = new UUID(0L, 21L);
	private static final TransferUnit WEST_UNIT = new TransferUnit(DIMENSION, Set.of(WEST));
	private static final TransferUnit EAST_UNIT = new TransferUnit(DIMENSION, Set.of(EAST));
	/** One unit holding both chunks, which is what a retirable relay has to be seeded from. */
	private static final TransferUnit PAIR_UNIT = new TransferUnit(DIMENSION, Set.of(WEST, EAST));

	@Test
	void twoUnitsInFlightToOneSessionKeepOneRelayEach() {
		var relays = relays(unitOf());

		relays.seeded(SESSION, DIMENSION, WEST, 10L, 1L);
		relays.seeded(SESSION, DIMENSION, EAST, 10L, 1L);

		assertEquals(2, relays.openRelays(SESSION),
			"a second unit replaced the first unit's relay, so the members of the first were never followed again");
	}

	@Test
	void aUnitIsRelayedOnlyOnceEveryChunkOfItIsSeeded() {
		var relays = relays(unitOf());

		relays.seeded(SESSION, DIMENSION, WEST, 10L, 1L);

		assertTrue(relays.active(SESSION), "one unit of one chunk opens on its own chunk");
		assertEquals(1, relays.openRelays(SESSION));
	}

	@Test
	void retiringOneUnitLeavesTheOtherRelayRunning() {
		var relays = relays(unitOf());
		relays.seeded(SESSION, DIMENSION, WEST, 10L, 1L);
		relays.seeded(SESSION, DIMENSION, EAST, 10L, 1L);

		relays.retire(SESSION, WEST_UNIT);

		assertEquals(1, relays.openRelays(SESSION), "the committed unit's relay ends, the one still preparing does not");
	}

	/**
	 * A relay that retires drops what it was seeded from. Left behind, the seeding reopens a relay for the unit from
	 * mixed baselines the moment one chunk's snapshot lands - the other chunks still on versions the destination has
	 * already moved past - and the destination drops the lower records and applies the first matching difference to a
	 * copy behind the relay's capture. A reopen has to start from a fresh snapshot of every chunk.
	 */
	@Test
	void aRetiredRelayDropsItsSeedingSoAReopenNeedsEveryChunkAgain() {
		var readable = new java.util.concurrent.atomic.AtomicBoolean(true);
		SourceCycleRelays.Preparing pair = (session, dimension, chunk) -> Optional.of(new OwnershipLedger.Offer(1L,
			PAIR_UNIT, OwnershipLedger.RealServer.INSTANCE, new OwnershipLedger.SubServer(session), Map.of(), 0L));
		var relays = new SourceCycleRelays(pair,
			(dimension, chunk, tick) -> readable.get() ? new byte[]{(byte) chunk.x()} : null,
			dimension -> LEVEL, CanonicalReader.SNAPSHOT_LIMITS, (session, dimension, chunk, tick) -> { });
		relays.seeded(SESSION, DIMENSION, WEST, 10L, 1L);
		relays.seeded(SESSION, DIMENSION, EAST, 10L, 1L);
		assertEquals(1, relays.openRelays(SESSION));
		readable.set(false);

		for (int waited = 0; waited < SourceCycleRelay.MAX_STALLED_TICKS; waited++) {
			relays.tick(11L + waited, (session, cycle) -> { });
		}

		assertEquals(0, relays.openRelays(SESSION), "a chunk that never comes back retires the relay");
		readable.set(true);
		relays.seeded(SESSION, DIMENSION, WEST, 20L, 2L);
		assertEquals(0, relays.openRelays(SESSION),
			"one chunk's fresh snapshot is not enough: the seeding went with the relay, so every chunk has to be seeded again");
	}

	/**
	 * A relay that stopped on a chunk whose change one record cannot carry stays open while it waits. It has to: a relay
	 * that left `open` would be reopened from the seeding the moment one snapshot landed, with its other chunks still on
	 * baselines the destination is past. And it is not ticked while it waits, because its own capture still holds the
	 * baseline it stopped on and would ask for the same snapshot every tick.
	 */
	@Test
	void aRelayWaitingForASnapshotStaysOpenAndIsNotTickedUntilItLands() {
		var cycles = new ArrayList<String>();
		var resends = new ArrayList<String>();
		var first = new java.util.concurrent.atomic.AtomicBoolean(true);
		SourceCycleRelays.Preparing pair = (session, dimension, chunk) -> Optional.of(new OwnershipLedger.Offer(1L,
			PAIR_UNIT, OwnershipLedger.RealServer.INSTANCE, new OwnershipLedger.SubServer(session), Map.of(), 0L));
		SourceCycleRelay.Diffs tooMuchThenNothing = (level, position, before, after, dimension, limits) -> {
			if (!first.compareAndSet(true, false)) return List.of();
			var slots = new ArrayList<gladiatorsarius.coworld.common.hash.CanonicalChunkDelta.Slot>();
			for (int slot = 0; slot <= gladiatorsarius.coworld.common.hash.ResidentChangeRecord.MAX_SLOTS; slot++) {
				slots.add(new gladiatorsarius.coworld.common.hash.CanonicalChunkDelta.Slot(
					new net.minecraft.core.BlockPos(slot % 14 + 1, 5, 5),
					new gladiatorsarius.coworld.common.hash.PlainSlotState("minecraft:stone"),
					new gladiatorsarius.coworld.common.hash.PlainSlotState("minecraft:andesite")));
			}
			return slots;
		};
		var relays = new SourceCycleRelays(pair,
			(dimension, chunk, tick) -> new byte[]{(byte) chunk.x()},
			dimension -> LEVEL, CanonicalReader.SNAPSHOT_LIMITS,
			(session, dimension, chunk, tick) -> resends.add(chunk.x() + "," + chunk.z()), tooMuchThenNothing);
		relays.seeded(SESSION, DIMENSION, WEST, 10L, 1L);
		relays.seeded(SESSION, DIMENSION, EAST, 10L, 1L);
		assertEquals(1, relays.openRelays(SESSION));

		relays.tick(11L, (session, cycle) -> cycles.add("cycle"));

		assertEquals(1, resends.size(), "the relay asked for the chunk's fresh snapshot");
		assertEquals(1, relays.openRelays(SESSION),
			"it stays open while it waits: a relay that left would be reopened from its seeding by that one snapshot");
		relays.tick(12L, (session, cycle) -> cycles.add("cycle"));
		assertEquals(1, resends.size(), "a waiting relay is not ticked, so it does not ask for the same snapshot again");

		relays.seeded(SESSION, DIMENSION, WEST, 20L, 2L);
		relays.tick(13L, (session, cycle) -> cycles.add("cycle"));

		assertTrue(cycles.size() > 0, "the snapshot rebaselined the relay, so it carries the next tick again");
	}

	/**
	 * What makes this server the source of an abort is the stop it holds, and a relay is the other question: whether one
	 * of a session's open relays carries this chunk, matched on dimension as well as position, across every unit that
	 * session has in flight. A match that ignored the dimension would call a chunk in another level carried, and the
	 * chain would then never send it again.
	 */
	@Test
	void aChunkIsCarriedOnlyByItsOwnDimensionsRelay() {
		var relays = relays(unitOf());
		relays.seeded(SESSION, DIMENSION, WEST, 10L, 1L);
		relays.seeded(SESSION, DIMENSION, EAST, 10L, 1L);

		assertTrue(relays.carries(SESSION, DIMENSION, WEST), "the relay carries the chunk it was seeded from");
		assertTrue(relays.carries(SESSION, DIMENSION, EAST), "and the other unit's, which is a relay of its own");
		assertFalse(relays.carries(SESSION, DIMENSION, new ChunkPos(9, 9)), "a chunk no unit of it covers is not carried");
		assertFalse(relays.carries(SESSION, Identifier.tryParse("minecraft:the_nether"), WEST),
			"the same position in another dimension is not the chunk this relay carries");
		assertFalse(relays.carries(new UUID(0L, 22L), DIMENSION, WEST), "another session's relays are not this one's");
	}

	/**
	 * A send that ends the session during the tick retires that session's relays from the map the loop is walking. Run
	 * over the map's own iterator, that re-entrant retire threw ConcurrentModificationException on the server thread and
	 * took the dedicated server down mid-run: run 53325852716 crashed at 16:39:41, four seconds before the next test's
	 * join was refused the connection, which is what the red test reported.
	 */
	@Test
	void aSendThatRetiresTheSessionDuringTheTickDoesNotBreakTheLoop() {
		var relays = relays(unitOf());
		relays.seeded(SESSION, DIMENSION, WEST, 10L, 1L);
		relays.seeded(SESSION, DIMENSION, EAST, 10L, 1L);
		assertEquals(2, relays.openRelays(SESSION));

		org.junit.jupiter.api.Assertions.assertDoesNotThrow(
			() -> relays.tick(11L, (session, cycle) -> relays.retire(session)),
			"a send that ends the session must not break the loop that is walking the relay map");

		assertEquals(0, relays.openRelays(SESSION), "the session's relays are retired and the loop finished");
	}

	private static SourceCycleRelays relays(SourceCycleRelays.Preparing preparing) {
		return new SourceCycleRelays(preparing, (dimension, chunk, tick) -> new byte[]{(byte) chunk.x()},
			dimension -> LEVEL, CanonicalReader.SNAPSHOT_LIMITS, (session, dimension, chunk, tick) -> { });
	}

	/** The unit each chunk is being prepared under: one unit per chunk, which is what a claim round offers. */
	private static SourceCycleRelays.Preparing unitOf() {
		Map<ChunkPos, TransferUnit> units = Map.of(WEST, WEST_UNIT, EAST, EAST_UNIT);
		return (session, dimension, chunk) -> Optional.ofNullable(units.get(chunk)).map(unit -> new OwnershipLedger.Offer(
			1L, unit, OwnershipLedger.RealServer.INSTANCE, new OwnershipLedger.SubServer(session), Map.of(), 0L));
	}
}
