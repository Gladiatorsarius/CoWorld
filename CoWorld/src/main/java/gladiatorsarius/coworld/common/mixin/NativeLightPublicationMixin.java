package gladiatorsarius.coworld.common.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import gladiatorsarius.coworld.common.hash.PublishedLightGate;
import net.minecraft.server.level.ThreadedLevelLightEngine;
import net.minecraft.world.level.lighting.LevelLightEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Adapter site 2: exclude reconciliation and publication together in the pinned server light path. */
@Mixin(LevelLightEngine.class)
abstract class NativeLightPublicationMixin implements PublishedLightGate.Access {
	@Unique private final PublishedLightGate coworld$publication = new PublishedLightGate();

	@Override
	public PublishedLightGate coworld$lightPublicationGate() {
		return coworld$publication;
	}

	@WrapMethod(method = "runLightUpdates", require = 1)
	private int coworld$guardNativePublication(Operation<Integer> original) {
		if (!((Object) this instanceof ThreadedLevelLightEngine)) return original.call();
		return coworld$publication.publish(() -> original.call());
	}
}
