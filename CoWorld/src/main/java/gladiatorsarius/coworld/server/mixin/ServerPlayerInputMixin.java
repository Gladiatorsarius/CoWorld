package gladiatorsarius.coworld.server.mixin;

import gladiatorsarius.coworld.server.deltasync.PlayerInputAction;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Marks the two player entry points the input path treats as external actions: using an item on a block and breaking
 * one. Everything the action writes while the mark is set is a write the action caused.
 *
 * <p>This decides nothing about forwarding. Whether such a write leaves the real server is the input path's answer,
 * and it answers only when the server has been configured to forward player actions at all. The mark is cleared on
 * the way out of both entry points, including when they throw.
 */
@Mixin(ServerPlayerGameMode.class)
public final class ServerPlayerInputMixin {
	@org.spongepowered.asm.mixin.Shadow
	@org.spongepowered.asm.mixin.Final
	protected ServerPlayer player;

	@Inject(method = "useItemOn", at = @At("HEAD"))
	private void coworld$beginItemUse(ServerPlayer player, Level level, ItemStack stack, InteractionHand hand,
			BlockHitResult hit, CallbackInfoReturnable<InteractionResult> cir) {
		PlayerInputAction.begin(player.getUUID(), player.level().getGameTime());
	}

	@Inject(method = "useItemOn", at = @At("RETURN"))
	private void coworld$endItemUse(ServerPlayer player, Level level, ItemStack stack, InteractionHand hand,
			BlockHitResult hit, CallbackInfoReturnable<InteractionResult> cir) {
		PlayerInputAction.end();
	}

	@Inject(method = "destroyBlock", at = @At("HEAD"))
	private void coworld$beginBreak(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
		PlayerInputAction.begin(player.getUUID(), player.level().getGameTime());
	}

	@Inject(method = "destroyBlock", at = @At("RETURN"))
	private void coworld$endBreak(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
		PlayerInputAction.end();
	}
}
