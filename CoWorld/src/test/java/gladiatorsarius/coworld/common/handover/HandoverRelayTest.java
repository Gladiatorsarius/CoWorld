package gladiatorsarius.coworld.common.handover;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets;
import gladiatorsarius.coworld.common.protocol.ConsolidationPackets;
import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.protocol.HandoverShadowPackets;
import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HandoverRelayTest {
	private static final Identifier OVERWORLD = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final ChunkPos WEST = new ChunkPos(-3, 2);
	private static final ChunkPos EAST = new ChunkPos(-2, 2);
	private static final TransferUnit UNIT = new TransferUnit(OVERWORLD, Set.of(WEST, EAST));
	private static final UUID SESSION = new UUID(0L, 9L);
	private static final UUID STATE = new UUID(0L, 5L);
	private static final HandoverPackets.OwnerRef CLIENT = new HandoverPackets.OwnerRef(SESSION);
	private static final HandoverPackets.Boundary BOUNDARY = new HandoverPackets.Boundary(
		Map.of(WEST, new HandoverPackets.Frontier(5, 3), EAST, new HandoverPackets.Frontier(6, 4)));
	private static final HandoverPackets.FinalState FINAL = new HandoverPackets.FinalState(
		Map.of(WEST, 4L, EAST, 5L), BOUNDARY, STATE);

	@Test
	void framesAnOfferWithItsOwnTag() {
		var frame = HandoverRelay.frame(offer());

		assertArrayEquals(new byte[]{HandoverRelay.OFFER}, Arrays.copyOf(frame, 1));
		assertInstanceOf(HandoverPackets.Offer.class, HandoverRelay.payload(frame));
	}

	@Test
	void framesTheChildsIntakeRoomWithItsOwnTag() {
		assertRelays(HandoverRelay.INTAKE_ROOM, new HandoverPackets.IntakeRoom(64, 40));
		var frame = HandoverRelay.frame(new HandoverPackets.IntakeRoom(64, 40));

		var decoded = assertInstanceOf(HandoverPackets.IntakeRoom.class, HandoverRelay.payload(frame));
		assertEquals(64, decoded.capacity());
		assertEquals(40, decoded.waiting());
		assertEquals(24, decoded.room(), "the room is what the client holds its relays against");
	}

	/**
	 * The refusal report crosses the link with a tag of its own, so a reader routes it without decoding it as another
	 * message: it is the only message in the set that is not about an attempt.
	 */
	@Test
	void framesTheChildsSnapshotRefusalWithItsOwnTag() {
		var refused = new HandoverPackets.SnapshotRefused(Identifier.fromNamespaceAndPath("minecraft", "overworld"),
			new net.minecraft.world.level.ChunkPos(-4, 7), 4521L, "the intake is full");
		assertRelays(HandoverRelay.SNAPSHOT_REFUSED, refused);

		var decoded = assertInstanceOf(HandoverPackets.SnapshotRefused.class,
			HandoverRelay.payload(HandoverRelay.frame(refused)));
		assertEquals(refused, decoded, "the dimension, the chunk, the tick and the reason all survive the frame");
	}

	@Test
	void framesAStopWithItsOwnTag() {
		assertRelays(HandoverRelay.STOP, stop());
	}

	@Test
	void framesAPlayerStateWithItsOwnTag() {
		var transfer = new gladiatorsarius.coworld.common.protocol.PlayerStatePackets.Transfer(
			new UUID(0L, 11L), SESSION, 40L, OVERWORLD, 0.25, -0.5, 0.0, 3L, true, new byte[]{10, 0, 0},
			new byte[]{10, 0, 0});

		var frame = HandoverRelay.frame(transfer);

		assertArrayEquals(new byte[]{HandoverRelay.PLAYER_STATE}, Arrays.copyOf(frame, 1),
			"a player state has its own tag, so a child can tell it from a handover step");
		var decoded = assertInstanceOf(gladiatorsarius.coworld.common.protocol.PlayerStatePackets.Transfer.class,
			HandoverRelay.payload(frame));
		assertEquals(transfer.playerId(), decoded.playerId());
		assertEquals(3L, decoded.destinationGeneration());
		assertArrayEquals(transfer.savedData(), decoded.savedData());
	}

	@Test
	void framesAPlayerPositionWithItsOwnTag() {
		var position = new gladiatorsarius.coworld.common.protocol.PlayerPosition(SESSION, new UUID(0L, 12L), 41L,
			1.5, 64.0, -3.25, 90.0f, -12.5f);

		var frame = HandoverRelay.frame(position);

		assertArrayEquals(new byte[]{HandoverRelay.PLAYER_POSITION}, Arrays.copyOf(frame, 1),
			"a player position has its own tag, so a child can tell it from a handover step");
		var decoded = assertInstanceOf(gladiatorsarius.coworld.common.protocol.PlayerPosition.class,
			HandoverRelay.payload(frame));
		assertEquals(position, decoded);
	}

	@Test
	void framesACommitWithItsOwnTag() {
		assertRelays(HandoverRelay.COMMIT, commit());
	}

	@Test
	void framesAnAbortWithItsOwnTag() {
		assertRelays(HandoverRelay.ABORT, abort());
	}

	@Test
	void framesAReadyWithItsOwnTag() {
		assertRelays(HandoverRelay.READY, ready());
	}

	@Test
	void framesAFinalMarkerWithItsOwnTag() {
		assertRelays(HandoverRelay.FINAL_MARKER, finalMarker());
	}

	@Test
	void framesAnInstallationWithItsOwnTag() {
		assertRelays(HandoverRelay.INSTALLED, installed());
	}

	@Test
	void framesAnAbortAppliedWithItsOwnTag() {
		assertRelays(HandoverRelay.ABORT_APPLIED, new HandoverPackets.AbortApplied(7L));
	}

	@Test
	void refusesAMessageThatDoesNotCrossTheHandoverLink() {
		var other = new CoWorldPackets.Accept(1, 0, 0, new UUID(0L, 1L), CoWorldPackets.ModStateVerdict.COMPATIBLE);

		assertThrows(IllegalArgumentException.class, () -> HandoverRelay.frame(other));
	}

	@Test
	void refusesNoMessageAtAll() {
		assertThrows(IllegalArgumentException.class, () -> HandoverRelay.frame(null));
	}

	@Test
	void aHandoverFrameIsOneTheRelayCarries() {
		assertTrue(HandoverRelay.isHandoverFrame(HandoverRelay.frame(offer())), "an offer is a handover frame");
		assertFalse(HandoverRelay.isHandoverFrame(new byte[]{(byte) 99, 0, 0, 0}),
			"a tag the relay does not carry is not one, which is how the client tells an input or position frame apart");
		assertTrue(HandoverRelay.isHandoverFrame(new byte[]{HandoverRelay.STOP, 0}),
			"a frame of exactly two bytes holds a tag and is one, whatever its body decodes to");
		assertFalse(HandoverRelay.isHandoverFrame(new byte[]{HandoverRelay.STOP}),
			"a frame too short to hold a message is not one");
		assertFalse(HandoverRelay.isHandoverFrame(null), "no frame is not one");
	}

	@Test
	void refusesAnUnknownTag() {
		assertThrows(IllegalArgumentException.class,
			() -> HandoverRelay.payload(new byte[]{(byte) 99, 0, 0, 0}));
	}

	@Test
	void refusesAFrameTooShortToHoldATag() {
		var thrown = assertThrows(IllegalArgumentException.class,
			() -> HandoverRelay.payload(new byte[]{HandoverRelay.STOP}));

		assertEquals("handover frame is outside its bound", thrown.getMessage());
	}

	@Test
	void aTwoByteFrameIsDecodedRatherThanRefusedForItsBound() {
		var thrown = assertThrows(IllegalArgumentException.class,
			() -> HandoverRelay.payload(new byte[]{(byte) 99, 0}));

		assertEquals("unknown handover frame tag", thrown.getMessage(),
			"a frame holding a tag and a body is inside the bound, so its unknown tag is what refuses it");
	}

	@Test
	void aFrameOfExactlyTheLinkLimitIsDecodedRatherThanRefusedForItsBound() {
		var atLimit = new byte[HandoverRelay.MAX_FRAME_BYTES];
		atLimit[0] = (byte) 99;

		var thrown = assertThrows(IllegalArgumentException.class, () -> HandoverRelay.payload(atLimit));

		assertEquals("unknown handover frame tag", thrown.getMessage(),
			"the link limit itself is inside the bound, so only one byte past it is refused for its length");
	}

	@Test
	void framesAPlayerReleaseWithItsOwnTag() {
		var release = new gladiatorsarius.coworld.common.protocol.PlayerRelease(SESSION, new UUID(0L, 13L));

		var frame = HandoverRelay.frame(release);

		assertArrayEquals(new byte[]{HandoverRelay.PLAYER_RELEASE}, Arrays.copyOf(frame, 1));
		assertEquals(release, HandoverRelay.payload(frame));
	}

	@Test
	void framesAShadowHashRequestWithItsOwnTag() {
		var request = new HandoverShadowPackets.ShadowHashRequest(7L, UNIT,
			Map.of(WEST, new HandoverPackets.Frontier(5, 3), EAST, new HandoverPackets.Frontier(6, 4)));

		var frame = HandoverRelay.frame(request);

		assertArrayEquals(new byte[]{HandoverRelay.SHADOW_REQUEST}, Arrays.copyOf(frame, 1));
		assertEquals(request, HandoverRelay.payload(frame));
	}

	@Test
	void framesAShadowHashReportWithItsOwnTag() {
		var report = new HandoverShadowPackets.ShadowHashReport(7L,
			Map.of(WEST, new byte[HandoverShadowPackets.HASH_BYTES], EAST, new byte[HandoverShadowPackets.HASH_BYTES]));

		var frame = HandoverRelay.frame(report);

		assertArrayEquals(new byte[]{HandoverRelay.SHADOW_REPORT}, Arrays.copyOf(frame, 1));
		var decoded = assertInstanceOf(HandoverShadowPackets.ShadowHashReport.class, HandoverRelay.payload(frame));
		assertEquals(7L, decoded.attemptId());
		assertArrayEquals(new byte[HandoverShadowPackets.HASH_BYTES], decoded.digest(EAST));
	}

	@Test
	void framesAPrepareRequestWithItsOwnTag() {
		var request = new ConsolidationPackets.PrepareRequest(OVERWORLD, Set.of(WEST, EAST));

		assertRelays(HandoverRelay.PREPARE_REQUEST, request);
		assertEquals(request, HandoverRelay.payload(HandoverRelay.frame(request)));
	}

	@Test
	void framesAPreparedObservationWithItsOwnTag() {
		var prepared = new ConsolidationPackets.Prepared(List.of(new ConsolidationPackets.History(
			OVERWORLD, STATE, 5, Map.of(WEST, 3L, EAST, 4L))));

		assertRelays(HandoverRelay.PREPARED, prepared);
		assertEquals(prepared, HandoverRelay.payload(HandoverRelay.frame(prepared)));
	}

	@Test
	void framesAnAttemptAnswerWithItsOwnTag() {
		var attempt = new ConsolidationPackets.Attempt(7L, true);

		assertRelays(HandoverRelay.ATTEMPT, attempt);
		assertEquals(attempt, HandoverRelay.payload(HandoverRelay.frame(attempt)));
	}

	@Test
	void refusesNoFrameAtAll() {
		assertThrows(IllegalArgumentException.class, () -> HandoverRelay.payload(null));
	}

	@Test
	void refusesAFrameOverTheLinkLimit() {
		var oversized = new byte[HandoverRelay.MAX_FRAME_BYTES + 1];
		oversized[0] = HandoverRelay.STOP;

		assertThrows(IllegalArgumentException.class, () -> HandoverRelay.payload(oversized));
	}

	@Test
	void refusesTrailingBytesAfterAMessage() {
		var frame = HandoverRelay.frame(abortApplied());
		var extended = Arrays.copyOf(frame, frame.length + 1);

		assertThrows(IllegalArgumentException.class, () -> HandoverRelay.payload(extended));
	}

	@Test
	void framesTheDestinationsInstallRefusalWithItsOwnTag() {
		var refused = new HandoverPackets.InstallRefused(7L, OVERWORLD, WEST.x(), WEST.z(), 3L,
			"install REFUSED_ENTITIES");

		assertRelays(HandoverRelay.INSTALL_REFUSED, refused);
		assertEquals(refused, HandoverRelay.payload(HandoverRelay.frame(refused)),
			"the reason and the exact target travel with the refusal");
	}

	@Test
	void cutsAnInstallRefusalReasonToItsBound() {
		var long_ = "x".repeat(HandoverPackets.InstallRefused.MAX_REASON_CHARS + 50);

		var refused = new HandoverPackets.InstallRefused(7L, OVERWORLD, WEST.x(), WEST.z(), 3L, long_);

		assertEquals(HandoverPackets.InstallRefused.MAX_REASON_CHARS, refused.reason().length(),
			"a capture's own message cannot grow the frame past its bound");
	}

	private static void assertRelays(byte tag, net.minecraft.network.protocol.common.custom.CustomPacketPayload target) {
		var frame = HandoverRelay.frame(target);

		assertArrayEquals(new byte[]{tag}, Arrays.copyOf(frame, 1));
		assertInstanceOf(target.getClass(), HandoverRelay.payload(frame));
		// The client's frame reader routes on this and drops every frame it does not recognise, so a tag this relay
		// can frame but not recognise is a message the child sends and the client never reads: the child's intake
		// room reaching a reader that does not know it leaves every snapshot held for a room that never arrives.
		assertTrue(HandoverRelay.isHandoverFrame(frame), "a frame this relay frames must be one a reader recognises");
	}

	private static HandoverPackets.AbortApplied abortApplied() {
		return new HandoverPackets.AbortApplied(7L);
	}

	private static HandoverPackets.Offer offer() {
		return new HandoverPackets.Offer(7L, UNIT, HandoverPackets.OwnerRef.REAL_SERVER, CLIENT,
			Map.of(WEST, 0L, EAST, 3L));
	}

	private static HandoverPackets.Stop stop() {
		return new HandoverPackets.Stop(7L, UNIT);
	}

	private static HandoverPackets.Commit commit() {
		return new HandoverPackets.Commit(7L, CLIENT, 2L);
	}

	private static HandoverPackets.Abort abort() {
		return new HandoverPackets.Abort(7L, true, FINAL);
	}

	private static HandoverPackets.Ready ready() {
		return new HandoverPackets.Ready(7L, BOUNDARY);
	}

	private static HandoverPackets.FinalMarker finalMarker() {
		return new HandoverPackets.FinalMarker(7L, FINAL);
	}

	private static HandoverPackets.Installed installed() {
		return new HandoverPackets.Installed(7L, FINAL);
	}
}
