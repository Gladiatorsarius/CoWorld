package gladiatorsarius.coworld.validation.mixin;

import gladiatorsarius.coworld.common.hash.ChunkSnapshotCapture;
import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.validation.NativeChunkCaptureTest;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(value = ChunkSnapshotCapture.class, remap = false)
abstract class ResidentBaselineReadFault {
	@Inject(method = "captureAtTickTail", at = @At("HEAD"), require = 1)
	private static void coworldFixtureBeforeRead(ServerLevel level, LevelChunk chunk, long tick,
			List<? extends Entity> entities, RngCapture.Partitions partitions, CallbackInfoReturnable<byte[]> cir) {
		NativeChunkCaptureTest.beforeResidentSnapshotRead(level, chunk);
	}
}
