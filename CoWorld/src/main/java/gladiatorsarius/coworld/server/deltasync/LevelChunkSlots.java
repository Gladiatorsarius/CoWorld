package gladiatorsarius.coworld.server.deltasync;

import gladiatorsarius.coworld.common.hash.PlainSlotState;
import gladiatorsarius.coworld.server.deltasync.ServerChunkInstall.Refusal;
import gladiatorsarius.coworld.server.deltasync.ServerChunkInstall.Refused;
import gladiatorsarius.coworld.server.deltasync.ServerChunkInstall.Write;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.Objects;

/**
 * The live half of {@link ServerChunkInstall}: one record's slot in the real server's own level.
 *
 * <p>The write is silent on purpose. The real server is not the owner, so it must not fire neighbour updates,
 * schedule ticks, wake block entities or run redstone for a chunk a child simulates; a section write with the chunk
 * marked unsaved changes the authoritative stored copy and nothing else. {@link PlainSlotState} already refuses the
 * states whose change would need more than that one write, so what this class writes is the whole effect.
 *
 * <p>Every refusal is a fact about the live level: no level for the dimension, a chunk that is not loaded, a level
 * handling a tick, a state this registry does not know, a change needing more than one write, or a slot that does not
 * hold the state the record says it held. Each one refuses the cycle whole, in {@link ServerChunkInstall}.
 *
 * <p>Server thread only.
 */
public final class LevelChunkSlots implements ServerChunkInstall.Slots {
	/** The level one dimension's chunks live in, or null when this server does not have that dimension. */
	@FunctionalInterface
	public interface Levels {
		ServerLevel level(Identifier dimension);
	}

	private final Levels levels;

	public LevelChunkSlots(Levels levels) {
		this.levels = Objects.requireNonNull(levels, "levels");
	}

	@Override
	public void write(Write write) {
		var dimension = Identifier.parse(write.chunk().dimension());
		var level = levels.level(dimension);
		if (level == null) throw new Refused(Refusal.NO_LEVEL, dimension.toString());
		if (!level.getServer().isSameThread() || level.isHandlingTick()) {
			throw new Refused(Refusal.LEVEL_TICKING, dimension.toString());
		}
		var position = write.position();
		if (level.isOutsideBuildHeight(position)) throw new Refused(Refusal.OUTSIDE_CHUNK, position.toString());
		var chunk = level.getChunkSource().getChunkNow(position.getX() >> 4, position.getZ() >> 4);
		if (chunk == null || chunk.getClass() != LevelChunk.class) {
			throw new Refused(Refusal.CHUNK_NOT_LOADED, position.toString());
		}
		var blocks = level.registryAccess().lookupOrThrow(Registries.BLOCK);
		var from = parse(write.from(), blocks);
		var to = parse(write.to(), blocks);
		try {
			PlainSlotState.requirePair(from, to);
		} catch (IllegalArgumentException notOneWrite) {
			throw new Refused(Refusal.NOT_ONE_WRITE, notOneWrite.getMessage());
		}
		if (chunk.getBlockState(position) != from) throw new Refused(Refusal.STATE_MISMATCH, position.toString());
		section(chunk, position).setBlockState(local(position, 0), local(position, 1), local(position, 2), to);
		if (chunk.getBlockState(position) != to) {
			throw new Refused(Refusal.STATE_MISMATCH, "write did not take at " + position);
		}
		chunk.markUnsaved();
	}

	@Override
	public void restore(Write write) {
		var dimension = Identifier.parse(write.chunk().dimension());
		var level = levels.level(dimension);
		if (level == null) return;
		var position = write.position();
		var chunk = level.getChunkSource().getChunkNow(position.getX() >> 4, position.getZ() >> 4);
		if (chunk == null || chunk.getClass() != LevelChunk.class) return;
		var blocks = level.registryAccess().lookupOrThrow(Registries.BLOCK);
		var from = parse(write.from(), blocks);
		if (chunk.getBlockState(position) != parse(write.to(), blocks)) return;
		section(chunk, position).setBlockState(local(position, 0), local(position, 1), local(position, 2), from);
		chunk.markUnsaved();
	}

	private static net.minecraft.world.level.chunk.LevelChunkSection section(LevelChunk chunk, BlockPos position) {
		return chunk.getSection(chunk.getSectionIndex(position.getY()));
	}

	private static int local(BlockPos position, int axis) {
		return switch (axis) {
			case 0 -> position.getX() & 15;
			case 1 -> position.getY() & 15;
			default -> position.getZ() & 15;
		};
	}

	private static BlockState parse(PlainSlotState state, net.minecraft.core.HolderLookup<Block> blocks) {
		try {
			return state.parse(blocks);
		} catch (IllegalArgumentException unknown) {
			throw new Refused(Refusal.UNKNOWN_STATE, state.id());
		}
	}

	/** The level key one dimension identifier names. */
	public static ResourceKey<Level> key(Identifier dimension) {
		return ResourceKey.create(Registries.DIMENSION, dimension);
	}
}
