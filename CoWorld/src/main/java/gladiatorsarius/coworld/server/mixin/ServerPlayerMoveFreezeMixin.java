package gladiatorsarius.coworld.server.mixin;

import gladiatorsarius.coworld.server.playerborder.PlayerFreeze;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundMoveVehiclePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Ignores a frozen player's own movement packets.
 *
 * <p>The tick guard stops this server simulating a frozen player, but vanilla's move handlers apply what their client
 * says regardless of any tick: without this, the client and the child would be two authorities over the same player,
 * the divergence would grow every tick, and the correction that follows would fire every tick and feel like being
 * dragged. While a player is frozen their client is a viewer: where they are comes from the child, and their own
 * movement packets change nothing here.
 *
 * <p>Rotation travels with the child's position message, so nothing is lost by ignoring it here. A player who is not
 * frozen is handled exactly as vanilla handles them, because the guard is one boolean read and a lookup that finds
 * nobody.
 *
 * <p>Vehicles are guarded too: a player driving one would otherwise move through the vehicle's packet while frozen.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public final class ServerPlayerMoveFreezeMixin {
	@Inject(method = "handleMovePlayer", at = @At("HEAD"), cancellable = true)
	private void coworld$ignorePlayerMoveWhileFrozen(ServerboundMovePlayerPacket packet, CallbackInfo ci) {
		if (frozen()) ci.cancel();
	}

	@Inject(method = "handleMoveVehicle", at = @At("HEAD"), cancellable = true)
	private void coworld$ignoreVehicleMoveWhileFrozen(ServerboundMoveVehiclePacket packet, CallbackInfo ci) {
		if (frozen()) ci.cancel();
	}

	private boolean frozen() {
		PlayerFreeze freeze = PlayerFreeze.server();
		if (!freeze.enabled()) return false;
		ServerPlayer player = ((ServerGamePacketListenerImpl) (Object) this).player;
		return player != null && freeze.frozen(player.getUUID());
	}
}
