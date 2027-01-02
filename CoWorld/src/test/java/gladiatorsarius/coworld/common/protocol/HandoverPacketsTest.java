package gladiatorsarius.coworld.common.protocol;

import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class HandoverPacketsTest {
	private static final Identifier OVERWORLD = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final ChunkPos CHUNK = new ChunkPos(2, 3);
	private static final ChunkPos OTHER = new ChunkPos(4, 3);
	private static final TransferUnit UNIT = new TransferUnit(OVERWORLD, Set.of(CHUNK));
	private static final UUID SESSION = new UUID(0L, 9L);
	private static final UUID STATE = new UUID(0L, 5L);
	private static final HandoverPackets.OwnerRef CLIENT = new HandoverPackets.OwnerRef(SESSION);
	private static final HandoverPackets.Boundary BOUNDARY = new HandoverPackets.Boundary(Map.of(CHUNK,
		new HandoverPackets.Frontier(5, 3)));

	/**
	 * A refusal report is bounded in bytes, not characters, because the wire bound is bytes: a reason that fits the
	 * character count can still be refused when it is written, and that refusal would come off the sender's own thread.
	 */
	@Test
	void snapshotRefusalIsBoundedInBytesAndNamesItsChunk() {
		Check.rejects(() -> new HandoverPackets.SnapshotRefused(null, CHUNK, 1L, "the intake is full"));
		Check.rejects(() -> new HandoverPackets.SnapshotRefused(OVERWORLD, null, 1L, "the intake is full"));
		Check.rejects(() -> new HandoverPackets.SnapshotRefused(OVERWORLD, CHUNK, -1L, "the intake is full"));
		Check.rejects(() -> new HandoverPackets.SnapshotRefused(OVERWORLD, CHUNK, 1L, null));
		Check.rejects(() -> new HandoverPackets.SnapshotRefused(OVERWORLD, CHUNK, 1L, " "));
		Check.rejects(() -> new HandoverPackets.SnapshotRefused(OVERWORLD, CHUNK, 1L,
			"x".repeat(HandoverPackets.SnapshotRefused.MAX_REASON_BYTES + 1)));
		// Fewer characters than the bound can still be more bytes than it, which is the case the char bound missed.
		Check.rejects(() -> new HandoverPackets.SnapshotRefused(OVERWORLD, CHUNK, 1L,
			"\u00e4".repeat(HandoverPackets.SnapshotRefused.MAX_REASON_BYTES / 2 + 1)));
		Check.accepts(() -> new HandoverPackets.SnapshotRefused(OVERWORLD, CHUNK, 0L, "the intake is full"));
		// The bound itself is accepted: a reason of exactly the maximum is a reason a child may report, and a test that
		// only ever refuses past the bound leaves the boundary between accepted and refused unproven.
		Check.accepts(() -> new HandoverPackets.SnapshotRefused(OVERWORLD, CHUNK, 0L,
			"x".repeat(HandoverPackets.SnapshotRefused.MAX_REASON_BYTES)));

		var accepted = new HandoverPackets.SnapshotRefused(OVERWORLD, CHUNK, 7L, "the intake is full");
		assertEquals(HandoverPackets.SnapshotRefused.TYPE, accepted.type(),
			"the payload's own type is what the relay tags the frame with");
		assertEquals(HandoverPackets.SnapshotRefused.ID, accepted.type().id(),
			"the payload type is the one the relay tags the frame with");
	}

	@Test
	void frontierRejectsNegativeValues() {
		Check.rejects(() -> new HandoverPackets.Frontier(-1, 0));
		Check.rejects(() -> new HandoverPackets.Frontier(0, -1));
		Check.accepts(() -> new HandoverPackets.Frontier(0, 0));
	}

	@Test
	void boundaryRejectsMissingChunks() {
		Check.rejects(() -> new HandoverPackets.Boundary(null));
		Check.accepts(() -> new HandoverPackets.Boundary(Map.of()));
	}

	@Test
	void installRefusalRejectsAnAttemptThatCannotExist() {
		Check.rejects(() -> new HandoverPackets.InstallRefused(0L, OVERWORLD, CHUNK.x(), CHUNK.z(), 0L, "reason"));
		Check.rejects(() -> new HandoverPackets.InstallRefused(-1L, OVERWORLD, CHUNK.x(), CHUNK.z(), 0L, "reason"));
		Check.rejects(() -> new HandoverPackets.InstallRefused(7L, null, CHUNK.x(), CHUNK.z(), 0L, "reason"));
		Check.rejects(() -> new HandoverPackets.InstallRefused(7L, OVERWORLD, CHUNK.x(), CHUNK.z(), -1L, "reason"));
	}

	@Test
	void installRefusalAcceptsTheFirstAttemptAndGenerationZero() {
		Check.accepts(() -> new HandoverPackets.InstallRefused(1L, OVERWORLD, CHUNK.x(), CHUNK.z(), 0L, null));
	}

	@Test
	void installRefusalKeepsAReasonInsideItsBound() {
		var atBound = "x".repeat(HandoverPackets.InstallRefused.MAX_REASON_CHARS);

		var refused = new HandoverPackets.InstallRefused(7L, OVERWORLD, CHUNK.x(), CHUNK.z(), 3L, atBound);

		assertEquals(atBound, refused.reason(), "a reason at the bound is kept whole");
		var over = "x".repeat(HandoverPackets.InstallRefused.MAX_REASON_CHARS + 1);
		var cut = new HandoverPackets.InstallRefused(7L, OVERWORLD, CHUNK.x(), CHUNK.z(), 3L, over);
		assertEquals(HandoverPackets.InstallRefused.MAX_REASON_CHARS, cut.reason().length(),
			"and one past it is cut to the bound");
		assertEquals(over.substring(0, HandoverPackets.InstallRefused.MAX_REASON_CHARS), cut.reason(),
			"with the reason's own first characters, not a placeholder");
	}

	@Test
	void installRefusalReportsItsOwnType() {
		assertEquals(HandoverPackets.InstallRefused.TYPE,
			new HandoverPackets.InstallRefused(7L, OVERWORLD, CHUNK.x(), CHUNK.z(), 0L, "reason").type());
	}

	@Test
	void finalStateRejectsMissingParts() {
		Check.rejects(() -> new HandoverPackets.FinalState(null, BOUNDARY, STATE));
		Check.rejects(() -> new HandoverPackets.FinalState(Map.of(CHUNK, 4L), null, STATE));
		Check.rejects(() -> new HandoverPackets.FinalState(Map.of(CHUNK, 4L), BOUNDARY, null));
	}

	@Test
	void finalStateRejectsMembersThatDisagree() {
		Check.rejects(() -> new HandoverPackets.FinalState(Map.of(CHUNK, 4L, OTHER, 4L), BOUNDARY, STATE));
		Check.rejects(() -> new HandoverPackets.FinalState(Map.of(OTHER, 4L), BOUNDARY, STATE));
		Check.accepts(() -> new HandoverPackets.FinalState(Map.of(CHUNK, 4L), BOUNDARY, STATE));
	}

	@Test
	void finalStateRejectsNegativeStopTicks() {
		Check.rejects(() -> new HandoverPackets.FinalState(Map.of(CHUNK, -1L), BOUNDARY, STATE));
		Check.accepts(() -> new HandoverPackets.FinalState(Map.of(CHUNK, 0L), BOUNDARY, STATE));
	}

	@Test
	void finalStateSaysItCarriesNothingWithAnEmptyMapNotANull() {
		Check.rejects(() -> new HandoverPackets.FinalState(Map.of(CHUNK, 4L), BOUNDARY, STATE, null));
		assertEquals(Map.of(), new HandoverPackets.FinalState(Map.of(CHUNK, 4L), BOUNDARY, STATE).inputs(),
			"the form without a map is how a state says it carries nothing");
	}

	@Test
	void aCarriedPayloadIsCopiedSoTheSenderCannotChangeItAfterwards() {
		byte[] bytes = {1, 2, 3};
		var bookkeeping = new HandoverPackets.InputBookkeeping(bytes);
		bytes[0] = 9;

		assertEquals(1, bookkeeping.bytes()[0], "the value kept the bytes it was given, not the array");

		byte[] handedOut = bookkeeping.bytes();
		handedOut[1] = 9;

		assertEquals(2, bookkeeping.bytes()[1], "and a reader cannot change the value either");
	}

	@Test
	void twoPayloadsWithTheSameBytesAreTheSameValue() {
		var one = new HandoverPackets.InputBookkeeping(new byte[] {1, 2});
		var other = new HandoverPackets.InputBookkeeping(new byte[] {1, 2});

		assertEquals(one, other, "equal bytes are equal bookkeeping");
		assertEquals(one.hashCode(), other.hashCode(), "and hash the same");
		assertEquals(new HandoverPackets.FinalState(Map.of(CHUNK, 4L), BOUNDARY, STATE, Map.of(CHUNK, one)),
			new HandoverPackets.FinalState(Map.of(CHUNK, 4L), BOUNDARY, STATE, Map.of(CHUNK, other)),
			"two states carrying the same bookkeeping are the same state");
	}

	@Test
	void aPayloadPrintsItsLengthRatherThanAnArrayIdentity() {
		var bookkeeping = new HandoverPackets.InputBookkeeping(new byte[] {1, 2, 3});

		assertEquals("InputBookkeeping[3 bytes]", bookkeeping.toString(),
			"a log line says how much bookkeeping travels, not where the array lives");
	}

	@Test
	void payloadsWithDifferentBytesAreNotTheSameValue() {
		var one = new HandoverPackets.InputBookkeeping(new byte[] {1, 2});
		var other = new HandoverPackets.InputBookkeeping(new byte[] {1, 3});

		assertNotEquals(one, other, "different bytes are different bookkeeping");
		assertNotEquals(one, new HandoverPackets.InputBookkeeping(new byte[] {1, 2, 0}),
			"a longer payload is not the shorter one either");
		assertNotEquals(new HandoverPackets.FinalState(Map.of(CHUNK, 4L), BOUNDARY, STATE, Map.of(CHUNK, one)),
			new HandoverPackets.FinalState(Map.of(CHUNK, 4L), BOUNDARY, STATE, Map.of(CHUNK, other)),
			"so two states carrying different bookkeeping are different states");
	}

	@Test
	void aPayloadHashesItsBytes() {
		byte[] bytes = {4, 5, 6};

		assertEquals(java.util.Arrays.hashCode(bytes), new HandoverPackets.InputBookkeeping(bytes).hashCode(),
			"the hash is the bytes' own hash, not a constant");
	}

	@Test
	void finalStateRejectsBookkeepingForAMemberItDoesNotName() {
		Check.rejects(() -> new HandoverPackets.FinalState(Map.of(CHUNK, 4L), BOUNDARY, STATE,
			Map.of(OTHER, new HandoverPackets.InputBookkeeping(new byte[] {1}))));
		Check.accepts(() -> new HandoverPackets.FinalState(Map.of(CHUNK, 4L), BOUNDARY, STATE,
			Map.of(CHUNK, new HandoverPackets.InputBookkeeping(new byte[] {1}))));
	}

	@Test
	void finalStateRefusesAPayloadPastTheBound() {
		var nullValue = new LinkedHashMap<ChunkPos, HandoverPackets.InputBookkeeping>();
		nullValue.put(CHUNK, null);
		Check.rejects(() -> new HandoverPackets.FinalState(Map.of(CHUNK, 4L), BOUNDARY, STATE, nullValue));
		Check.rejects(() -> new HandoverPackets.FinalState(Map.of(CHUNK, 4L), BOUNDARY, STATE,
			Map.of(CHUNK, new HandoverPackets.InputBookkeeping(new byte[HandoverPackets.MAX_INPUT_SNAPSHOT_BYTES + 1]))));
		Check.accepts(() -> new HandoverPackets.FinalState(Map.of(CHUNK, 4L), BOUNDARY, STATE,
			Map.of(CHUNK, new HandoverPackets.InputBookkeeping(new byte[HandoverPackets.MAX_INPUT_SNAPSHOT_BYTES]))));
	}

	@Test
	void aFinalMarkerCarriesItsBookkeepingThroughTheCodec() {
		var carried = new byte[] {7, 8, 9};
		var marker = new HandoverPackets.FinalMarker(4L, new HandoverPackets.FinalState(Map.of(CHUNK, 4L), BOUNDARY,
			STATE, Map.of(CHUNK, new HandoverPackets.InputBookkeeping(carried))));

		var decoded = roundTrip(marker);

		assertEquals(1, decoded.state().inputs().size(), "the member's bookkeeping travels with the marker");
		assertEquals(java.util.Arrays.toString(carried),
			java.util.Arrays.toString(decoded.state().inputs().get(CHUNK).bytes()), "and arrives byte for byte");
	}

	@Test
	void aTwoMemberMarkerKeepsEachMemberWithItsOwnFrontierAndBookkeeping() {
		// The wire form is three sections in one order - the stop ticks, the boundary, then the bookkeeping - and a
		// one-member state cannot tell them apart. Two members with bookkeeping on only one pins the order: a codec that
		// wrote or read the sections in another order, or paired a member with the wrong frontier, fails here.
		var boundary = new HandoverPackets.Boundary(Map.of(
			CHUNK, new HandoverPackets.Frontier(5, 3),
			OTHER, new HandoverPackets.Frontier(6, 4)));
		var carried = new HandoverPackets.InputBookkeeping(new byte[] {7, 8, 9});
		var marker = new HandoverPackets.FinalMarker(4L, new HandoverPackets.FinalState(
			Map.of(CHUNK, 4L, OTHER, 5L), boundary, STATE, Map.of(OTHER, carried)));

		var decoded = roundTrip(marker);

		assertEquals(Map.of(CHUNK, 4L, OTHER, 5L), decoded.state().lastCompletedTicksAtStop(),
			"each member keeps its own stop tick");
		assertEquals(new HandoverPackets.Frontier(5, 3), decoded.state().boundary().chunks().get(CHUNK));
		assertEquals(new HandoverPackets.Frontier(6, 4), decoded.state().boundary().chunks().get(OTHER),
			"and its own frontier, not the other member's");
		assertEquals(java.util.Set.of(OTHER), decoded.state().inputs().keySet(),
			"the bookkeeping stays with the member that carried it");
		assertEquals(java.util.Arrays.toString(new byte[] {7, 8, 9}),
			java.util.Arrays.toString(decoded.state().inputs().get(OTHER).bytes()));
	}

	@Test
	void aFinalMarkerAtTheBookkeepingBoundSurvivesTheCodec() {
		var carried = new byte[HandoverPackets.MAX_INPUT_SNAPSHOT_BYTES];
		var marker = new HandoverPackets.FinalMarker(4L, new HandoverPackets.FinalState(Map.of(CHUNK, 4L), BOUNDARY,
			STATE, Map.of(CHUNK, new HandoverPackets.InputBookkeeping(carried))));

		var decoded = roundTrip(marker);

		assertEquals(HandoverPackets.MAX_INPUT_SNAPSHOT_BYTES, decoded.state().inputs().get(CHUNK).bytes().length,
			"a payload exactly at the bound is inside it, not outside");
	}

	@Test
	void aTruncatedMarkerIsRefusedRatherThanRead() {
		var marker = new HandoverPackets.FinalMarker(4L, new HandoverPackets.FinalState(Map.of(CHUNK, 4L), BOUNDARY,
			STATE, Map.of(CHUNK, new HandoverPackets.InputBookkeeping(new byte[] {1, 2, 3}))));
		var whole = encoded(marker);
		var truncated = java.util.Arrays.copyOf(whole, whole.length - 2);

		org.junit.jupiter.api.Assertions.assertThrows(RuntimeException.class,
			() -> HandoverPackets.FinalMarker.CODEC.decode(buffer(truncated)),
			"a frame that ends inside its bookkeeping is refused");
	}

	private static HandoverPackets.FinalMarker roundTrip(HandoverPackets.FinalMarker marker) {
		return HandoverPackets.FinalMarker.CODEC.decode(buffer(encoded(marker)));
	}

	private static byte[] encoded(HandoverPackets.FinalMarker marker) {
		var buf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
		HandoverPackets.FinalMarker.CODEC.encode(buf, marker);
		byte[] bytes = new byte[buf.readableBytes()];
		buf.readBytes(bytes);
		buf.release();
		return bytes;
	}

	private static net.minecraft.network.FriendlyByteBuf buffer(byte[] bytes) {
		return new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.wrappedBuffer(bytes));
	}

	@Test
	void offerRejectsMissingParts() {
		Check.rejects(() -> new HandoverPackets.Offer(1L, null, HandoverPackets.OwnerRef.REAL_SERVER, CLIENT,
			Map.of(CHUNK, 0L)));
		Check.rejects(() -> new HandoverPackets.Offer(1L, UNIT, null, CLIENT, Map.of(CHUNK, 0L)));
		Check.rejects(() -> new HandoverPackets.Offer(1L, UNIT, HandoverPackets.OwnerRef.REAL_SERVER, null,
			Map.of(CHUNK, 0L)));
		Check.rejects(() -> new HandoverPackets.Offer(1L, UNIT, HandoverPackets.OwnerRef.REAL_SERVER, CLIENT, null));
	}

	@Test
	void offerRejectsANonPositiveAttempt() {
		Check.rejects(() -> new HandoverPackets.Offer(0L, UNIT, HandoverPackets.OwnerRef.REAL_SERVER, CLIENT,
			Map.of(CHUNK, 0L)));
		Check.rejects(() -> new HandoverPackets.Offer(-1L, UNIT, HandoverPackets.OwnerRef.REAL_SERVER, CLIENT,
			Map.of(CHUNK, 0L)));
		Check.accepts(() -> new HandoverPackets.Offer(1L, UNIT, HandoverPackets.OwnerRef.REAL_SERVER, CLIENT,
			Map.of(CHUNK, 0L)));
	}

	@Test
	void offerRejectsIdenticalRoles() {
		Check.rejects(() -> new HandoverPackets.Offer(1L, UNIT, CLIENT, CLIENT, Map.of(CHUNK, 0L)));
	}

	@Test
	void offerRejectsGenerationsThatDoNotCoverTheUnit() {
		Check.rejects(() -> new HandoverPackets.Offer(1L, UNIT, HandoverPackets.OwnerRef.REAL_SERVER, CLIENT,
			Map.of()));
		Check.rejects(() -> new HandoverPackets.Offer(1L, UNIT, HandoverPackets.OwnerRef.REAL_SERVER, CLIENT,
			Map.of(CHUNK, 0L, OTHER, 0L)));
	}

	@Test
	void offerRejectsNegativeGenerations() {
		Check.rejects(() -> new HandoverPackets.Offer(1L, UNIT, HandoverPackets.OwnerRef.REAL_SERVER, CLIENT,
			Map.of(CHUNK, -1L)));
		Check.accepts(() -> new HandoverPackets.Offer(1L, UNIT, HandoverPackets.OwnerRef.REAL_SERVER, CLIENT,
			Map.of(CHUNK, 0L)));
	}

	@Test
	void offerCopiesItsGenerations() {
		Map<ChunkPos, Long> generations = new LinkedHashMap<>();
		generations.put(CHUNK, 2L);

		HandoverPackets.Offer offer = new HandoverPackets.Offer(1L, UNIT, HandoverPackets.OwnerRef.REAL_SERVER,
			CLIENT, generations);
		generations.put(CHUNK, 7L);

		assertEquals(Map.of(CHUNK, 2L), offer.sourceGenerations());
	}

	@Test
	void readyRejectsInvalidFields() {
		Check.rejects(() -> new HandoverPackets.Ready(0L, BOUNDARY));
		Check.rejects(() -> new HandoverPackets.Ready(1L, null));
		Check.accepts(() -> new HandoverPackets.Ready(1L, BOUNDARY));
	}

	@Test
	void stopRejectsInvalidFields() {
		Check.rejects(() -> new HandoverPackets.Stop(0L, UNIT));
		Check.rejects(() -> new HandoverPackets.Stop(1L, null));
		Check.accepts(() -> new HandoverPackets.Stop(1L, UNIT));
	}

	@Test
	void finalMarkerRejectsInvalidFields() {
		Check.rejects(() -> new HandoverPackets.FinalMarker(0L, stoppedState()));
		Check.rejects(() -> new HandoverPackets.FinalMarker(1L, null));
		Check.accepts(() -> new HandoverPackets.FinalMarker(1L, stoppedState()));
	}

	@Test
	void installedRejectsInvalidFields() {
		Check.rejects(() -> new HandoverPackets.Installed(0L, stoppedState()));
		Check.rejects(() -> new HandoverPackets.Installed(1L, null));
		Check.accepts(() -> new HandoverPackets.Installed(1L, stoppedState()));
	}

	@Test
	void commitRejectsInvalidFields() {
		Check.rejects(() -> new HandoverPackets.Commit(0L, CLIENT, 1L));
		Check.rejects(() -> new HandoverPackets.Commit(1L, null, 1L));
		Check.rejects(() -> new HandoverPackets.Commit(1L, CLIENT, 0L));
		Check.rejects(() -> new HandoverPackets.Commit(1L, CLIENT, -1L));
		Check.accepts(() -> new HandoverPackets.Commit(1L, CLIENT, 1L));
	}

	@Test
	void abortRejectsAnInvalidAttempt() {
		Check.rejects(() -> new HandoverPackets.Abort(0L, false, null));
		Check.accepts(() -> new HandoverPackets.Abort(1L, false, null));
	}

	@Test
	void abortRejectsAStopThatWasNeverRequested() {
		Check.rejects(() -> new HandoverPackets.Abort(1L, false, stoppedState()));
		Check.accepts(() -> new HandoverPackets.Abort(1L, true, stoppedState()));
	}

	@Test
	void abortAppliedRejectsAnInvalidAttempt() {
		Check.rejects(() -> new HandoverPackets.AbortApplied(0L));
		Check.accepts(() -> new HandoverPackets.AbortApplied(1L));
	}

	@Test
	void intakeRoomRejectsAnInvalidCapacity() {
		Check.rejects(() -> new HandoverPackets.IntakeRoom(0, 0));
		Check.rejects(() -> new HandoverPackets.IntakeRoom(-1, 0));
		Check.accepts(() -> new HandoverPackets.IntakeRoom(1, 0));
	}

	@Test
	void intakeRoomRejectsAWaitingCountOutsideTheCapacity() {
		Check.rejects(() -> new HandoverPackets.IntakeRoom(8, -1));
		Check.rejects(() -> new HandoverPackets.IntakeRoom(8, 9));
		Check.accepts(() -> new HandoverPackets.IntakeRoom(8, 0));
		Check.accepts(() -> new HandoverPackets.IntakeRoom(8, 8));
	}

	@Test
	void intakeRoomReportsTheRoomItHasLeft() {
		// The client holds its relays on this number, so it is the difference and not either count: a room computed
		// from the capacity alone, from the waiting count alone, or with the wrong sign all read as "some room left".
		assertEquals(5, new HandoverPackets.IntakeRoom(8, 3).room());
		assertEquals(8, new HandoverPackets.IntakeRoom(8, 0).room());
		assertEquals(0, new HandoverPackets.IntakeRoom(8, 8).room());
		assertEquals(HandoverPackets.IntakeRoom.TYPE, new HandoverPackets.IntakeRoom(8, 3).type());
	}

	@Test
	void anIntakeRoomCarriesItsCountsThroughTheCodec() {
		var buf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
		HandoverPackets.IntakeRoom.CODEC.encode(buf, new HandoverPackets.IntakeRoom(64, 7));
		var decoded = HandoverPackets.IntakeRoom.CODEC.decode(buf);
		buf.release();

		assertEquals(64, decoded.capacity());
		assertEquals(7, decoded.waiting());
		assertEquals(57, decoded.room());
	}

	private static HandoverPackets.FinalState stoppedState() {
		return new HandoverPackets.FinalState(Map.of(CHUNK, 4L), BOUNDARY, STATE);
	}
}
