package gladiatorsarius.coworld.server.subserver;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * The intake room is the only thing that lets the client release the snapshots it holds, so the report that carries it
 * cannot depend on the number changing: a first report lost on the way up would leave the client holding everything for
 * a child that runs and is handed nothing.
 */
class SubServerIntakeRoomTest {
	@Test
	void theFirstReportIsAlwaysDue() {
		assertTrue(SubServerAgent.intakeRoomDue(0, -1, 100L, Long.MIN_VALUE),
			"the client holds every snapshot until it hears a room, so the first number is always sent");
	}

	@Test
	void aChangedNumberIsReportedAtOnce() {
		assertTrue(SubServerAgent.intakeRoomDue(3, 0, 100L, 99L), "a change is never held back for the beat");
	}

	@Test
	void anUnchangedNumberIsRepeatedOnTheSlowBeat() {
		assertFalse(SubServerAgent.intakeRoomDue(0, 0, 100L, 99L), "one frame per tail is not needed");
		assertTrue(SubServerAgent.intakeRoomDue(0, 0, 100L,
			100L - SubServerAgent.INTAKE_ROOM_REPEAT_TICKS), "but a lost report is repeated rather than never sent");
	}
}
