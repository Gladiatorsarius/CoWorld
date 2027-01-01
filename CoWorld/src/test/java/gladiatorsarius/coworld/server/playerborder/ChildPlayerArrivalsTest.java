package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.common.protocol.PlayerStatePackets;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChildPlayerArrivalsTest {
	private static final UUID PLAYER = new UUID(0, 801);
	private static final UUID SESSION = new UUID(0, 802);

	private final List<Long> spawned = new ArrayList<>();

	@Test
	void nothingArrivedMeansNothingIsSpawned() {
		var arrivals = new ChildPlayerArrivals();

		assertTrue(arrivals.take(transfer -> {
			spawned.add(transfer.completedTick());
			return Optional.of("player");
		}).isEmpty(), "a player was made from nothing");
		assertTrue(spawned.isEmpty());
	}

	@Test
	void theNewestArrivalIsTheOneThatBecomesAPlayer() {
		var arrivals = new ChildPlayerArrivals();
		arrivals.arrived(transfer(1L));
		arrivals.arrived(transfer(2L));
		arrivals.arrived(transfer(3L));

		var made = arrivals.take(state -> {
			spawned.add(state.completedTick());
			return Optional.of("player");
		});

		assertTrue(made.isPresent());
		assertEquals(List.of(3L), spawned, "a player was made from an older state than the newest");
		assertEquals(0, arrivals.waiting(), "arrivals were left waiting after a tail took them");
	}

	@Test
	void aTransferThatDoesNotReadMakesNoPlayer() {
		var arrivals = new ChildPlayerArrivals();
		arrivals.arrived(transfer(1L));

		assertTrue(arrivals.take(state -> Optional.empty()).isEmpty());
		assertEquals(0, arrivals.waiting());
	}

	@Test
	void waitingCountsWhatHasNotBeenTakenAndClearDropsIt() {
		var arrivals = new ChildPlayerArrivals();
		arrivals.arrived(transfer(1L));
		arrivals.arrived(transfer(2L));

		assertEquals(2, arrivals.waiting());

		arrivals.clear();

		assertEquals(0, arrivals.waiting(), "a cleared table still reports arrivals");
		assertTrue(arrivals.take(state -> Optional.of("player")).isEmpty(), "a cleared arrival still made a player");
	}

	private static PlayerStatePackets.Transfer transfer(long tick) {
		return new PlayerStatePackets.Transfer(PLAYER, SESSION, tick,
			Identifier.withDefaultNamespace("overworld"), 0.0, 0.0, 0.0, 1L, false, new byte[] {1}, new byte[] {2});
	}
}
