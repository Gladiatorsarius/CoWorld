package gladiatorsarius.coworld.common.protocol;

import gladiatorsarius.coworld.common.protocol.GroupPackets.EntityGroupState;
import gladiatorsarius.coworld.common.protocol.GroupPackets.Member;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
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
		return group(leadState, new byte[] {2, 3});
	}

	private static EntityGroupState group(byte[] leadState, byte[] riderState) {
		return new EntityGroupState(3, OVERWORLD, LEAD, new ChunkPos(4, 4), 7, 41,
			List.of(new Member(LEAD, leadState), new Member(RIDER, riderState)));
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
		// One member at the largest state pins the header and that member's framing, so the second member's size is the
		// only unknown left: the size that fills the frame exactly follows from it, with no search.
		int second = secondMemberFilling(SubServerLink.MAX_FRAME_BYTES - 1);
		assertEquals(SubServerLink.MAX_FRAME_BYTES - 1, encodedLength(largestMember(), new byte[second]));

		byte[] frame = GroupRelay.frame(group(largestMember(), new byte[second]));

		assertEquals(SubServerLink.MAX_FRAME_BYTES, frame.length);
		assertEquals(LEAD, GroupRelay.payload(frame).lead());
		assertThrows(IllegalArgumentException.class, () -> GroupRelay.frame(group(largestMember(), new byte[second + 1])));
	}

	@Test
	void aBodyOfExactlyOneLinkFrameIsRefused() {
		// The bound is exclusive on the body: a body of exactly MAX_FRAME_BYTES leaves no room for the tag.
		int second = secondMemberFilling(SubServerLink.MAX_FRAME_BYTES);
		assertEquals(SubServerLink.MAX_FRAME_BYTES, encodedLength(largestMember(), new byte[second]));

		assertThrows(IllegalArgumentException.class, () -> GroupRelay.frame(group(largestMember(), new byte[second])));
	}

	@Test
	void aFrameBiggerThanOneLinkFrameIsNotDecoded() {
		byte[] tooLong = new byte[SubServerLink.MAX_FRAME_BYTES + 1];
		tooLong[0] = GroupRelay.GROUP;

		assertThrows(IllegalArgumentException.class, () -> GroupRelay.payload(tooLong));
	}

	private static byte[] largestMember() {
		return new byte[GroupPackets.MAX_MEMBER_BYTES];
	}

	/** The second member's size that makes the group encode to exactly this many bytes, given the largest first. */
	private static int secondMemberFilling(int bodyBytes) {
		int probe = encodedLength(largestMember(), new byte[] {1});
		// Swapping the one-byte second member for this one changes the body by (size + its two-byte length prefix) - 18,
		// so a body this much larger is the same body with a second member of this size in it.
		return bodyBytes - probe;
	}

	private static int encodedLength(byte[] data) {
		return encodedLength(data, new byte[] {2, 3});
	}

	private static int encodedLength(byte[] leadState, byte[] riderState) {
		var buffer = new FriendlyByteBuf(Unpooled.buffer());
		try {
			EntityGroupState.CODEC.encode(buffer, group(leadState, riderState));
			return buffer.readableBytes();
		} finally {
			buffer.release();
		}
	}

	@Test
	void aGroupLargerThanOneLinkFrameIsRefusedRatherThanTruncated() {
		assertThrows(IllegalArgumentException.class, () -> GroupRelay.frame(group(largestMember(), largestMember())));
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
		assertEquals(SubServerLink.MAX_FRAME_BYTES,
			GroupRelay.framed(GroupRelay.GROUP, body(SubServerLink.MAX_FRAME_BYTES - 1)).length);
		assertThrows(IllegalArgumentException.class,
			() -> GroupRelay.framed(GroupRelay.GROUP, body(SubServerLink.MAX_FRAME_BYTES)));
	}

	private static FriendlyByteBuf body(int bytes) {
		var buffer = new FriendlyByteBuf(Unpooled.buffer());
		buffer.writeBytes(new byte[bytes]);
		return buffer;
	}
}
