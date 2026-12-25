package gladiatorsarius.coworld.common.mixin;

import gladiatorsarius.coworld.common.hash.OneShotAccess;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.behavior.AcquirePoi;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import org.apache.commons.lang3.mutable.MutableLong;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

import java.util.Optional;
import java.util.function.BiPredicate;
import java.util.function.Predicate;

@Mixin(AcquirePoi.class)
abstract class AcquirePoiMixin {
	// Site 10: bind the clock and eligibility of the native retry cache, not an approximation.
	@Inject(method = "create(Ljava/util/function/Predicate;Lnet/minecraft/world/entity/ai/memory/MemoryModuleType;Lnet/minecraft/world/entity/ai/memory/MemoryModuleType;ZLjava/util/Optional;Ljava/util/function/BiPredicate;)Lnet/minecraft/world/entity/ai/behavior/BehaviorControl;",
		at = @At("RETURN"), locals = LocalCapture.CAPTURE_FAILHARD)
	private static void coworld$bindAcquisition(Predicate<Holder<PoiType>> poiType, MemoryModuleType<GlobalPos> validate,
		MemoryModuleType<GlobalPos> acquire, boolean onlyIfAdult, Optional<Byte> event,
		BiPredicate<ServerLevel, BlockPos> validPoi, CallbackInfoReturnable<BehaviorControl<PathfinderMob>> cir,
		int batchSize, int rate, MutableLong nextStart, Long2ObjectMap<?> retries) {
		String kind = acquire == MemoryModuleType.HOME ? "acquire_poi_home"
			: acquire == MemoryModuleType.POTENTIAL_JOB_SITE ? "acquire_poi_job"
			: acquire == MemoryModuleType.MEETING_POINT ? "acquire_poi_meeting" : null;
		if (kind != null) ((OneShotAccess) cir.getReturnValue()).coworld$bindPoiAcquisition(kind, nextStart, retries::isEmpty);
	}
}
