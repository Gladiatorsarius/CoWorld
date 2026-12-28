package gladiatorsarius.coworld.server.entity;

import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Group;
import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Riding;
import gladiatorsarius.coworld.common.protocol.GroupPackets.Member;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EntityGroupStateProducerTest {
	private static final UUID BOAT = new UUID(0L, 0x01);
	private static final UUID RIDER = new UUID(0L, 0x02);
	private static final UUID PLAYER = new UUID(0L, 0x09);
	private static final byte[] BOAT_STATE = {1, 2, 3};
	private static final byte[] RIDER_STATE = {4, 5};

	private static Group group(UUID... members) {
		return new Group(members[0], new ChunkPos(0, 0), Set.of(members));
	}

	/** The source level's members, as the caller's seam would read them. */
	private static EntityGroupStateProducer.States states(Map<UUID, byte[]> held) {
		return member -> Optional.ofNullable(held.get(member));
	}

	@Test
	void everyMemberIsReadInInstallOrder() {
		var held = new HashMap<UUID, byte[]>();
		held.put(BOAT, BOAT_STATE);
		held.put(RIDER, RIDER_STATE);

		var produced = EntityGroupStateProducer.produce(group(BOAT, RIDER),
			List.of(new Riding(BOAT, List.of(RIDER))), List.of(), states(held)).orElseThrow();

		assertEquals(List.of(BOAT, RIDER), produced.members().stream().map(Member::uuid).toList());
		assertArrayEquals(BOAT_STATE, produced.members().get(0).data());
		assertArrayEquals(RIDER_STATE, produced.members().get(1).data());
		assertEquals(BOAT, produced.lead());
	}

	@Test
	void aMemberTheSourceNoLongerHoldsRefusesTheWholeGroup() {
		var held = new HashMap<UUID, byte[]>();
		held.put(BOAT, BOAT_STATE);

		var produced = EntityGroupStateProducer.produce(group(BOAT, RIDER), List.of(), List.of(), states(held));

		assertTrue(produced.isEmpty(), "a group sent short would install a destination that is neither authority");
	}

	@Test
	void aPlayerRidingIsNotAMemberToRead() {
		var held = new HashMap<UUID, byte[]>();
		held.put(BOAT, BOAT_STATE);
		held.put(RIDER, RIDER_STATE);

		var produced = EntityGroupStateProducer.produce(group(BOAT, RIDER),
			List.of(new Riding(BOAT, List.of(PLAYER, RIDER))), List.of(), states(held)).orElseThrow();

		assertEquals(2, produced.members().size(), "a player is a reference the member's state carries");
	}

	@Test
	void aGroupWithoutItsLeadIsRefused() {
		var held = new HashMap<UUID, byte[]>();
		held.put(BOAT, BOAT_STATE);

		// The lead has to be one of the members: a group whose lead is not carried cannot be installed whole.
		assertThrows(IllegalArgumentException.class, () -> EntityGroupStateProducer.produce(
			new Group(BOAT, new ChunkPos(0, 0), Set.of(RIDER)), List.of(), List.of(), states(held)));
		assertThrows(IllegalArgumentException.class, () -> EntityGroupStateProducer.produce(
			new Group(BOAT, new ChunkPos(0, 0), Set.of()), List.of(), List.of(), states(held)));
	}

	@Test
	void theProducedGroupNamesTheGroupItCameFrom() {
		var held = new HashMap<UUID, byte[]>();
		held.put(BOAT, BOAT_STATE);

		var produced = EntityGroupStateProducer.produce(group(BOAT), List.of(), List.of(), states(held)).orElseThrow();

		assertEquals(Set.of(BOAT), produced.group().members());
		assertEquals(1, produced.members().size());
	}
}
