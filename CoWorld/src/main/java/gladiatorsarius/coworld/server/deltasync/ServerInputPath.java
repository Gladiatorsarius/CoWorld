package gladiatorsarius.coworld.server.deltasync;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Frontier;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.common.protocol.InputPackets;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * The real server's one input path: the gate an action goes through on its way to the chunk's owner, over the routes
 * that same owner acknowledges.
 *
 * <p>docs/delta-sync.md makes the question one of ownership only. This class answers it from one place: the chunk's
 * committed owner comes from the real server's own routing, and the sequencer that assigns the action's sequence is
 * the routing that session acknowledges on. A chunk nobody owns is left alone with nothing sequenced, so an unowned
 * chunk behaves exactly as it does today. A chunk whose owner has no routing is refused rather than handed back to
 * the real server, because an owned chunk is never the real server's to apply; the caller resolves that
 * disagreement.
 *
 * <p>Nothing here applies, suppresses or reorders anything, and no vanilla path reaches this class yet: which paths
 * are the external actions the docs list is a separate decision, and the caller that makes one is not built.
 * Server thread only.
 */
public final class ServerInputPath {
	private static final ServerInputForwarding.Forwarding LEFT_ALONE =
		new ServerInputForwarding.Forwarding(ServerInputForwarding.Decision.LEFT_ALONE, Optional.empty());
	private static final ServerInputForwarding.Forwarding REFUSED =
		new ServerInputForwarding.Forwarding(ServerInputForwarding.Decision.REFUSED, Optional.empty());

	private final ServerInputForwarding.Owners owners;
	private final ServerInputLanes lanes;

	public ServerInputPath(ServerInputForwarding.Owners owners, ServerInputLanes lanes) {
		this.owners = Objects.requireNonNull(owners, "owners");
		this.lanes = Objects.requireNonNull(lanes, "lanes");
	}

	/**
	 * Decide one action at one position: left alone when no child owns the chunk, forwarded as this owner's next
	 * sequenced delivery when one does, and refused when the chunk has an owner this server has no route for.
	 */
	public ServerInputForwarding.Forwarding action(Identifier dimension, BlockPos position, UUID cause,
			InputPackets.BlockUpdate update) {
		var chunk = ServerInputForwarding.target(dimension, position);
		var owner = owners.ownerOf(chunk);
		if (owner.isEmpty()) return LEFT_ALONE;
		var routing = lanes.routing(owner.get().ownerSession());
		if (routing.isEmpty()) return REFUSED;
		return new ServerInputForwarding(owners, routing.get()).action(dimension, position, cause, update);
	}

	/** Take one acknowledgement from an owner; only its own route can accept it. */
	public boolean acknowledge(UUID session, InputPackets.Watermark watermark) {
		return lanes.acknowledge(session, watermark);
	}

	/** The floor each chunk of one cycle has to carry, from the sequences its owner acknowledged. */
	public Map<Chunk, Long> floors(UUID session, Map<History, Frontier> installed) {
		return lanes.floors(session, installed);
	}
}
