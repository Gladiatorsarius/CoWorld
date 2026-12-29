package gladiatorsarius.coworld.common.handover;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets;
import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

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
		var frame = HandoverRelay.frame(new HandoverPackets.IntakeRoom(64, 40));

		assertArrayEquals(new byte[]{HandoverRelay.INTAKE_ROOM}, Arrays.copyOf(frame, 1));
		var decoded = assertInstanceOf(HandoverPackets.IntakeRoom.class, HandoverRelay.payload(frame));
		assertEquals(64, decoded.capacity());
		assertEquals(40, decoded.waiting());
		assertEquals(24, decoded.room(), "the room is what the client holds its relays against");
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
	void refusesAnUnknownTag() {
		assertThrows(IllegalArgumentException.class,
			() -> HandoverRelay.payload(new byte[]{(byte) 99, 0, 0, 0}));
	}

	@Test
	void refusesAFrameTooShortToHoldATag() {
		assertThrows(IllegalArgumentException.class, () -> HandoverRelay.payload(new byte[]{HandoverRelay.STOP}));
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

	private static void assertRelays(byte tag, net.minecraft.network.protocol.common.custom.CustomPacketPayload target) {
		var frame = HandoverRelay.frame(target);

		assertArrayEquals(new byte[]{tag}, Arrays.copyOf(frame, 1));
		assertInstanceOf(target.getClass(), HandoverRelay.payload(frame));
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
