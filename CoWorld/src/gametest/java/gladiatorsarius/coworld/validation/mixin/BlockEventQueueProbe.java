package gladiatorsarius.coworld.validation.mixin;

import gladiatorsarius.coworld.validation.NativeChunkCaptureTest;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockEventData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerLevel.class)
public abstract class BlockEventQueueProbe {
	@Inject(method = "doBlockEvent", at = @At("RETURN"), require = 1)
	private void coworldFixtureAfterDoBlockEvent(BlockEventData event, CallbackInfoReturnable<Boolean> ci) {
		NativeChunkCaptureTest.afterBlockEvent((ServerLevel) (Object) this, event, ci.getReturnValueZ());
	}
}
