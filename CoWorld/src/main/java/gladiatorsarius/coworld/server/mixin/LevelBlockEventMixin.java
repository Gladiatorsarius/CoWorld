package gladiatorsarius.coworld.server.mixin;

import gladiatorsarius.coworld.server.redstone.capture.BandChangeTrigger;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Reports a block event at a cell to the border band trigger, for shapes that change without a state. */
@Mixin(Level.class)
public final class LevelBlockEventMixin {
	@Inject(method = "blockEvent", at = @At("HEAD"))
	private void coworld$bandBlockEvent(BlockPos pos, Block block, int id, int param, CallbackInfo ci) {
		Level level = (Level) (Object) this;
		BandChangeTrigger.onBlockEvent(level, pos);
	}
}
