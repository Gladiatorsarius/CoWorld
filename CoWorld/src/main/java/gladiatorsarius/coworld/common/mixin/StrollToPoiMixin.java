package gladiatorsarius.coworld.common.mixin;

import gladiatorsarius.coworld.common.hash.PoiStrollAccess;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.behavior.StrollToPoi;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import org.apache.commons.lang3.mutable.MutableLong;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

@Mixin(StrollToPoi.class)
abstract class StrollToPoiMixin {
	// Site 10. The vanilla trigger closes over the same cooldown reference.
	@Inject(method = "create", at = @At("RETURN"), locals = LocalCapture.CAPTURE_FAILHARD)
	private static void coworld$bindCooldown(MemoryModuleType<GlobalPos> poi, float speed, int closeEnough, int radius,
		CallbackInfoReturnable<BehaviorControl<PathfinderMob>> cir, MutableLong cooldown) {
		((PoiStrollAccess) cir.getReturnValue()).coworld$bindPoiStroll("stroll_to_poi", cooldown);
	}
}
