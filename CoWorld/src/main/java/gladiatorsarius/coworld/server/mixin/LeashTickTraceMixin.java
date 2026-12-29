package gladiatorsarius.coworld.server.mixin;

import gladiatorsarius.coworld.server.entity.LeashTickTrace;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Leashable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Temporary diagnosis: says what the level's leash tick saw and left behind for a member a game test is watching.
 *
 * <p>Delete with {@link LeashTickTrace} when the drop is explained.
 */
@Mixin(Leashable.class)
public interface LeashTickTraceMixin {
	@Inject(method = "tickLeash", at = @At("HEAD"))
	private static void coworld$beforeLeashTick(ServerLevel level, Entity entity, CallbackInfo ci) {
		LeashTickTrace.before(entity);
	}

	@Inject(method = "tickLeash", at = @At("RETURN"))
	private static void coworld$afterLeashTick(ServerLevel level, Entity entity, CallbackInfo ci) {
		LeashTickTrace.after(entity);
	}
}
