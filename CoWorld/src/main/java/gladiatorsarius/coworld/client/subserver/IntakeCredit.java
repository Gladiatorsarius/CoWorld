package gladiatorsarius.coworld.client.subserver;

/**
 * How many snapshot frames this client may put on the link to its child right now.
 *
 * <p>The child reports its intake as a level: the room it has, which is its capacity less what is waiting in it. A
 * client that spends each report as fresh credit for another capacity worth of frames puts far more on the link than
 * the intake has slots. Run 53175099615's second attempt is the measurement: 308 frames read by a 64-slot intake in
 * about a second, 101 of them refused, because a child that drains its queue at every tail reports the same room up
 * to twenty times a second and nothing on either side counted the frames already in the pipe.
 *
 * <p>So the credit is cumulative rather than per report. {@code sent} and {@code consumed} are counts for the whole
 * life of one child, and what the child has not read yet is their difference. Only
 * {@code capacity - waiting - unread} may go out, which bounds the pipe and the queue together by the intake's own
 * capacity.
 *
 * <p>Both counters belong to one child. A child that starts reports its own numbers from zero, so the client resets
 * its own when it installs a new link: a number carried across would either hand the new child the old one's credit
 * or hold it for frames it never received.
 */
public final class IntakeCredit {
    private IntakeCredit() {
    }

    /** Whether the child has reported an intake at all. -1 is "not yet", which is not a full intake. */
    public static boolean reported(int capacity) {
        return capacity > 0;
    }

    /**
     * The frames this client may send now.
     *
     * @param capacity  the intake's capacity, from the child's last report
     * @param waiting   what the child said was waiting in its intake in that report
     * @param sent      frames this client has put on the link to this child
     * @param consumed  frames this child has read, whatever it did with them
     * @param preferred whether a snapshot for the unit being prepared is held
     */
    public static int allowance(int capacity, int waiting, long sent, long consumed, boolean preferred) {
        if (capacity <= 0 || waiting < 0 || consumed < 0) {
            return 0;
        }
        long unread = Math.max(0L, sent - consumed);
        long room = (long) capacity - waiting - unread;
        if (room > 0) {
            return (int) Math.min(room, capacity);
        }
        // A unit being prepared outranks the view: the child drops a view snapshot to make room for an offered chunk,
        // so one frame may go while nothing is unread. It never goes past the capacity, because a forced frame into a
        // full pipe is the flood this class exists to stop.
        if (preferred && unread < capacity) {
            return 1;
        }
        return 0;
    }
}
