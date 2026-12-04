package gladiatorsarius.coworld.common.mixin;

import gladiatorsarius.coworld.common.hash.TriggerGateAccess;
import net.minecraft.world.entity.ai.behavior.GateBehavior;
import net.minecraft.world.entity.ai.behavior.OneShot;
import net.minecraft.world.entity.ai.behavior.ShufflingList;
import net.minecraft.world.entity.ai.behavior.TriggerGate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

import java.util.List;

@Mixin(TriggerGate.class)
abstract class TriggerGateMixin {
	// Site 10. The returned trigger retains this exact shuffle list.
	@Inject(method = "triggerGate", at = @At("RETURN"), locals = LocalCapture.CAPTURE_FAILHARD)
	private static void coworld$bindTriggerGate(List<?> triggers, GateBehavior.OrderPolicy ordering,
		GateBehavior.RunningPolicy running, CallbackInfoReturnable<OneShot<?>> cir, ShufflingList<?> list) {
		((TriggerGateAccess) cir.getReturnValue()).coworld$bindTriggerGate(list);
	}
}
