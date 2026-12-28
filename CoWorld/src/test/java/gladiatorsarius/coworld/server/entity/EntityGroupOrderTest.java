package gladiatorsarius.coworld.server.entity;

import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Group;
import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Leash;
import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Riding;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EntityGroupOrderTest {
	private static final UUID BOAT = new UUID(0L, 0x01);
	private static final UUID RIDER = new UUID(0L, 0x02);
	private static final UUID BACKPACK = new UUID(0L, 0x03);
	private static final UUID PLAYER = new UUID(0L, 0x09);
	private static final UUID LOOSE = new UUID(0L, 0x0A);

	private static Group group(UUID... members) {
		return new Group(members[0], new ChunkPos(0, 0), Set.of(members));
	}

	@Test
	void aVehicleComesBeforeItsPassengers() {
		var order = EntityGroupOrder.of(group(BOAT, RIDER), List.of(new Riding(BOAT, List.of(RIDER))), List.of());

		assertEquals(List.of(BOAT, RIDER), order);
	}

	@Test
	void aStackIsOrderedBottomUp() {
		var order = EntityGroupOrder.of(group(BOAT, RIDER, BACKPACK),
			List.of(new Riding(BOAT, List.of(RIDER)), new Riding(RIDER, List.of(BACKPACK))), List.of());

		assertEquals(List.of(BOAT, RIDER, BACKPACK), order);
	}

	@Test
	void aLeashHolderComesBeforeTheEntityItLeads() {
		// The leashed entity has the smaller UUID, so only the leash can put the holder first.
		var order = EntityGroupOrder.of(group(LOOSE, BOAT), List.of(), List.of(new Leash(BOAT, LOOSE)));

		assertEquals(List.of(LOOSE, BOAT), order, "the holder exists before the entity it leads, whatever the UUIDs say");
	}

	@Test
	void membersWithNoLinkBetweenThemComeOutInUuidOrder() {
		var order = EntityGroupOrder.of(group(LOOSE, BOAT, RIDER), List.of(), List.of());

		assertEquals(List.of(BOAT, RIDER, LOOSE), order);
	}

	@Test
	void aPlayerPassengerIsNotAMemberToOrder() {
		var order = EntityGroupOrder.of(group(BOAT, RIDER), List.of(new Riding(BOAT, List.of(PLAYER, RIDER))),
			List.of());

		assertEquals(List.of(BOAT, RIDER), order, "a player is a reference the member's own state carries");
	}

	@Test
	void anUnsignedUuidOrderComparesTheHighHalfFirst() {
		var late = new UUID(1L, 0L);
		var early = new UUID(0L, 0xFFFFL);

		var order = EntityGroupOrder.of(new Group(late, new ChunkPos(0, 0), Set.of(late, early)), List.of(),
			List.of());

		assertEquals(List.of(early, late), order, "the unsigned order looks at the high half before the low one");
	}

	@Test
	void aVehicleThatIsNotAMemberIsNotOrdered() {
		var order = EntityGroupOrder.of(group(RIDER), List.of(new Riding(BOAT, List.of(RIDER))), List.of());

		assertEquals(List.of(RIDER), order, "a vehicle outside the group is a reference the member's state carries");
	}

	@Test
	void aLeashHolderThatIsNotAMemberIsNotOrdered() {
		var order = EntityGroupOrder.of(group(LOOSE), List.of(), List.of(new Leash(LOOSE, BOAT)));

		assertEquals(List.of(LOOSE), order);
	}

	@Test
	void aLeashedEntityThatIsNotAMemberIsNotOrdered() {
		var order = EntityGroupOrder.of(group(BOAT), List.of(), List.of(new Leash(LOOSE, BOAT)));

		assertEquals(List.of(BOAT), order);
	}

	@Test
	void aCycleIsRefused() {
		assertThrows(IllegalArgumentException.class, () -> EntityGroupOrder.of(group(BOAT, RIDER),
			List.of(new Riding(BOAT, List.of(RIDER)), new Riding(RIDER, List.of(BOAT))), List.of()));
	}

	@Test
	void anEntityThatRidesItselfIsRefused() {
		assertThrows(IllegalArgumentException.class,
			() -> EntityGroupOrder.of(group(BOAT), List.of(new Riding(BOAT, List.of(BOAT))), List.of()));
	}

	@Test
	void aSingleMemberIsItsOwnOrder() {
		assertEquals(List.of(BOAT), EntityGroupOrder.of(group(BOAT), List.of(), List.of()));
	}

	@Test
	void thePassengerListOrderIsKept() {
		var order = EntityGroupOrder.of(group(BOAT, RIDER, BACKPACK),
			List.of(new Riding(BOAT, List.of(BACKPACK, RIDER))), List.of());

		assertEquals(List.of(BOAT, BACKPACK, RIDER), order, "the source listed the backpack first, so it is seated first");
	}
}
