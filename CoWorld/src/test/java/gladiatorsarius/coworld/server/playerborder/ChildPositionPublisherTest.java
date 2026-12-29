package gladiatorsarius.coworld.server.playerborder;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChildPositionPublisherTest {
	private static final UUID PLAYER = new UUID(0, 501);
	private static final UUID SESSION = new UUID(0, 502);

	@Test
	void onePositionPerTick() {
		var publisher = new ChildPositionPublisher(SESSION, PLAYER);

		assertTrue(publisher.nextTick(7L), "the first position of a tick was refused");
		assertFalse(publisher.nextTick(7L), "a second position would go out in the same tick");
		assertFalse(publisher.nextTick(6L), "an earlier tick was published after a later one");
		assertTrue(publisher.nextTick(8L), "the next tick was refused");
	}

	@Test
	void aStalledChildCannotFloodByRepeatingItself() {
		var publisher = new ChildPositionPublisher(SESSION, PLAYER);
		publisher.nextTick(3L);

		for (int i = 0; i < 100; i++) {
			assertFalse(publisher.nextTick(3L), "a repeated tick was published");
		}
	}
}
