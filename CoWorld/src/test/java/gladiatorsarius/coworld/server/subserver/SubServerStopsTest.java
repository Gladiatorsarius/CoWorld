package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.protocol.InputPackets;
import gladiatorsarius.coworld.common.protocol.InputRelay;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.deltasync.InputSnapshotCodecs;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The stop book without a server: a real channel, a real lane and a real window, so a capture that quietly takes
 * nothing is caught here rather than in the game test that runs once per CI.
 */
class SubServerStopsTest {
	private static final Identifier WORLD = Identifier.parse("minecraft:overworld");
	private static final ChunkPos CHUNK = new ChunkPos(2, 3);
	private static final ChunkHashComparer.ChunkKey KEY = new ChunkHashComparer.ChunkKey(WORLD, CHUNK);
	private static final TransferUnit UNIT = new TransferUnit(WORLD, Set.of(CHUNK));
	private static final UUID SESSION = new UUID(0L, 0xC0FFEEL);
	private static final long GENERATION = 3L;
	private static final UUID CAUSE = new UUID(0L, 0xACEDL);
	private static final InputPackets.BlockUpdate UPDATE =
		new InputPackets.BlockUpdate(1, 64, 1, "minecraft:andesite");

	/** A child that owns whatever the predicate says, at this test's session and generation. */
	private static SubServerInputChannel.Lanes lanes(java.util.function.Predicate<ChunkHashComparer.ChunkKey> owned) {
		return new SubServerInputChannel.Lanes() {
			@Override
			public Optional<SubServerInputLane> laneFor(ChunkHashComparer.ChunkKey chunk, UUID ownerSession,
					long generation) {
				return owns(chunk, ownerSession, generation)
					? Optional.of(new SubServerInputLane(chunk, SESSION, GENERATION, (edited, update) -> { }))
					: Optional.empty();
			}

			@Override
			public boolean owns(ChunkHashComparer.ChunkKey chunk, UUID ownerSession, long generation) {
				return owned.test(chunk) && SESSION.equals(ownerSession) && generation == GENERATION;
			}
		};
	}

	private static SubServerInputChannel channel() {
		return new SubServerInputChannel(lanes(chunk -> chunk.equals(KEY)));
	}

	/** A boundary source that has reported one completed tick past the anchor, which is what a cycle does. */
	private static SubServerStops.Boundaries oneTickPast(SubServerChunkVersions versions) {
		return (dimension, position) -> versions.boundary(dimension, position)
			.map(boundary -> new SubServerChunkVersions.Boundary(boundary.completedTick() + 1, boundary.version()));
	}

	private static byte[] frame(ChunkPos chunk, long sequence, UUID cause) {
		var action = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
		InputPackets.BlockUpdate.CODEC.encode(action, UPDATE);
		byte[] bytes = new byte[action.readableBytes()];
		action.readBytes(bytes);
		action.release();
		return InputRelay.deliveryFrame(new InputPackets.Delivery(
			new InputPackets.Scope(WORLD, chunk.x(), chunk.z(), SESSION, GENERATION), sequence, cause, bytes));
	}

	private static byte[] frame(long sequence, UUID cause) {
		var action = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
		InputPackets.BlockUpdate.CODEC.encode(action, UPDATE);
		byte[] bytes = new byte[action.readableBytes()];
		action.readBytes(bytes);
		action.release();
		return InputRelay.deliveryFrame(new InputPackets.Delivery(
			new InputPackets.Scope(WORLD, CHUNK.x(), CHUNK.z(), SESSION, GENERATION), sequence, cause, bytes));
	}

