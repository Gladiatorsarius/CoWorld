package gladiatorsarius.coworld.validation.mixin;

import java.util.Set;
import net.minecraft.world.ticks.LevelChunkTicks;
import net.minecraft.world.ticks.ScheduledTick;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LevelChunkTicks.class)
public interface QueueDedupProbe {
	@Accessor("ticksPerPosition")
	Set<ScheduledTick<?>> coworldFixtureDedup();
}
