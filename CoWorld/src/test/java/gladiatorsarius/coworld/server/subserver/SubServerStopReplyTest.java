package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SubServerStopReplyTest {
	private static final Identifier WORLD = Identifier.parse("minecraft:overworld");
	private static final ChunkPos WEST = new ChunkPos(2, 3);
	private static final ChunkPos EAST = new ChunkPos(3, 3);
	private static final TransferUnit UNIT = new TransferUnit(WORLD, Set.of(WEST, EAST));
	private static final UUID STATE_ID = new UUID(0L, 0x5EEDL);

	private static SubServerInputChannel noLanes() {
		return new SubServerInputChannel((chunk, session, generation) -> Optional.empty());
	}

	@Test
	void aMemberTheChildNeverAnchoredIsRefused() {
		var versions = new SubServerChunkVersions();
		assertTrue(versions.anchor(WEST, 40L, 3L));

		assertTrue(SubServerStopReply.stateFor(UNIT, versions, noLanes(), STATE_ID).isEmpty(),
			"a stop that named a tick this child never reached would be invented, so it is refused");
	}

	@Test
	void anAnchoredUnitReportsItsTicksAndVersions() {
		var versions = new SubServerChunkVersions();
		assertTrue(versions.anchor(WEST, 40L, 3L));
		assertTrue(versions.anchor(EAST, 41L, 7L));

		var state = SubServerStopReply.stateFor(UNIT, versions, noLanes(), STATE_ID).orElseThrow();

		assertEquals(STATE_ID, state.stateId(), "the correlation id travels with the marker");
		assertEquals(40L, state.lastCompletedTicksAtStop().get(WEST), "the member's own stop tick");
		assertEquals(41L, state.lastCompletedTicksAtStop().get(EAST));
		assertEquals(3L, state.boundary().chunks().get(WEST).version(), "and the version it anchored");
		assertEquals(7L, state.boundary().chunks().get(EAST).version());
		assertTrue(state.inputs().isEmpty(), "a member with no lane carries no bookkeeping");
	}
}
