package gladiatorsarius.coworld.server.ownership;

import gladiatorsarius.coworld.common.handover.control.SourceHandoverFence.StoppedReceipt;
import net.minecraft.world.level.ChunkPos;

import java.util.HashMap;
import java.util.Optional;

/**
 * Passive projection of an exact bound source observation. It does not check current lifecycle,
 * authenticate or prove native state, publish a marker, record a ledger event, confirm installation
 * or grant authority. Use with the original binding on the caller's serialized path.
 */
public final class ObservedStopProjection {
	private ObservedStopProjection() {}

	public static Optional<OwnershipLedger.FinalState> project(StopAttemptBinding binding, StoppedReceipt receipt) {
		// Equal attempt values can come from distinct offers, for example with different destinations.
		if (binding == null || receipt == null || binding.attempt() != receipt.attempt()) return Optional.empty();
		var observed = receipt.boundary();
		var frontiers = new HashMap<ChunkPos, OwnershipLedger.Frontier>(observed.chunks().size());
		observed.chunks().forEach((chunk, frontier) ->
				frontiers.put(chunk, new OwnershipLedger.Frontier(frontier.completedTick(), frontier.version())));
		return Optional.of(new OwnershipLedger.FinalState(receipt.lastCompletedTicksAtStop(),
				new OwnershipLedger.Boundary(frontiers), observed.stateId()));
	}
}
