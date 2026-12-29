package gladiatorsarius.coworld.common.protocol;

import gladiatorsarius.coworld.common.protocol.GroupPackets.EntityGroupState;
import gladiatorsarius.coworld.common.protocol.GroupPackets.Member;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GroupRelayTest {
	private static final Identifier OVERWORLD = Identifier.parse("minecraft:overworld");
	private static final UUID LEAD = new UUID(0L, 0x11);
	private static final UUID RIDER = new UUID(0L, 0x22);

	private static EntityGroupState group(byte[] leadState) {
		return new EntityGroupState(3, OVERWORLD, LEAD, new ChunkPos(4, 4), 7, 41,
			List.of(new Member(LEAD, leadState), new Member(RIDER, new byte[] {2, 3})));
	}

	@Test
	void aGroupSurvivesTheFrame() {
		byte[] frame = GroupRelay.frame(group(new byte[] {1}));

		assertTrue(GroupRelay.isGroupFrame(frame));
		var decoded = GroupRelay.payload(frame);
		assertEquals(OVERWORLD, decoded.dimension());
		assertEquals(LEAD, decoded.lead());
		assertEquals(new ChunkPos(4, 4), decoded.leadChunk());
		assertEquals(3, decoded.attemptId());
		assertEquals(7, decoded.generation());
		assertEquals(41, decoded.completedTick());
		assertEquals(2, decoded.members().size());
	}

	@Test
	void anotherKindOfFrameIsNotAGroup() {
		assertFalse(GroupRelay.isGroupFrame(new byte[] {0x41, 1}));
		assertFalse(GroupRelay.isGroupFrame(new byte[] {GroupRelay.GROUP}));
		assertFalse(GroupRelay.isGroupFrame(null));
		assertThrows(IllegalArgumentException.class, () -> GroupRelay.payload(new byte[] {0x41, 1}));
	}

	@Test
	void aFrameOfJustTheTagAndOneByteIsStillAGroup() {
		// The tag alone is not a group, and the tag plus one byte is: the boundary is length two, not "more than two".
		assertFalse(GroupRelay.isGroupFrame(new byte[] {GroupRelay.GROUP}));
		assertTrue(GroupRelay.isGroupFrame(new byte[] {GroupRelay.GROUP, 1}));
	}

	@Test
	void aGroupThatExactlyFillsOneLinkFrameIsStillSentAndOneByteMoreIsNot() {
		// The frame bound is inclusive: a body of MAX_FRAME_BYTES - 1 is the largest group one frame carries.
		int size = SubServerLink.MAX_FRAME_BYTES - 1 - encodedLength(new byte[] {1});
		for (int attempt = 0; attempt < 8; attempt++) {
			int encoded = encodedLength(new byte[size]);
			if (encoded == SubServerLink.MAX_FRAME_BYTES - 1) break;
			size += (SubServerLink.MAX_FRAME_BYTES - 1) - encoded;
		}
		assertEquals(SubServerLink.MAX_FRAME_BYTES - 1, encodedLength(new byte[size]));
		byte[] frame = GroupRelay.frame(group(new byte[size]));
		assertEquals(SubServerLink.MAX_FRAME_BYTES, frame.length);
		int tooBig = size + 1;
		assertThrows(IllegalArgumentException.class, () -> GroupRelay.frame(group(new byte[tooBig])));
	}

	@Test
	void aBodyOfExactlyOneLinkFrameIsRefused() {
		// The bound is exclusive on the body: a body of exactly MAX_FRAME_BYTES leaves no room for the tag.
		int size = SubServerLink.MAX_FRAME_BYTES - encodedLength(new byte[] {1});
		for (int attempt = 0; attempt < 8; attempt++) {
			int encoded = encodedLength(new byte[size]);
			if (encoded == SubServerLink.MAX_FRAME_BYTES) break;
			size += SubServerLink.MAX_FRAME_BYTES - encoded;
		}
		assertEquals(SubServerLink.MAX_FRAME_BYTES, encodedLength(new byte[size]));
		int body = size;
		assertThrows(IllegalArgumentException.class, () -> GroupRelay.frame(group(new byte[body])));
	}

	private static int encodedLength(byte[] data) {
		var buffer = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
		try {
			EntityGroupState.CODEC.encode(buffer, group(data));
			return buffer.readableBytes();
		} finally {
			buffer.release();
		}
	}

	@Test
	void aGroupLargerThanOneLinkFrameIsRefusedRatherThanTruncated() {
		byte[] tooBig = new byte[SubServerLink.MAX_FRAME_BYTES];
		assertThrows(IllegalArgumentException.class, () -> GroupRelay.frame(group(tooBig)));
	}

	@Test
	void anInstallAnswerSurvivesTheFrame() {
		var answer = new GroupPackets.GroupInstalled(4L, OVERWORLD, LEAD, 7L, 41L, true);

		byte[] frame = GroupRelay.installedFrame(answer);

		assertTrue(GroupRelay.isInstalledFrame(frame));
		assertFalse(GroupRelay.isGroupFrame(frame));
		var read = GroupRelay.installedPayload(frame);
		assertEquals(4L, read.attemptId());
		assertEquals(OVERWORLD, read.dimension());
		assertEquals(LEAD, read.lead());
		assertEquals(7L, read.generation());
		assertEquals(41L, read.completedTick());
		assertTrue(read.installed());
	}

	@Test
	void anotherKindOfFrameOrAShortOneIsNotAnInstallAnswer() {
		assertFalse(GroupRelay.isInstalledFrame(new byte[] {GroupRelay.GROUP, 1}));
		assertFalse(GroupRelay.isInstalledFrame(new byte[] {GroupRelay.GROUP_INSTALLED}));
		assertFalse(GroupRelay.isInstalledFrame(null));
		assertThrows(IllegalArgumentException.class,
			() -> GroupRelay.installedPayload(new byte[] {GroupRelay.GROUP, 1}));
	}
	@Test
	void anInstallAnswerOfExactlyTwoBytesIsAFrameAndNoAnswerIsNotFramed() {
		// The shortest install answer frame is the tag plus one body byte: length 2 is a frame, length 1 is not.
		// Without this the length bound could drift by one and the null check could be dropped, and no test would see it.
		assertTrue(GroupRelay.isInstalledFrame(new byte[] {GroupRelay.GROUP_INSTALLED, 0}));
		assertFalse(GroupRelay.isInstalledFrame(new byte[] {GroupRelay.GROUP_INSTALLED}));
		assertThrows(IllegalArgumentException.class, () -> GroupRelay.installedFrame(null));
	}
	@Test
	void aFrameBodyOfExactlyOneLinkFrameIsRefusedAndOneByteLessIsNot() {
		byte[] atBoundary = new byte[SubServerLink.MAX_FRAME_BYTES];
		assertThrows(IllegalArgumentException.class, () -> GroupRelay.framed(GroupRelay.GROUP, atBoundary));
		byte[] justUnder = new byte[SubServerLink.MAX_FRAME_BYTES - 1];
		assertEquals(SubServerLink.MAX_FRAME_BYTES, GroupRelay.framed(GroupRelay.GROUP, justUnder).length);
	}
}
