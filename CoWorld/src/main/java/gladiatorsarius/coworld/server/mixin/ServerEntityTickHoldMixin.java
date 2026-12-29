package gladiatorsarius.coworld.server.mixin;

import gladiatorsarius.coworld.server.entity.EntityTickGate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Keeps an entity that belongs to a group on its way to another owner out of the server's tick.
 *
 * <p>{@code docs/entity-handover.md} has the source stop every member after its final tick and the destination
 * install the whole group before any member starts the next one, so a member of a group mid-transfer must not tick
 * anywhere. The server ticks an entity with no vehicle here, and a passenger ticks inside its vehicle's tick, so
 * cancelling the vehicle's tick holds the whole riding tree without a second hook.
 *
 * <p>The check is one volatile flag read when nothing is in flight, which is the ordinary case on a server that is
 * not moving an entity group.
 */
@Mixin(ServerLevel.class)
public final class ServerEntityTickHoldMixin {
	@Inject(method = "tickNonPassenger", at = @At("HEAD"), cancellable = true)
	private void coworld$holdTransferringGroup(Entity entity, CallbackInfo ci) {
		if (EntityTickGate.blocks(entity.getUUID())) ci.cancel();
	}
}
