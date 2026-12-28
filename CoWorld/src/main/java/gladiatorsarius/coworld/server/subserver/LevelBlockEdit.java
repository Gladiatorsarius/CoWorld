package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.protocol.InputPackets;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;

import java.util.Objects;

/**
 * Where an applied input's block update actually lands: one block state in one owned chunk of the child's level.
 *
 * <p>This is the {@link SubServerInputLane.WorldEdit} the child uses, and it keeps the lane's fail-closed shape. The
 * position must fall inside the lane's own chunk, so a delivery can never edit a neighbour. The level must exist for
 * the delivery's dimension, the chunk must be loaded, and the level must not be handling a tick, because the lane
 * applies at a completed boundary and a write in the middle of a tick would change a chunk the tick is still using.
 * The state is parsed from its canonical string, so an unknown block, property or value is an exception here rather
 * than a silent default.
 *
 * <p>The write goes through the level, so the chunk's own change notification and version bookkeeping see it. A write
 * that changes nothing is not a failure: an owner may apply a state the chunk already has, and the sequencer has
 * already counted it.
 *
 * <p>Server thread only. The caller owns the tick boundary and the pause around it, and nothing here proves that the
 * write matches what the real server expects.
 */
public final class LevelBlockEdit implements SubServerInputLane.WorldEdit {
	/** The child's levels, by dimension, so the edit never guesses which level a delivery belongs to. */
	public interface Levels {
		ServerLevel level(Identifier dimension);
	}

	private final Levels levels;

	public LevelBlockEdit(Levels levels) {
		this.levels = Objects.requireNonNull(levels, "levels");
	}

	@Override
	public void setBlock(ChunkHashComparer.ChunkKey chunk, InputPackets.BlockUpdate update) {
		Objects.requireNonNull(chunk, "chunk");
		Objects.requireNonNull(update, "update");
		BlockPos position = new BlockPos(update.x(), update.y(), update.z());
		requireInside(chunk, position);
		ServerLevel level = levels.level(chunk.dimension());
		if (level == null) throw new IllegalArgumentException("no level for " + chunk.dimension());
		if (level.isHandlingTick()) throw new IllegalStateException("block edit during a running tick");
		if (level.getChunkSource().getChunkNow(chunk.position().x(), chunk.position().z()) == null) {
			throw new IllegalStateException("chunk is not loaded");
		}
		level.setBlock(position, update.parseState(BuiltInRegistries.BLOCK), Block.UPDATE_ALL);
	}

	/** A position outside the lane's own chunk is refused before any level is touched. */
	static void requireInside(ChunkHashComparer.ChunkKey chunk, BlockPos position) {
		if ((position.getX() >> 4) != chunk.position().x() || (position.getZ() >> 4) != chunk.position().z()) {
			throw new IllegalArgumentException("position outside the target chunk");
		}
	}
}
