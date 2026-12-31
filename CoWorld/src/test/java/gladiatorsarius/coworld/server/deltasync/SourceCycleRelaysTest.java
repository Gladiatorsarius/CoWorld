package gladiatorsarius.coworld.server.deltasync;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
