package gladiatorsarius.coworld.common.hash;

import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SnapshotEntityRestoreTest {
	private static final UUID MOB = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
	private static final UUID PLAYER = UUID.fromString("00000000-0000-0000-0000-0000000000b2");

	@Test
	void aPlayerTheDestinationHoldsIsKeptInsteadOfRefusingTheChunk() {
		var decision = SnapshotEntityRestore.decideIdentities(Set.of(PLAYER), Set.of(PLAYER), Set.of(PLAYER), Set.of());

		assertFalse(decision.hasRefusal(), "the player connected here is the same player, not a duplicate");
		assertEquals(Set.of(PLAYER), decision.kept());
	}

	@Test
	void everyOtherHeldIdentityStillRefuses() {
		var decision = SnapshotEntityRestore.decideIdentities(Set.of(MOB, PLAYER), Set.of(MOB, PLAYER), Set.of(PLAYER),
			Set.of());

		assertTrue(decision.hasRefusal(), "a mob whose identity the level already holds is a duplicate");
		assertEquals(MOB, decision.refused());
		assertTrue(decision.kept().isEmpty(), "a refused replacement keeps nothing");
	}

	@Test
	void anIdentityTheChunkItselfHoldsIsNotHeldElsewhere() {
		var decision = SnapshotEntityRestore.decideIdentities(Set.of(MOB), Set.of(MOB), Set.of(), Set.of(MOB));

		assertFalse(decision.hasRefusal(), "the chunk's own member is replaced, not duplicated");
		assertTrue(decision.kept().isEmpty());
	}

	@Test
	void aRefusalNamesWhereTheLevelHoldsTheIdentity() {
		var detail = SnapshotEntityRestore.refusalDetail(MOB, "minecraft:cod", -1, 0, "ENTITY_TICKING", "live");

		assertEquals(MOB + " minecraft:cod held in -1,0 ENTITY_TICKING live", detail,
			"a refusal has to name the holding chunk and whether the copy there is live: the uuid alone cannot tell a "
				+ "member the level holds twice over from a copy a removal left registered");
	}

	@Test
	void aSnapshotWithNoHeldIdentityKeepsNothing() {
		var decision = SnapshotEntityRestore.decideIdentities(Set.of(MOB, PLAYER), Set.of(), Set.of(), Set.of());

		assertNull(decision.refused());
		assertTrue(decision.kept().isEmpty());
	}
}
