package gladiatorsarius.coworld.common.mixin;

import gladiatorsarius.coworld.common.hash.OneShotAccess;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.behavior.SetHiddenState;
import org.apache.commons.lang3.mutable.MutableInt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

@Mixin(SetHiddenState.class)
abstract class SetHiddenStateMixin {
	@Inject(method = "create", at = @At("RETURN"), locals = LocalCapture.CAPTURE_FAILHARD)
	private static void coworld$bindHiddenTicks(int seconds, int closeEnoughDist,
		CallbackInfoReturnable<BehaviorControl<LivingEntity>> cir, int stayHiddenTicks, MutableInt ticksHidden) {
		((OneShotAccess) cir.getReturnValue()).coworld$bindHiddenTicks(ticksHidden);
	}
}
