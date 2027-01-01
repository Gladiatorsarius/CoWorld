package gladiatorsarius.coworld.server.entity;

import gladiatorsarius.coworld.common.protocol.GroupPackets.Member;
import net.minecraft.nbt.CompoundTag;
import gladiatorsarius.coworld.server.entity.EntityGroupInstall.Outcome;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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

	/** The destination, as a map of member to complete state, with a way to fail the create. */
	private static final class FakeSlots implements EntityGroupInstall.Slots {
		private final Map<UUID, byte[]> held = new HashMap<>();
		private final List<List<UUID>> creates = new ArrayList<>();
		private boolean failCreate;
		private boolean failAdmit;

		@Override
		public List<CompoundTag> admit(List<Member> members) {
			if (failAdmit) throw new IllegalStateException("read refused");
			return members.stream().map(member -> new CompoundTag()).toList();
		}

		@Override
		public void install(List<Member> members, List<CompoundTag> admitted) {
			if (failCreate) throw new IllegalStateException("create refused");
			var created = new ArrayList<UUID>();
			for (Member member : members) {
				held.put(member.uuid(), member.data());
				created.add(member.uuid());
			}
			creates.add(created);
		}

		@Override
		public boolean holds(UUID member) {
			return resident(member).isPresent();
		}

		@Override
		public boolean holdsPlayer(UUID member) {
			return false;
		}

		@Override
		public Optional<byte[]> resident(UUID member) {
			return Optional.ofNullable(held.get(member));
		}

		@Override
		public void remove(UUID member) {
			held.remove(member);
		}

		@Override
		public void restoreAll(Map<UUID, byte[]> states) {
			held.putAll(states);
		}
	}

	private static Member member(UUID id, byte[] state) {
		return new Member(id, state);
	}

	@Test
	void theWholeGroupLands() {
		var slots = new FakeSlots();

		assertEquals(Outcome.INSTALLED, EntityGroupInstall.install(slots,
			List.of(member(LEAD, LEAD_STATE), member(PASSENGER, PASSENGER_STATE))));

		assertArrayEquals(LEAD_STATE, slots.held.get(LEAD));
		assertArrayEquals(PASSENGER_STATE, slots.held.get(PASSENGER));
		assertEquals(List.of(List.of(LEAD, PASSENGER)), slots.creates,
			"the group is created in one call, in the order it arrived");
	}

	@Test
	void aStrangerInTheChunkIsNotThisGroupsToRemove() {
		// Two mobs in one chunk are two singleton groups: installing one must leave the other's entity alone.
		var slots = new FakeSlots();
		slots.held.put(STRANGER, new byte[] {9});

		assertEquals(Outcome.INSTALLED, EntityGroupInstall.install(slots, List.of(member(LEAD, LEAD_STATE))));

		assertArrayEquals(new byte[] {9}, slots.held.get(STRANGER),
			"an entity the group does not carry belongs to another group's install");
		assertTrue(slots.held.containsKey(LEAD));
	}

	@Test
	void aMemberTheDestinationHoldsIsReplacedNotDuplicated() {
		var slots = new FakeSlots();
		slots.held.put(LEAD, new byte[] {7, 7});

		assertEquals(Outcome.INSTALLED, EntityGroupInstall.install(slots, List.of(member(LEAD, LEAD_STATE))));

		assertArrayEquals(LEAD_STATE, slots.held.get(LEAD));
	}

	@Test
	void aRefusedCreateChangesNothing() {
		var slots = new FakeSlots();
		slots.held.put(LEAD, new byte[] {7, 7});
		slots.failCreate = true;

		assertEquals(Outcome.FAILED, EntityGroupInstall.install(slots,
			List.of(member(LEAD, LEAD_STATE), member(PASSENGER, PASSENGER_STATE))));

		assertArrayEquals(new byte[] {7, 7}, slots.held.get(LEAD), "the create is all or nothing on its own");
		assertFalse(slots.held.containsKey(PASSENGER));
	}

	@Test
	void aGroupIsAtLeastOneMemberAndEachOnce() {
		assertThrows(IllegalArgumentException.class, () -> EntityGroupInstall.install(new FakeSlots(), List.of()));
		assertThrows(IllegalArgumentException.class, () -> EntityGroupInstall.install(new FakeSlots(),
			List.of(member(LEAD, LEAD_STATE), member(LEAD, LEAD_STATE))));
	}

	@Test
	void anInstallThatThrowsIsReportedAsFailedAndNotAsInstalled() {
		var slots = new FakeSlots();
		var members = List.of(new Member(LEAD, new byte[]{1}));
		slots.failCreate = true;

		assertEquals(EntityGroupInstall.Outcome.FAILED, EntityGroupInstall.install(slots, members,
			slots.admit(members)), "an install that threw was reported as installed");
	}

	@Test
	void anAdmitAndInstallThatThrowsIsReportedAsFailed() {
		var slots = new FakeSlots();
		slots.failCreate = true;

		assertEquals(EntityGroupInstall.Outcome.FAILED,
			EntityGroupInstall.install(slots, List.of(new Member(LEAD, new byte[]{1}))),
			"an install that threw inside the call was reported as installed");
	}

	@Test
	void anInstallOfAlreadyAdmittedStatesPutsEveryMemberInTheLevel() {
		var slots = new FakeSlots();
		var members = List.of(new Member(LEAD, new byte[]{1}), new Member(PASSENGER, new byte[]{2}));

		assertEquals(EntityGroupInstall.Outcome.INSTALLED,
			EntityGroupInstall.install(slots, members, slots.admit(members)),
			"an install of admitted states was not reported as installed");
		assertTrue(slots.holds(LEAD) && slots.holds(PASSENGER),
			"the members of an admitted install are not in the level");
	}

	@Test
	void aReadThatThrowsBeforeAnythingIsInstalledIsReportedAsFailed() {
		var slots = new FakeSlots();
		slots.failAdmit = true;

		assertEquals(EntityGroupInstall.Outcome.FAILED,
			EntityGroupInstall.install(slots, List.of(new Member(LEAD, new byte[]{1}))),
			"a group whose states could not be read was reported as installed");
	}

	@Test
	void anAdmittedInstallRefusesAGroupThatNamesOneMemberTwice() {
		var slots = new FakeSlots();
		var twice = List.of(new Member(LEAD, new byte[]{1}), new Member(LEAD, new byte[]{2}));

		assertThrows(IllegalArgumentException.class,
			() -> EntityGroupInstall.install(slots, twice, slots.admit(twice)),
			"an admitted install did not check the group it was handed");
	}
}
