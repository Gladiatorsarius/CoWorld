package gladiatorsarius.coworld.common.mixin;

import gladiatorsarius.coworld.common.hash.OneShotAccess;
import net.minecraft.world.entity.ai.behavior.OneShot;
import net.minecraft.world.entity.ai.behavior.SetEntityLookTarget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SetEntityLookTarget.class)
abstract class SetEntityLookTargetMixin {
	// Site 10. Identify the factory without inspecting the returned trigger closure.
	@Inject(method = "create(Ljava/util/function/Predicate;F)Lnet/minecraft/world/entity/ai/behavior/OneShot;", at = @At("RETURN"))
	private static void coworld$identifyBehavior(CallbackInfoReturnable<OneShot<?>> cir) {
		((OneShotAccess) cir.getReturnValue()).coworld$bindOneShot("entity_look_target", null);
	}
}
