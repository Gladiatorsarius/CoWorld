package gladiatorsarius.coworld.validation.mixin;

import gladiatorsarius.coworld.validation.NativeChunkCaptureTest;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BlockEntity.class)
abstract class BlockEntitySaveFault {
	@Inject(method = "saveWithFullMetadata(Lnet/minecraft/world/level/storage/ValueOutput;)V", at = @At("RETURN"), require = 1)
	private void coworldFixtureAfterSave(ValueOutput output, CallbackInfo ci) {
		NativeChunkCaptureTest.afterBlockEntitySave((BlockEntity) (Object) this, output);
	}
}
