package gladiatorsarius.coworld.server.mixin;

import gladiatorsarius.coworld.server.sync.ServerChunkMarks;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Reports an entity entering, leaving or moving between chunks to the snapshot change marks.
 *
 * <p>An entity changes a chunk's canonical state whenever it is tracked there or stops being tracked there, and no
 * single call on the entity says so: the entity section manager moves an entity when its section changes and starts or
 * ends tracking when its chunk does. These callbacks are the level's own notifications of exactly those three events,
 * and they are the one place that holds both the level and the entity, so they can name a dimension and a chunk
 * column. A player is an entity like any other here, and a passenger moves with its vehicle, so its own move is
 * reported too.
 *
 * <p>This is a class target because the callback type is package-private; the level comes from its synthetic outer
 * field.
 */
@Mixin(targets = "net.minecraft.server.level.ServerLevel$EntityCallbacks")
public final class ServerLevelEntityCallbacksMixin {
	@Shadow
	@Final
	private ServerLevel this$0;

	/**
	 * The entity changed section, which is where a cross-chunk move shows up. The chunk it left comes from the section
	 * manager's own record, because a move rewrites the entity's position before this callback runs, and every
	 * passenger riding it changed chunk without ticking itself.
	 */
	@Inject(method = "onSectionChange(Lnet/minecraft/world/entity/Entity;)V", at = @At("RETURN"))
	private void coworld$markEntityMoved(Entity entity, CallbackInfo ci) {
		var dimension = this$0.dimension().identifier();
		ServerChunkMarks.onEntityArrived(dimension, entity.getUUID(), entity.getBlockX(), entity.getBlockZ());
		for (Entity passenger : entity.getPassengers()) {
			ServerChunkMarks.onEntityChanged(this$0.dimension().identifier(), passenger.getBlockX(),
				passenger.getBlockZ());
		}
	}

	@Inject(method = "onTrackingStart(Lnet/minecraft/world/entity/Entity;)V", at = @At("RETURN"))
	private void coworld$markEntityTracked(Entity entity, CallbackInfo ci) {
		ServerChunkMarks.onEntityChanged(this$0.dimension().identifier(), entity.getBlockX(), entity.getBlockZ());
	}

	@Inject(method = "onTrackingEnd(Lnet/minecraft/world/entity/Entity;)V", at = @At("RETURN"))
	private void coworld$markEntityUntracked(Entity entity, CallbackInfo ci) {
		ServerChunkMarks.onEntityChanged(this$0.dimension().identifier(), entity.getBlockX(), entity.getBlockZ());
		// An entity that stopped being tracked will not arrive anywhere: its recorded departure is dead weight.
		ServerChunkMarks.clearDeparture(entity.getUUID());
	}

	@Inject(method = "onDestroyed(Lnet/minecraft/world/entity/Entity;)V", at = @At("RETURN"))
	private void coworld$forgetDestroyedEntity(Entity entity, CallbackInfo ci) {
		ServerChunkMarks.clearDeparture(entity.getUUID());
	}
}
