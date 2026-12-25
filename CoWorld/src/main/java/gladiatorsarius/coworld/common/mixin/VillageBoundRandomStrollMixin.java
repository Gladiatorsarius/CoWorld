package gladiatorsarius.coworld.common.mixin;

import gladiatorsarius.coworld.common.hash.OneShotAccess;
import net.minecraft.world.entity.ai.behavior.VillageBoundRandomStroll;
import net.minecraft.world.entity.ai.behavior.OneShot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(VillageBoundRandomStroll.class)
abstract class VillageBoundRandomStrollMixin {
	// Site 10: vanilla retains no mutable factory state for this one-shot.
	@Inject(method = "create(FII)Lnet/minecraft/world/entity/ai/behavior/OneShot;", at = @At("RETURN"))
	private static void coworld$identifyBehavior(CallbackInfoReturnable<OneShot<?>> cir) {
		((OneShotAccess) cir.getReturnValue()).coworld$bindOneShot("village_random_stroll", null);
	}
}