	@Test
	void aCaptureKeepsTheWindowItsLaneHeldAndDropsTheLane() {
		var channel = channel();
		assertEquals(SubServerInputChannel.Routed.ACCEPTED, channel.receive(frame(1L, CAUSE)));
		var versions = new SubServerChunkVersions();
		assertTrue(versions.anchor(WORLD, CHUNK, 40L, 3L));
		var stops = new SubServerStops();
		assertEquals(SubServerStops.Admission.NEW, stops.stop(7L, UNIT));

		assertEquals(1, stops.capture(oneTickPast(versions), versions::installedAnchor, channel, 40L), "the stop is frozen once");
		var pending = stops.nextToReport(41L);

		assertNotNull(pending, "the tail after the capture answers it");
		assertTrue(pending.getValue().windows().containsKey(CHUNK),
			"the bookkeeping its lane held travels with the reply");
		assertTrue(pending.getValue().frozen().containsKey(CHUNK), "and the lane itself is kept for a hand-back");
		assertTrue(channel.lane(KEY).isEmpty(), "while the lane is gone, so nothing applies behind the reply");
	}

	@Test
	void anAttemptTheReaderAbortedDuringTheCaptureIsNotFrozen() {
		var channel = channel();
		assertEquals(SubServerInputChannel.Routed.ACCEPTED, channel.receive(frame(1L, CAUSE)));
		var versions = new SubServerChunkVersions();
		assertTrue(versions.anchor(WORLD, CHUNK, 40L, 3L));
		var stops = new SubServerStops();
		assertEquals(SubServerStops.Admission.NEW, stops.stop(1L, UNIT));
		var second = new TransferUnit(WORLD, Set.of(new ChunkPos(6, 3)));
		assertEquals(SubServerStops.Admission.NEW, stops.stop(2L, second));

		// The reader aborts the second attempt while the capture is walking the book: the abort hands its lanes back
		// to the restoring queue, so a capture that froze it afterwards would take lanes nothing puts back.
		boolean[] aborted = {false};
		int captured = stops.capture((dimension, position) -> {
			if (!aborted[0]) {
				aborted[0] = true;
				stops.abort(2L);
			}
			return versions.boundary(dimension, position)
				.map(boundary -> new SubServerChunkVersions.Boundary(boundary.completedTick() + 1, boundary.version()));
		}, versions::installedAnchor, channel, 40L);

		assertEquals(1, captured, "only the attempt still in the book is frozen");
		assertNotNull(stops.nextToReport(41L), "and the one still in the book is answered");
		assertEquals(1L, stops.nextToReport(41L).getKey(), "which is the attempt that was not aborted");
	}

	@Test
	void theTailThatFrozeTheStopDoesNotAnswerIt() {
		var channel = channel();
		assertEquals(SubServerInputChannel.Routed.ACCEPTED, channel.receive(frame(1L, CAUSE)));
		var versions = new SubServerChunkVersions();
		assertTrue(versions.anchor(WORLD, CHUNK, 40L, 3L));
		var stops = new SubServerStops();
		assertEquals(SubServerStops.Admission.NEW, stops.stop(7L, UNIT));
		stops.capture(oneTickPast(versions), versions::installedAnchor, channel, 40L);

		assertNull(stops.nextToReport(40L), "the tick after the stop has not completed at the tail that froze it");
		assertNotNull(stops.nextToReport(41L), "it is answered one tail later");
	}

	@Test
	void aWindowPastTheCodecBoundRefusesTheReplyForItsOwnReason() {
		var channel = channel();
		for (int i = 0; i <= InputSnapshotCodecs.LIMITS.pendingCount(); i++) {
			channel.receive(frame(i + 1L, new UUID(0L, 500L + i)));
		}
		var versions = new SubServerChunkVersions();
		assertTrue(versions.anchor(WORLD, CHUNK, 40L, 3L));
		var stops = new SubServerStops();
		assertEquals(SubServerStops.Admission.NEW, stops.stop(9L, UNIT));
		stops.capture(oneTickPast(versions), versions::installedAnchor, channel, 40L);

		var pending = stops.nextToReport(41L);

		assertNotNull(pending, "the attempt is still answered, with a refusal rather than silence");
		assertNotNull(pending.getValue().refusal(), "a window past the codec's bound cannot be answered");
		assertTrue(pending.getValue().refusal().contains("does not encode"),
			"and the refusal is about the bookkeeping, not about a missing boundary, got "
				+ pending.getValue().refusal());
	}

