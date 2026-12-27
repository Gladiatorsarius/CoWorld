package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.protocol.InputPackets;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.subserver.LevelBlockEdit;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;

import java.util.concurrent.atomic.AtomicReference;

/**
 * The child's block edit against a real chunk.
 *
 * <p>A unit test cannot reach this: the write needs a live level, a loaded chunk and a real block state, and the edit
 * refuses to run while the level is handling a tick. Every case therefore does its work inside the end-of-tick event,
 * which is the boundary the lane applies at.
 */
public final class LevelBlockEditGameTest {
	private static LevelBlockEdit editFor(GameTestHelper helper) {
		return new LevelBlockEdit(dimension -> helper.getLevel());
	}

	private static ChunkHashComparer.ChunkKey chunkOf(BlockPos position) {
		return new ChunkHashComparer.ChunkKey(helperDimension(), new ChunkPos(position.getX() >> 4,
			position.getZ() >> 4));
	}

	private static net.minecraft.resources.Identifier helperDimension() {
		return net.minecraft.resources.Identifier.fromNamespaceAndPath("minecraft", "overworld");
	}

	@GameTest
	public void aBlockUpdateWritesThroughTheLevel(GameTestHelper helper) {
		var position = helper.absolutePos(new BlockPos(2, 1, 2));
		var chunk = chunkOf(position);
		var result = new AtomicReference<Throwable>();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (result.get() != null) return;
			try {
				editFor(helper).setBlock(chunk, new InputPackets.BlockUpdate(position.getX(), position.getY(),
					position.getZ(), "minecraft:stone"));
			} catch (Throwable refused) {
				result.set(refused);
			}
		});

		helper.runAfterDelay(4, () -> {
			helper.assertTrue(result.get() == null, "the edit was refused: " + result.get());
			helper.assertTrue(helper.getLevel().getBlockState(position).is(Blocks.STONE),
				"the block did not change");
			helper.succeed();
		});
	}

	@GameTest
	public void aStateThatDoesNotParseIsRefused(GameTestHelper helper) {
		var position = helper.absolutePos(new BlockPos(3, 1, 3));
		var chunk = chunkOf(position);
		var refused = new AtomicReference<Throwable>();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (refused.get() != null) return;
			try {
				editFor(helper).setBlock(chunk, new InputPackets.BlockUpdate(position.getX(), position.getY(),
					position.getZ(), "minecraft:not_a_block"));
			} catch (RuntimeException expected) {
				refused.set(expected);
			}
		});

		helper.runAfterDelay(4, () -> {
			helper.assertTrue(refused.get() != null, "an unparseable state was accepted");
			helper.succeed();
		});
	}

	@GameTest
	public void aPositionInAnotherChunkIsRefused(GameTestHelper helper) {
		var position = helper.absolutePos(new BlockPos(4, 1, 4));
		var elsewhere = new ChunkHashComparer.ChunkKey(helperDimension(),
			new ChunkPos((position.getX() >> 4) + 1, position.getZ() >> 4));
		var refused = new AtomicReference<Throwable>();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (refused.get() != null) return;
			try {
				editFor(helper).setBlock(elsewhere, new InputPackets.BlockUpdate(position.getX(), position.getY(),
					position.getZ(), "minecraft:stone"));
			} catch (RuntimeException expected) {
				refused.set(expected);
			}
		});

		helper.runAfterDelay(4, () -> {
			helper.assertTrue(refused.get() != null, "an out-of-chunk position was accepted");
			helper.assertFalse(helper.getLevel().getBlockState(position).is(Blocks.STONE),
				"the refused edit still changed the chunk");
			helper.succeed();
		});
	}
}
