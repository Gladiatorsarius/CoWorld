package gladiatorsarius.coworld.server.mixin;

import gladiatorsarius.coworld.server.redstone.capture.PistonProposalHold;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Reports a resolved piston proposal to the border hold, so the bands a move is about to change are not published as
 * completed summaries while it is pending.
 *
 * <p>This is the one native moment a move is a single decided proposal: {@code resolve} has just filled both lists
 * the game will apply, and nothing has moved yet. Reading them here needs no world read and no coverage proof,
 * because the hold only refuses boundaries; the ownership side of the move still goes through the adapter's footprint
 * check with its own residency proof.
 */
@Mixin(PistonStructureResolver.class)
public final class PistonStructureResolverMixin {
	@Shadow @Final private Level level;
	@Shadow @Final private BlockPos pistonPos;
	@Shadow @Final private Direction pistonDirection;
	@Shadow @Final private Direction pushDirection;

	@Inject(method = "resolve", at = @At("RETURN"))
	private void coworld$holdResolvedProposal(CallbackInfoReturnable<Boolean> result) {
		if (!Boolean.TRUE.equals(result.getReturnValue()) || level == null || PistonProposalHold.installed() == null) {
			return;
		}
		var server = level.getServer();
		if (server == null || !server.isSameThread()) {
			return;
		}
		var resolver = (PistonStructureResolver) (Object) this;
		PistonProposalHold.resolved(level, pistonPos, pistonDirection, pushDirection, resolver.getToPush(),
			resolver.getToDestroy(), server.getTickCount());
	}
}
