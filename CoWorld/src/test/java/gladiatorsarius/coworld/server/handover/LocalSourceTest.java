package gladiatorsarius.coworld.server.handover;

import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.logcapture.CapturedLog;
import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LocalSourceTest {
	private static final Identifier OVERWORLD = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final ChunkPos FIRST = new ChunkPos(1, 2);
	private static final ChunkPos SECOND = new ChunkPos(2, 2);
	private static final TransferUnit UNIT = new TransferUnit(OVERWORLD, Set.of(FIRST, SECOND));
	private static final long STOPPED_AT = 42L;

	private final List<CustomPacketPayload> reported = new ArrayList<>();
	/** The source's own boundary version for each member: the state the destination anchored its snapshot at. */
	private static final long SOURCE_VERSION = 5L;

	private final LocalSource source = new LocalSource(reported::add, () -> STOPPED_AT,
		(unit, dimension, chunk) -> UNIT.equals(unit) && OVERWORLD.equals(dimension) && UNIT.chunks().contains(chunk)
			? SOURCE_VERSION : 0L);

	@Test
	void theStopIsAnsweredWithAFinalMarkerNamingTheTickItStoppedAt() {
		assertTrue(source.accept(new HandoverPackets.Stop(7L, UNIT)));

		assertEquals(1, reported.size(), "one stop earns one marker");
		var marker = (HandoverPackets.FinalMarker) reported.getFirst();
		assertEquals(7L, marker.attemptId());
		var state = marker.state();
		assertEquals(STOPPED_AT, state.lastCompletedTicksAtStop().get(FIRST));
		assertEquals(STOPPED_AT, state.lastCompletedTicksAtStop().get(SECOND));
		for (var frontier : state.boundary().chunks().values()) {
			// The ledger accepts a frontier exactly one tick past the tick the member stopped at.
			assertEquals(STOPPED_AT + 1, frontier.completedTick());
		}
		assertEquals(UNIT.chunks(), state.boundary().chunks().keySet(), "every member of the unit is named");
		assertTrue(source.holding(7L));
	}

	/**
	 * The abort is answered here because this server is the attempt's source, which is the role the coordinator waits
	 * on. Without the answer the reservation stayed canceling, the source stayed stopped and the abort was re-sent every
	 * retry window for the life of the process - run 53297367253 re-sent one 5,553 times while the abort had in fact
	 * been consumed.
	 */
	@Test
	void theAbortIsAnsweredWithTheConfirmationTheCoordinatorWaitsFor() {
		assertTrue(source.accept(new HandoverPackets.Stop(9L, UNIT)));
		reported.clear();

		try (var capture = CapturedLog.attach("CoWorldServer")) {
			assertTrue(source.accept(new HandoverPackets.Abort(9L, true, null)));

			assertEquals(1, reported.size(), "the source's own confirmation is the answer the coordinator is waiting on");
			assertEquals(9L, ((HandoverPackets.AbortApplied) reported.getFirst()).attemptId());
			assertFalse(source.holding(9L), "the stop the abort ends is no longer held");
			var lines = capture.lines().stream().map(Object::toString)
				.filter(line -> line.contains("[handover] source answered abort")).toList();
			assertEquals(1, lines.size(), "the answer is reported once: " + capture.lines());
			assertTrue(lines.getFirst().contains("attempt=9"),
				"the line does not name the attempt: " + lines.getFirst());
		}
	}

	/**
	 * Only a held stop earns the answer, because a held stop is what makes this server the source. When the real server
	 * is the destination it never received the stop, LocalDestination owns the payload, and an answer from here would be
	 * refused by the ledger - blaming this role on every retry of an abort it was never the source of.
	 */
	@Test
	void anAbortForAnAttemptThisSourceNeverStoppedIsNotAnswered() {
		assertFalse(source.accept(new HandoverPackets.Abort(10L, false, null)));

		assertTrue(reported.isEmpty(), "the role that has to confirm is the source, and this server is not it");
	}

	/**
	 * The frontier names the version the source's own boundary carries. A zero is a frontier behind the readiness the
	 * ledger holds - the destination anchored the member at the version its snapshot named - and the ledger refuses the
	 * marker without saying which number was wrong: the chain then waits out its budget for a stop that already happened.
	 */
	@Test
	void theFinalFrontierCarriesTheSourcesOwnVersionAndNotZero() {
		assertTrue(source.accept(new HandoverPackets.Stop(8L, UNIT)));

		var state = ((HandoverPackets.FinalMarker) reported.getFirst()).state();
		for (var frontier : state.boundary().chunks().values()) {
			assertEquals(SOURCE_VERSION, frontier.version(), "the frontier carries the source's own boundary version");
		}
	}

	@Test
	void eachStopGetsItsOwnCorrelationId() {
		source.accept(new HandoverPackets.Stop(9L, UNIT));
		source.accept(new HandoverPackets.Stop(10L, UNIT));

		var first = ((HandoverPackets.FinalMarker) reported.get(0)).state().stateId();
		var second = ((HandoverPackets.FinalMarker) reported.get(1)).state().stateId();

		assertFalse(first.equals(second), "the correlation id ties one marker to one installation, not to the unit");
	}

	@Test
	void aCommitEndsTheStopItHeld() {
		source.accept(new HandoverPackets.Stop(11L, UNIT));

		assertTrue(source.accept(new HandoverPackets.Commit(11L, new HandoverPackets.OwnerRef(
			new java.util.UUID(0L, 5L)), 1L)));

		assertFalse(source.holding(11L));
	}

	@Test
	void aCommitForAnAttemptThisSourceNeverHeldIsNotConsumed() {
		assertFalse(source.accept(new HandoverPackets.Commit(99L, new HandoverPackets.OwnerRef(
			new java.util.UUID(0L, 5L)), 1L)), "a commit for nothing this source held is not this source's to consume");
	}

	@Test
	void aStopSaysWhichAttemptStoppedAndHowMuchItHeld() {
		try (var capture = CapturedLog.attach("CoWorldServer")) {
			source.accept(new HandoverPackets.Stop(14L, UNIT));

			var lines = capture.lines().stream().map(Object::toString)
				.filter(line -> line.contains("[handover] source stopped")).toList();
			assertEquals(1, lines.size(), "a stop is reported once: " + capture.lines());
			assertTrue(lines.getFirst().contains("attempt=14"), "the line does not name the attempt: " + lines.getFirst());
		}
	}

	@Test
	void anAbortEndsTheStopItHeld() {
		source.accept(new HandoverPackets.Stop(12L, UNIT));

		assertTrue(source.accept(new HandoverPackets.Abort(12L, false, null)));

		assertFalse(source.holding(12L));
	}
}
