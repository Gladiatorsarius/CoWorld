package gladiatorsarius.coworld.server.mixin;

import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
import gladiatorsarius.coworld.server.redstone.VanillaPistonMoveFootprint;
import gladiatorsarius.coworld.server.redstone.capture.NativePistonProposalAdapter;
import gladiatorsarius.coworld.server.redstone.VanillaPistonMoveRule.DeferralOutcome;
import gladiatorsarius.coworld.server.redstone.capture.PistonMoveDeferral;
import gladiatorsarius.coworld.server.redstone.capture.PistonMoveDeferrals;
import gladiatorsarius.coworld.server.redstone.capture.PistonProposalHold;
import gladiatorsarius.coworld.server.redstone.capture.ResidentPositionCoverage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Reports a resolved piston proposal to the border hold, and proves its footprint for the band families.
 *
 * <p>This is the one native moment a move is a single decided proposal: {@code resolve} has just filled both lists
 * the game will apply, and nothing has moved yet. The hold keeps the bands the move touches from being published as
 * completed summaries while it is pending, and the proven footprint is what the capture of a released boundary carries
 * as its proposal layer, so the piston move family publishes its dependencies beside both bands instead of refusing
 * them for a proposal it cannot see.
 *
 * <p>The proof is the resolver's own identity: the operation is this resolver, and residency is the level's own
 * resident chunk object for the asked chunk. When no proof can be built the adapter refuses, nothing is handed on, and
 * the hold alone keeps the boundaries unresolved, which is the fail-closed answer.
 */
@Mixin(PistonStructureResolver.class)
public final class PistonStructureResolverMixin {
	@Shadow @Final private Level level;
	@Shadow @Final private BlockPos pistonPos;
	@Shadow @Final private Direction pistonDirection;
	@Shadow @Final private Direction pushDirection;

	@Inject(method = "resolve", at = @At("RETURN"), cancellable = true)
	private void coworld$holdResolvedProposal(CallbackInfoReturnable<Boolean> result) {
		if (!Boolean.TRUE.equals(result.getReturnValue()) || level == null || PistonProposalHold.installed() == null) {
			return;
		}
		var server = level.getServer();
		if (server == null || !server.isSameThread() || !(level instanceof ServerLevel serverLevel)) {
			return;
		}
		var resolver = (PistonStructureResolver) (Object) this;
		var toPush = resolver.getToPush();
		var toDestroy = resolver.getToDestroy();
		if (!PistonProposalHold.resolved(level, pistonPos, pistonDirection, pushDirection, toPush, toDestroy,
				server.getTickCount())) {
			// No cell of this move sits in a band column, so no boundary is touched and there is nothing to prove.
			// The proof reads chunk residency, so it is not paid for a move that cannot reach a border.
			return;
		}
		var proof = new ResidentPositionCoverage.Proof() {
			@Override
			public boolean isCurrentOperation(ServerLevel candidate, Object operation) {
				return candidate == serverLevel && operation == resolver;
			}

			@Override
			public boolean isCurrentResident(ServerLevel candidate, Object operation, Chunk chunk,
					LevelChunk resident) {
				return candidate == serverLevel && operation == resolver && resident.getLevel() == candidate
					&& resident.getPos().x() == chunk.x() && resident.getPos().z() == chunk.z();
			}
		};
		// Extending pushes toward the piston's own facing; a retraction pushes the other way, which is exactly the
		// adapter's own movement rule.
		boolean extending = pushDirection == pistonDirection;
		var footprint = NativePistonProposalAdapter.preflightOnOwnerThread(serverLevel, resolver, proof, pistonPos,
			pistonDirection, extending, true, pushDirection, toPush, toDestroy);
		var dimension = level.dimension().identifier().toString();
		long now = server.getTickCount();
		PistonProposalHold.proven(dimension, footprint, now);
		// The move's own cells are the only place the ownership question can be asked before anything changes: the
		// verdict is recorded per boundary and read by the capture that carries this proposal's layer.
		if (footprint instanceof VanillaPistonMoveFootprint.Footprint proven) {
			var outcome = PistonMoveDeferral.classify(dimension, proven, now);
			// A move that would join owners, or one this rule cannot read, is not applied: the piston is held here and
			// asked again later, and the re-trigger resolves it from scratch, so nothing is ever resumed half-applied.
			if (outcome != DeferralOutcome.PROCEED && PistonMoveDeferrals.defer(dimension, pistonPos, pistonDirection,
					now)) {
				result.setReturnValue(false);
			}
		}
	}
}
