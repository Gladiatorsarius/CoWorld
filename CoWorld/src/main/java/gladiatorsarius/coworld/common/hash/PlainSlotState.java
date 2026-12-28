package gladiatorsarius.coworld.common.hash;

import net.minecraft.core.HolderLookup;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Objects;

/**
 * One plain block state a resident single-slot change may carry, and the pairs that may be carried at all.
 *
 * <p>A single block write is only a single block write when nothing else has to follow it. A state that owns a block
 * entity, a state that emits light, and a change that moves the block between the solid and non-solid classes the
 * heightmap is built from each need work this lane does not do, so they are refused here rather than applied and
 * silently left wrong. That keeps the apply side's promise: what it writes is the whole effect of the change.
 *
 * <p>The state travels as its canonical string - the same form the parser reads back - so the payload names a state
 * and not an ordinal, and an unknown state is refused on the far side instead of resolving to something else.
 *
 * <p>This is a shape check, not a proof: it does not establish that the change happened, that the digest covers the
 * producer's result, or that a receiver may apply it.
 */
public record PlainSlotState(String id) {
	public PlainSlotState {
		if (id == null || id.isEmpty() || id.length() > ResidentChangeRecord.MAX_STATE_CHARS) {
			throw new IllegalArgumentException("invalid plain slot state");
		}
	}

	/** The plain state this state can be carried as, refusing one whose change would need more than one write. */
	public static PlainSlotState of(BlockState state) {
		Objects.requireNonNull(state, "state");
		requirePlain(state);
		return new PlainSlotState(net.minecraft.commands.arguments.blocks.BlockStateParser.serialize(state));
	}

	/**
	 * Whether a change from one state to another is a single block write: both states plain, and the heightmap class
	 * unchanged.
	 */
	public static void requirePair(BlockState from, BlockState to) {
		Objects.requireNonNull(from, "from");
		Objects.requireNonNull(to, "to");
		if (from == to) throw new IllegalArgumentException("a change needs two different states");
		requirePlain(from);
		requirePlain(to);
		if (from.isSolidRender() != to.isSolidRender()) {
			throw new IllegalArgumentException("a change across the heightmap classes is not one block write");
		}
	}

	/** The state this id names, parsed against the block registry. An unknown state is refused, not defaulted. */
	public BlockState parse(HolderLookup<Block> blocks) {
		try {
			return net.minecraft.commands.arguments.blocks.BlockStateParser.parseForBlock(blocks, id, false)
				.blockState();
		} catch (com.mojang.brigadier.exceptions.CommandSyntaxException unknown) {
			throw new IllegalArgumentException("unknown block state: " + id, unknown);
		}
	}

	private static void requirePlain(BlockState state) {
		if (state.hasBlockEntity()) {
			throw new IllegalArgumentException("a block entity state is not one block write: " + state);
		}
		if (state.getLightEmission() > 0) {
			throw new IllegalArgumentException("a light-emitting state needs a light update: " + state);
		}
	}
}
