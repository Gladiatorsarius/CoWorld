package gladiatorsarius.coworld.common.mixin;

import gladiatorsarius.coworld.common.hash.OneShotAccess;
import net.minecraft.world.entity.ai.behavior.OneShot;
import net.minecraft.world.entity.ai.behavior.declarative.BehaviorBuilder;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.piglin.PiglinAi;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.function.Predicate;

@Mixin(PiglinAi.class)
abstract class PiglinAiMixin {
	// Site 10: the sole conditional walk in this factory. The wrapped action runs as a trigger.
	@Redirect(method = "createIdleMovementBehaviors", at = @At(value = "INVOKE", target =
		"Lnet/minecraft/world/entity/ai/behavior/declarative/BehaviorBuilder;triggerIf(Ljava/util/function/Predicate;Lnet/minecraft/world/entity/ai/behavior/OneShot;)Lnet/minecraft/world/entity/ai/behavior/OneShot;"), allow = 1)
	private static OneShot<Piglin> coworld$identifyConditionalWalk(Predicate<Piglin> condition, OneShot<? super Piglin> action) {
		OneShot<Piglin> result = BehaviorBuilder.triggerIf(condition, action);
		((OneShotAccess) result).coworld$bindOneShot("piglin_conditional_walk", null);
		return result;
	}
}
