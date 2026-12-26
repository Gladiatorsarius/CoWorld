package gladiatorsarius.coworld.validation.mixin;

import gladiatorsarius.coworld.validation.NativeChunkCaptureTest;
import net.minecraft.world.level.lighting.LayerLightSectionStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LayerLightSectionStorage.class)
abstract class NativeLightReconciliationProbe {
	@Inject(method = "markNewInconsistencies", at = @At("HEAD"))
	private void coworld$atNativeReconciliation(CallbackInfo ci) {
		NativeChunkCaptureTest.atNativeReconciliation((LayerLightSectionStorage<?>) (Object) this);
	}
}
