package gladiatorsarius.coworld.common.mixin;

import gladiatorsarius.coworld.common.hash.PoiStrollAccess;
import net.minecraft.world.entity.ai.behavior.OneShot;
import org.apache.commons.lang3.mutable.MutableLong;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(OneShot.class)
abstract class PoiStrollStateMixin implements PoiStrollAccess {
	@Unique private MutableLong coworld$poiStrollCooldown;
	@Unique private String coworld$poiStrollKind;

	@Override
	public MutableLong coworld$poiStrollCooldown() {
		return coworld$poiStrollCooldown;
	}

	@Override
	public String coworld$poiStrollKind() {
		return coworld$poiStrollKind;
	}

	@Override
	public void coworld$bindPoiStroll(String kind, MutableLong state) {
		coworld$poiStrollKind = kind;
		coworld$poiStrollCooldown = state;
	}
}
