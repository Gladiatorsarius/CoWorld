package gladiatorsarius.coworld.common.mixin;

import gladiatorsarius.coworld.common.hash.VisibilityMemoryAccess;
import it.unimi.dsi.fastutil.objects.Object2BooleanMap;
import it.unimi.dsi.fastutil.objects.Object2BooleanOpenHashMap;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.memory.NearestVisibleLivingEntities;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(NearestVisibleLivingEntities.class)
abstract class VisibilityMemoryMixin implements VisibilityMemoryAccess {
	@Unique
	private Object2BooleanMap<LivingEntity> coworld$visibilityCache;

	// Site 10. Retain the native map captured by the predicate without wrapping its lookups.
	@ModifyVariable(method = "<init>(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Ljava/util/List;)V",
		at = @At("STORE"), ordinal = 0)
	private Object2BooleanOpenHashMap<LivingEntity> coworld$captureVisibilityCache(Object2BooleanOpenHashMap<LivingEntity> cache) {
		coworld$visibilityCache = cache;
		return cache;
	}

	@Override
	public Object2BooleanMap<LivingEntity> coworld$visibilityCache() {
		return coworld$visibilityCache;
	}
}