	@Test
	void aBoundaryThatNeverLeftTheAnchorRefusesTheReply() {
		var channel = channel();
		assertEquals(SubServerInputChannel.Routed.ACCEPTED, channel.receive(frame(1L, CAUSE)));
		var versions = new SubServerChunkVersions();
		assertTrue(versions.anchor(WORLD, CHUNK, 40L, 3L));
		var stops = new SubServerStops();
		assertEquals(SubServerStops.Admission.NEW, stops.stop(13L, UNIT));

		// The source reports exactly the anchor, which is what happens when no cycle has run for this chunk - or when the
		// cycles are registered after the capture. Either way a reply now would name a tick nothing produced.
		stops.capture(versions::boundary, versions::installedAnchor, channel, 40L);
		var pending = stops.nextToReport(41L);

		assertNotNull(pending);
		assertNotNull(pending.getValue().refusal(), "a boundary that never moved past the anchor refuses the reply");
		assertTrue(pending.getValue().refusal().contains("no cycle has reported a completed tick"),
			"and says so by name rather than as a missing boundary, got " + pending.getValue().refusal());
		assertTrue(pending.getValue().windows().isEmpty(),
			"and no window is encoded for a reply that cannot be sent - the lane still comes back from frozen()");
		assertTrue(pending.getValue().frozen().containsKey(CHUNK),
			"which is what the hand-back restores from");
	}

	@Test
	void aProducedCycleIsWhatMakesTheReplyAnswerable() {
		var channel = channel();
		assertEquals(SubServerInputChannel.Routed.ACCEPTED, channel.receive(frame(1L, CAUSE)));
		var versions = new SubServerChunkVersions();
		assertTrue(versions.anchor(WORLD, CHUNK, 40L, 3L));
		assertTrue(versions.produced(WORLD, CHUNK, 41L, 4L), "the cycle moved the produced boundary past the anchor");
		var stops = new SubServerStops();
		assertEquals(SubServerStops.Admission.NEW, stops.stop(7L, UNIT));

		// The driver reports 41 and the install put the chunk at 40, so a cycle has reported a completed tick and the
		// reply names it. With one map holding both, the produced boundary was the anchor it was compared with, and this
		// reply was refused for a tick that had completed.
		stops.capture(versions::boundary, versions::installedAnchor, channel, 41L);
		var pending = stops.nextToReport(42L);

		assertNotNull(pending);
		assertNull(pending.getValue().refusal(), "a produced tick past the install anchor answers the reply");
		assertTrue(pending.getValue().windows().containsKey(CHUNK), "and the window travels with it");
		assertEquals(41L, pending.getValue().stoppedAt().get(CHUNK), "the reply names the tick the cycle produced");
	}

	@Test
	void aRefusedCaptureStillKeepsEveryLaneItFroze() {
		var second = new ChunkPos(4, 3);
		var secondKey = new ChunkHashComparer.ChunkKey(WORLD, second);
		var unit = new TransferUnit(WORLD, Set.of(CHUNK, second));
		var channel = new SubServerInputChannel(lanes(chunk -> chunk.equals(KEY) || chunk.equals(secondKey)));
		for (int i = 0; i <= InputSnapshotCodecs.LIMITS.pendingCount(); i++) {
			channel.receive(frame(CHUNK, i + 1L, new UUID(0L, 700L + i)));
		}
		// The second member's lane holds one action, so it is a lane that a hand-back has to put back even though the
		// refusal comes from its neighbour's window.
		assertEquals(SubServerInputChannel.Routed.ACCEPTED, channel.receive(frame(second, 1L, new UUID(0L, 900L))));
		var versions = new SubServerChunkVersions();
		assertTrue(versions.anchor(WORLD, CHUNK, 40L, 3L));
		assertTrue(versions.anchor(WORLD, second, 40L, 3L));
		var stops = new SubServerStops();
		assertEquals(SubServerStops.Admission.NEW, stops.stop(11L, unit));

		stops.capture(oneTickPast(versions), versions::installedAnchor, channel, 40L);
		var pending = stops.nextToReport(41L);

		assertNotNull(pending);
		assertNotNull(pending.getValue().refusal(), "a window past the codec bound refuses the reply");
		assertTrue(pending.getValue().frozen().keySet().containsAll(Set.of(CHUNK, second)),
			"while every lane the capture froze comes back with the refusal, not only the ones that fitted");
	}

