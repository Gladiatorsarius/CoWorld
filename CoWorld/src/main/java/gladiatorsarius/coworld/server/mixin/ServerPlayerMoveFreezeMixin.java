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

	/*
	 * Everything else a frozen player's client can ask this server to do to the world. A frozen player is a viewer:
	 * their client may still send these packets, and without the guard each one is a second authority acting on the
	 * world while the child is the authority over the player - the duplication the move guard exists to prevent, one
	 * step further out. Container clicks are the worst of them, because a click is how a stack moves.
	 */
	@Inject(method = "handleUseItemOn", at = @At("HEAD"), cancellable = true)
	private void coworld$ignoreUseItemOnWhileFrozen(net.minecraft.network.protocol.game.ServerboundUseItemOnPacket packet,
			CallbackInfo ci) {
		if (frozen()) ci.cancel();
	}

	@Inject(method = "handleUseItem", at = @At("HEAD"), cancellable = true)
	private void coworld$ignoreUseItemWhileFrozen(net.minecraft.network.protocol.game.ServerboundUseItemPacket packet,
			CallbackInfo ci) {
		if (frozen()) ci.cancel();
	}

	@Inject(method = "handlePlayerAction", at = @At("HEAD"), cancellable = true)
	private void coworld$ignorePlayerActionWhileFrozen(
			net.minecraft.network.protocol.game.ServerboundPlayerActionPacket packet, CallbackInfo ci) {
		if (frozen()) ci.cancel();
	}

	@Inject(method = "handleInteract", at = @At("HEAD"), cancellable = true)
	private void coworld$ignoreInteractWhileFrozen(net.minecraft.network.protocol.game.ServerboundInteractPacket packet,
			CallbackInfo ci) {
		if (frozen()) ci.cancel();
	}

	@Inject(method = "handleContainerClick", at = @At("HEAD"), cancellable = true)
	private void coworld$ignoreContainerClickWhileFrozen(
			net.minecraft.network.protocol.game.ServerboundContainerClickPacket packet, CallbackInfo ci) {
		if (frozen()) ci.cancel();
	}

	@Inject(method = "handleContainerButtonClick", at = @At("HEAD"), cancellable = true)
	private void coworld$ignoreContainerButtonWhileFrozen(
			net.minecraft.network.protocol.game.ServerboundContainerButtonClickPacket packet, CallbackInfo ci) {
		if (frozen()) ci.cancel();
	}

	@Inject(method = "handleSetCreativeModeSlot", at = @At("HEAD"), cancellable = true)
	private void coworld$ignoreCreativeSlotWhileFrozen(
			net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket packet, CallbackInfo ci) {
		if (frozen()) ci.cancel();
	}

	/*
	 * The rest of what a client can ask this server to write on its behalf. Sign text is the one that matters most:
	 * the sign is a block entity in a chunk the child owns, so the child's copy is authoritative and a write here is a
	 * second authority over it - the same duplication the move guard exists to prevent, one block at a time.
	 */
	@Inject(method = "handleSignUpdate", at = @At("HEAD"), cancellable = true)
	private void coworld$ignoreSignUpdateWhileFrozen(
			net.minecraft.network.protocol.game.ServerboundSignUpdatePacket packet, CallbackInfo ci) {
		if (frozen()) ci.cancel();
	}

	@Inject(method = "handleEditBook", at = @At("HEAD"), cancellable = true)
	private void coworld$ignoreEditBookWhileFrozen(
			net.minecraft.network.protocol.game.ServerboundEditBookPacket packet, CallbackInfo ci) {
		if (frozen()) ci.cancel();
	}

	@Inject(method = "handleRenameItem", at = @At("HEAD"), cancellable = true)
	private void coworld$ignoreRenameItemWhileFrozen(
			net.minecraft.network.protocol.game.ServerboundRenameItemPacket packet, CallbackInfo ci) {
		if (frozen()) ci.cancel();
	}

	@Inject(method = "handlePlaceRecipe", at = @At("HEAD"), cancellable = true)
	private void coworld$ignorePlaceRecipeWhileFrozen(
			net.minecraft.network.protocol.game.ServerboundPlaceRecipePacket packet, CallbackInfo ci) {
		if (frozen()) ci.cancel();
	}

	@Inject(method = "handlePickItemFromBlock", at = @At("HEAD"), cancellable = true)
	private void coworld$ignorePickItemFromBlockWhileFrozen(
			net.minecraft.network.protocol.game.ServerboundPickItemFromBlockPacket packet, CallbackInfo ci) {
		if (frozen()) ci.cancel();
	}

	@Inject(method = "handlePickItemFromEntity", at = @At("HEAD"), cancellable = true)
	private void coworld$ignorePickItemFromEntityWhileFrozen(
			net.minecraft.network.protocol.game.ServerboundPickItemFromEntityPacket packet, CallbackInfo ci) {
		if (frozen()) ci.cancel();
	}

	@Inject(method = "handleClientCommand", at = @At("HEAD"), cancellable = true)
	private void coworld$ignoreClientCommandWhileFrozen(
			net.minecraft.network.protocol.game.ServerboundClientCommandPacket packet, CallbackInfo ci) {
		if (!frozen()) return;
		if (packet.getAction() == net.minecraft.network.protocol.game.ServerboundClientCommandPacket.Action
				.PERFORM_RESPAWN) {
			// Two things end a freeze from this command, and both leave the child with nothing to simulate: the player
			// died, or they came back through the end portal. Neither is a player who is still standing in the chunk
			// the child owns, and the command is the only thing that puts them back in a level - dropping it would
			// leave a respawned player on the credits screen with no way off it. So the freeze ends and vanilla runs.
			ServerPlayer player = ((ServerGamePacketListenerImpl) (Object) this).player;
			if (player != null && player.getHealth() <= 0.0F) {
				PlayerFreeze.server().unfreeze(player.getUUID(), PlayerFreeze.Reason.DIED);
				return;
			}
			if (player != null && player.wonGame) {
				PlayerFreeze.server().unfreeze(player.getUUID(), PlayerFreeze.Reason.LEFT_DIMENSION);
				return;
			}
		}
		ci.cancel();
	}

	private boolean frozen() {
		PlayerFreeze freeze = PlayerFreeze.server();
		if (!freeze.enabled()) return false;
		ServerPlayer player = ((ServerGamePacketListenerImpl) (Object) this).player;
		return player != null && freeze.frozen(player.getUUID());
	}
}
