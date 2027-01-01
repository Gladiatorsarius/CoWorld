package gladiatorsarius.coworld.client.subserver;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The arithmetic that keeps this client from putting more snapshot frames on the link than its child's intake can
 * hold. The numbers are the ones run 53175099615's second attempt produced: a 64-slot intake, 308 frames read in about
 * a second, 101 of them refused, while the client had been told room 64 over and over.
 */
class IntakeCreditTest {
    private static final int CAPACITY = 64;

    @Test
    void aChildThatHasNotReportedIsNotAFullIntake() {
        assertEquals(0, IntakeCredit.allowance(-1, -1, 0L, -1L, false), "nothing may go before the first report");
        assertEquals(0, IntakeCredit.allowance(-1, -1, 0L, -1L, true), "not even a unit's own snapshot");
    }

    @Test
    void theFirstReportGrantsTheWholeIntake() {
        assertEquals(CAPACITY, IntakeCredit.allowance(CAPACITY, 0, 0L, 0L, false));
    }

    @Test
    void theSameReportTwiceGrantsNothingMoreWhileNothingWasRead() {
        // The defect this class exists for: the child reports room 64 at every tail, and a client that spends each
        // report as fresh credit sends 64 more every time. After one full batch nothing may go until the child says
        // it read something.
        assertEquals(0, IntakeCredit.allowance(CAPACITY, 0, CAPACITY, 0L, false),
            "a repeated room report must not grant a second batch");
        assertEquals(0, IntakeCredit.allowance(CAPACITY, 0, CAPACITY, 0L, true),
            "and a unit's own snapshot may not break the bound either");
    }

    @Test
    void framesTheChildReadReturnTheirCredit() {
        // Half of what went out has been read: that much room is back, and no more.
        assertEquals(CAPACITY / 2, IntakeCredit.allowance(CAPACITY, 0, CAPACITY, CAPACITY / 2, false));
        // All of it read, so the whole intake is free again.
        assertEquals(CAPACITY, IntakeCredit.allowance(CAPACITY, 0, CAPACITY, CAPACITY, false));
    }

    @Test
    void aRefusedFrameStillCountsAsReadSoTheSenderNeverStalls() {
        // The child refused every frame it was sent. A refusal the client is not told about is credit that never comes
        // back, and a client out of credit stops sending for good: the count has to move on a refusal too.
        assertEquals(CAPACITY, IntakeCredit.allowance(CAPACITY, 0, CAPACITY, CAPACITY, false));
    }

    @Test
    void whatIsWaitingInTheIntakeIsNotRoom() {
        assertEquals(0, IntakeCredit.allowance(CAPACITY, CAPACITY, 0L, 0L, false), "a full intake has no room");
        assertEquals(10, IntakeCredit.allowance(CAPACITY, CAPACITY - 10, 0L, 0L, false));
    }

    @Test
    void aUnitBeingPreparedMayTakeOneFrameTheRoomDoesNotCover() {
        assertEquals(1, IntakeCredit.allowance(CAPACITY, CAPACITY, 0L, 0L, true),
            "the child drops a view snapshot for an offered chunk, so one frame may go");
        assertEquals(0, IntakeCredit.allowance(CAPACITY, CAPACITY, CAPACITY, 0L, true),
            "but not while the pipe is already full, which is the flood itself");
    }

    @Test
    void aNewChildStartsFromZero() {
        // Both counters belong to one child. A client that keeps the old ones holds the new child's first snapshots
        // for frames it never received, or hands it credit it never reported.
        assertEquals(0, IntakeCredit.allowance(CAPACITY, 0, CAPACITY * 3, 0L, false), "the old child's sends");
        assertEquals(CAPACITY, IntakeCredit.allowance(CAPACITY, 0, 0L, 0L, false), "the new child's own numbers");
    }
}
