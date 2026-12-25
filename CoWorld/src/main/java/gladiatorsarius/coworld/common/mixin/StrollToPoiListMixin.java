package gladiatorsarius.coworld.common.mixin;

import gladiatorsarius.coworld.common.hash.OneShotAccess;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.behavior.StrollToPoiList;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.villager.Villager;
import org.apache.commons.lang3.mutable.MutableLong;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

import java.util.List;

@Mixin(StrollToPoiList.class)
abstract class StrollToPoiListMixin {
	// Site 10: retain the cooldown held by the actual vanilla trigger.
	@Inject(method = "create", at = @At("RETURN"), locals = LocalCapture.CAPTURE_FAILHARD)
	private static void coworld$bindCooldown(MemoryModuleType<List<GlobalPos>> destinations, float speed,
		int range, int nearRange, MemoryModuleType<GlobalPos> origin,
		CallbackInfoReturnable<BehaviorControl<Villager>> cir, MutableLong cooldown) {
		((OneShotAccess) cir.getReturnValue()).coworld$bindOneShot("stroll_to_poi_list", cooldown);
	}
}
