package gladiatorsarius.coworld.server.subserver;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The bookkeeping behind a prepared chunk staying resident. The ticket itself is applied on the server thread by
 * {@link PreparedChunkTickets#drain()}, so what is testable here is what the ticket means: one per chunk, owned by the
 * attempt that installed it, given back only when its last holder lets go.
 */
class PreparedChunkTicketsTest {
	private static final Identifier OVERWORLD = Identifier.tryParse("minecraft:overworld");
	private static final Identifier NETHER = Identifier.tryParse("minecraft:the_nether");
	private static final ChunkPos WEST = new ChunkPos(-11, 7);
	private static final ChunkPos EAST = new ChunkPos(-10, 7);
	private static final long FIRST = 9441L;
	private static final long SECOND = 9442L;

	@Test
	void aChunkInstalledTwiceTakesOneTicket() {
		var tickets = new Recording();

		assertTrue(tickets.holds.hold(FIRST, OVERWORLD, WEST));
		assertFalse(tickets.holds.hold(FIRST, OVERWORLD, WEST), "the resend window's second install takes no ticket");
		assertEquals(1, tickets.holds.held());

		tickets.holds.drain();

		assertEquals(List.of("take " + WEST), tickets.calls);
	}

	/**
	 * The ticket belongs to the attempt, not to the chunk. A stale attempt releasing a chunk a live retry has installed
	 * must not unload it: the retry would then capture nothing and never answer readiness, which is the fault this whole
	 * class exists to prevent.
	 */
	@Test
	void aStaleAttemptsReleaseDoesNotStripALiveAttemptsTicket() {
		var tickets = new Recording();
		tickets.holds.hold(FIRST, OVERWORLD, WEST);
		tickets.holds.hold(SECOND, OVERWORLD, WEST);
		tickets.holds.drain();

		assertEquals(0, tickets.holds.release(FIRST),
			"the stale attempt gave its hold back but the chunk's ticket stayed: a live attempt still holds it");
		tickets.holds.drain();

		assertEquals(List.of("take " + WEST), tickets.calls,
			"the chunk's ticket went with the stale attempt's hold: " + tickets.calls);
		assertEquals(1, tickets.holds.holdersOf(OVERWORLD, WEST), "the live retry still holds the chunk");

		assertEquals(1, tickets.holds.release(SECOND));
		tickets.holds.drain();
		assertEquals(List.of("take " + WEST, "give " + WEST), tickets.calls,
			"the last holder letting go did not give the ticket back");
	}

	@Test
	void aCommitGivesBackEveryChunkOfThatAttempt() {
		var tickets = new Recording();
		tickets.holds.hold(FIRST, OVERWORLD, WEST);
		tickets.holds.hold(FIRST, OVERWORLD, EAST);
		tickets.holds.drain();

		assertEquals(2, tickets.holds.release(FIRST));
		tickets.holds.drain();

		assertEquals(List.of("take " + WEST, "take " + EAST, "give " + WEST, "give " + EAST), tickets.calls);
		assertEquals(0, tickets.holds.held());
	}

	/** A release gives back that attempt's chunks only, never a chunk another attempt is preparing. */
	@Test
	void aReleaseLeavesAnotherAttemptsChunksHeld() {
		var tickets = new Recording();
		tickets.holds.hold(FIRST, OVERWORLD, WEST);
		tickets.holds.hold(SECOND, OVERWORLD, EAST);
		tickets.holds.drain();

		assertEquals(1, tickets.holds.release(FIRST), "only the released attempt's chunk is given back");
		tickets.holds.drain();

		assertEquals(List.of("take " + WEST, "take " + EAST, "give " + WEST), tickets.calls,
			"the other attempt's chunk lost its ticket: " + tickets.calls);
		assertEquals(1, tickets.holds.holdersOf(OVERWORLD, EAST));
	}

	@Test
	void theSamePositionInAnotherDimensionIsAnotherChunk() {
		var tickets = new Recording();
		tickets.holds.hold(FIRST, OVERWORLD, WEST);
		tickets.holds.hold(FIRST, NETHER, WEST);
		tickets.holds.drain();

		assertEquals(2, tickets.holds.held());
		assertEquals(List.of("take " + WEST, "take " + WEST), tickets.calls);
	}

	/** Nothing reaches the level until the drain, and the drain runs on the thread that may touch one. */
	@Test
	void nothingIsAppliedBeforeTheDrain() {
		var tickets = new Recording();
		tickets.holds.hold(FIRST, OVERWORLD, WEST);

		assertEquals(List.of(), tickets.calls, "a hold applied its ticket on the thread that queued it");

		assertEquals(1, tickets.holds.drain());
		assertEquals(List.of("take " + WEST), tickets.calls);
		assertEquals(0, tickets.holds.drain(), "a drained queue applies nothing twice");
	}

	private static final class Recording implements PreparedChunkTickets.Tickets {
		private final List<String> calls = new ArrayList<>();
		private final PreparedChunkTickets holds = new PreparedChunkTickets(this);

		@Override
		public void take(Identifier dimension, ChunkPos position) {
			calls.add("take " + position);
		}

		@Override
		public void give(Identifier dimension, ChunkPos position) {
			calls.add("give " + position);
		}
	}
}
