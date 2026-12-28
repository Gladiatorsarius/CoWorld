package gladiatorsarius.coworld.server.mixin;

import gladiatorsarius.coworld.server.sync.ServerChunkMarks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Reports a block entity's own change to the snapshot change marks.
 *
 * <p>An inventory, a sign's text or a comparator's output changes a chunk's canonical state without touching a block
 * state, so the block-state hook cannot see it. There are two entry points and both matter: the instance
 * {@code setChanged()} a block entity calls on itself, and the static
 * {@code setChanged(Level, BlockPos, BlockState)} that containers call when their contents change - a chest insert goes
 * through the static one, which does not call the instance method at all. A block entity that is not in a level, or is
 * in a client level, marks nothing.
 */
@Mixin(BlockEntity.class)
public final class BlockEntitySetChangedMixin {
	@Inject(method = "setChanged", at = @At("RETURN"))
	private void coworld$markBlockEntityChanged(CallbackInfo ci) {
		BlockEntity self = (BlockEntity) (Object) this;
		Level level = self.getLevel();
		if (level == null || level.isClientSide()) return;
		ServerChunkMarks.onBlockEntityChanged(level.dimension().identifier(), self.getBlockPos());
	}

	/**
	 * The container path: a chest, a hopper or a furnace changing its contents marks its chunk here, because vanilla's
	 * static helper does not go through the instance method above.
	 */
	@Inject(method = "setChanged(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)V",
		at = @At("RETURN"))
	private static void coworld$markContainerChanged(Level level, BlockPos pos, BlockState state, CallbackInfo ci) {
		if (level == null || level.isClientSide()) return;
		ServerChunkMarks.onBlockEntityChanged(level.dimension().identifier(), pos);
	}
}
