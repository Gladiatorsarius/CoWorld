package gladiatorsarius.coworld.common.protocol;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * The member list a snapshot carries, at the bound: a part that names exactly the bound is accepted and one past it is
 * refused, so a unit's members are never truncated into a list the destination would trust as complete.
 */
class SnapshotPacketsUnitMembersTest {
	private static final Identifier DIMENSION = Identifier.fromNamespaceAndPath("minecraft", "overworld");

	@Test
	void aPartKeepsTheMembersItWasGivenAndNormalisesNullToEmpty() {
		var members = List.of(new UUID(0L, 1), new UUID(0L, 2));

		var kept = part(members);
		assertEquals(members, kept.unitMembers(), "the list a sender named is the list the part carries");

		var absent = part(null);
		assertEquals(List.of(), absent.unitMembers(), "a part that names no members answers empty, not null");
	}

	@Test
	void aPartNamingExactlyTheBoundIsAccepted() {
		var atBound = members(SnapshotPackets.MAX_UNIT_MEMBERS);

		var accepted = assertDoesNotThrow(() -> part(atBound));

		assertEquals(SnapshotPackets.MAX_UNIT_MEMBERS, accepted.unitMembers().size(),
			"the bound itself is inside the bound");
	}

	@Test
	void aPartNamingOneMoreThanTheBoundIsRefused() {
		var pastBound = members(SnapshotPackets.MAX_UNIT_MEMBERS + 1);

		assertThrows(IllegalArgumentException.class, () -> part(pastBound),
			"one past the bound is refused rather than truncated");
	}

	private static SnapshotPackets.SnapshotPart part(List<UUID> members) {
		return new SnapshotPackets.SnapshotPart(new UUID(0L, 9), 1L, 0, 1, DIMENSION, 0, 0, 5L, 1L, 0L,
			new byte[] {1}, members);
	}

	private static List<UUID> members(int count) {
		var members = new ArrayList<UUID>(count);
		for (int index = 0; index < count; index++) members.add(new UUID(0L, index));
		return members;
	}
}
