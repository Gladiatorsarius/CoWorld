package gladiatorsarius.coworld.client.subserver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class ClientHandBacksTest {
	private final List<Runnable> dispatched = new ArrayList<>();
	private int handBacks;
	private boolean explode;
	private final ClientHandBacks backs = new ClientHandBacks(() -> {
		handBacks++;
		if (explode) throw new IllegalStateException("child will not stop");
	}, dispatched::add);

	@Test
	void aDisconnectHandsTheChildBackOnceOnTheDispatcherThread() {
		assertTrue(backs.onDisconnect());

		assertEquals(0, handBacks, "nothing runs inside the disconnect event");
		assertEquals(1, dispatched.size());
		dispatched.getFirst().run();
		assertEquals(1, handBacks);
		assertTrue(backs.handedBack());
	}

	@Test
	void aSecondDisconnectForTheSameConnectionDoesNothing() {
		backs.onDisconnect();

		assertFalse(backs.onDisconnect());
		assertEquals(1, dispatched.size());
	}

	@Test
	void aJoinArmsTheNextHandBack() {
		backs.onDisconnect();
		backs.onJoin();

		assertFalse(backs.handedBack());
		assertTrue(backs.onDisconnect());
		assertEquals(2, dispatched.size());
	}

	@Test
	void aHandBackThatThrowsDoesNotEscapeTheDispatchedTask() {
		explode = true;
		backs.onDisconnect();

		dispatched.getFirst().run();

		assertEquals(1, handBacks);
		assertTrue(backs.handedBack(), "a failed hand-back is not retried into a loop");
	}
}
