package gladiatorsarius.coworld.validation.mixin;

import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Level.class)
public interface ScheduledRngLevelFixture {
	@Accessor("subTickCount")
	long coworld$currentSubTickCount();

	@Accessor("subTickCount")
	void coworld$setSubTickCount(long count);

	@Accessor("skyDarken")
	int coworld$skyDarken();

	@Accessor("skyDarken")
	void coworld$setSkyDarken(int amount);
}
