package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.common.protocol.PlayerStatePackets;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerBorderStateTicketsTest {
	private static final UUID PLAYER = new UUID(0, 51);
	private static final UUID OTHER = new UUID(0, 52);
	private static final Identifier OVERWORLD = Identifier.withDefaultNamespace("overworld");

	private record Held(UUID playerId, long destinationGeneration, long completedTick)
		implements PlayerBorderStateTickets.Ticket {
	}

	private final List<PlayerStatePackets.Transfer> sent = new ArrayList<>();
	private final PlayerBorderStateTickets tickets = new PlayerBorderStateTickets();

	@Test
	void oneTicketIsBuiltAndHandedOnOnce() {
		var ticket = new Held(PLAYER, 3L, 40L);

		assertEquals(1, tickets.offer(List.of(ticket), this::state, sent::add));
		assertEquals(0, tickets.offer(List.of(ticket), this::state, sent::add),
			"the same ticket is not built again on the next tick");

		assertEquals(1, sent.size());
		assertEquals(3L, sent.getFirst().destinationGeneration());
		assertEquals(40L, sent.getFirst().completedTick());
	}

	@Test
	void aNewerTicketForTheSamePlayerIsBuiltToo() {
		tickets.offer(List.of(new Held(PLAYER, 3L, 40L)), this::state, sent::add);

		assertEquals(1, tickets.offer(List.of(new Held(PLAYER, 4L, 44L)), this::state, sent::add));

		assertEquals(2, sent.size());
		assertEquals(4L, sent.getLast().destinationGeneration());
	}

	@Test
	void everyPlayerWithATicketGetsItsOwnState() {
		int handed = tickets.offer(List.of(new Held(PLAYER, 1L, 10L), new Held(OTHER, 1L, 11L)), this::state,
			sent::add);

		assertEquals(2, handed);
		assertEquals(2, sent.size());
		assertEquals(PLAYER, sent.get(0).playerId());
		assertEquals(OTHER, sent.get(1).playerId());
	}

	@Test
	void aStateThatCannotBeBuiltSendsNothingAndStaysOwed() {
		var ticket = new Held(PLAYER, 3L, 40L);
		PlayerBorderStateTickets.StateSource broken = (player, generation, completed) -> {
			throw new IllegalStateException("this player's state cannot be read");
		};

		assertEquals(0, tickets.offer(List.of(ticket), broken, sent::add));
		assertTrue(sent.isEmpty(), "a state that cannot be built whole is not sent in part");
		assertEquals(0, tickets.remembered(), "an unbuilt ticket is not remembered as done");

		assertEquals(1, tickets.offer(List.of(ticket), this::state, sent::add),
			"the ticket is built once the state can be read");
	}

	@Test
	void aPlayerWhoseConnectionEndedStartsAfresh() {
		var ticket = new Held(PLAYER, 3L, 40L);
		tickets.offer(List.of(ticket), this::state, sent::add);

		tickets.forget(PLAYER);

		assertEquals(1, tickets.offer(List.of(ticket), this::state, sent::add),
			"the next connection's ticket is built even at the same generation");
		assertEquals(1, tickets.remembered());
	}

	private PlayerStatePackets.Transfer state(UUID playerId, long generation, long completedTick) {
		return new PlayerStatePackets.Transfer(playerId, new UUID(0, 53), completedTick, OVERWORLD, 0.0, 0.0, 0.0,
			generation, false, new byte[]{10, 0, 0}, new byte[]{10, 0, 0});
	}
}
