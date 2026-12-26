package gladiatorsarius.coworld.validation.mixin;

import gladiatorsarius.coworld.validation.NativeChunkCaptureTest;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelChunk.class)
abstract class QueueRegistrationProbe {
	@Inject(method = "registerTickContainerInLevel", at = @At("RETURN"), require = 1)
	private void coworldFixtureAfterRegister(ServerLevel level, CallbackInfo ci) {
		NativeChunkCaptureTest.afterQueueRegistration((LevelChunk) (Object) this);
	}
}
