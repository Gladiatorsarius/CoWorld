package gladiatorsarius.coworld.server.mixin;

import gladiatorsarius.coworld.server.sync.ServerChunkMarks;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.entity.EntityAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Records the section an entity is leaving, before the section manager replaces it.
 *
 * <p>The manager's callback holds the section the entity was registered in. The entity itself does not: a move rewrites
 * its own position and chunk before this callback runs, so anything read from the entity afterwards is the arrival.
 * This records the departure so the level's section-change callback can mark the chunk that lost an entity, which
 * otherwise changes without a mark.
 */
@Mixin(targets = "net.minecraft.world.level.entity.PersistentEntitySectionManager$Callback")
public final class PersistentEntitySectionCallbackMixin {
	@Shadow
	private long currentSectionKey;

	@Shadow
	private EntityAccess entity;

	@Inject(method = "onMove()V", at = @At("HEAD"))
	private void coworld$recordDeparture(CallbackInfo ci) {
		if (currentSectionKey == Long.MAX_VALUE) return;
		ServerChunkMarks.recordDeparture(entity.getUUID(), SectionPos.x(currentSectionKey),
			SectionPos.z(currentSectionKey));
	}
}
