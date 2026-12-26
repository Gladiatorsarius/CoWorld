package gladiatorsarius.coworld.validation.mixin;

import gladiatorsarius.coworld.validation.NativeChunkCaptureTest;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelChunkSection.class)
abstract class ResidentBlockSetterFault {
	@Inject(method = "setBlockState(IIILnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/world/level/block/state/BlockState;",
		at = @At("RETURN"), require = 1)
	private void coworldFixtureAfterBlockSetter(int x, int y, int z, BlockState state,
			CallbackInfoReturnable<BlockState> cir) {
		NativeChunkCaptureTest.afterNativeBlockSetter((LevelChunkSection) (Object) this, x, y, z, state);
	}
}
