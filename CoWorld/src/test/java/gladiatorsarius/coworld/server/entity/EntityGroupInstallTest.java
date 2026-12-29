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

	/** The destination, as a map of member to complete state, with a way to fail one step. */
	private static final class FakeSlots implements EntityGroupInstall.Slots {
		private final Map<UUID, byte[]> held = new HashMap<>();
		private final List<List<UUID>> creates = new ArrayList<>();
		private boolean failCreate;
		private boolean failRemove;
		private UUID failRemoveFor;
		private boolean failUndo;

		@Override
		public EntityGroupInstall.Undo install(List<Member> members) {
			if (failCreate) throw new IllegalStateException("create refused");
			var created = new ArrayList<UUID>();
			for (Member member : members) {
				held.put(member.uuid(), member.data());
				created.add(member.uuid());
			}
			creates.add(created);
			return () -> {
				if (failUndo) throw new IllegalStateException("undo refused");
				created.forEach(held::remove);
			};
		}

		@Override
		public boolean holds(UUID member) {
			return resident(member).isPresent();
		}

		@Override
		public Optional<byte[]> resident(UUID member) {
			return Optional.ofNullable(held.get(member));
		}

		@Override
		public void remove(UUID member) {
			if (failRemove || member.equals(failRemoveFor)) throw new IllegalStateException("remove refused");
			held.remove(member);
		}

		@Override
		public void restore(UUID member, byte[] state) {
			held.put(member, state);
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
		assertEquals(List.of(List.of(LEAD, PASSENGER)), slots.creates,
			"the group is created in one call, in the order it arrived");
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
	void aRefusedCreateChangesNothing() {
		var slots = new FakeSlots();
		slots.held.put(LEAD, new byte[]{7, 7});
		slots.failCreate = true;

		assertEquals(Outcome.FAILED, EntityGroupInstall.install(slots,
			List.of(member(LEAD, LEAD_STATE), member(PASSENGER, PASSENGER_STATE)), Set.of()));

		assertArrayEquals(new byte[]{7, 7}, slots.held.get(LEAD), "the create is all or nothing on its own");
		assertFalse(slots.held.containsKey(PASSENGER));
	}

	@Test
	void aRefusedRemovalPutsTheGroupBack() {
		var slots = new FakeSlots();
		slots.held.put(STRANGER, new byte[]{9});
		slots.failRemove = true;

		assertEquals(Outcome.FAILED, EntityGroupInstall.install(slots, List.of(member(LEAD, LEAD_STATE)),
			Set.of(STRANGER)));

		assertFalse(slots.held.containsKey(LEAD), "the group this install created is gone again");
		assertArrayEquals(new byte[]{9}, slots.held.get(STRANGER));
	}

	@Test
	void aResidentRemovedBeforeAFailedOneIsPutBack() {
		var slots = new FakeSlots();
		var other = new UUID(0L, 0x44);
		slots.held.put(STRANGER, new byte[]{9});
		slots.held.put(other, new byte[]{8});
		slots.failRemoveFor = other;

		var residents = new java.util.LinkedHashSet<UUID>();
		residents.add(STRANGER);
		residents.add(other);

		assertEquals(Outcome.FAILED, EntityGroupInstall.install(slots, List.of(member(LEAD, LEAD_STATE)), residents));

		assertArrayEquals(new byte[]{9}, slots.held.get(STRANGER), "the resident that already left is back");
		assertArrayEquals(new byte[]{8}, slots.held.get(other));
		assertFalse(slots.held.containsKey(LEAD), "the group this install created is gone again");
	}

	@Test
	void aFailedUndoIsReportedAsSuch() {
		var slots = new FakeSlots();
		slots.held.put(STRANGER, new byte[]{9});
		slots.failRemove = true;
		slots.failUndo = true;

		assertEquals(Outcome.FAILED_ROLLBACK, EntityGroupInstall.install(slots, List.of(member(LEAD, LEAD_STATE)),
			Set.of(STRANGER)));
	}

	@Test
	void aGroupIsAtLeastOneMemberAndEachOnce() {
		assertThrows(IllegalArgumentException.class,
			() -> EntityGroupInstall.install(new FakeSlots(), List.of(), Set.of()));
		assertThrows(IllegalArgumentException.class, () -> EntityGroupInstall.install(new FakeSlots(),
			List.of(member(LEAD, LEAD_STATE), member(LEAD, LEAD_STATE)), Set.of()));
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

		assertEquals(Outcome.INSTALLED, EntityGroupInstall.install(slots, List.of(member(LEAD, LEAD_STATE)),
			new HashSet<>(Set.of(LEAD))));

		assertArrayEquals(LEAD_STATE, slots.held.get(LEAD));
	}
}
