package gladiatorsarius.coworld.server.subserver;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * The intake room is the only thing that lets the client release the snapshots it holds, so the report that carries it
 * cannot depend on the number changing: a first report lost on the way up would leave the client holding everything for
 * a child that runs and is handed nothing. The same goes for the count of frames this child has read, which is the only
 * way a client that has spent its room hears that it has any back.
 */
class SubServerIntakeRoomTest {
	private static final long NONE = -1L;

	@Test
	void theFirstReportIsAlwaysDue() {
		assertTrue(SubServerAgent.intakeRoomDue(0, -1, 0L, NONE, 100L, Long.MIN_VALUE),
			"the client holds every snapshot until it hears a room, so the first number is always sent");
	}

	@Test
	void aChangedNumberIsReportedAtOnce() {
		assertTrue(SubServerAgent.intakeRoomDue(3, 0, 7L, 7L, 100L, 99L), "a change is never held back for the beat");
	}

	@Test
	void framesThisChildReadAreReportedAtOnceEvenWhenTheWaitingCountDidNotMove() {
		// A refusal leaves the waiting count where it was. If the report only went out on that change, the client that
		// spent its room on the refused frames would never hear the room was back and would hold the unit for good.
		assertTrue(SubServerAgent.intakeRoomDue(0, 0, 308L, 0L, 100L, 99L),
			"a frame read is credit the client has back, and it has to be told");
	}

	@Test
	void anUnchangedNumberIsRepeatedOnTheSlowBeat() {
		assertFalse(SubServerAgent.intakeRoomDue(0, 0, 5L, 5L, 100L, 99L), "one frame per tail is not needed");
		assertTrue(SubServerAgent.intakeRoomDue(0, 0, 5L, 5L, 100L,
			100L - SubServerAgent.INTAKE_ROOM_REPEAT_TICKS), "but a lost report is repeated rather than never sent");
	}
}
