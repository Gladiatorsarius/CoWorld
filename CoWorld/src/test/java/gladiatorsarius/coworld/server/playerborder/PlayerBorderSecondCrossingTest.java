package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Boundary;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.FinalState;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Frontier;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Owner;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A player crosses into a child-owned chunk and then walks back home.
 *
 * <p>Reproduces a bug on main: after the first crossing the coordinator's per-player tracker is replaced with one that
 * starts at the current tick, but its first tick is only asked for on the next tick, which it then refuses - so it is
 * replaced again, and again, and no tick is ever granted to that player again. The first crossing stays the player's
 * last, so the crossing home is never recorded and the freeze it would lift is never lifted by this path.
 *
 * <p>This test fails on main (the crossing home is never recorded, so `crossing` keeps returning the first one, id 1)
 * and passes once the replacement tracker starts at the tick
 * after the one that produced the ticket.
 */
class PlayerBorderSecondCrossingTest {
	private static final String OVERWORLD = "minecraft:overworld";
	private static final Identifier OVERWORLD_ID = Identifier.withDefaultNamespace("overworld");
	private static final Owner SERVER = RealServer.INSTANCE;
	private static final Owner DESTINATION = new SubServer(new UUID(0, 1));
	private static final UUID PLAYER = new UUID(0, 9);

	private final OwnershipLedger ledger = new OwnershipLedger(30);
	private final PlayerBorderCoordinator coordinator = new PlayerBorderCoordinator(ledger,
		Map.of(OVERWORLD, OVERWORLD_ID)::get, 40);

	@Test
	void aPlayerWhoCrossedIntoAChildCrossesHomeAgain() {
		commit(new ChunkPos(1, 0), 10);
		coordinator.tick(20, List.of(sample(14.0, 8)));
		coordinator.tick(21, List.of(sample(15.5, 8)));
		coordinator.tick(22, List.of(sample(16.2, 8)));
		assertNotNull(coordinator.crossing(PLAYER), "the crossing into the child was not recorded");

		coordinator.tick(23, List.of(sample(15.0, 8)));
		coordinator.tick(24, List.of(sample(14.0, 8)));

		var home = coordinator.crossing(PLAYER);
		assertNotNull(home, "the crossing home was never recorded, so nothing lifts the freeze");
		assertEquals(2L, home.id(), "the crossing home is a new crossing, not the first one read again");
		assertEquals(23L, home.completedTick(), "the crossing home was recorded on the first tick after the first"
			+ " crossing, not on a later one after the tracker was refused again");
		assertEquals(SERVER, home.destination());
	}

	private static PlayerBorderCoordinator.Sample sample(double x, double z) {
		return new PlayerBorderCoordinator.Standing(PLAYER, OVERWORLD_ID, x, z);
	}

	private void commit(ChunkPos chunk, long tick) {
		var unit = new TransferUnit(OVERWORLD_ID, Set.of(chunk));
		var offer = ledger.offer(unit, SERVER, DESTINATION, tick).orElseThrow();
		var ready = new Boundary(Map.of(chunk, new Frontier(tick, 0)));
		var stopped = new FinalState(Map.of(chunk, tick),
			new Boundary(Map.of(chunk, new Frontier(tick + 1, 0))), new UUID(1, tick));
		assertTrue(ledger.ready(offer, offer.destination(), ready, tick));
		assertTrue(ledger.requestStop(offer, true, tick));
		assertTrue(ledger.sourceStopped(offer, offer.source(), stopped, tick));
		ledger.destinationInstalled(offer, DESTINATION, stopped, tick).orElseThrow();
	}
}
