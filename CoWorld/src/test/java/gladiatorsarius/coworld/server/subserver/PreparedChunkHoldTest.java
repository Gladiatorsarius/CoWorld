package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.protocol.SnapshotPackets.Snapshot;
import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The composition of the prepared-chunk holds: which snapshot is held at all, and whose release a refusal's release
 * belongs to.
 *
 * <p>Both answers come from the offer that authorized the chunk, and getting either wrong is silent. A chunk held under
 * no attempt can only be released by guessing, which is how a stale attempt strips a live retry's ticket; a chunk no
 * offer names that is held anyway stays ticketed for the child's whole life.
 */
class PreparedChunkHoldTest {
	private static final Identifier DIMENSION = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final UUID SESSION = new UUID(0L, 0xAA);
	private static final long ATTEMPT = 9441L;
	private static final long GENERATION = 4L;
	private static final ChunkPos OFFERED = new ChunkPos(-11, 7);
	private static final ChunkPos VIEW = new ChunkPos(9, 9);

	@Test
	void aSnapshotTheOfferNamesIsHeldUnderThatAttempt() {
		var offers = new SubServerOffers();
		offer(offers, OFFERED);

		assertEquals(ATTEMPT, SubServerAgent.holderFor(SESSION, offers, snapshot(OFFERED, GENERATION)),
			"the offered chunk's install belongs to the attempt that was offered it");
	}

	@Test
	void aSnapshotNoOfferNamesIsNotHeld() {
		var offers = new SubServerOffers();
		offer(offers, OFFERED);

		assertEquals(-1L, SubServerAgent.holderFor(SESSION, offers, snapshot(VIEW, GENERATION)),
			"a view chunk's install has no attempt behind it, so nothing may hold it");
		assertEquals(-1L, SubServerAgent.holderFor(SESSION, offers, snapshot(OFFERED, GENERATION + 1)),
			"nor does the right chunk at a generation no offer names");
		assertEquals(-1L, SubServerAgent.holderFor(new UUID(0L, 0xBB), offers, snapshot(OFFERED, GENERATION)),
			"nor does another session's offer");
		assertEquals(-1L, SubServerAgent.holderFor(null, offers, snapshot(OFFERED, GENERATION)),
			"a child with no session names no attempt at all");
	}

	/** An unnamed holder takes no ticket, so the guard the install relies on is the class's own, not its caller's. */
	@Test
	void anUnnamedHolderTakesNoTicket() {
		var tickets = new Recording();

		assertFalse(tickets.holds.hold(-1L, DIMENSION, OFFERED), "an unnamed holder is not a hold");
		assertEquals(0, tickets.holds.held());
		assertEquals(0, tickets.holds.drain(), "and it queued no ticket to apply");
		assertTrue(tickets.calls.isEmpty());
	}

	/** A refusal releases the attempt that installed the chunk, which is what the offer lookup answers. */
	@Test
	void aRefusalsReleaseGivesBackOnlyThatAttemptsChunks() {
		var offers = new SubServerOffers();
		offer(offers, OFFERED);
		long holder = SubServerAgent.holderFor(SESSION, offers, snapshot(OFFERED, GENERATION));
		var tickets = new Recording();
		tickets.holds.hold(holder, DIMENSION, OFFERED);
		tickets.holds.hold(ATTEMPT + 1, DIMENSION, VIEW);
		tickets.holds.drain();

		assertEquals(1, tickets.holds.release(holder));
		tickets.holds.drain();

		assertEquals(List.of("take " + OFFERED, "take " + VIEW, "give " + OFFERED), tickets.calls,
			"the refusal gave back the wrong set: " + tickets.calls);
	}

	private static void offer(SubServerOffers offers, ChunkPos chunk) {
		offers.offer(new HandoverPackets.Offer(ATTEMPT, new TransferUnit(DIMENSION, Set.of(chunk)),
			new HandoverPackets.OwnerRef(new UUID(0L, 0xCC)), new HandoverPackets.OwnerRef(SESSION),
			Map.of(chunk, GENERATION)), SESSION);
	}

	private static Snapshot snapshot(ChunkPos chunk, long generation) {
		return new Snapshot(SESSION, DIMENSION, chunk.x(), chunk.z(), 100L, 2L, generation, new byte[]{1});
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
