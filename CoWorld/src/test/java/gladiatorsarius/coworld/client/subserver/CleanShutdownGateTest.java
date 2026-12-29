package gladiatorsarius.coworld.client.subserver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * The gate a leave asks before it closes: when a close is held, what the real server is told, and how the wait ends.
 */
class CleanShutdownGateTest {
	private final List<String> ran = new ArrayList<>();
	private final List<String> sent = new ArrayList<>();

	private Runnable close(String name) {
		return () -> ran.add(name);
	}

	private CleanShutdownGate gate(boolean childUp, int timeoutTicks) {
		return new CleanShutdownGate(new CleanShutdown(timeoutTicks), () -> childUp,
			() -> sent.add("leaving"));
	}

	@AfterEach
	void forgetTheInstalledGate() {
		CleanShutdownGate.uninstall();
	}

	@Test
	void aLeaveWithNoChildToHandBackClosesAtOnce() {
		var gate = gate(false, 5);

		assertFalse(gate.holdClose(close("disconnect")), "nothing is waited for");
		assertTrue(sent.isEmpty(), "the real server is not told");
		assertTrue(ran.isEmpty(), "and the close is the caller's");
	}

	@Test
	void aLeaveWithAChildHoldsTheCloseAndAsksOnce() {
		var gate = gate(true, 5);

		assertTrue(gate.holdClose(close("disconnect")), "the close is held");
		assertEquals(List.of("leaving"), sent, "the real server was told this client is leaving");
		assertTrue(ran.isEmpty(), "a held close does not run");

		assertTrue(gate.holdClose(close("second")), "a second close is held too");
		assertEquals(List.of("leaving"), sent, "and does not ask a second time");
	}

	@Test
	void theAnswerEndsTheWait() {
		var gate = gate(true, 5);
		gate.holdClose(close("disconnect"));

		assertTrue(gate.endWait(), "the answer ended the wait");
		assertEquals(List.of("disconnect"), ran, "and the held close ran");
		assertFalse(gate.endWait(), "a second answer ends nothing");
	}

	@Test
	void theTimeoutEndsTheWait() {
		var gate = gate(true, 3);
		gate.holdClose(close("disconnect"));

		gate.tickWait();
		gate.tickWait();
		assertTrue(ran.isEmpty(), "the wait is not over yet");
		gate.tickWait();

		assertEquals(List.of("disconnect"), ran, "the last tick closes anyway");
	}

	@Test
	void aLeaveTheRealServerCannotBeToldClosesAtOnce() {
		var gate = new CleanShutdownGate(new CleanShutdown(5), () -> true, () -> {
			throw new IllegalStateException("no channel");
		});

		assertTrue(gate.holdClose(close("disconnect")), "the caller must not run it");
		assertEquals(List.of("disconnect"), ran, "nothing is waited for, so the held close ran");
	}

	@Test
	void noInstalledGateLetsTheCloseThrough() {
		CleanShutdownGate.uninstall();

		assertFalse(CleanShutdownGate.hold(close("disconnect")));
		assertFalse(CleanShutdownGate.holding(), "no close is held");
	}

	@Test
	void aCloseIsHeldOnlyWhileTheWaitRuns() {
		CleanShutdownGate.install(gate(true, 5));

		assertTrue(CleanShutdownGate.hold(close("disconnect")));
		assertTrue(CleanShutdownGate.holding(), "the wait is the one window a closed listener takes a payload in");

		assertTrue(CleanShutdownGate.replied());
		assertFalse(CleanShutdownGate.holding(), "the answer ended it");
	}

	@Test
	void aJoinEndsTheWaitTheConnectionBeforeItLeft() {
		CleanShutdownGate.install(gate(true, 5));
		CleanShutdownGate.hold(close("disconnect"));

		assertTrue(CleanShutdownGate.abandon(), "the join ended the wait it inherited");
		assertEquals(List.of("disconnect"), ran, "and the held close ran before the new session was bound");
		assertFalse(CleanShutdownGate.abandon(), "there is no second wait to end");
	}
}
