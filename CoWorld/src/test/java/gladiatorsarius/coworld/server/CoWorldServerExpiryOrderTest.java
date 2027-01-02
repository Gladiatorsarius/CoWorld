package gladiatorsarius.coworld.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter;
import gladiatorsarius.coworld.server.arbitration.TpsGuard;
import gladiatorsarius.coworld.server.handover.HandoverCoordinator;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.ownership.OwnershipSpine;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

/**
 * The order a tick expires attempts in. The ledger's expiry retires an offer at both endpoints, and the coordinator is
 * the only holder of the attempts themselves, so it has to expire first: run the other way round and every expired
 * attempt stays in the coordinator's active map, no abort is dispatched and a stopped source is never told to resume.
 * That was the order on main, and no offer timeout ever produced an abort at all.
 */
class CoWorldServerExpiryOrderTest {
	private static final Identifier OVERWORLD = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final ChunkPos CHUNK = new ChunkPos(2, 3);
	private static final TransferUnit UNIT = new TransferUnit(OVERWORLD, Set.of(CHUNK));
	private static final UUID SESSION = new UUID(0L, 9L);
	private static final OwnershipLedger.Owner SERVER = OwnershipLedger.RealServer.INSTANCE;
	private static final OwnershipLedger.Owner CLIENT = new OwnershipLedger.SubServer(SESSION);
	private static final long TIMEOUT = 100L;

	@Test
	void theCoordinatorExpiresTheAttemptBeforeTheSpineDoes() {
		var ledger = new OwnershipLedger(TIMEOUT);
		var sent = new HashMap<OwnershipLedger.Owner, List<CustomPacketPayload>>();
		var peers = new HashMap<OwnershipLedger.Owner, HandoverCoordinator.Peer>();
		peers.put(SERVER, payload -> sent.computeIfAbsent(SERVER, key -> new ArrayList<>()).add(payload));
		peers.put(CLIENT, payload -> sent.computeIfAbsent(CLIENT, key -> new ArrayList<>()).add(payload));
		var coordinator = new HandoverCoordinator(ledger, offer -> true, peers::get);
		var offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		coordinator.receive(CLIENT, new HandoverPackets.Ready(offer.id(), boundary()), 1L);
		var spine = new OwnershipSpine(ledger, new ClaimArbiter(64, 3), new TpsGuard(20, 100));

		CoWorldServer.expireAttempts(TIMEOUT, spine, coordinator);

		assertEquals(1, coordinator.pendingAborts().size(),
			"the source owes a confirmation for the attempt that expired, so the coordinator has to have seen it");
		assertTrue(sent.getOrDefault(SERVER, List.of()).stream().anyMatch(HandoverPackets.Abort.class::isInstance),
			"the source is told to abort in the tick the attempt expired");
	}

	private static HandoverPackets.Boundary boundary() {
		return new HandoverPackets.Boundary(Map.of(CHUNK, new HandoverPackets.Frontier(4, 2)));
	}
}
