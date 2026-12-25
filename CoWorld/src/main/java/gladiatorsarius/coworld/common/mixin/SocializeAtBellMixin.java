package gladiatorsarius.coworld.common.mixin;

import gladiatorsarius.coworld.common.hash.OneShotAccess;
import net.minecraft.world.entity.ai.behavior.SocializeAtBell;
import net.minecraft.world.entity.ai.behavior.OneShot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SocializeAtBell.class)
abstract class SocializeAtBellMixin {
	// Site 10: vanilla retains no mutable factory state for this one-shot.
	@Inject(method = "create", at = @At("RETURN"))
	private static void coworld$identifyBehavior(CallbackInfoReturnable<OneShot<?>> cir) {
		((OneShotAccess) cir.getReturnValue()).coworld$bindOneShot("socialize_at_bell", null);
	}
}
