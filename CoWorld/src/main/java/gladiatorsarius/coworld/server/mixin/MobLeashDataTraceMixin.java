package gladiatorsarius.coworld.server.mixin;

import gladiatorsarius.coworld.server.entity.LeashTickTrace;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Temporary diagnosis: names the caller that clears a watched member's leash.
 *
 * <p>Delete with {@link LeashTickTrace} when the drop is explained.
 */
@Mixin(Mob.class)
public abstract class MobLeashDataTraceMixin {
	@Inject(method = "setLeashData", at = @At("HEAD"))
	private void coworld$traceCleared(Leashable.LeashData data, CallbackInfo ci) {
		LeashTickTrace.cleared((Mob) (Object) this, data);
	}
}
