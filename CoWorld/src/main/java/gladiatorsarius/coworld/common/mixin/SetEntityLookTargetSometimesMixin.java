package gladiatorsarius.coworld.common.mixin;

import gladiatorsarius.coworld.common.hash.OneShotAccess;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.behavior.SetEntityLookTargetSometimes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

import java.util.function.Predicate;

@Mixin(SetEntityLookTargetSometimes.class)
abstract class SetEntityLookTargetSometimesMixin {
	// Site 10. Retain the same ticker referenced by the returned trigger.
	@Inject(method = "create(FLnet/minecraft/util/valueproviders/UniformInt;Ljava/util/function/Predicate;)Lnet/minecraft/world/entity/ai/behavior/BehaviorControl;",
		at = @At("RETURN"), locals = LocalCapture.CAPTURE_FAILHARD)
	private static void coworld$bindTicker(float distance, UniformInt interval, Predicate<LivingEntity> filter,
		CallbackInfoReturnable<BehaviorControl<LivingEntity>> result, float distanceSquared,
		SetEntityLookTargetSometimes.Ticker ticker) {
		((OneShotAccess) result.getReturnValue()).coworld$bindLookTicker(ticker);
	}
}
