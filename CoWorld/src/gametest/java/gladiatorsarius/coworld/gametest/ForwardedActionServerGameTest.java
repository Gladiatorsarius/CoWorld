package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.inputsync.InputScope;
import gladiatorsarius.coworld.server.CoWorldServer;
import gladiatorsarius.coworld.server.deltasync.PendingDrops;
import gladiatorsarius.coworld.server.deltasync.ServerInputLanes;
import gladiatorsarius.coworld.server.deltasync.ServerInputPath;
import gladiatorsarius.coworld.server.playerborder.GametestPlayers;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;

import java.util.Optional;
import java.util.UUID;

/**
 * The server's half of a forwarded action, against a live server: a player's own break in a chunk a child owns leaves
 * the real server as that owner's sequenced input instead of being applied here, and the drop it owes is recorded
 * against the owner's confirmation.
 *
 * <p>A client game test cannot reach this. It can move only its own copy of the player, the real server refuses that
 * move, and the action is then rejected before any write carries the mark - so the server's log holds nothing to
 * assert. Here the unit and the acting player are both under the test's control.
 *
 * <p>Everything the action touches is the production path: the vanilla entry point sets the mark, the level's write is
 * where the mark is read, and the answer to it is the server's own input path over a route the test joined. What the
 * test installs is the wiring a live client would have brought with it - a claimed chunk, a session with a player and
 * a route - and it is put back before the test returns.
 */
public final class ForwardedActionServerGameTest {
	/** The session that owns the chunk, which is the child a live server would be sending to. */
	private static final UUID SESSION = new UUID(0L, 0xC1);
	private static final long GENERATION = 7;

	@GameTest(maxTicks = 100)
	public void aBreakInAnOwnedChunkLeavesTheRealServerAndItsDropIsOwed(GameTestHelper helper) {
		var level = helper.getLevel();
		var dimension = level.dimension().identifier();
		var slot = interior(helper, 8, 8);
		var chunk = new ChunkHashComparer.ChunkKey(dimension, new ChunkPos(slot.getX() >> 4, slot.getZ() >> 4));
		level.setBlockAndUpdate(slot, Blocks.STONE.defaultBlockState());

		var player = GametestPlayers.unregistered(helper);
		var lanes = new ServerInputLanes();
		lanes.joined(SESSION);
		var path = new ServerInputPath(c -> Optional.of(new InputScope<>(c, SESSION, GENERATION)), lanes);
		var drops = new PendingDrops();
		var restore = CoWorldServer.installInputWiringForTest(path,
			asked -> chunk.equals(asked) ? Optional.of(new InputScope<>(asked, SESSION, GENERATION)) : Optional.empty(),
			session -> SESSION.equals(session) ? player : null, drops);
		boolean appliedHere;
		boolean sequenced;
		int owed;
		try {
			// The vanilla entry point a player's break arrives at on the server, which is where the mark is set.
			player.gameMode.destroyBlock(slot);
			appliedHere = level.getBlockState(slot).is(Blocks.STONE);
			sequenced = path.predicted(SESSION, dimension, slot);
			owed = drops.size();
		} finally {
			restore.run();
			player.discard();
		}

		helper.assertTrue(appliedHere, "the break was applied by the real server, so it never left for the chunk's owner");
		helper.assertTrue(sequenced, "the break was not sequenced for the owner: the input path never saw it as a forwarded action");
		helper.assertTrue(owed == 1, "the drop the player is owed for the break was not recorded: " + owed);
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void aBreakInAChunkNobodyOwnsIsAppliedHereAndOwesNoDrop(GameTestHelper helper) {
		var level = helper.getLevel();
		var dimension = level.dimension().identifier();
		var slot = interior(helper, 8, 8);
		level.setBlockAndUpdate(slot, Blocks.STONE.defaultBlockState());

		var player = GametestPlayers.unregistered(helper);
		var lanes = new ServerInputLanes();
		lanes.joined(SESSION);
		var path = new ServerInputPath(c -> Optional.of(new InputScope<>(c, SESSION, GENERATION)), lanes);
		var drops = new PendingDrops();
		// The same wiring, with nothing claimed: the owners answer none, which is what an unowned chunk answers.
		var restore = CoWorldServer.installInputWiringForTest(path, asked -> Optional.empty(),
			session -> SESSION.equals(session) ? player : null, drops);
		boolean appliedHere;
		boolean sequenced;
		int owed;
		try {
			player.gameMode.destroyBlock(slot);
			appliedHere = !level.getBlockState(slot).is(Blocks.STONE);
			sequenced = path.predicted(SESSION, dimension, slot);
			owed = drops.size();
		} finally {
			restore.run();
			player.discard();
		}

		helper.assertTrue(appliedHere, "the break was not applied by the real server, so an unowned chunk did not behave as it does today");
		helper.assertTrue(!sequenced, "the break was sequenced for an owner although no child owns the chunk");
		helper.assertTrue(owed == 0, "an unowned chunk's break recorded a drop the owner owes: " + owed);
		helper.succeed();
	}

	/** An interior slot of the structure's chunk, so the write cannot fall on a chunk edge. */
	private static BlockPos interior(GameTestHelper helper, int x, int z) {
		var origin = helper.absolutePos(new BlockPos(0, 1, 0));
		var position = new BlockPos(origin.getX() + x, origin.getY() + 1, origin.getZ() + z);
		var chunk = new ChunkPos(position.getX() >> 4, position.getZ() >> 4);
		helper.getLevel().getChunk(chunk.x(), chunk.z());
		return position;
	}
}
