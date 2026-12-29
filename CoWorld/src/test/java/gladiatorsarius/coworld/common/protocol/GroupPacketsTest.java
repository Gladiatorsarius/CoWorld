package gladiatorsarius.coworld.common.protocol;

import gladiatorsarius.coworld.common.types.TransferUnit;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GroupPacketsTest {
	private static final ChunkPos CHUNK = new ChunkPos(4, 4);
	private static final Identifier OVERWORLD = Identifier.parse("minecraft:overworld");
	private static final UUID LEAD = new UUID(0L, 0x11);
	private static final UUID PASSENGER = new UUID(0L, 0x22);
	/** Its unsigned high half is the largest there is, and its signed value is the smallest. */
	private static final UUID UNSIGNED_LARGEST = new UUID(Long.MIN_VALUE, 0L);
	private static final UUID MIDDLE = new UUID(0L, -1L);
	private static final UUID SMALLEST = new UUID(0L, 1L);

	private static FriendlyByteBuf buffer() {
		return new FriendlyByteBuf(Unpooled.buffer());
	}

	private static GroupPackets.EntityGroupState group() {
		return new GroupPackets.EntityGroupState(9L, OVERWORLD, LEAD, CHUNK, 4L, 100L, List.of(
			new GroupPackets.Member(LEAD, new byte[]{1, 2, 3}),
			new GroupPackets.Member(PASSENGER, new byte[]{4, 5})));
	}

	@Test
	void aGroupsStateSurvivesTheWire() {
		var buf = buffer();
		var sent = group();

		GroupPackets.EntityGroupState.CODEC.encode(buf, sent);
		var received = GroupPackets.EntityGroupState.CODEC.decode(buf);

		assertEquals(sent.attemptId(), received.attemptId());
		assertEquals(OVERWORLD, received.dimension());
		assertEquals(LEAD, received.lead());
		assertEquals(4L, received.generation());
		assertEquals(100L, received.completedTick());
		assertEquals(2, received.members().size());
		assertEquals(List.of(LEAD, PASSENGER), received.members().stream().map(GroupPackets.Member::uuid).toList(),
			"members travel in the canonical order");
		assertEquals(3, received.members().get(0).data().length);
		assertEquals(GroupPackets.EntityGroupState.TYPE, received.type());
	}

	@Test
	void aGroupIsAWholeGroupWithItsLead() {
		assertThrows(IllegalArgumentException.class, () -> new GroupPackets.EntityGroupState(0L, OVERWORLD, LEAD, CHUNK,
			0L, 0L, List.of()));
		assertThrows(IllegalArgumentException.class, () -> new GroupPackets.EntityGroupState(0L, OVERWORLD, LEAD, CHUNK,
			0L, 0L, List.of(new GroupPackets.Member(PASSENGER, new byte[]{1}))));
		assertThrows(IllegalArgumentException.class, () -> new GroupPackets.EntityGroupState(0L, OVERWORLD, LEAD, CHUNK,
			0L, 0L, List.of(new GroupPackets.Member(LEAD, new byte[]{1}),
				new GroupPackets.Member(LEAD, new byte[]{2}))));
		assertThrows(IllegalArgumentException.class, () -> new GroupPackets.EntityGroupState(-1L, OVERWORLD, LEAD, CHUNK,
			0L, 0L, List.of(new GroupPackets.Member(LEAD, new byte[]{1}))));
		assertThrows(NullPointerException.class, () -> new GroupPackets.EntityGroupState(0L, OVERWORLD, LEAD, null,
			0L, 0L, List.of(new GroupPackets.Member(LEAD, new byte[]{1}))));
		assertThrows(IllegalArgumentException.class, () -> new GroupPackets.Member(LEAD, new byte[0]));
	}

	@Test
	void aGroupsBoundsAcceptZeroAndRefuseNegative() {
		var members = List.of(new GroupPackets.Member(LEAD, new byte[]{1}));

		Check.accepts(() -> new GroupPackets.EntityGroupState(0L, OVERWORLD, LEAD, CHUNK, 0L, 0L, members));
		Check.rejects(() -> new GroupPackets.EntityGroupState(-1L, OVERWORLD, LEAD, CHUNK, 0L, 0L, members));
		Check.rejects(() -> new GroupPackets.EntityGroupState(0L, OVERWORLD, LEAD, CHUNK, -1L, 0L, members));
		Check.rejects(() -> new GroupPackets.EntityGroupState(0L, OVERWORLD, LEAD, CHUNK, 0L, -1L, members));
	}

	@Test
	void aGroupHoldsTheLargestGroupAndRefusesOneMemberMore() {
		var largest = members(GroupPackets.MAX_MEMBERS);

		Check.accepts(() -> new GroupPackets.EntityGroupState(1L, OVERWORLD, LEAD, CHUNK, 1L, 1L, largest));
		Check.rejects(() -> new GroupPackets.EntityGroupState(1L, OVERWORLD, LEAD, CHUNK, 1L, 1L,
			members(GroupPackets.MAX_MEMBERS + 1)));
	}

	@Test
	void aMemberHoldsTheLargestStateAndRefusesOneByteMore() {
		Check.accepts(() -> new GroupPackets.Member(LEAD, new byte[GroupPackets.MAX_MEMBER_BYTES]));
		Check.rejects(() -> new GroupPackets.Member(LEAD, new byte[GroupPackets.MAX_MEMBER_BYTES + 1]));
	}

	@Test
	void membersAreOrderedByUnsignedIdentityWhateverOrderTheyArriveIn() {
		var sent = new GroupPackets.EntityGroupState(1L, OVERWORLD, SMALLEST, CHUNK, 1L, 1L, List.of(
			new GroupPackets.Member(UNSIGNED_LARGEST, new byte[]{1}),
			new GroupPackets.Member(MIDDLE, new byte[]{2}),
			new GroupPackets.Member(SMALLEST, new byte[]{3})));
		var canonical = List.of(SMALLEST, MIDDLE, UNSIGNED_LARGEST);

		assertEquals(canonical, sent.ordered().stream().map(GroupPackets.Member::uuid).toList(),
			"unsigned 128-bit order, which is neither the order they arrived in nor the signed UUID order");

		var buf = buffer();
		GroupPackets.EntityGroupState.CODEC.encode(buf, sent);

		assertEquals(canonical, GroupPackets.EntityGroupState.CODEC.decode(buf).members().stream()
			.map(GroupPackets.Member::uuid).toList(), "the wire carries that order too");
	}

	@Test
	void aUnitCarriesItsGroupsOnTheWire() {
		var unit = new TransferUnit(OVERWORLD, Set.of(new ChunkPos(1, 2)), Set.of(LEAD, PASSENGER));
		var buf = buffer();

		HandoverPackets.Stop.CODEC.encode(buf, new HandoverPackets.Stop(7L, unit));
		var received = HandoverPackets.Stop.CODEC.decode(buf);

		assertEquals(7L, received.attemptId());
		assertEquals(unit, received.unit());
		assertEquals(Set.of(LEAD, PASSENGER), received.unit().entityGroups());
	}

	@Test
	void aUnitCanCarryAGroupAndNoChunk() {
		var unit = new TransferUnit(OVERWORLD, Set.of(), Set.of(LEAD));
		var buf = buffer();

		HandoverPackets.Stop.CODEC.encode(buf, new HandoverPackets.Stop(1L, unit));

		assertEquals(unit, HandoverPackets.Stop.CODEC.decode(buf).unit());
		assertTrue(unit.chunks().isEmpty());
	}

	@Test
	void aUnitWithNeitherChunkNorGroupIsRefused() {
		assertThrows(IllegalArgumentException.class, () -> new TransferUnit(OVERWORLD, Set.of(), Set.of()));
	}


	private static int encodedLength(GroupPackets.EntityGroupState group) {
		var buffer = buffer();
		try {
			GroupPackets.EntityGroupState.CODEC.encode(buffer, group);
			return buffer.readableBytes();
		} finally {
			buffer.release();
		}
	}

	private static List<GroupPackets.Member> members(int count) {
		List<GroupPackets.Member> members = new ArrayList<>(count);
		members.add(new GroupPackets.Member(LEAD, new byte[]{1}));
		for (int index = 1; index < count; index++) {
			members.add(new GroupPackets.Member(new UUID(0L, 0x100L + index), new byte[]{1}));
		}
		return members;
	}


	@Test
	void theEncodedSizeIsTheBytesTheCodecWrites() {
		assertEquals(encodedLength(group()), group().encodedSize());
	}

	@Test
	void theEncodedSizeCountsAOneByteStateAndZeroBoundaries() {
		var smallest = new GroupPackets.EntityGroupState(0L, Identifier.parse("a:b"), LEAD, new ChunkPos(0, 0), 0L, 0L,
			List.of(new GroupPackets.Member(LEAD, new byte[]{1})));

		assertEquals(encodedLength(smallest), smallest.encodedSize());
	}

	@Test
	void theEncodedSizeCountsTheTwoByteBoundaryOfEveryBoundary() {
		var at127 = new GroupPackets.EntityGroupState(127L, OVERWORLD, LEAD, CHUNK, 127L, 127L,
			List.of(new GroupPackets.Member(LEAD, new byte[]{1})));
		var at128 = new GroupPackets.EntityGroupState(128L, OVERWORLD, LEAD, CHUNK, 128L, 128L,
			List.of(new GroupPackets.Member(LEAD, new byte[]{1})));

		assertEquals(encodedLength(at127), at127.encodedSize());
		assertEquals(encodedLength(at128), at128.encodedSize());
	}

	@Test
	void theEncodedSizeCountsEveryFieldAtItsWidest() {
		var widest = new GroupPackets.EntityGroupState(16384L, Identifier.parse("coworld:a_dimension_name_that_is_long"),
			LEAD, new ChunkPos(-1, 1 << 20), 2097152L, 268435456L, List.of(
				new GroupPackets.Member(LEAD, new byte[128]),
				new GroupPackets.Member(PASSENGER, new byte[16384])));

		assertEquals(encodedLength(widest), widest.encodedSize());
	}

	@Test
	void theLargestMemberStillFitsOneGroupsFrame() {
		var longestDimension = Identifier.parse("coworld:" + "a".repeat(248));
		var largest = new GroupPackets.EntityGroupState(1L, longestDimension, LEAD, new ChunkPos(0, 0), 1L, 1L,
			List.of(new GroupPackets.Member(LEAD, new byte[GroupPackets.MAX_MEMBER_BYTES])));

		assertTrue(largest.encodedSize() <= GroupPackets.GROUP_PAYLOAD_LIMIT);
	}

	@Test
	void anInstallReportNamesTheAttemptItAnswers() {
		var sent = new GroupPackets.GroupInstalled(5L, OVERWORLD, LEAD, 7L, 41L, true);
		var buffer = buffer();
		GroupPackets.GroupInstalled.CODEC.encode(buffer, sent);
		var read = GroupPackets.GroupInstalled.CODEC.decode(buffer);
		assertEquals(5L, read.attemptId());
		assertEquals(OVERWORLD, read.dimension());
		assertEquals(LEAD, read.lead());
		assertEquals(7L, read.generation());
		assertEquals(41L, read.completedTick());
		assertTrue(read.installed());
		assertThrows(IllegalArgumentException.class,
			() -> new GroupPackets.GroupInstalled(-1L, OVERWORLD, LEAD, 7L, 41L, true));
	}
	@Test
	void anInstallReportAtZeroIsAcceptedAndANegativeOneIsNot() {
		// Zero is a valid boundary for every counter, so the guard refuses negatives and not zero.
		var atZero = new GroupPackets.GroupInstalled(0L, OVERWORLD, LEAD, 0L, 0L, true);
		assertEquals(0L, atZero.attemptId());
		assertEquals(0L, atZero.generation());
		assertEquals(0L, atZero.completedTick());
		assertThrows(IllegalArgumentException.class,
			() -> new GroupPackets.GroupInstalled(0L, OVERWORLD, LEAD, -1L, 0L, true));
		assertThrows(IllegalArgumentException.class,
			() -> new GroupPackets.GroupInstalled(-1L, OVERWORLD, LEAD, 0L, 0L, true));
		assertThrows(IllegalArgumentException.class,
			() -> new GroupPackets.GroupInstalled(0L, OVERWORLD, LEAD, 0L, -1L, true));
	}

	@Test
	void anInstallReportNamesItselfOnTheWire() {
		var report = new GroupPackets.GroupInstalled(0L, OVERWORLD, LEAD, 0L, 0L, false);

		assertEquals(GroupPackets.GroupInstalled.TYPE, report.type());
		assertEquals(GroupPackets.GroupInstalled.ID, report.type().id());
	}
}
