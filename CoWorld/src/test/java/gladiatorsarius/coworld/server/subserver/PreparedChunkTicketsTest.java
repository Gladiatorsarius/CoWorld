package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every path that ends a unit's preparation gives its tickets back, and every path that does not end it keeps them.
 *
 * <p>A ticket left behind forces a chunk in the world the next process takes over, and a ticket given back while the
 * unit still prepares puts that chunk back on the unload path that drops its capture as "the chunk is not loaded or was
 * replaced".
 */
class PreparedChunkTicketsTest {
	private static final Identifier OVERWORLD = Identifier.tryParse("minecraft:overworld");
	private static final ChunkPos WEST = new ChunkPos(-11, 7);
	private static final ChunkPos EAST = new ChunkPos(-10, 7);
	private static final TransferUnit UNIT = new TransferUnit(OVERWORLD, Set.of(WEST, EAST));

	@Test
	void aChunkInstalledTwiceTakesOneTicket() {
		var tickets = new Recording();

		tickets.holds.hold(OVERWORLD, WEST);
		tickets.holds.hold(OVERWORLD, WEST);

		assertEquals(List.of("take " + WEST), tickets.calls, "a resend-window install took a second ticket");
		assertEquals(1, tickets.holds.held());
	}

	@Test
	void aCommitGivesBackEveryTicketOfTheUnit() {
		var tickets = new Recording();
		tickets.holds.hold(OVERWORLD, WEST);
		tickets.holds.hold(OVERWORLD, EAST);

		tickets.holds.release(UNIT);

		// The order the unit's chunks are given back in is the order the unit itself holds them, which is a set's and
		// not this class's to promise: pinned here, the assertion passed or failed with the hash seed of the JVM, and
		// the mutation job's own coverage run is a JVM of its own (mutation-shard-1, 2027-01-02, "1 tests did not pass
		// without mutation").
		assertEquals(4, tickets.calls.size(), "the commit gave back something other than the unit's two tickets: "
			+ tickets.calls);
		assertEquals(2, tickets.calls.stream().filter(call -> call.startsWith("give ")).count(),
			"the commit did not give back every ticket of the unit: " + tickets.calls);
		assertTrue(tickets.calls.containsAll(List.of("take " + WEST, "take " + EAST, "give " + WEST, "give " + EAST)),
			"the commit did not give back the unit's tickets: " + tickets.calls);
		assertEquals(0, tickets.holds.held());
	}

	/**
	 * The path this class was added for: an attempt ends on this side without a commit and without an abort from the
	 * real server, on a refusal it cannot recover from. Before this, only a commit and an abort gave a ticket back, so
	 * the chunks an earlier member of the same unit had installed stayed forced until the child stopped.
	 */
	@Test
	void aTerminalRefusalGivesBackTheTicketsTheUnitAlreadyTook() {
		var tickets = new Recording();
		tickets.holds.hold(OVERWORLD, WEST);

		tickets.holds.release(UNIT);

		assertEquals(List.of("take " + WEST, "give " + WEST), tickets.calls,
			"a refused attempt left the ticket its first member took: " + tickets.calls);
		assertEquals(0, tickets.holds.held());
	}

	@Test
	void aStoppingChildGivesBackEverythingItStillHolds() {
		var tickets = new Recording();
		tickets.holds.hold(OVERWORLD, WEST);
		tickets.holds.hold(OVERWORLD, EAST);

		tickets.holds.releaseAll();

		assertEquals(2, tickets.calls.stream().filter(call -> call.startsWith("give ")).count());
		assertEquals(0, tickets.holds.held(), "a stopped child left a ticket forcing a chunk in the next process");
	}

	/** A unit that was never installed gives nothing back, however often it is released. */
	@Test
	void releasingAUnitNothingInstalledGivesNothingBack() {
		var tickets = new Recording();

		tickets.holds.release(UNIT);
		tickets.holds.release(null);

		assertEquals(List.of(), tickets.calls);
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
