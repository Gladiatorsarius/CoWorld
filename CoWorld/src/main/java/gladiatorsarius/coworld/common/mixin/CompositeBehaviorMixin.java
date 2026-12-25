package gladiatorsarius.coworld.common.mixin;

import gladiatorsarius.coworld.common.hash.CompositeBehaviorAccess;
import net.minecraft.world.entity.ai.behavior.GateBehavior;
import net.minecraft.world.entity.ai.behavior.ShufflingList;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(GateBehavior.class)
abstract class CompositeBehaviorMixin implements CompositeBehaviorAccess {
	@Shadow @Final private ShufflingList<?> behaviors;
	@Unique private List<?> coworld$initialBehaviorOrder;

	// Site 10. Assign stable child positions before vanilla shuffles the backing entries.
	@Inject(method = "<init>", at = @At("RETURN"))
	private void coworld$rememberChildOrder(CallbackInfo ci) {
		coworld$initialBehaviorOrder = behaviors.stream().toList();
	}

	@Override
	public List<?> coworld$initialBehaviorOrder() {
		return coworld$initialBehaviorOrder;
	}
}
