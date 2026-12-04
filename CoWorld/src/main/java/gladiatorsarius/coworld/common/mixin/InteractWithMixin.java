package gladiatorsarius.coworld.common.mixin;

import gladiatorsarius.coworld.common.hash.OneShotAccess;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.behavior.InteractWith;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(InteractWith.class)
abstract class InteractWithMixin {
	// Site 10. Identify this audited factory without treating all BehaviorBuilder triggers alike.
	@Inject(method = "of(Lnet/minecraft/world/entity/EntityType;ILjava/util/function/Predicate;Ljava/util/function/Predicate;Lnet/minecraft/world/entity/ai/memory/MemoryModuleType;FI)Lnet/minecraft/world/entity/ai/behavior/BehaviorControl;",
		at = @At("RETURN"))
	private static void coworld$identifyInteraction(CallbackInfoReturnable<BehaviorControl<?>> cir) {
		((OneShotAccess) cir.getReturnValue()).coworld$bindOneShot("interact_with", null);
	}
}
