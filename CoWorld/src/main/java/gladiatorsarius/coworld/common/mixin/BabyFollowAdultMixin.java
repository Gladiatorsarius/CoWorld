package gladiatorsarius.coworld.common.mixin;

import gladiatorsarius.coworld.common.hash.OneShotAccess;
import net.minecraft.world.entity.ai.behavior.OneShot;
import net.minecraft.world.entity.ai.behavior.BabyFollowAdult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BabyFollowAdult.class)
abstract class BabyFollowAdultMixin {
	// Site 10. Identify the factory without inspecting the returned trigger closure.
	@Inject(method = "create(Lnet/minecraft/util/valueproviders/UniformInt;Ljava/util/function/Function;Lnet/minecraft/world/entity/ai/memory/MemoryModuleType;Z)Lnet/minecraft/world/entity/ai/behavior/OneShot;", at = @At("RETURN"))
	private static void coworld$identifyBehavior(CallbackInfoReturnable<OneShot<?>> cir) {
		((OneShotAccess) cir.getReturnValue()).coworld$bindOneShot("baby_follow_adult", null);
	}
}
