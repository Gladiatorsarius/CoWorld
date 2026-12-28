package gladiatorsarius.coworld.common.protocol;

import gladiatorsarius.coworld.common.types.TransferUnit;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GroupPacketsTest {
	private static final Identifier OVERWORLD = Identifier.parse("minecraft:overworld");
	private static final UUID LEAD = new UUID(0L, 0x11);
	private static final UUID PASSENGER = new UUID(0L, 0x22);

	private static FriendlyByteBuf buffer() {
		return new FriendlyByteBuf(Unpooled.buffer());
	}

	private static GroupPackets.EntityGroupState group() {
		return new GroupPackets.EntityGroupState(9L, OVERWORLD, LEAD, 4L, 100L, List.of(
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
	}

	@Test
	void aGroupIsAWholeGroupWithItsLead() {
		assertThrows(IllegalArgumentException.class, () -> new GroupPackets.EntityGroupState(0L, OVERWORLD, LEAD,
			0L, 0L, List.of()));
		assertThrows(IllegalArgumentException.class, () -> new GroupPackets.EntityGroupState(0L, OVERWORLD, LEAD,
			0L, 0L, List.of(new GroupPackets.Member(PASSENGER, new byte[]{1}))));
		assertThrows(IllegalArgumentException.class, () -> new GroupPackets.EntityGroupState(0L, OVERWORLD, LEAD,
			0L, 0L, List.of(new GroupPackets.Member(LEAD, new byte[]{1}),
				new GroupPackets.Member(LEAD, new byte[]{2}))));
		assertThrows(IllegalArgumentException.class, () -> new GroupPackets.EntityGroupState(-1L, OVERWORLD, LEAD,
			0L, 0L, List.of(new GroupPackets.Member(LEAD, new byte[]{1}))));
		assertThrows(IllegalArgumentException.class, () -> new GroupPackets.Member(LEAD, new byte[0]));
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
}