	@Test
	void aMemberWithNoBoundaryStillKeepsItsLaneForTheHandBack() {
		var second = new ChunkPos(6, 3);
		var secondKey = new ChunkHashComparer.ChunkKey(WORLD, second);
		var unit = new TransferUnit(WORLD, Set.of(CHUNK, second));
		var channel = new SubServerInputChannel(lanes(chunk -> chunk.equals(KEY) || chunk.equals(secondKey)));
		assertEquals(SubServerInputChannel.Routed.ACCEPTED, channel.receive(frame(CHUNK, 1L, CAUSE)));
		assertEquals(SubServerInputChannel.Routed.ACCEPTED, channel.receive(frame(second, 1L, new UUID(0L, 901L))));
		var versions = new SubServerChunkVersions();
		assertTrue(versions.anchor(WORLD, CHUNK, 40L, 3L), "only one member has a boundary");
		var stops = new SubServerStops();
		assertEquals(SubServerStops.Admission.NEW, stops.stop(12L, unit));

		stops.capture(oneTickPast(versions), versions::installedAnchor, channel, 40L);
		var pending = stops.nextToReport(41L);

		assertNotNull(pending);
		assertNotNull(pending.getValue().refusal(), "a unit with an unbound member cannot be reported");
		assertTrue(pending.getValue().frozen().keySet().containsAll(Set.of(CHUNK, second)),
			"and the lane of the member with no boundary still comes back with the refusal");
	}

	@Test
	void aSpecificRefusalIsNotReplacedByTheMissingBoundaryOne() {
		var second = new ChunkPos(6, 3);
		var secondKey = new ChunkHashComparer.ChunkKey(WORLD, second);
		var unit = new TransferUnit(WORLD, Set.of(CHUNK, second));
		var channel = new SubServerInputChannel(lanes(chunk -> chunk.equals(KEY) || chunk.equals(secondKey)));
		var versions = new SubServerChunkVersions();
		// One member's boundary still names the tick its install anchored, so no cycle reported it; the other has no
		// boundary at all. Both refuse the reply, and the specific reason is the one worth keeping.
		assertTrue(versions.anchor(WORLD, CHUNK, 40L, 3L));
		var stops = new SubServerStops();
		assertEquals(SubServerStops.Admission.NEW, stops.stop(13L, unit));

		stops.capture(versions::boundary, versions::installedAnchor, channel, 40L);
		var pending = stops.nextToReport(41L);

		assertNotNull(pending);
		assertTrue(pending.getValue().refusal().contains("no cycle has reported a completed tick"),
			"the anchored member's reason is the one the reply keeps, got " + pending.getValue().refusal());
	}

	@Test
	void anAnsweredAttemptKeepsWhatTheFreezeTookForTheHandBack() {
		var channel = channel();
		channel.receive(frame(1L, CAUSE));
		var versions = new SubServerChunkVersions();
		assertTrue(versions.anchor(WORLD, CHUNK, 40L, 3L));
		var stops = new SubServerStops();
		assertEquals(SubServerStops.Admission.NEW, stops.stop(14L, UNIT));
		stops.capture(oneTickPast(versions), versions::installedAnchor, channel, 40L);
		var answered = stops.nextToReport(41L);
		assertNotNull(answered);
		assertFalse(answered.getValue().windows().isEmpty(), "the capture encoded the window it carried");

		stops.reported(14L, new UUID(0L, 0xBEEFL));

		assertNull(stops.nextToReport(41L), "an answered attempt is not due again");
		// The attempt stays in the book so a retransmission is answered with the same id, and an abort still finds it.
		var stillHeld = stops.abort(14L);
		assertNotNull(stillHeld);
		assertEquals(new UUID(0L, 0xBEEFL), stillHeld.stateId(),
			"the state id is what a retransmission is answered with");
		assertTrue(stillHeld.windows().containsKey(CHUNK),
			"and what the freeze took is still there: an abort after the marker leaves the unit this child's");
		assertTrue(stillHeld.frozen().containsKey(CHUNK), "so its lanes come back with it");
	}

