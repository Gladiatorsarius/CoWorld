package gladiatorsarius.coworld.server.mixin;

import gladiatorsarius.coworld.server.redstone.capture.BandChangeTrigger;
import gladiatorsarius.coworld.server.sync.ServerChunkMarks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Reports a block state change in a resident chunk to the border band trigger and to the snapshot change marks.
 *
 * <p>Both want the same event and the same test: the method answers the previous state, or null when nothing changed.
 */
@Mixin(LevelChunk.class)
public final class LevelChunkSetBlockStateMixin {
	/**
	 * A write a player action caused on a chunk a child owns does not land on the real server: the action leaves as
	 * that owner's sequenced input, and this server answers "nothing changed" exactly as it would for a write that
	 * changed nothing. Everything else - an unowned chunk, a write no player action caused, and every write when the
	 * server has not been configured to forward player actions - takes the ordinary path untouched.
	 */
	@Inject(method = "setBlockState", at = @At("HEAD"), cancellable = true)
	private void coworld$forwardPlayerAction(BlockPos pos, BlockState state, int flags,
			CallbackInfoReturnable<BlockState> cir) {
		LevelChunk chunk = (LevelChunk) (Object) this;
		if (!gladiatorsarius.coworld.server.deltasync.PlayerInputAction.active()) return;
		if (gladiatorsarius.coworld.server.CoWorldServer.forwardPlayerAction(
				chunk.getLevel().dimension().identifier(), pos, chunk.getBlockState(pos), state)) {
			cir.setReturnValue(null);
		}
	}

	/**
	 * The method answers the previous state, or null when nothing changed, so the return value is the whole
	 * change test and no band is marked for a write that did not alter the chunk.
	 */
	@Inject(method = "setBlockState", at = @At("RETURN"))
	private void coworld$bandStateChanged(BlockPos pos, BlockState state, int flags,
										  CallbackInfoReturnable<BlockState> cir) {
		LevelChunk chunk = (LevelChunk) (Object) this;
		boolean changed = cir.getReturnValue() != null;
		BandChangeTrigger.onStateChanged(chunk, pos, changed);
		if (changed) {
			ServerChunkMarks.onBlockStateChanged(chunk.getLevel().dimension().identifier(), pos);
		}
	}
}
