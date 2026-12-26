package gladiatorsarius.coworld.validation.mixin;

import gladiatorsarius.coworld.validation.NativeChunkCaptureTest;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelChunkSection.class)
abstract class ResidentBiomeFillFault {
	@Inject(method = "fillBiomesFromNoise(Lnet/minecraft/world/level/biome/BiomeResolver;III)V", at = @At("RETURN"), require = 1)
	private void coworldFixtureAfterBiomeFill(BiomeResolver resolver, int x, int y, int z, CallbackInfo ci) {
		NativeChunkCaptureTest.afterBiomeFill((LevelChunkSection) (Object) this);
	}
}