	@Test
	void anAbortedAttemptHandsItsFrozenLaneBack() {
		var channel = channel();
		assertEquals(SubServerInputChannel.Routed.ACCEPTED, channel.receive(frame(1L, CAUSE)));
		var versions = new SubServerChunkVersions();
		assertTrue(versions.anchor(WORLD, CHUNK, 40L, 3L));
		var stops = new SubServerStops();
		assertEquals(SubServerStops.Admission.NEW, stops.stop(7L, UNIT));
		stops.capture(oneTickPast(versions), versions::installedAnchor, channel, 40L);

		var dropped = stops.abort(7L);

		assertNotNull(dropped, "an abort drops the attempt");
		assertTrue(dropped.frozen().containsKey(CHUNK), "and hands its frozen lane back");
		assertEquals(SESSION, dropped.frozen().get(CHUNK).ownerSession(), "at the session it was frozen at");
		assertEquals(GENERATION, dropped.frozen().get(CHUNK).generation());
		assertNull(stops.nextToReport(41L), "and no reply is built for it");
	}

	@Test
	void theBookIsBoundedAndSaysWhenItIsFull() {
		var stops = new SubServerStops();
		for (int i = 0; i < SubServerStops.MAX_HELD_STOPS; i++) {
			assertEquals(SubServerStops.Admission.NEW, stops.stop(100L + i, UNIT));
		}

		assertEquals(SubServerStops.Admission.FULL, stops.stop(999L, UNIT), "a full book refuses a new stop");
		assertNull(stops.nextToReport(10L), "and holds nothing for the one it refused");
		assertEquals(SubServerStops.Admission.DUPLICATE, stops.stop(100L, UNIT),
			"while a retransmission of an attempt it already holds is still just a duplicate");
	}

	@Test
	void aRefusedAttemptIsAnsweredOnceAndLeavesTheBook() {
		var channel = channel();
		assertEquals(SubServerInputChannel.Routed.ACCEPTED, channel.receive(frame(1L, CAUSE)));
		var versions = new SubServerChunkVersions();
		assertTrue(versions.anchor(WORLD, CHUNK, 40L, 3L));
		var stops = new SubServerStops();
		assertEquals(SubServerStops.Admission.NEW, stops.stop(7L, UNIT));
		stops.capture(oneTickPast(versions), versions::installedAnchor, channel, 40L);
		var refused = new java.util.ArrayList<Long>();

		// The selection is "not answered yet", so a refusal that left its attempt in place would be selected again on
		// the next pass - inside the tick tail, forever. This returns only if the book takes the refusal out.
		int answered = stops.drain(41L, (attemptId, pending) -> {
			refused.add(attemptId);
			return false;
		});

		assertEquals(0, answered, "a refused reply is not an answer");
		assertEquals(java.util.List.of(7L), refused, "it is tried exactly once");
		assertNull(stops.nextToReport(42L), "and it is out of the book, so no later tail selects it again");
	}

	@Test
	void theDrainAnswersEveryDueAttemptAndStops() {
		var stops = new SubServerStops();
		assertEquals(SubServerStops.Admission.NEW, stops.stop(7L, UNIT));
		assertEquals(SubServerStops.Admission.NEW, stops.stop(8L, new TransferUnit(WORLD, Set.of(new ChunkPos(4, 3)))));

		int answered = stops.drain(0L, (attemptId, pending) -> true);

		assertEquals(0, answered, "nothing was captured, so nothing is due");
		assertTrue(stops.isEmpty() == false, "and the attempts are still there to capture later");
	}

	@Test
	void aRepeatedStopIsNotASecondStop() {
		var stops = new SubServerStops();

		assertEquals(SubServerStops.Admission.NEW, stops.stop(7L, UNIT), "the first stop is new");
		assertEquals(SubServerStops.Admission.DUPLICATE, stops.stop(7L, UNIT), "the retransmission is not");
	}
}
