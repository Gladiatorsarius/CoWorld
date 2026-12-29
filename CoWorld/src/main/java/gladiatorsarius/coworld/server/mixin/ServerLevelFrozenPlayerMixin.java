package gladiatorsarius.coworld.server.mixin;

import gladiatorsarius.coworld.server.playerborder.PlayerFreeze;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Stops the level ticking a player whose state a child is publishing.
 *
 * <p>The guard on {@code ServerPlayer.tick} is the narrow one and it is not enough on its own: a level can reach a
 * player's tick without going through the method this codebase injects into, and a guard that only sometimes fires is
 * worse than none, because it reads as covered. This is the outer interception - the level's own per-entity tick - so
 * whichever way the level reaches a player, a frozen one is skipped and every other entity is untouched.
 *
 * <p>Both guards read the same table and both cost one boolean while freezing is off.
 */
@Mixin(ServerLevel.class)
public final class ServerLevelFrozenPlayerMixin {
	@Inject(method = "tickNonPassenger", at = @At("HEAD"), cancellable = true)
	private void coworld$skipFrozenPlayer(Entity entity, CallbackInfo ci) {
		PlayerFreeze freeze = PlayerFreeze.server();
		if (!freeze.enabled()) return;
		if (entity instanceof ServerPlayer player && freeze.frozen(player.getUUID())) {
			freeze.noteCancelledTick(player.getUUID());
			ci.cancel();
		}
	}
}
