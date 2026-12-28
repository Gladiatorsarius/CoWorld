package gladiatorsarius.coworld.server.mixin;

import gladiatorsarius.coworld.server.sync.ServerChunkMarks;
import net.minecraft.world.ticks.ScheduledTick;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Reports a scheduled block or fluid tick to the snapshot change marks.
 *
 * <p>A scheduled tick changes a chunk's canonical state - the canonical form carries the chunk's scheduled ticks -
 * without any block state or block entity change. Every schedule the level makes passes through this one method, and
 * the container it passes through is registered against its dimension when the level is created, because the container
 * itself knows no dimension. A container that is not registered marks nothing.
 */
@Mixin(targets = "net.minecraft.world.ticks.LevelTicks")
public final class LevelTicksMixin {
	@Inject(method = "schedule(Lnet/minecraft/world/ticks/ScheduledTick;)V", at = @At("HEAD"))
	private void coworld$markScheduledTick(ScheduledTick<?> tick, CallbackInfo ci) {
		ServerChunkMarks.onScheduledTick(this, tick.pos());
	}
}
