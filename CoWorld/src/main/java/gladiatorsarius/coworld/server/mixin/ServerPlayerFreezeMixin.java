package gladiatorsarius.coworld.server.mixin;

import gladiatorsarius.coworld.server.playerborder.PlayerFreeze;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Stops the real server ticking a player whose state a child is publishing.
 *
 * <p>{@code docs/player-border-handover.md}: "Only the current owner publishes authoritative results." A player who
 * stands in a child-owned chunk is simulated there, so this server must not move them, must not write their inventory
 * and must not run their timers - which is what a tick does. Skipping the tick leaves the player exactly as this
 * server last left them, so an autosave or a shutdown during the freeze writes the real server's own last state rather
 * than something invented.
 *
 * <p>This decides nothing about when a player is frozen: {@link PlayerFreeze} owns that, including every way a freeze
 * ends. This only reads it, once per tick, and only for a player who is frozen at all.
 */
@Mixin(ServerPlayer.class)
public final class ServerPlayerFreezeMixin {
	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void coworld$skipTickWhileFrozen(CallbackInfo ci) {
		ServerPlayer player = (ServerPlayer) (Object) this;
		PlayerFreeze freeze = PlayerFreeze.server();
		// Nothing is frozen while freezing is switched off, so the lookup is skipped entirely rather than run per tick.
		if (freeze.enabled() && freeze.frozen(player.getUUID())) {
			freeze.noteCancelledTick(player.getUUID());
			ci.cancel();
		}
	}
}
