package gladiatorsarius.coworld.server.entity;

import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Leash;
import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Position;
import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Riding;
import gladiatorsarius.coworld.common.protocol.GroupPackets;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Owner;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Ownership;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import gladiatorsarius.coworld.logcapture.CapturedLog;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EntityTransferCoordinatorTest {
	private static final Identifier OVERWORLD = Identifier.parse("minecraft:overworld");
	private static final Identifier NETHER = Identifier.parse("minecraft:the_nether");
	private static final UUID LEAD = new UUID(0L, 0x11);
	private static final UUID RIDER = new UUID(0L, 0x22);
	private static final UUID TRAILING = new UUID(0L, 0x33);
	private static final UUID SESSION = new UUID(0L, 0xAA);
	private static final UUID OTHER_SESSION = new UUID(0L, 0xBB);
	private static final Ownership REAL = new Ownership(RealServer.INSTANCE, 0);
	private static final Ownership OFFLOADED = new Ownership(new SubServer(SESSION), 7);
	private static final Ownership ELSEWHERE = new Ownership(new SubServer(OTHER_SESSION), 9);

	/** One dimension's entities, mutable so a test can move or drop one between boundaries. */
	private static final class Roster implements EntityTransferCoordinator.Roster {
		private final Map<UUID, Position> nonPlayers = new HashMap<>();
		private final Set<UUID> players = new HashSet<>();
		private final List<Riding> riding = new ArrayList<>();
		private final List<Leash> leashes = new ArrayList<>();

		private Roster at(UUID entity, double x, double z) {
			nonPlayers.put(entity, new Position(x, z));
			return this;
		}

		private Roster riding(UUID vehicle, UUID... passengers) {
			riding.add(new Riding(vehicle, List.of(passengers)));
			return this;
		}

		private Roster leashedTo(UUID entity, UUID holder) {
			leashes.add(new Leash(entity, holder));
			return this;
		}

		@Override
		public Map<UUID, Position> nonPlayers() {
			return nonPlayers;
		}

		@Override
		public Set<UUID> players() {
			return players;
		}

		@Override
		public List<Riding> riding() {
			return riding;
		}

		@Override
		public List<Leash> leashes() {
			return leashes;
		}
	}

	/** The ledger's committed answer per chunk, which a test changes to model a handover. */
	private static final class Committed implements EntityTransferCoordinator.Committed {
		private final Map<ChunkPos, Ownership> owners = new HashMap<>();

		private Committed owns(ChunkPos chunk, Ownership ownership) {
			owners.put(chunk, ownership);
			return this;
		}

		@Override
		public Ownership ownership(ChunkPos position) {
			return owners.getOrDefault(position, REAL);
		}
	}

	/** Every payload handed to a destination, and whether the destination had a connection. */
	private static final class Delivery implements EntityTransferCoordinator.Delivery {
		private final List<GroupPackets.EntityGroupState> sent = new ArrayList<>();
		private boolean connected = true;

		@Override
		public boolean send(Owner destination, GroupPackets.EntityGroupState payload) {
			if (!connected) return false;
			sent.add(payload);
			return true;
		}
	}

	private static EntityGroupStateProducer.States states(boolean holdsEveryMember) {
		return member -> holdsEveryMember ? Optional.of(new byte[] {1}) : Optional.empty();
	}

	/** A release that records what it was asked to drop, and can refuse to drop some of it. */
	private static final class Released {
		final List<Set<UUID>> asked = new ArrayList<>();
		Set<UUID> keepOnly = null;

		Set<UUID> released(Identifier dimension, Set<UUID> members) {
			asked.add(members);
			return keepOnly == null ? members : keepOnly;
		}
	}

	private static Roster horseAndRider() {
		return new Roster().at(LEAD, 1, 1).at(RIDER, 2, 2).riding(LEAD, RIDER);
	}

	@Test
	void theFirstBoundaryAdoptsWhereEveryGroupAlreadyIsAndSendsNothing() {
		var delivery = new Delivery();
		var coordinator = new EntityTransferCoordinator(new EntityGroupInstalls(), delivery);

		int begun = coordinator.tick(OVERWORLD, 40, horseAndRider(), new Committed().owns(new ChunkPos(0, 0), OFFLOADED),
			states(true));

		assertEquals(0, begun);
		assertTrue(delivery.sent.isEmpty());
		assertTrue(coordinator.mayTick(LEAD));
	}

	@Test
	void aGroupCarryingAPlayerPassengerIsNotSent() {
		var delivery = new Delivery();
		var committed = new Committed();
		var released = new Released();
		var coordinator = new EntityTransferCoordinator(new EntityGroupInstalls(), delivery, released::released);
		var player = new UUID(0L, 0x44);
		var roster = new Roster().at(LEAD, 1, 1).riding(LEAD, player);
		roster.players.add(player);

		coordinator.tick(OVERWORLD, 40, roster, committed, states(true));
		assertEquals(0, coordinator.tick(OVERWORLD, 41, roster, committed.owns(new ChunkPos(0, 0), OFFLOADED),
			states(true)), "a group carrying a player passenger cannot travel yet, so it is not sent");

		assertTrue(delivery.sent.isEmpty(), "nothing was captured or sent");
		assertTrue(coordinator.mayTick(LEAD), "the member was never held");
	}

	@Test
	void aMemberTheSourceStillHoldsKeepsItsAuthorityAndIsPlannedAgain() {
		var delivery = new Delivery();
		var committed = new Committed();
		var released = new Released();
		// The rider was not in the level when the answer arrived, so the source could not drop it.
		released.keepOnly = Set.of(LEAD);
		var coordinator = new EntityTransferCoordinator(new EntityGroupInstalls(), delivery, released::released);
		coordinator.tick(OVERWORLD, 40, horseAndRider(), committed, states(true));
		assertEquals(1, coordinator.tick(OVERWORLD, 41, horseAndRider(),
			committed.owns(new ChunkPos(0, 0), OFFLOADED), states(true)));
		var payload = delivery.sent.getFirst();

		assertTrue(coordinator.installed(payload.attemptId(), payload.dimension(), payload.lead(),
			payload.generation(), payload.completedTick(), OFFLOADED.owner()));

		assertEquals(Set.of(LEAD, RIDER), released.asked.getFirst());
		// The member the source still holds keeps the authority it had, so its group is planned again at the next
		// boundary instead of being settled on a destination that does not hold it.
		assertEquals(1, coordinator.tick(OVERWORLD, 42, horseAndRider(),
			committed.owns(new ChunkPos(0, 0), OFFLOADED), states(true)),
			"a member the source still holds is planned again");
	}

	@Test
	void anInstallReleasesTheSourceCopiesOfEveryMember() {
		var delivery = new Delivery();
		var committed = new Committed();
		var released = new HashMap<Identifier, Set<UUID>>();
		var coordinator = new EntityTransferCoordinator(new EntityGroupInstalls(), delivery,
			(dimension, members) -> {
				released.put(dimension, members);
				return members;
			});
		coordinator.tick(OVERWORLD, 40, horseAndRider(), committed, states(true));
		assertEquals(1, coordinator.tick(OVERWORLD, 41, horseAndRider(),
			committed.owns(new ChunkPos(0, 0), OFFLOADED), states(true)));
		var payload = delivery.sent.getFirst();
		assertTrue(released.isEmpty(), "nothing leaves the source before the destination answers");

		assertTrue(coordinator.installed(payload.attemptId(), payload.dimension(), payload.lead(),
			payload.generation(), payload.completedTick(), OFFLOADED.owner()));

		assertEquals(Set.of(LEAD, RIDER), released.get(OVERWORLD),
			"the destination holds the group, so the source's copies of its members go");
	}

	@Test
	void aRefusalKeepsTheSourceCopies() {
		var delivery = new Delivery();
		var committed = new Committed();
		var released = new ArrayList<Set<UUID>>();
		var coordinator = new EntityTransferCoordinator(new EntityGroupInstalls(), delivery,
			(dimension, members) -> {
				released.add(members);
				return members;
			});
		coordinator.tick(OVERWORLD, 40, horseAndRider(), committed, states(true));
		assertEquals(1, coordinator.tick(OVERWORLD, 41, horseAndRider(),
			committed.owns(new ChunkPos(0, 0), OFFLOADED), states(true)));
		var payload = delivery.sent.getFirst();

		assertTrue(coordinator.failed(payload.attemptId(), payload.dimension(), payload.lead(),
			payload.generation(), payload.completedTick(), 42, OFFLOADED.owner()));

		assertTrue(released.isEmpty(), "a refused group is still the source's, so its members stay");
	}

	@Test
	void aGroupMissingFromOneBoundaryKeepsItsAuthoritySoItsReturnCrossesAgain() {
		var delivery = new Delivery();
		var committed = new Committed();
		var coordinator = new EntityTransferCoordinator(new EntityGroupInstalls(), delivery);
		coordinator.tick(OVERWORLD, 40, horseAndRider(), committed, states(true));
		assertEquals(1, coordinator.tick(OVERWORLD, 41, horseAndRider(),
			committed.owns(new ChunkPos(0, 0), OFFLOADED), states(true)));

		// The level does not show the group at this boundary: a chunk that was unloaded, a read that came back short.
		assertEquals(0, coordinator.tick(OVERWORLD, 42, new Roster(), committed, states(true)));

		// It is back, in the chunk the sub-server owns, and the owner it was last settled with is remembered.
		assertEquals(1, coordinator.tick(OVERWORLD, 43, horseAndRider(), committed, states(true)));
		assertEquals(2, delivery.sent.size());
	}

	@Test
	void aGroupGoneLongerThanTheAuthorityWindowIsAdoptedWhereItIsOnItsReturn() {
		var delivery = new Delivery();
		var committed = new Committed();
		var coordinator = new EntityTransferCoordinator(new EntityGroupInstalls(), delivery);
		coordinator.tick(OVERWORLD, 40, horseAndRider(), committed, states(true));
		assertEquals(1, coordinator.tick(OVERWORLD, 41, horseAndRider(),
			committed.owns(new ChunkPos(0, 0), OFFLOADED), states(true)));

		long past = 41 + EntityTransferCoordinator.AUTHORITY_WINDOW_TICKS + 1;
		assertEquals(0, coordinator.tick(OVERWORLD, past, new Roster(), committed, states(true)));

		assertEquals(0, coordinator.tick(OVERWORLD, past + 1, horseAndRider(), committed, states(true)));
		assertEquals(1, delivery.sent.size(),
			"a member gone past the window is not remembered, so its return is an adoption and not a crossing");
	}

	@Test
	void aGroupLargerThanTheProtocolDescribesIsRefusedAndTheLevelKeepsReconciling() {
		var delivery = new Delivery();
		var committed = new Committed();
		var coordinator = new EntityTransferCoordinator(new EntityGroupInstalls(), delivery);
		var hugeLead = new UUID(0L, 0x900);
		var passengers = new UUID[GroupPackets.MAX_MEMBERS];
		var roster = new Roster().at(hugeLead, 1, 1).at(LEAD, 145, 145);
		for (int index = 0; index < passengers.length; index++) {
			passengers[index] = new UUID(0L, 0x1000L + index);
			roster.at(passengers[index], 2, 2);
		}
		roster.riding(hugeLead, passengers);
		coordinator.tick(OVERWORLD, 40, roster, committed, states(true));

		// Both chunks move to the sub-server: the small group travels, the one the protocol cannot describe does not.
		int begun = coordinator.tick(OVERWORLD, 41, roster,
			committed.owns(new ChunkPos(0, 0), OFFLOADED).owns(new ChunkPos(9, 9), OFFLOADED), states(true));

		assertEquals(1, begun);
		assertEquals(1, delivery.sent.size());
		assertEquals(LEAD, delivery.sent.getFirst().lead());
		assertTrue(coordinator.mayTick(hugeLead), "a group that was refused was never held");
	}

	@Test
	void aLevelThatStopsBeingOffloadedKeepsNoAuthorityOrRefusalBudget() {
		var delivery = new Delivery();
		var committed = new Committed();
		var coordinator = new EntityTransferCoordinator(new EntityGroupInstalls(), delivery);
		// Adopted in the nether, where the group already is: nothing crosses and nothing is sent.
		coordinator.tick(NETHER, 40, horseAndRider(), committed, states(true));

		// The level stops being offloaded, so the reconcile stops running for it and remembers nothing about it.
		coordinator.releaseDimensionsNotIn(Set.of());

		// Its chunk now belongs to the sub-server. With the authority dropped, the group is adopted where it is; a kept
		// authority would make this a crossing and send it.
		assertEquals(0, coordinator.tick(NETHER, 41, horseAndRider(),
			committed.owns(new ChunkPos(0, 0), OFFLOADED), states(true)));
		assertTrue(delivery.sent.isEmpty());
	}

	@Test
	void aBoundaryWithoutTheGroupDoesNotHandItsRefusalsAFreshBudget() {
		var delivery = new Delivery();
		var committed = new Committed();
		var coordinator = new EntityTransferCoordinator(new EntityGroupInstalls(), delivery);
		coordinator.tick(OVERWORLD, 39, horseAndRider(), committed, states(true));
		var offloaded = committed.owns(new ChunkPos(0, 0), OFFLOADED);
		long tick = 40;
		// Four attempts the destination answered failed, each after the backoff the last one set.
		for (int attempt = 1; attempt <= 4; attempt++) {
			assertEquals(1, coordinator.tick(OVERWORLD, tick, horseAndRider(), offloaded, states(true)));
			assertTrue(coordinator.failed(delivery.sent.getLast().attemptId(), OVERWORLD, LEAD, 7, tick, tick,
				new SubServer(SESSION)));
			tick += EntityTransferCoordinator.RETRY_TICKS;
		}
		// One boundary the level does not show the group in, between its fourth and fifth attempt.
		assertEquals(0, coordinator.tick(OVERWORLD, tick - 10, new Roster(), offloaded, states(true)));
		assertEquals(1, coordinator.tick(OVERWORLD, tick, horseAndRider(), offloaded, states(true)));
		assertTrue(coordinator.failed(delivery.sent.getLast().attemptId(), OVERWORLD, LEAD, 7, tick, tick,
			new SubServer(SESSION)));
		for (long later = tick + EntityTransferCoordinator.RETRY_TICKS; later < tick + 400;
				later += EntityTransferCoordinator.RETRY_TICKS) {
			assertEquals(0, coordinator.tick(OVERWORLD, later, horseAndRider(), offloaded, states(true)));
		}

		assertEquals(5, delivery.sent.size(),
			"the fifth attempt was its last, so the boundary without the group gave it no fresh budget");
	}

	@Test
	void aLeadCrossingSendsTheWholeGroupOnceAndHoldsEveryMember() {
		var delivery = new Delivery();
		var committed = new Committed();
		var coordinator = new EntityTransferCoordinator(new EntityGroupInstalls(), delivery);
		coordinator.tick(OVERWORLD, 40, horseAndRider(), committed, states(true));

		int begun = coordinator.tick(OVERWORLD, 41, horseAndRider(), committed.owns(new ChunkPos(0, 0), OFFLOADED),
			states(true));

		assertEquals(1, begun);
		assertEquals(1, delivery.sent.size());
		var payload = delivery.sent.getFirst();
		assertEquals(OVERWORLD, payload.dimension());
		assertEquals(LEAD, payload.lead());
		assertEquals(7, payload.generation());
		assertEquals(41, payload.completedTick());
		assertEquals(2, payload.members().size());
		assertFalse(coordinator.mayTick(LEAD));
		assertFalse(coordinator.mayTick(RIDER));
	}

	@Test
	void aTrailingMemberInAnotherOwnersChunkDoesNotMoveTheGroup() {
		var delivery = new Delivery();
		var committed = new Committed().owns(new ChunkPos(9, 9), ELSEWHERE);
		var coordinator = new EntityTransferCoordinator(new EntityGroupInstalls(), delivery);
		var roster = new Roster().at(LEAD, 1, 1).at(TRAILING, 145, 145).leashedTo(TRAILING, LEAD);
		coordinator.tick(OVERWORLD, 40, roster, committed, states(true));

		int begun = coordinator.tick(OVERWORLD, 41, roster, committed, states(true));

		assertEquals(0, begun);
		assertTrue(delivery.sent.isEmpty());
		assertTrue(coordinator.mayTick(TRAILING));
	}

	@Test
	void aMemberJoiningFromAnotherOwnerMakesItsGroupCross() {
		// The lead's own owner is already the destination, so only the joining member's own authority shows that the
		// group has an entity from somewhere else in it.
		var delivery = new Delivery();
		var committed = new Committed().owns(new ChunkPos(0, 0), OFFLOADED).owns(new ChunkPos(9, 9), ELSEWHERE);
		var coordinator = new EntityTransferCoordinator(new EntityGroupInstalls(), delivery);
		var apart = new Roster().at(LEAD, 1, 1).at(RIDER, 145, 145);
		coordinator.tick(OVERWORLD, 40, apart, committed, states(true));

		int begun = coordinator.tick(OVERWORLD, 41, horseAndRider(), committed, states(true));

		assertEquals(1, begun);
		assertEquals(2, delivery.sent.getFirst().members().size());
	}

	@Test
	void aRefusedDeliveryLeavesTheGroupWhereItIsAndWaitsOutItsBackoff() {
		var delivery = new Delivery();
		delivery.connected = false;
		var committed = new Committed();
		var coordinator = new EntityTransferCoordinator(new EntityGroupInstalls(), delivery);
		coordinator.tick(OVERWORLD, 40, horseAndRider(), committed, states(true));

		assertEquals(0, coordinator.tick(OVERWORLD, 41, horseAndRider(), committed.owns(new ChunkPos(0, 0), OFFLOADED),
			states(true)));
		assertTrue(coordinator.mayTick(LEAD));

		delivery.connected = true;
		// One boundary cannot retry a refused group every tick.
		assertEquals(0, coordinator.tick(OVERWORLD, 42, horseAndRider(), committed, states(true)));
		assertTrue(delivery.sent.isEmpty());
		assertEquals(1, coordinator.tick(OVERWORLD, 41 + EntityTransferCoordinator.RETRY_TICKS, horseAndRider(),
			committed, states(true)));
		assertEquals(1, delivery.sent.size());
	}

	@Test
	void aHoldWhoseLeadChunkMovedUnderItIsReleasedAtThatBoundary() {
		var delivery = new Delivery();
		var committed = new Committed();
		var coordinator = new EntityTransferCoordinator(new EntityGroupInstalls(), delivery);
		coordinator.tick(OVERWORLD, 40, horseAndRider(), committed, states(true));
		assertEquals(1, coordinator.tick(OVERWORLD, 41, horseAndRider(),
			committed.owns(new ChunkPos(0, 0), OFFLOADED), states(true)));
		assertFalse(coordinator.mayTick(LEAD));

		// The lead chunk's committed ownership moves to another session while the payload is in flight: the destination
		// the payload was sent to no longer owns it, so the hold ends here instead of at the timeout.
		assertEquals(1, coordinator.tick(OVERWORLD, 42, horseAndRider(),
			committed.owns(new ChunkPos(0, 0), ELSEWHERE), states(true)));

		assertEquals(2, delivery.sent.size(), "the released group is planned again at this same boundary");
		assertEquals(9, delivery.sent.getLast().generation(), "and it goes to the owner the chunk has now");

		// The release itself is not a failed attempt, so the group still has all five: four refusals here and the
		// fifth is the one that abandons it, which is only true if the boundary that released it counted nothing.
		var destination = new SubServer(OTHER_SESSION);
		assertTrue(coordinator.failed(delivery.sent.getLast().attemptId(), OVERWORLD, LEAD, 9, 42, 42, destination));
		long tick = 42;
		for (int attempt = 2; attempt <= 5; attempt++) {
			tick += EntityTransferCoordinator.RETRY_TICKS;
			assertEquals(1, coordinator.tick(OVERWORLD, tick, horseAndRider(), committed, states(true)));
			assertTrue(coordinator.failed(delivery.sent.getLast().attemptId(), OVERWORLD, LEAD, 9, tick, tick,
				destination));
		}
		assertEquals(6, delivery.sent.size());
		assertEquals(0, coordinator.tick(OVERWORLD, tick + EntityTransferCoordinator.RETRY_TICKS, horseAndRider(),
			committed, states(true)), "the fifth attempt was its last");
		assertEquals(6, delivery.sent.size());
	}

	@Test
	void aGroupAlreadyOnItsWayIsNotSentAgain() {
		var delivery = new Delivery();
		var committed = new Committed();
		var coordinator = new EntityTransferCoordinator(new EntityGroupInstalls(), delivery);
		coordinator.tick(OVERWORLD, 40, horseAndRider(), committed, states(true));
		coordinator.tick(OVERWORLD, 41, horseAndRider(), committed.owns(new ChunkPos(0, 0), OFFLOADED), states(true));

		assertEquals(0, coordinator.tick(OVERWORLD, 42, horseAndRider(), committed, states(true)));
		assertEquals(1, delivery.sent.size());
		assertFalse(coordinator.mayTick(LEAD));
	}

	@Test
	void aHoldThatIsNeverInstalledIsReleasedAndNotRepeatedImmediately() {
		var delivery = new Delivery();
		var committed = new Committed();
		var coordinator = new EntityTransferCoordinator(new EntityGroupInstalls(), delivery);
		coordinator.tick(OVERWORLD, 40, horseAndRider(), committed, states(true));
		coordinator.tick(OVERWORLD, 41, horseAndRider(), committed.owns(new ChunkPos(0, 0), OFFLOADED), states(true));

		long expired = 41 + EntityTransferCoordinator.TRANSFER_TIMEOUT_TICKS;
		coordinator.expire(expired);
		assertTrue(coordinator.mayTick(LEAD));
		assertEquals(0, coordinator.tick(OVERWORLD, expired + 1, horseAndRider(), committed, states(true)));
		assertEquals(1, delivery.sent.size());
		assertEquals(1, coordinator.tick(OVERWORLD, expired + EntityTransferCoordinator.RETRY_TICKS, horseAndRider(),
			committed, states(true)));
		assertEquals(2, delivery.sent.size());
	}

	@Test
	void aGroupTheSourceNoLongerHoldsWholeIsNotSent() {
		var delivery = new Delivery();
		var committed = new Committed();
		var coordinator = new EntityTransferCoordinator(new EntityGroupInstalls(), delivery);
		coordinator.tick(OVERWORLD, 40, horseAndRider(), committed, states(true));

		int begun = coordinator.tick(OVERWORLD, 41, horseAndRider(), committed.owns(new ChunkPos(0, 0), OFFLOADED),
			states(false));

		assertEquals(0, begun);
		assertTrue(delivery.sent.isEmpty());
		assertTrue(coordinator.mayTick(RIDER));
	}

	@Test
	void aGroupTooLargeForOneLinkFrameIsNotSentAndHoldsNothing() {
		var delivery = new Delivery();
		var committed = new Committed();
		var coordinator = new EntityTransferCoordinator(new EntityGroupInstalls(), delivery);
		coordinator.tick(OVERWORLD, 40, horseAndRider(), committed, member -> Optional.of(new byte[600 * 1024]));

		int begun = coordinator.tick(OVERWORLD, 41, horseAndRider(), committed.owns(new ChunkPos(0, 0), OFFLOADED),
			member -> Optional.of(new byte[600 * 1024]));

		assertEquals(0, begun);
		assertTrue(delivery.sent.isEmpty());
		assertTrue(coordinator.mayTick(LEAD));
	}

	@Test
	void aGroupWhoseMemberAnotherGroupAlreadyHoldsIsNotSentAndDoesNotEscapeTheBoundary() {
		var delivery = new Delivery();
		var committed = new Committed();
		var installs = new EntityGroupInstalls();
		installs.expect(new EntityGroupInstalls.GroupKey(NETHER, LEAD), 0, 0, Set.of(LEAD));
		var coordinator = new EntityTransferCoordinator(installs, delivery);
		coordinator.tick(OVERWORLD, 40, horseAndRider(), committed, states(true));

		int begun = coordinator.tick(OVERWORLD, 41, horseAndRider(), committed.owns(new ChunkPos(0, 0), OFFLOADED),
			states(true));

		assertEquals(0, begun);
		assertTrue(delivery.sent.isEmpty());
		assertTrue(coordinator.mayTick(RIDER));
	}

	@Test
	void aGroupWhoseMembershipChangedMidFlightIsReleasedAndSentAgainAfterItsBackoff() {
		var delivery = new Delivery();
		var committed = new Committed();
		var coordinator = new EntityTransferCoordinator(new EntityGroupInstalls(), delivery);
		coordinator.tick(OVERWORLD, 40, horseAndRider(), committed, states(true));
		coordinator.tick(OVERWORLD, 41, horseAndRider(), committed.owns(new ChunkPos(0, 0), OFFLOADED), states(true));

		var joined = new Roster().at(LEAD, 1, 1).at(RIDER, 2, 2).at(TRAILING, 3, 3).riding(LEAD, RIDER, TRAILING);
		assertEquals(0, coordinator.tick(OVERWORLD, 42, joined, committed, states(true)));
		// The member the payload did not carry is not left held by a transfer that cannot install it.
		assertTrue(coordinator.mayTick(RIDER));
		assertEquals(1, delivery.sent.size());

		assertEquals(1, coordinator.tick(OVERWORLD, 42 + EntityTransferCoordinator.RETRY_TICKS, joined, committed,
			states(true)));
		assertEquals(3, delivery.sent.getLast().members().size());
	}

	@Test
	void anInstalledGroupMovesAuthorityAndReleasesItsMembers() {
		var delivery = new Delivery();
		var committed = new Committed();
		var coordinator = new EntityTransferCoordinator(new EntityGroupInstalls(), delivery);
		coordinator.tick(OVERWORLD, 40, horseAndRider(), committed, states(true));
		coordinator.tick(OVERWORLD, 41, horseAndRider(), committed.owns(new ChunkPos(0, 0), OFFLOADED), states(true));
		long attempt = delivery.sent.getFirst().attemptId();

		assertTrue(coordinator.installed(attempt, OVERWORLD, LEAD, 7, 41, new SubServer(SESSION)));
		assertTrue(coordinator.mayTick(LEAD));

		// The destination is now the group's authority, so the same committed ownership is not a crossing.
		assertEquals(0, coordinator.tick(OVERWORLD, 42, horseAndRider(), committed, states(true)));
		assertEquals(1, delivery.sent.size());
	}

	@Test
	void anInstallThatNamesAnotherAttemptChangesNothing() {
		var delivery = new Delivery();
		var committed = new Committed();
		var released = new Released();
		var coordinator = new EntityTransferCoordinator(new EntityGroupInstalls(), delivery, released::released);
		coordinator.tick(OVERWORLD, 40, horseAndRider(), committed, states(true));
		coordinator.tick(OVERWORLD, 41, horseAndRider(), committed.owns(new ChunkPos(0, 0), OFFLOADED), states(true));
		long attempt = delivery.sent.getFirst().attemptId();

		assertFalse(coordinator.installed(attempt, OVERWORLD, LEAD, 7, 40, new SubServer(SESSION)));
		assertFalse(coordinator.mayTick(LEAD));
		assertTrue(released.asked.isEmpty(), "an answer that names no held attempt drops nothing");
	}

	@Test
	void anInstallNamingAnotherAttemptIdChangesNothing() {
		var delivery = new Delivery();
		var committed = new Committed();
		var released = new Released();
		var coordinator = new EntityTransferCoordinator(new EntityGroupInstalls(), delivery, released::released);
		coordinator.tick(OVERWORLD, 40, horseAndRider(), committed, states(true));
		coordinator.tick(OVERWORLD, 41, horseAndRider(), committed.owns(new ChunkPos(0, 0), OFFLOADED), states(true));
		long attempt = delivery.sent.getFirst().attemptId();

		assertFalse(coordinator.installed(attempt + 1, OVERWORLD, LEAD, 7, 41, new SubServer(SESSION)));
		assertFalse(coordinator.mayTick(LEAD));
		assertTrue(released.asked.isEmpty(), "a duplicate answer drops nothing");
	}

	@Test
	void anInstallFromAnotherDestinationChangesNothing() {
		var delivery = new Delivery();
		var committed = new Committed();
		var coordinator = new EntityTransferCoordinator(new EntityGroupInstalls(), delivery);
		coordinator.tick(OVERWORLD, 40, horseAndRider(), committed, states(true));
		coordinator.tick(OVERWORLD, 41, horseAndRider(), committed.owns(new ChunkPos(0, 0), OFFLOADED), states(true));
		long attempt = delivery.sent.getFirst().attemptId();

		// A session that guesses the boundary is not the destination the group was sent to.
		assertFalse(coordinator.installed(attempt, OVERWORLD, LEAD, 7, 41, new SubServer(OTHER_SESSION)));
		assertFalse(coordinator.mayTick(LEAD));
	}

	@Test
	void aFailedInstallReleasesTheHoldAndWaitsOutItsBackoff() {
		var delivery = new Delivery();
		var committed = new Committed();
		var coordinator = new EntityTransferCoordinator(new EntityGroupInstalls(), delivery);
		coordinator.tick(OVERWORLD, 40, horseAndRider(), committed, states(true));
		coordinator.tick(OVERWORLD, 41, horseAndRider(), committed.owns(new ChunkPos(0, 0), OFFLOADED), states(true));
		long attempt = delivery.sent.getFirst().attemptId();

		assertTrue(coordinator.failed(attempt, OVERWORLD, LEAD, 7, 41, 41, new SubServer(SESSION)));
		assertTrue(coordinator.mayTick(LEAD));
		assertEquals(0, coordinator.tick(OVERWORLD, 42, horseAndRider(), committed, states(true)));
		assertEquals(1, delivery.sent.size());
		assertEquals(1, coordinator.tick(OVERWORLD, 41 + EntityTransferCoordinator.RETRY_TICKS, horseAndRider(),
			committed, states(true)));
	}

	@Test
	void aFailedInstallFromAnotherDestinationChangesNothing() {
		var delivery = new Delivery();
		var committed = new Committed();
		var coordinator = new EntityTransferCoordinator(new EntityGroupInstalls(), delivery);
		coordinator.tick(OVERWORLD, 40, horseAndRider(), committed, states(true));
		coordinator.tick(OVERWORLD, 41, horseAndRider(), committed.owns(new ChunkPos(0, 0), OFFLOADED), states(true));
		long attempt = delivery.sent.getFirst().attemptId();

		assertFalse(coordinator.failed(attempt, OVERWORLD, LEAD, 7, 41, 41, new SubServer(OTHER_SESSION)));
		assertFalse(coordinator.mayTick(LEAD));
	}

	@Test
	void aHoldIsKeptRightUpToTheTimeoutAndOnlyThenReleased() {
		var delivery = new Delivery();
		var committed = new Committed();
		var coordinator = new EntityTransferCoordinator(new EntityGroupInstalls(), delivery);
		coordinator.tick(OVERWORLD, 40, horseAndRider(), committed, states(true));
		coordinator.tick(OVERWORLD, 41, horseAndRider(), committed.owns(new ChunkPos(0, 0), OFFLOADED), states(true));

		// One tick before the window closes the hold is still the transfer's, so the boundary is not shifted early.
		assertEquals(0, coordinator.tick(OVERWORLD,
			41 + EntityTransferCoordinator.TRANSFER_TIMEOUT_TICKS - 1, horseAndRider(), committed, states(true)));
		coordinator.expire(41 + EntityTransferCoordinator.TRANSFER_TIMEOUT_TICKS - 1);
		assertFalse(coordinator.mayTick(LEAD));

		coordinator.expire(41 + EntityTransferCoordinator.TRANSFER_TIMEOUT_TICKS);
		assertTrue(coordinator.mayTick(LEAD));
	}

	@Test
	void aHoldExpiresWithNoLevelReconcileAtAll() {
		var delivery = new Delivery();
		var committed = new Committed();
		var coordinator = new EntityTransferCoordinator(new EntityGroupInstalls(), delivery);
		coordinator.tick(OVERWORLD, 40, horseAndRider(), committed, states(true));
		coordinator.tick(OVERWORLD, 41, horseAndRider(), committed.owns(new ChunkPos(0, 0), OFFLOADED), states(true));
		assertFalse(coordinator.mayTick(LEAD));

		// The level is gone, or its reconcile throws, so nothing reconciles it again: the hold still ends on its own.
		coordinator.expire(40 + EntityTransferCoordinator.TRANSFER_TIMEOUT_TICKS);
		assertFalse(coordinator.mayTick(LEAD), "the window has not closed yet");
		coordinator.expire(41 + EntityTransferCoordinator.TRANSFER_TIMEOUT_TICKS);
		assertTrue(coordinator.mayTick(LEAD), "a hold nobody answers must not outlive its window");
	}

	@Test
	void aGroupWhoseDestinationIsTheRealServerMovesAuthorityWithoutAPayloadOrAHold() {
		var delivery = new Delivery();
		var committed = new Committed().owns(new ChunkPos(0, 0), OFFLOADED);
		var coordinator = new EntityTransferCoordinator(new EntityGroupInstalls(), delivery);
		coordinator.tick(OVERWORLD, 40, horseAndRider(), committed, states(true));

		int begun = coordinator.tick(OVERWORLD, 41, horseAndRider(), committed.owns(new ChunkPos(0, 0), REAL),
			states(true));

		assertEquals(0, begun);
		assertTrue(delivery.sent.isEmpty(), "the real server needs no payload");
		assertTrue(coordinator.mayTick(LEAD), "and nobody is held for it");
		// The authority moved, so the same ownership is not a crossing at the next boundary either.
		assertEquals(0, coordinator.tick(OVERWORLD, 42, horseAndRider(), committed, states(true)));
		assertTrue(delivery.sent.isEmpty());
	}

	@Test
	void aGroupThatCannotBeSentIsAbandonedAfterItsLastAttempt() {
		var delivery = new Delivery();
		var committed = new Committed();
		var coordinator = new EntityTransferCoordinator(new EntityGroupInstalls(), delivery);
		coordinator.tick(OVERWORLD, 40, horseAndRider(), committed, member -> Optional.empty());

		long boundary = 41;
		for (int attempt = 0; attempt <= EntityTransferCoordinator.MAX_SEND_ATTEMPTS; attempt++) {
			assertEquals(0, coordinator.tick(OVERWORLD, boundary, horseAndRider(),
				committed.owns(new ChunkPos(0, 0), OFFLOADED), member -> Optional.empty()));
			boundary += EntityTransferCoordinator.RETRY_TICKS;
		}

		// The attempts are spent, so a capture is no longer run for a group that cannot travel.
		assertEquals(0, coordinator.tick(OVERWORLD, boundary, horseAndRider(), committed, member -> Optional.empty()));
		assertTrue(delivery.sent.isEmpty());
	}

	@Test
	void aSendThatThrowsIsARefusedSendAndTheBoundaryStillEnds() {
		var committed = new Committed();
		var coordinator = new EntityTransferCoordinator(new EntityGroupInstalls(),
			(destination, payload) -> {
				throw new IllegalStateException("connection closed");
			});
		coordinator.tick(OVERWORLD, 40, horseAndRider(), committed, states(true));

		assertEquals(0, coordinator.tick(OVERWORLD, 41, horseAndRider(), committed.owns(new ChunkPos(0, 0), OFFLOADED),
			states(true)));
		assertTrue(coordinator.mayTick(LEAD), "the hold the send left behind is released");
	}

	@Test
	void aDestinationThatKeepsRefusingIsAbandonedAfterItsLastAttempt() {
		var delivery = new Delivery();
		var committed = new Committed();
		var captures = new int[] {0};
		var coordinator = new EntityTransferCoordinator(new EntityGroupInstalls(), delivery);
		EntityGroupStateProducer.States states = member -> {
			captures[0]++;
			return Optional.of(new byte[] {1});
		};
		coordinator.tick(OVERWORLD, 40, horseAndRider(), committed, states);
		committed.owns(new ChunkPos(0, 0), OFFLOADED);
		long boundary = 41;
		for (int attempt = 0; attempt < EntityTransferCoordinator.MAX_SEND_ATTEMPTS; attempt++) {
			coordinator.tick(OVERWORLD, boundary, horseAndRider(), committed, states);
			coordinator.failed(delivery.sent.getLast().attemptId(), OVERWORLD, LEAD, 7, boundary, boundary,
				new SubServer(SESSION));
			boundary += EntityTransferCoordinator.RETRY_TICKS;
		}
		int capturesWhenAbandoned = captures[0];
		int sendsWhenAbandoned = delivery.sent.size();

		// The attempts are spent, so the next boundary runs no capture and sends nothing for this group.
		coordinator.tick(OVERWORLD, boundary, horseAndRider(), committed, states);

		assertEquals(EntityTransferCoordinator.MAX_SEND_ATTEMPTS, sendsWhenAbandoned);
		assertEquals(sendsWhenAbandoned, delivery.sent.size());
		assertEquals(capturesWhenAbandoned, captures[0]);
	}

	@Test
	void aHoldInALevelThatStoppedBeingOffloadedIsReleased() {
		var delivery = new Delivery();
		var committed = new Committed();
		var coordinator = new EntityTransferCoordinator(new EntityGroupInstalls(), delivery);
		coordinator.tick(OVERWORLD, 40, horseAndRider(), committed, states(true));
		coordinator.tick(OVERWORLD, 41, horseAndRider(), committed.owns(new ChunkPos(0, 0), OFFLOADED), states(true));

		coordinator.releaseDimensionsNotIn(Set.of());

		assertTrue(coordinator.mayTick(LEAD), "a level nobody offloads in keeps no hold");
	}

	@Test
	void aTemporaryRefusalIsNeverAbandonedAndWaitsLongerEachTime() {
		assertEquals(Integer.MAX_VALUE, EntityTransferCoordinator.attemptsFor("no connection"));
		assertEquals(EntityTransferCoordinator.RETRY_TICKS, EntityTransferCoordinator.waitFor("no connection", 1));
		assertEquals(EntityTransferCoordinator.RETRY_TICKS * 2,
			EntityTransferCoordinator.waitFor("no connection", 2));
		assertEquals(EntityTransferCoordinator.MAX_BACKOFF_TICKS,
			EntityTransferCoordinator.waitFor("no connection", 20));
	}

	@Test
	void aRefusalThatWillNotChangeEndsAfterItsFewAttempts() {
		assertEquals(EntityTransferCoordinator.MAX_SEND_ATTEMPTS, EntityTransferCoordinator.attemptsFor("too large"));
		assertEquals(EntityTransferCoordinator.RETRY_TICKS, EntityTransferCoordinator.waitFor("too large", 3));
		assertEquals(EntityTransferCoordinator.MAX_UNREADABLE_ATTEMPTS,
			EntityTransferCoordinator.attemptsFor("incomplete"));
	}

	@Test
	void aGroupThatLeavesTheLevelReleasesTheHoldItLeft() {
		var delivery = new Delivery();
		var committed = new Committed();
		var coordinator = new EntityTransferCoordinator(new EntityGroupInstalls(), delivery);
		coordinator.tick(OVERWORLD, 40, horseAndRider(), committed, states(true));
		coordinator.tick(OVERWORLD, 41, horseAndRider(), committed.owns(new ChunkPos(0, 0), OFFLOADED), states(true));

		int begun = coordinator.tick(OVERWORLD, 42, new Roster(), committed, states(true));

		assertEquals(0, begun);
		assertTrue(coordinator.mayTick(LEAD));
	}

	@Test
	void aRegroupedLeadCrossingCarriesItsNewMembers() {
		var delivery = new Delivery();
		var committed = new Committed();
		var coordinator = new EntityTransferCoordinator(new EntityGroupInstalls(), delivery);
		coordinator.tick(OVERWORLD, 40, horseAndRider(), committed, states(true));

		var regrouped = new Roster().at(LEAD, 1, 1).at(RIDER, 2, 2).at(TRAILING, 3, 3).riding(LEAD, RIDER, TRAILING);
		assertEquals(1, coordinator.tick(OVERWORLD, 41, regrouped, committed.owns(new ChunkPos(0, 0), OFFLOADED),
			states(true)));
		assertEquals(3, delivery.sent.getFirst().members().size());
		assertFalse(coordinator.mayTick(TRAILING));
	}

	@Test
	void aGroupHeldBackByAPlayerPassengerSaysWhyInTheLog() {
		var delivery = new Delivery();
		var committed = new Committed();
		var coordinator = new EntityTransferCoordinator(new EntityGroupInstalls(), delivery,
			(dimension, members) -> members);
		var player = new UUID(0L, 0x44);
		var roster = new Roster().at(LEAD, 1, 1).riding(LEAD, player);
		roster.players.add(player);
		coordinator.tick(OVERWORLD, 40, roster, committed, states(true));
		var wasDebug = gladiatorsarius.coworld.server.log.CoWorldLog.isDebugEnabled();
		gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");
		try (var capture = CapturedLog.attach("CoWorldServer")) {
			coordinator.tick(OVERWORLD, 41, roster, committed.owns(new ChunkPos(0, 0), OFFLOADED), states(true));

			assertEquals(List.of("INFO [entity] group not sent dimension=minecraft:overworld lead=" + LEAD
				+ " reason=player passenger"), capture.lines().stream().map(Object::toString).toList(),
				"the reason a group was not sent was not reported");
		} finally {
			if (!wasDebug) gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
		}
	}


	@Test
	void aSentGroupReportsWhatItSent() {
		var delivery = new Delivery();
		var committed = new Committed();
		var coordinator = new EntityTransferCoordinator(new EntityGroupInstalls(), delivery);
		coordinator.tick(OVERWORLD, 40, horseAndRider(), committed, states(true));
		var wasDebug = gladiatorsarius.coworld.server.log.CoWorldLog.isDebugEnabled();
		gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");
		try (var capture = CapturedLog.attach("CoWorldServer")) {
			coordinator.tick(OVERWORLD, 41, horseAndRider(), committed.owns(new ChunkPos(0, 0), OFFLOADED),
				states(true));

			assertEquals(List.of("INFO [entity] group sent dimension=minecraft:overworld lead=" + LEAD
				+ " members=2 tick=41 attempt=1"), capture.lines().stream().map(Object::toString).toList(),
				"what was sent was not reported");
		} finally {
			if (!wasDebug) gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
		}
	}

	@Test
	void aGroupWhoseMembersChangedInFlightIsReleasedAndSaysWhy() {
		var delivery = new Delivery();
		var committed = new Committed();
		var coordinator = new EntityTransferCoordinator(new EntityGroupInstalls(), delivery);
		coordinator.tick(OVERWORLD, 40, horseAndRider(), committed, states(true));
		assertEquals(1, coordinator.tick(OVERWORLD, 41, horseAndRider(),
			committed.owns(new ChunkPos(0, 0), OFFLOADED), states(true)));
		var regrouped = new Roster().at(LEAD, 1, 1).at(RIDER, 2, 2).at(TRAILING, 3, 3).riding(LEAD, RIDER, TRAILING);
		var wasDebug = gladiatorsarius.coworld.server.log.CoWorldLog.isDebugEnabled();
		gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");
		try (var capture = CapturedLog.attach("CoWorldServer")) {
			coordinator.tick(OVERWORLD, 42, regrouped, committed.owns(new ChunkPos(0, 0), OFFLOADED), states(true));

			assertTrue(capture.lines().stream().map(Object::toString)
				.anyMatch(line -> line.startsWith("INFO [entity] group released dimension=minecraft:overworld lead="
					+ LEAD + " reason=")),
				"a group whose members changed in flight was not reported as released: " + capture.lines());
		} finally {
			if (!wasDebug) gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
		}
	}

	@Test
	void aGroupWhoseDestinationMovedInFlightIsReleasedAndSaysWhy() {
		var delivery = new Delivery();
		var committed = new Committed();
		var coordinator = new EntityTransferCoordinator(new EntityGroupInstalls(), delivery);
		coordinator.tick(OVERWORLD, 40, horseAndRider(), committed, states(true));
		assertEquals(1, coordinator.tick(OVERWORLD, 41, horseAndRider(),
			committed.owns(new ChunkPos(0, 0), OFFLOADED), states(true)));
		var moved = new Ownership(new SubServer(SESSION), 8);
		var wasDebug = gladiatorsarius.coworld.server.log.CoWorldLog.isDebugEnabled();
		gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");
		try (var capture = CapturedLog.attach("CoWorldServer")) {
			coordinator.tick(OVERWORLD, 42, horseAndRider(), committed.owns(new ChunkPos(0, 0), moved),
				states(true));

			assertTrue(capture.lines().stream().map(Object::toString)
				.anyMatch(line -> line.startsWith("INFO [entity] group released dimension=minecraft:overworld lead="
					+ LEAD + " reason=destination moved")),
				"a group whose destination moved was not reported as released: " + capture.lines());
		} finally {
			if (!wasDebug) gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
		}
	}

	@Test
	void theLastAttemptOfAGroupSaysItWasAbandoned() {
		var delivery = new Delivery();
		var committed = new Committed();
		var coordinator = new EntityTransferCoordinator(new EntityGroupInstalls(), delivery);
		coordinator.tick(OVERWORLD, 39, horseAndRider(), committed, states(true));
		var offloaded = committed.owns(new ChunkPos(0, 0), OFFLOADED);
		var wasDebug = gladiatorsarius.coworld.server.log.CoWorldLog.isDebugEnabled();
		gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");
		try (var capture = CapturedLog.attach("CoWorldServer")) {
			long tick = 40;
			for (int attempt = 1; attempt <= 4; attempt++) {
				assertEquals(1, coordinator.tick(OVERWORLD, tick, horseAndRider(), offloaded, states(true)));
				assertTrue(coordinator.failed(delivery.sent.getLast().attemptId(), OVERWORLD, LEAD, 7, tick, tick,
					new SubServer(SESSION)));
				tick += EntityTransferCoordinator.RETRY_TICKS;
			}
			assertEquals(0, coordinator.tick(OVERWORLD, tick - 10, new Roster(), offloaded, states(true)));
			assertEquals(1, coordinator.tick(OVERWORLD, tick, horseAndRider(), offloaded, states(true)));
			assertTrue(coordinator.failed(delivery.sent.getLast().attemptId(), OVERWORLD, LEAD, 7, tick, tick,
				new SubServer(SESSION)));

			assertEquals(List.of("INFO [entity] group abandoned dimension=minecraft:overworld lead=" + LEAD
				+ " reason=refused"),
				capture.lines().stream().map(Object::toString).filter(line -> line.contains("abandoned")).toList(),
				"the last attempt of a group was not reported as abandoned: " + capture.lines());
		} finally {
			if (!wasDebug) gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
		}
	}

	@Test
	void aGroupTheProtocolCannotDescribeSaysItWasNotSentAndWhy() {
		var delivery = new Delivery();
		var committed = new Committed();
		var coordinator = new EntityTransferCoordinator(new EntityGroupInstalls(), delivery);
		var hugeLead = new UUID(0L, 0x900);
		var passengers = new UUID[GroupPackets.MAX_MEMBERS];
		var roster = new Roster().at(hugeLead, 1, 1).at(LEAD, 145, 145);
		for (int index = 0; index < passengers.length; index++) {
			passengers[index] = new UUID(0L, 0x1000L + index);
			roster.at(passengers[index], 2, 2);
		}
		roster.riding(hugeLead, passengers);
		coordinator.tick(OVERWORLD, 40, roster, committed, states(true));
		var wasDebug = gladiatorsarius.coworld.server.log.CoWorldLog.isDebugEnabled();
		gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");
		try (var capture = CapturedLog.attach("CoWorldServer")) {
			coordinator.tick(OVERWORLD, 41, roster,
				committed.owns(new ChunkPos(0, 0), OFFLOADED).owns(new ChunkPos(9, 9), OFFLOADED), states(true));

			assertEquals(List.of("INFO [entity] group not sent dimension=minecraft:overworld lead=" + hugeLead
				+ " reason=too large"),
				capture.lines().stream().map(Object::toString).filter(line -> line.contains("not sent")).toList(),
				"a group the protocol cannot describe was not reported: " + capture.lines());
		} finally {
			if (!wasDebug) gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
		}
	}

	@Test
	void aHoldNobodyAnsweredIsReleasedAndSaysNoInstallCame() {
		var delivery = new Delivery();
		var committed = new Committed();
		var coordinator = new EntityTransferCoordinator(new EntityGroupInstalls(), delivery);
		coordinator.tick(OVERWORLD, 40, horseAndRider(), committed, states(true));
		assertEquals(1, coordinator.tick(OVERWORLD, 41, horseAndRider(),
			committed.owns(new ChunkPos(0, 0), OFFLOADED), states(true)));
		var wasDebug = gladiatorsarius.coworld.server.log.CoWorldLog.isDebugEnabled();
		gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");
		try (var capture = CapturedLog.attach("CoWorldServer")) {
			coordinator.expire(41 + EntityTransferCoordinator.TRANSFER_TIMEOUT_TICKS);

			assertEquals(List.of("INFO [entity] group released dimension=minecraft:overworld lead=" + LEAD
				+ " reason=no install"),
				capture.lines().stream().map(Object::toString).filter(line -> line.contains("released")).toList(),
				"a hold nobody answered was not reported: " + capture.lines());
		} finally {
			if (!wasDebug) gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
		}
	}

	@Test
	void aHoldInALevelThatStoppedBeingOffloadedIsReleasedAndSaysSo() {
		var delivery = new Delivery();
		var committed = new Committed();
		var coordinator = new EntityTransferCoordinator(new EntityGroupInstalls(), delivery);
		coordinator.tick(OVERWORLD, 40, horseAndRider(), committed, states(true));
		assertEquals(1, coordinator.tick(OVERWORLD, 41, horseAndRider(),
			committed.owns(new ChunkPos(0, 0), OFFLOADED), states(true)));
		var wasDebug = gladiatorsarius.coworld.server.log.CoWorldLog.isDebugEnabled();
		gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");
		try (var capture = CapturedLog.attach("CoWorldServer")) {
			coordinator.releaseDimensionsNotIn(Set.of());

			assertEquals(List.of("INFO [entity] group released dimension=minecraft:overworld lead=" + LEAD
				+ " reason=no longer offloaded"),
				capture.lines().stream().map(Object::toString).filter(line -> line.contains("released")).toList(),
				"a hold in a level that stopped being offloaded was not reported: " + capture.lines());
		} finally {
			if (!wasDebug) gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
		}
	}

	@Test
	void aGroupOfExactlyTheProtocolMaximumTravels() {
		var delivery = new Delivery();
		var committed = new Committed();
		var coordinator = new EntityTransferCoordinator(new EntityGroupInstalls(), delivery);
		var hugeLead = new UUID(0L, 0x900);
		var passengers = new UUID[GroupPackets.MAX_MEMBERS - 1];
		var roster = new Roster().at(hugeLead, 1, 1);
		for (int index = 0; index < passengers.length; index++) {
			passengers[index] = new UUID(0L, 0x1000L + index);
			roster.at(passengers[index], 2, 2);
		}
		roster.riding(hugeLead, passengers);
		coordinator.tick(OVERWORLD, 40, roster, committed, states(true));

		int begun = coordinator.tick(OVERWORLD, 41, roster,
			committed.owns(new ChunkPos(0, 0), OFFLOADED), states(true));

		assertEquals(1, begun, "a group of exactly the protocol maximum was refused");
		assertEquals(hugeLead, delivery.sent.getFirst().lead());
	}

	@Test
	void aGroupGoneExactlyTheAuthorityWindowIsStillRemembered() {
		var delivery = new Delivery();
		var committed = new Committed();
		var coordinator = new EntityTransferCoordinator(new EntityGroupInstalls(), delivery);
		coordinator.tick(OVERWORLD, 40, horseAndRider(), committed, states(true));
		assertEquals(1, coordinator.tick(OVERWORLD, 41, horseAndRider(),
			committed.owns(new ChunkPos(0, 0), OFFLOADED), states(true)));

		long edge = 41 + EntityTransferCoordinator.AUTHORITY_WINDOW_TICKS;
		assertEquals(0, coordinator.tick(OVERWORLD, edge, new Roster(), committed, states(true)));
		assertEquals(1, coordinator.tick(OVERWORLD, edge + 1, horseAndRider(), committed, states(true)));

		assertEquals(2, delivery.sent.size(),
			"a member gone exactly the window is still remembered, so its return is a crossing");
	}
}
