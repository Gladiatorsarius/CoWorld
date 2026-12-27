package gladiatorsarius.coworld.server.mixin;

import gladiatorsarius.coworld.server.redstone.capture.BandChangeTrigger;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Reports a block state change in a resident chunk to the border band trigger. */
@Mixin(LevelChunk.class)
public final class LevelChunkSetBlockStateMixin {
	/**
	 * The method answers the previous state, or null when nothing changed, so the return value is the whole
	 * change test and no band is marked for a write that did not alter the chunk.
	 */
	@Inject(method = "setBlockState", at = @At("RETURN"))
	private void coworld$bandStateChanged(BlockPos pos, BlockState state, int flags,
										  CallbackInfoReturnable<BlockState> cir) {
		LevelChunk chunk = (LevelChunk) (Object) this;
		BandChangeTrigger.onStateChanged(chunk, pos, cir.getReturnValue() != null);
	}
}
