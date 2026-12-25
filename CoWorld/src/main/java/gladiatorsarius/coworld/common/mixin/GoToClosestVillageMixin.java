package gladiatorsarius.coworld.common.mixin;

import gladiatorsarius.coworld.common.hash.OneShotAccess;
import net.minecraft.world.entity.ai.behavior.GoToClosestVillage;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GoToClosestVillage.class)
abstract class GoToClosestVillageMixin {
	// Site 10: vanilla retains no mutable factory state for this one-shot.
	@Inject(method = "create", at = @At("RETURN"))
	private static void coworld$identifyBehavior(CallbackInfoReturnable<BehaviorControl<?>> cir) {
		((OneShotAccess) cir.getReturnValue()).coworld$bindOneShot("go_to_closest_village", null);
	}
}
