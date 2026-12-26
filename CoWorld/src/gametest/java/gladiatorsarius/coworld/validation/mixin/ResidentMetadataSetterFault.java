package gladiatorsarius.coworld.validation.mixin;

import gladiatorsarius.coworld.validation.NativeChunkCaptureTest;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChunkAccess.class)
abstract class ResidentMetadataSetterFault {
	@Inject(method = "setInhabitedTime(J)V", at = @At("RETURN"), require = 1)
	private void coworldFixtureAfterInhabitedTime(long time, CallbackInfo ci) {
		NativeChunkCaptureTest.afterInhabitedTime((ChunkAccess) (Object) this);
	}
}
