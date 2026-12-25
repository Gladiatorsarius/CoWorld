package gladiatorsarius.coworld.common.mixin;

import gladiatorsarius.coworld.common.hash.OneShotAccess;
import it.unimi.dsi.fastutil.longs.Long2LongMap;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.behavior.SetClosestHomeAsWalkTarget;
import org.apache.commons.lang3.mutable.MutableLong;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

@Mixin(SetClosestHomeAsWalkTarget.class)
abstract class SetClosestHomeAsWalkTargetMixin {
	// Site 10: retain the cache and clock used by the actual vanilla trigger.
	@Inject(method = "create", at = @At("RETURN"), locals = LocalCapture.CAPTURE_FAILHARD)
	private static void coworld$bindHomeSearch(float speed, CallbackInfoReturnable<BehaviorControl<PathfinderMob>> cir,
		Long2LongMap recentHomes, MutableLong lastUpdate) {
		((OneShotAccess) cir.getReturnValue()).coworld$bindHomeSearch(lastUpdate, recentHomes);
	}
}
