package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.common.protocol.PlayerPosition;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChildPositionPublisherTest {
	private static final UUID PLAYER = new UUID(0, 501);
	private static final UUID SESSION = new UUID(0, 502);

	@Test
	void thePlayerItSimulatesPublishesOnePositionPerTick() {
		var publisher = new ChildPositionPublisher(SESSION, PLAYER);
		var sent = new ArrayList<PlayerPosition>();

		assertTrue(publisher.publish(position(PLAYER, 7L), sent::add), "the first position of a tick was refused");
		assertFalse(publisher.publish(position(PLAYER, 7L), sent::add), "a second position went out in the same tick");
		assertFalse(publisher.publish(position(PLAYER, 6L), sent::add), "an earlier tick was published");
		assertTrue(publisher.publish(position(PLAYER, 8L), sent::add));

		assertEquals(List.of(7L, 8L), sent.stream().map(PlayerPosition::tick).toList(),
			"the frames sent do not match the ticks published");
	}

	@Test
	void anotherPlayersPositionIsRefused() {
		var publisher = new ChildPositionPublisher(SESSION, PLAYER);

		assertThrows(IllegalArgumentException.class,
			() -> publisher.publish(position(new UUID(0, 503), 7L), position -> { }));
		assertTrue(publisher.nextTick(7L), "a refused publish still took the tick");
	}

	@Test
	void anotherSessionsPositionIsRefused() {
		var publisher = new ChildPositionPublisher(SESSION, PLAYER);
		var otherSession = new PlayerPosition(new UUID(0, 504), PLAYER, 7L, 0.0, 0.0, 0.0, 0.0f, 0.0f);

		assertThrows(IllegalArgumentException.class, () -> publisher.publish(otherSession, position -> { }));
		assertTrue(publisher.nextTick(7L), "a refused publish still took the tick");
	}

	@Test
	void itNamesTheSessionAndPlayerItSpeaksFor() {
		var publisher = new ChildPositionPublisher(SESSION, PLAYER);

		assertEquals(SESSION, publisher.sessionId());
		assertEquals(PLAYER, publisher.playerId());
	}

	private static PlayerPosition position(UUID player, long tick) {
		return new PlayerPosition(SESSION, player, tick, 1.5, 64.0, -2.5, 90.0f, 10.0f);
	}

	@Test
	void onePositionPerTick() {
		var publisher = new ChildPositionPublisher(SESSION, PLAYER);

		assertTrue(publisher.nextTick(7L), "the first position of a tick was refused");
		assertFalse(publisher.nextTick(7L), "a second position would go out in the same tick");
		assertFalse(publisher.nextTick(6L), "an earlier tick was published after a later one");
		assertTrue(publisher.nextTick(8L), "the next tick was refused");
	}
}
