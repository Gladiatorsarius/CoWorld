package gladiatorsarius.coworld.common.handover;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets;
import gladiatorsarius.coworld.common.protocol.GroupPackets;
import gladiatorsarius.coworld.common.protocol.HandoverPackets;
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
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

class HandoverRelayTest {
	private static final Identifier OVERWORLD = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final ChunkPos WEST = new ChunkPos(-3, 2);
	private static final ChunkPos EAST = new ChunkPos(-2, 2);
	private static final TransferUnit UNIT = new TransferUnit(OVERWORLD, Set.of(WEST, EAST));
	private static final UUID SESSION = new UUID(0L, 9L);
	private static final UUID STATE = new UUID(0L, 5L);
	private static final UUID LEAD = new UUID(0L, 0x11L);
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
	void framesAStopWithItsOwnTag() {
		assertRelays(HandoverRelay.STOP, stop());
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

	@Test
	void relaysAGroupStateAndItsConfirmation() {
		assertRelays(HandoverRelay.GROUP_STATE, groupState());
		assertRelays(HandoverRelay.GROUP_INSTALLED, groupInstalled());
	}

	private static GroupPackets.EntityGroupState groupState() {
		return new GroupPackets.EntityGroupState(7L, OVERWORLD, LEAD, 2L, 100L,
			List.of(new GroupPackets.Member(LEAD, new byte[]{1, 2})));
	}

	private static GroupPackets.EntityGroupInstalled groupInstalled() {
		return new GroupPackets.EntityGroupInstalled(7L, OVERWORLD, LEAD, 2L, 100L, true);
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
