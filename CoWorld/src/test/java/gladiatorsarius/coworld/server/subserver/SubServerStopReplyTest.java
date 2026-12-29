package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SubServerStopReplyTest {
	private static final Identifier WORLD = Identifier.parse("minecraft:overworld");
	private static final ChunkPos WEST = new ChunkPos(2, 3);
	private static final ChunkPos EAST = new ChunkPos(3, 3);
	private static final TransferUnit UNIT = new TransferUnit(WORLD, Set.of(WEST, EAST));
	private static final UUID STATE_ID = new UUID(0L, 0x5EEDL);

	private static Map<ChunkPos, byte[]> noWindows() {
		return Map.of();
	}

	/** The state a reply carries, failing the test when it refused instead. */
	private static gladiatorsarius.coworld.common.protocol.HandoverPackets.FinalState sent(
			SubServerStopReply.Reply reply) {
		return ((SubServerStopReply.Reply.Sent) reply).state();
	}

	private static Map<ChunkPos, Long> stoppedAt(long tick) {
		return Map.of(WEST, tick, EAST, tick);
	}

	private static Map<ChunkPos, SubServerChunkVersions.Boundary> frontier(long tick, long version) {
		return Map.of(WEST, new SubServerChunkVersions.Boundary(tick, version),
			EAST, new SubServerChunkVersions.Boundary(tick, version));
	}

	@Test
	void aFrontierThatIsNotTheTickAfterTheStopIsRefused() {
		var reply = SubServerStopReply.stateFor(UNIT, stoppedAt(1L), frontier(1L, 2L), noWindows(), STATE_ID);
		assertTrue(reply instanceof SubServerStopReply.Reply.Refused,
			"a frontier level with the stop tick is the state the ledger refuses, so it is never sent");
		assertTrue(((SubServerStopReply.Reply.Refused) reply).reason().contains("one tick past"),
			"and the refusal says which member has no frontier past its stop, got "
				+ ((SubServerStopReply.Reply.Refused) reply).reason());
	}

	@Test
	void theStateNamesTheStopTickAndTheNextCompletedFrontier() {
		var state = sent(SubServerStopReply.stateFor(UNIT, stoppedAt(1L), frontier(2L, 5L), noWindows(), STATE_ID));

		assertEquals(STATE_ID, state.stateId(), "the correlation id travels with the marker");
		assertEquals(1L, state.lastCompletedTicksAtStop().get(WEST), "the tick the member had at the stop");
		assertEquals(2L, state.boundary().chunks().get(WEST).completedTick(),
			"and the next completed tick as its frontier");
		assertEquals(5L, state.boundary().chunks().get(WEST).version(), "at the version it holds there");
		assertTrue(state.inputs().isEmpty(), "a member with no lane carries no bookkeeping");
	}

	@Test
	void aWindowThatDoesNotFitTheFrameIsRefusedForItsOwnReason() {
		var huge = new byte[SubServerStopReply.MAX_ENCODED_BYTES + 1];
		var reply = SubServerStopReply.stateFor(UNIT, stoppedAt(1L), frontier(2L, 5L),
			Map.of(WEST, huge, EAST, new byte[] {1}), STATE_ID);

		assertTrue(reply instanceof SubServerStopReply.Reply.Refused, "a window past the frame bound is refused");
		assertTrue(((SubServerStopReply.Reply.Refused) reply).reason().contains("does not fit the frame"),
			"and the refusal is about the size, not about a missing boundary");
	}

	@Test
	void theWindowTheReplyCarriesIsTheOneItWasGiven() {
		var state = sent(SubServerStopReply.stateFor(UNIT, stoppedAt(1L), frontier(2L, 5L),
			Map.of(WEST, new byte[] {4, 5}), STATE_ID));

		assertEquals(java.util.Arrays.toString(new byte[] {4, 5}),
			java.util.Arrays.toString(state.inputs().get(WEST).bytes()),
			"the bookkeeping the lane held when it was frozen is what the reply carries");
		assertFalse(state.inputs().containsKey(EAST), "a member with no window carries none");
	}

	@Test
	void aMemberWithNoCapturedStopIsRefused() {
		assertTrue(SubServerStopReply.stateFor(UNIT, Map.of(WEST, 1L), frontier(2L, 5L), noWindows(), STATE_ID)
			instanceof SubServerStopReply.Reply.Refused,
			"a member nothing captured has no tick to report, so the reply is refused");
	}

	@Test
	void theLedgerAcceptsTheStateTheReplyBuilds() {
		var from = new OwnershipLedger.SubServer(new UUID(0L, 0xA1L));
		var to = new OwnershipLedger.SubServer(new UUID(0L, 0xB2L));
		var ledger = new OwnershipLedger(10);
		var first = ledger.offer(UNIT, OwnershipLedger.RealServer.INSTANCE, from, 0).orElseThrow();
		var firstBoundary = new OwnershipLedger.Boundary(Map.of(
			WEST, new OwnershipLedger.Frontier(0L, 1L), EAST, new OwnershipLedger.Frontier(0L, 1L)));
		var firstFinal = new OwnershipLedger.Boundary(Map.of(
			WEST, new OwnershipLedger.Frontier(1L, 2L), EAST, new OwnershipLedger.Frontier(1L, 2L)));
		var firstStopped = new OwnershipLedger.FinalState(Map.of(WEST, 0L, EAST, 0L), firstFinal, new UUID(0L, 3L));
		assertTrue(ledger.ready(first, from, firstBoundary, 0), "the source is ready");
		assertTrue(ledger.requestStop(first, true, 0), "the real server is asked to stop");
		assertTrue(ledger.sourceStopped(first, OwnershipLedger.RealServer.INSTANCE, firstStopped, 1),
			"the real server reports its final state");
		assertTrue(ledger.destinationInstalled(first, from, firstStopped, 2).isPresent(), "the child takes the unit");

		var offer = ledger.offer(UNIT, from, to, 0).orElseThrow();
		var boundary = new OwnershipLedger.Boundary(Map.of(
			WEST, new OwnershipLedger.Frontier(1L, 2L), EAST, new OwnershipLedger.Frontier(1L, 2L)));
		assertTrue(ledger.ready(offer, to, boundary, 0), "the destination is ready");
		assertTrue(ledger.requestStop(offer, true, 0), "the source is asked to stop");

		var state = sent(SubServerStopReply.stateFor(UNIT, stoppedAt(1L), frontier(2L, 5L), noWindows(), STATE_ID));
		// The ledger gets exactly the boundary the reply built, not a fixture that happens to look like it: a fixture
		// is how this test passed while the reply's own version was never the one the ledger checked.
		var fromReply = new java.util.HashMap<ChunkPos, OwnershipLedger.Frontier>();
		state.boundary().chunks().forEach((chunk, frontier) ->
			fromReply.put(chunk, new OwnershipLedger.Frontier(frontier.completedTick(), frontier.version())));
		var accepted = new OwnershipLedger.FinalState(state.lastCompletedTicksAtStop(),
			new OwnershipLedger.Boundary(fromReply), state.stateId());

		assertTrue(ledger.sourceStopped(offer, from, accepted, 1),
			"a state whose frontier is one tick past its stop tick is what the ledger accepts");
		assertFalse(ledger.sourceStopped(offer, from, new OwnershipLedger.FinalState(state.lastCompletedTicksAtStop(),
			new OwnershipLedger.Boundary(Map.of(
				WEST, new OwnershipLedger.Frontier(1L, 2L), EAST, new OwnershipLedger.Frontier(1L, 2L))),
			state.stateId()), 2),
			"while a frontier level with the stop tick is refused, which is the failure this test exists for");
	}
}
