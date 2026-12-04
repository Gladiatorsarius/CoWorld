package gladiatorsarius.coworld.common.hash;

import it.unimi.dsi.fastutil.objects.Object2BooleanMap;
import net.minecraft.world.entity.LivingEntity;

public interface VisibilityMemoryAccess {
	Object2BooleanMap<LivingEntity> coworld$visibilityCache();
}
