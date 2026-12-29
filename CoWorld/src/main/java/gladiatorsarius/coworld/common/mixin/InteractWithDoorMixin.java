package gladiatorsarius.coworld.common.mixin;

import gladiatorsarius.coworld.common.hash.OneShotAccess;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.behavior.InteractWithDoor;
import net.minecraft.world.level.pathfinder.Node;
import org.apache.commons.lang3.mutable.MutableInt;
import org.apache.commons.lang3.mutable.MutableObject;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

@Mixin(InteractWithDoor.class)
abstract class InteractWithDoorMixin {
	// Site 10. The interact_with_door one-shot keeps its remaining cooldown and last checked node in the behavior
	// instance, which vanilla does not save. adapter.md names the kind, not this class, so the mapping is inferred.
	@Inject(method = "create", at = @At("RETURN"), locals = LocalCapture.CAPTURE_FAILHARD)
	private static void coworld$bindDoorInteraction(CallbackInfoReturnable<BehaviorControl<LivingEntity>> cir,
		MutableObject<Node> lastNode, MutableInt cooldown) {
		((OneShotAccess) cir.getReturnValue()).coworld$bindDoorInteraction(lastNode, cooldown);
	}
}
