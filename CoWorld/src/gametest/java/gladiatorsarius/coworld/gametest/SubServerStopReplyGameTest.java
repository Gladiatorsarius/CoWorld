package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.subserver.SubServerChunkVersions;
import gladiatorsarius.coworld.server.subserver.SubServerInputChannel;
import gladiatorsarius.coworld.server.subserver.SubServerStopReply;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.ChunkPos;

import java.util.Set;
import java.util.UUID;

/**
 * In-game check that a stopped child reports the boundary its own installs reached.
 *
 * <p>The real server installs the final state from the state that stopped, so the numbers have to be the ones the
 * child actually anchored. This runs the reply builder on a live server over the chunks the server really holds: a
 * member nothing was anchored for is refused rather than given an invented tick, and a fully anchored unit reports
 * exactly the completed tick and version its boundaries hold.
 */
public final class SubServerStopReplyGameTest {
	private static final UUID STATE_ID = new UUID(0L, 0x5EEDL);

	@GameTest
	public void aStopReportsTheBoundariesTheChildAnchored(GameTestHelper helper) {
		var level = helper.getLevel();
		var dimension = level.dimension().identifier();
		var origin = helper.absolutePos(new BlockPos(2, 2, 2));
		var west = new ChunkPos(origin.getX() >> 4, origin.getZ() >> 4);
		var east = new ChunkPos(west.x() + 1, west.z());
		var unit = new TransferUnit(dimension, Set.of(west, east));
		var versions = new SubServerChunkVersions();
		var noLanes = new SubServerInputChannel((chunk, session, generation) -> java.util.Optional.empty());

		helper.assertTrue(versions.anchor(west, 40L, 3L), "the child anchored one member");
		var stoppedAt = new java.util.HashMap<ChunkPos, Long>();
		stoppedAt.put(west, 40L);
		var stoppedFrontier = new java.util.HashMap<ChunkPos, SubServerChunkVersions.Boundary>();
		stoppedFrontier.put(west, new SubServerChunkVersions.Boundary(41L, 3L));
		helper.assertTrue(SubServerStopReply.stateFor(unit, stoppedAt, stoppedFrontier, noLanes, STATE_ID).isEmpty(),
			"a member nothing was captured for is refused rather than given a tick the child never reached");

		helper.assertTrue(versions.anchor(east, 41L, 7L), "the child anchored the other member");
		stoppedAt.put(east, 41L);
		stoppedFrontier.put(east, new SubServerChunkVersions.Boundary(42L, 7L));
		var state = SubServerStopReply.stateFor(unit, stoppedAt, stoppedFrontier, noLanes, STATE_ID).orElse(null);
		helper.assertTrue(state != null, "a fully anchored unit reports its final state");
		helper.assertTrue(state.stateId().equals(STATE_ID), "the state id travels with the marker");
		helper.assertTrue(state.inputs().isEmpty(),
			"a member this child holds no lane for carries no bookkeeping");
		helper.assertTrue(state.lastCompletedTicksAtStop().get(west) == 40L
			&& state.lastCompletedTicksAtStop().get(east) == 41L,
			"each member's stop tick is the completed tick it anchored, got " + state.lastCompletedTicksAtStop());
		var westFrontier = state.boundary().chunks().get(west);
		var eastFrontier = state.boundary().chunks().get(east);
		helper.assertTrue(westFrontier != null && westFrontier.version() == 3L
			&& westFrontier.completedTick() == 41L,
			"the member's frontier is the boundary the install anchored, got " + westFrontier);
		helper.assertTrue(eastFrontier != null && eastFrontier.version() == 7L
			&& eastFrontier.completedTick() == 42L,
			"and so is the other member's, got " + eastFrontier);
		helper.succeed();
	}
}
