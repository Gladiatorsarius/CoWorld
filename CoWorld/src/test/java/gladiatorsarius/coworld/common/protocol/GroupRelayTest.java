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
	void aGroupLargerThanOneLinkFrameIsRefusedRatherThanTruncated() {
		byte[] tooBig = new byte[SubServerLink.MAX_FRAME_BYTES];
		assertThrows(IllegalArgumentException.class, () -> GroupRelay.frame(group(tooBig)));
	}
}
