package gladiatorsarius.coworld.server.entity;

import gladiatorsarius.coworld.server.entity.EntityGroupInstalls.GroupKey;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EntityGroupInstallsTest {
	private static final Identifier OVERWORLD = Identifier.parse("minecraft:overworld");
	private static final Identifier NETHER = Identifier.parse("minecraft:the_nether");
	private static final UUID LEAD = new UUID(0L, 0x11);
	private static final UUID PASSENGER = new UUID(0L, 0x22);
	private static final UUID TRAILING = new UUID(0L, 0x33);
	private static final GroupKey GROUP = new GroupKey(OVERWORLD, LEAD);

	@Test
	void everyMemberOfAGroupMidTransferIsHeldBack() {
		var installs = new EntityGroupInstalls();

		installs.expect(GROUP, 4L, 100L, Set.of(LEAD, PASSENGER, TRAILING));

		assertFalse(installs.mayTick(LEAD), "the lead waits for the whole group");
		assertFalse(installs.mayTick(PASSENGER));
		assertFalse(installs.mayTick(TRAILING), "a trailing member waits even though it is in another chunk");
		assertTrue(installs.pending(GROUP).isPresent());
	}

	@Test
	void theAttemptReleasesEveryMemberWhenTheGroupIsInstalled() {
		var installs = new EntityGroupInstalls();
		installs.expect(GROUP, 4L, 100L, Set.of(LEAD, PASSENGER, TRAILING));

		assertTrue(installs.release(GROUP, 4L, 100L));

		assertTrue(installs.mayTick(LEAD));
		assertTrue(installs.mayTick(PASSENGER));
		assertTrue(installs.mayTick(TRAILING));
		assertTrue(installs.pending(GROUP).isEmpty());
	}

	@Test
	void aReleaseNamingAnotherAttemptIsRefused() {
		var installs = new EntityGroupInstalls();
		installs.expect(GROUP, 4L, 100L, Set.of(LEAD, PASSENGER));

		assertFalse(installs.release(GROUP, 3L, 100L), "another generation cannot release this transfer");
		assertFalse(installs.release(GROUP, 4L, 99L), "nor another tick");
		assertFalse(installs.mayTick(PASSENGER), "the group is still mid-transfer");
		assertTrue(installs.pending(GROUP).isPresent());
	}

	@Test
	void aNewerAttemptReplacesTheOlderAndReleasesTheMembersItDrops() {
		var installs = new EntityGroupInstalls();
		installs.expect(GROUP, 4L, 100L, Set.of(LEAD, PASSENGER, TRAILING));

		installs.expect(GROUP, 5L, 101L, Set.of(LEAD, PASSENGER));

		assertEquals(Set.of(LEAD, PASSENGER), installs.pending(GROUP).orElseThrow().members());
		assertTrue(installs.mayTick(TRAILING), "a member the newer attempt does not carry is free again");
		assertFalse(installs.mayTick(LEAD));
		assertFalse(installs.release(GROUP, 4L, 100L), "the superseded attempt can no longer release the group");
		assertEquals(5L, installs.pending(GROUP).orElseThrow().generation());
	}

	@Test
	void anEntityAnotherGroupHoldsIsRefused() {
		var installs = new EntityGroupInstalls();
		installs.expect(GROUP, 4L, 100L, Set.of(LEAD, PASSENGER));
		var other = new GroupKey(OVERWORLD, new UUID(0L, 0x44));

		assertThrows(IllegalArgumentException.class,
			() -> installs.expect(other, 4L, 100L, Set.of(new UUID(0L, 0x44), PASSENGER)));
		assertTrue(installs.pending(GROUP).isPresent());
	}

	@Test
	void aGroupInAnotherDimensionIsADifferentGroup() {
		var installs = new EntityGroupInstalls();
		installs.expect(GROUP, 4L, 100L, Set.of(LEAD));

		assertTrue(installs.pending(new GroupKey(NETHER, LEAD)).isEmpty());
		assertFalse(installs.release(new GroupKey(NETHER, LEAD), 4L, 100L));
		assertFalse(installs.mayTick(LEAD), "the overworld group still holds it");
	}

	@Test
	void releasingAGroupThatIsNotMidTransferIsFalse() {
		assertFalse(new EntityGroupInstalls().release(GROUP, 4L, 100L));
	}

	@Test
	void anEntityInNoGroupMayTick() {
		var installs = new EntityGroupInstalls();
		installs.expect(GROUP, 4L, 100L, Set.of(LEAD));

		assertTrue(installs.mayTick(TRAILING), "an entity in no group is held by nothing");
		assertFalse(installs.mayTick(LEAD));
	}

	@Test
	void aGroupMustBeAWholeGroupAtOneAttempt() {
		var installs = new EntityGroupInstalls();

		assertThrows(IllegalArgumentException.class, () -> installs.expect(GROUP, 4L, 100L, Set.of()));
		assertThrows(IllegalArgumentException.class, () -> installs.expect(GROUP, 4L, 100L, Set.of(PASSENGER)));
		assertThrows(IllegalArgumentException.class, () -> installs.expect(GROUP, -1L, 100L, Set.of(LEAD)));
		assertThrows(IllegalArgumentException.class, () -> installs.expect(GROUP, 4L, -1L, Set.of(LEAD)));
	}

	@Test
	void theFirstAttemptIsAllowed() {
		var installs = new EntityGroupInstalls();

		installs.expect(GROUP, 0L, 0L, Set.of(LEAD));

		assertTrue(installs.pending(GROUP).isPresent(),
			"generation zero and tick zero are a real attempt, not a negative one");
		assertTrue(installs.release(GROUP, 0L, 0L));
	}

	@Test
	void clearingForgetsEveryTransfer() {
		var installs = new EntityGroupInstalls();
		installs.expect(GROUP, 4L, 100L, Set.of(LEAD, PASSENGER));

		installs.clear();

		assertTrue(installs.mayTick(PASSENGER));
	}

	@Test
	void clearingForgetsTheTransferItselfNotOnlyItsMembers() {
		var installs = new EntityGroupInstalls();
		installs.expect(GROUP, 4L, 100L, Set.of(LEAD, PASSENGER));

		installs.clear();

		assertTrue(installs.pending(GROUP).isEmpty(), "a cleared transfer is still reported as pending");
	}
}
