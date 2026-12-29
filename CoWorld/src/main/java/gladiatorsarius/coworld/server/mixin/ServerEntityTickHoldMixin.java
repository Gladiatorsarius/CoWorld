package gladiatorsarius.coworld.server.mixin;

import gladiatorsarius.coworld.server.entity.EntityTickHold;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Keeps an entity that belongs to a group on its way to another owner out of the server's tick.
 *
 * <p>{@code docs/entity-handover.md} has the source stop every group member after its final tick N and the destination
 * install the whole group before any member starts N+1, so a member of a group mid-transfer must not tick anywhere.
 * The server ticks an entity with no vehicle through {@code tickNonPassenger}, and a passenger ticks inside its
 * vehicle's tick, so cancelling a non-player vehicle's tick holds its whole riding tree without a second hook.
 *
 * <p>A player is the one vehicle this misses: a player is ticked by the connection's own path, never through
 * {@code tickNonPassenger}, and its passengers are ticked there too, so a member riding a player is not held here.
 * {@code docs/entity-handover.md} records that as not done.
 *
 * <p>The check is one volatile read and, while the gate is armed, one lookup in a concurrent map that takes no lock:
 * on a server that is not moving an entity group the map is empty and every entity ticks as it did before.
 */
@Mixin(ServerLevel.class)
public final class ServerEntityTickHoldMixin {
	@Inject(method = "tickNonPassenger", at = @At("HEAD"), cancellable = true)
	private void coworld$holdTransferringGroup(Entity entity, CallbackInfo ci) {
		if (EntityTickHold.blocks(entity.getUUID())) ci.cancel();
	}
}
