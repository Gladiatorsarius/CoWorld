package gladiatorsarius.coworld.server.entity;

import gladiatorsarius.coworld.common.protocol.GroupPackets.Member;
import gladiatorsarius.coworld.server.entity.EntityGroupInstall.Outcome;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EntityGroupInstallTest {
	private static final UUID LEAD = new UUID(0L, 0x11);
	private static final UUID PASSENGER = new UUID(0L, 0x22);
	private static final UUID STRANGER = new UUID(0L, 0x33);
	private static final byte[] LEAD_STATE = {1, 2, 3};
	private static final byte[] PASSENGER_STATE = {4, 5};

	/** The destination, as a map of member to complete state, with a way to fail one write. */
	private static final class FakeSlots implements EntityGroupInstall.Slots {
		private final Map<UUID, byte[]> held = new HashMap<>();
		private final List<UUID> writes = new ArrayList<>();
		private final Map<UUID, Integer> failures = new HashMap<>();
		private final Map<UUID, Integer> attempts = new HashMap<>();

		/** Fail this member's nth write, counting from one. */
		FakeSlots failOn(UUID member, int nth) {
			failures.put(member, nth);
			return this;
		}

		@Override
		public Optional<byte[]> resident(UUID member) {
			return Optional.ofNullable(held.get(member));
		}

		@Override
		public void write(UUID member, byte[] state) {
			int attempt = attempts.merge(member, 1, Integer::sum);
			if (failures.getOrDefault(member, -1) == attempt) throw new IllegalStateException("write refused");
			held.put(member, state);
			writes.add(member);
		}

		@Override
		public void remove(UUID member) {
			held.remove(member);
		}
	}

	private static Member member(UUID id, byte[] state) {
		return new Member(id, state);
	}

	@Test
	void theWholeGroupLands() {
		var slots = new FakeSlots();

		assertEquals(Outcome.INSTALLED, EntityGroupInstall.install(slots,
			List.of(member(LEAD, LEAD_STATE), member(PASSENGER, PASSENGER_STATE)), Set.of()));

		assertArrayEquals(LEAD_STATE, slots.held.get(LEAD));
		assertArrayEquals(PASSENGER_STATE, slots.held.get(PASSENGER));
		assertEquals(List.of(LEAD, PASSENGER), slots.writes, "the members are written in the order they arrived");
	}

	@Test
	void aResidentTheGroupDoesNotCarryLeaves() {
		var slots = new FakeSlots();
		slots.held.put(STRANGER, new byte[]{9});

		assertEquals(Outcome.INSTALLED, EntityGroupInstall.install(slots, List.of(member(LEAD, LEAD_STATE)),
			Set.of(LEAD, STRANGER)));

		assertFalse(slots.held.containsKey(STRANGER), "the group is the whole authority over its chunk's entities");
		assertTrue(slots.held.containsKey(LEAD));
	}

	@Test
	void aResidentTheGroupCarriesIsReplacedNotDuplicated() {
		var slots = new FakeSlots();
		slots.held.put(LEAD, new byte[]{7, 7});

		assertEquals(Outcome.INSTALLED, EntityGroupInstall.install(slots, List.of(member(LEAD, LEAD_STATE)),
			Set.of(LEAD)));

		assertArrayEquals(LEAD_STATE, slots.held.get(LEAD));
	}

	@Test
	void aFailedWriteLeavesNothingBehind() {
		var slots = new FakeSlots();
		slots.held.put(LEAD, new byte[]{7, 7});
		slots.failOn(PASSENGER, 1);

		assertEquals(Outcome.FAILED, EntityGroupInstall.install(slots,
			List.of(member(LEAD, LEAD_STATE), member(PASSENGER, PASSENGER_STATE)), Set.of()));

		assertArrayEquals(new byte[]{7, 7}, slots.held.get(LEAD), "the member that was already here is back");
		assertFalse(slots.held.containsKey(PASSENGER));
	}

	@Test
	void aMemberWrittenIntoAnEmptySlotIsTakenOutAgainWhenALaterWriteFails() {
		var slots = new FakeSlots();
		slots.failOn(PASSENGER, 1);

		assertEquals(Outcome.FAILED, EntityGroupInstall.install(slots,
			List.of(member(LEAD, LEAD_STATE), member(PASSENGER, PASSENGER_STATE)), Set.of()));

		assertFalse(slots.held.containsKey(LEAD), "the member this install created is gone again");
	}

	@Test
	void aFailedUndoIsReportedAsSuch() {
		var slots = new FakeSlots();
		// The lead was here before, so undoing it is a write back, and that write is the one that fails.
		slots.held.put(LEAD, new byte[]{7, 7});
		slots.failOn(PASSENGER, 1);
		slots.failOn(LEAD, 2);

		assertEquals(Outcome.FAILED_ROLLBACK, EntityGroupInstall.install(slots,
			List.of(member(LEAD, LEAD_STATE), member(PASSENGER, PASSENGER_STATE)), Set.of()));
	}

	@Test
	void aGroupIsAtLeastOneMemberAndEachOnce() {
		assertThrows(IllegalArgumentException.class, () -> EntityGroupInstall.install(new FakeSlots(), List.of(), Set.of()));
		assertThrows(IllegalArgumentException.class, () -> EntityGroupInstall.install(new FakeSlots(),
			List.of(member(LEAD, LEAD_STATE), member(LEAD, LEAD_STATE)), Set.of()));
	}

	@Test
	void anEmptyGroupOverAResidentTakesItOut() {
		var slots = new FakeSlots();
		slots.held.put(STRANGER, new byte[]{9});

		assertEquals(Outcome.INSTALLED, EntityGroupInstall.install(slots, List.of(member(LEAD, LEAD_STATE)),
			Set.of(STRANGER)));

		assertFalse(slots.held.containsKey(STRANGER));
	}

	@Test
	void aResidentThatIsAlreadyGoneIsNotRemovedAgain() {
		var slots = new FakeSlots();

		assertEquals(Outcome.INSTALLED, EntityGroupInstall.install(slots, List.of(member(LEAD, LEAD_STATE)),
			Set.of(STRANGER)));

		assertFalse(slots.held.containsKey(STRANGER));
	}

	@Test
	void aResidentSetIsNotRequiredToBeDisjointFromTheGroup() {
		var slots = new FakeSlots();
		var residents = new HashSet<>(Set.of(LEAD));

		assertEquals(Outcome.INSTALLED, EntityGroupInstall.install(slots, List.of(member(LEAD, LEAD_STATE)), residents));

		assertArrayEquals(LEAD_STATE, slots.held.get(LEAD));
	}
}
