package gladiatorsarius.coworld.server.entity;

import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath;
import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Group;
import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Leash;
import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Position;
import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Riding;
import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Topology;
import gladiatorsarius.coworld.server.entity.EntityOwnershipTracker.CompletedGroup;
import gladiatorsarius.coworld.server.entity.EntityOwnershipTracker.TransferCandidate;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Ownership;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EntityOwnershipTrackerTest {
	private static final UUID A = new UUID(0, 1);
	private static final UUID B = new UUID(0, 2);
	private static final UUID C = new UUID(0, 3);
	private static final UUID PLAYER = new UUID(0, 4);
	private static final Identifier DIMENSION = Identifier.withDefaultNamespace("overworld");
	private static final Position WEST = new Position(-1, 0);
	private static final Position EAST = new Position(16, 0);
	private static final SubServer REMOTE = new SubServer(new UUID(0, 5));
	private static final Ownership WEST_OWNER = new Ownership(RealServer.INSTANCE, 0);
	private static final Ownership EAST_OWNER = new Ownership(REMOTE, 7);
	private static final Map<ChunkPos, Ownership> OWNERS = Map.of(WEST.chunk(), WEST_OWNER, EAST.chunk(), EAST_OWNER);

	@Test
	void trailingMemberCrossingDoesNotNeedEvenALookupOfItsChunk() {
		var topology = mount(WEST, EAST);
		var old = List.of(settled(A, RealServer.INSTANCE, A, B));

		var plan = EntityOwnershipTracker.plan(DIMENSION, 10, Map.of(WEST.chunk(), WEST_OWNER), old, topology);

		assertEquals(Map.of(A, WEST_OWNER), plan.destinations());
		assertTrue(plan.regrouped().isEmpty());
		assertTrue(plan.transfers().isEmpty());
	}

	@Test
	void leadCrossingCarriesEveryMemberAndUsesCommittedDestinationGeneration() {
		var topology = mount(EAST, WEST);
		var old = List.of(settled(A, RealServer.INSTANCE, A, B));

		var plan = EntityOwnershipTracker.plan(DIMENSION, 10, OWNERS, old, topology);

		assertEquals(DIMENSION, plan.dimension());
		assertEquals(10, plan.completedTick());
		assertTrue(plan.regrouped().isEmpty());
		assertEquals(Map.of(A, new TransferCandidate(topology.groups().get(A), EAST_OWNER,
			Map.of(A, RealServer.INSTANCE, B, RealServer.INSTANCE), Set.of(A))), plan.transfers());
	}

	@Test
	void splitProducesOnlyTheDetachedGroupThatChangesOwner() {
		var topology = EntityGroupMath.resolve(Map.of(A, WEST, B, EAST), Set.of(), List.of(), List.of());
		var old = List.of(settled(A, RealServer.INSTANCE, A, B));

		var plan = EntityOwnershipTracker.plan(DIMENSION, 10, OWNERS, old, topology);

		assertEquals(Set.of(A, B), plan.regrouped());
		assertEquals(Map.of(A, WEST_OWNER, B, EAST_OWNER), plan.destinations());
		assertEquals(Map.of(B, new TransferCandidate(topology.groups().get(B), EAST_OWNER,
			Map.of(B, RealServer.INSTANCE), Set.of(A))), plan.transfers());
	}

	@Test
	void mergeIncludesTheDestinationResidentAndAllRemoteSourcesInOneCandidate() {
		var third = new SubServer(new UUID(0, 6));
		var topology = EntityGroupMath.resolve(Map.of(A, WEST, B, EAST, C, EAST), Set.of(PLAYER),
			List.of(new Riding(B, List.of(PLAYER, C))), List.of(new Leash(B, A)));
		var old = List.of(settled(A, RealServer.INSTANCE, A),
			settled(B, REMOTE, B), settled(C, third, C));

		var plan = EntityOwnershipTracker.plan(DIMENSION, 10, OWNERS, old, topology);

		assertEquals(Set.of(A), plan.regrouped());
		assertEquals(Map.of(A, new TransferCandidate(topology.groups().get(A), WEST_OWNER,
			Map.of(A, RealServer.INSTANCE, B, REMOTE, C, third), Set.of(A, B, C))), plan.transfers());
		assertEquals(topology, plan.topology());
	}

	@Test
	void simultaneousSplitAndMergeShareTheOldGroupWithoutDuplicatingMembers() {
		var topology = EntityGroupMath.resolve(Map.of(A, EAST, B, WEST, C, EAST), Set.of(),
			List.of(new Riding(C, List.of(B))), List.of());
		var old = List.of(settled(A, RealServer.INSTANCE, A, B),
			settled(C, REMOTE, C));

		var plan = EntityOwnershipTracker.plan(DIMENSION, 10, OWNERS, old, topology);

		assertEquals(Set.of(A, C), plan.regrouped());
		assertEquals(Map.of(A, new TransferCandidate(topology.groups().get(A), EAST_OWNER,
			Map.of(A, RealServer.INSTANCE), Set.of(A)), C, new TransferCandidate(topology.groups().get(C), EAST_OWNER,
			Map.of(B, RealServer.INSTANCE, C, REMOTE), Set.of(A, C))), plan.transfers());
	}

	@Test
	void committedOwnerChangeTriggersTransferWithoutMovingTheLead() {
		var topology = EntityGroupMath.resolve(Map.of(A, EAST), Set.of(), List.of(), List.of());
		var old = List.of(settled(A, RealServer.INSTANCE, A));

		var plan = EntityOwnershipTracker.plan(DIMENSION, 10, OWNERS, old, topology);

		assertTrue(plan.regrouped().isEmpty());
		assertEquals(Map.of(A, new TransferCandidate(topology.groups().get(A), EAST_OWNER,
			Map.of(A, RealServer.INSTANCE), Set.of(A))), plan.transfers());
	}

	@Test
	void leadChangeAndNewChunkGenerationDoNotTriggerATransferBetweenSameOwner() {
		var topology = EntityGroupMath.resolve(Map.of(A, WEST, B, EAST), Set.of(),
			List.of(new Riding(B, List.of(A))), List.of());
		var old = List.of(settled(A, RealServer.INSTANCE, A, B));
		var committed = new Ownership(RealServer.INSTANCE, 8);

		var plan = EntityOwnershipTracker.plan(DIMENSION, 10, Map.of(EAST.chunk(), committed), old, topology);

		assertEquals(Set.of(B), plan.regrouped());
		assertEquals(Map.of(B, committed), plan.destinations());
		assertTrue(plan.transfers().isEmpty());
	}

	@Test
	void disappearedGroupNeverBecomesATransferCandidate() {
		var topology = EntityGroupMath.resolve(Map.of(), Set.of(), List.of(), List.of());
		var old = List.of(settled(A, REMOTE, A));

		var plan = EntityOwnershipTracker.plan(DIMENSION, 10, Map.of(), old, topology);

		assertTrue(plan.destinations().isEmpty());
		assertTrue(plan.transfers().isEmpty());
	}

	@Test
	void refusesCurrentEntityWithoutKnownPriorAuthority() {
		var old = List.of(settled(A, RealServer.INSTANCE, A));

		assertThrows(IllegalArgumentException.class,
			() -> EntityOwnershipTracker.plan(DIMENSION, 10, OWNERS, old, mount(WEST, EAST)));
	}

	@Test
	void refusesMissingCommittedLeadOwner() {
		var old = List.of(settled(A, RealServer.INSTANCE, A, B));

		assertThrows(IllegalArgumentException.class,
			() -> EntityOwnershipTracker.plan(DIMENSION, 10, Map.of(EAST.chunk(), EAST_OWNER), old, mount(WEST, EAST)));
	}

	@Test
	void refusesOverlappingOldGroups() {
		var old = List.of(settled(A, RealServer.INSTANCE, A, B),
			settled(B, REMOTE, B));

		assertThrows(IllegalArgumentException.class,
			() -> EntityOwnershipTracker.plan(DIMENSION, 10, OWNERS, old, mount(WEST, EAST)));
	}

	@Test
	void refusesOverlappingCurrentGroups() {
		var topology = new Topology(Map.of(A, new Group(A, WEST.chunk(), Set.of(A, B)),
			B, new Group(B, EAST.chunk(), Set.of(B))), List.of(), List.of());
		var old = List.of(settled(A, RealServer.INSTANCE, A, B));

		assertThrows(IllegalArgumentException.class,
			() -> EntityOwnershipTracker.plan(DIMENSION, 10, OWNERS, old, topology));
	}

	@Test
	void resultAndWholeGroupSourcesAreImmutable() {
		var old = new ArrayList<>(List.of(settled(A, RealServer.INSTANCE, A, B)));
		var plan = EntityOwnershipTracker.plan(DIMENSION, 10, OWNERS, old, mount(EAST, WEST));

		old.clear();

		assertEquals(Set.of(A, B), plan.transfers().get(A).previousOwners().keySet());
		assertThrows(UnsupportedOperationException.class, () -> plan.transfers().clear());
		assertThrows(UnsupportedOperationException.class, () -> plan.transfers().get(A).previousOwners().clear());
	}

	/** One old group whose members were all last settled with the same owner. */
	@Test
	void aMemberJoiningFromAnotherOwnerMakesTheGroupCross() {
		// The lead's own owner is the destination, so only the member that came from elsewhere shows the crossing.
		var topology = mount(WEST, WEST);
		var old = List.of(new CompletedGroup(A, Set.of(A, B), Map.of(A, RealServer.INSTANCE, B, REMOTE)));

		var plan = EntityOwnershipTracker.plan(DIMENSION, 10, Map.of(WEST.chunk(), WEST_OWNER), old, topology);

		assertEquals(Map.of(A, new TransferCandidate(topology.groups().get(A), WEST_OWNER,
			Map.of(A, RealServer.INSTANCE, B, REMOTE), Set.of(A))), plan.transfers());
	}

	@Test
	void refusesAMemberTheBoundaryViewHasNoAuthorityFor() {
		var old = List.of(new CompletedGroup(A, Set.of(A, B), Map.of(A, RealServer.INSTANCE)));

		assertThrows(IllegalArgumentException.class,
			() -> EntityOwnershipTracker.plan(DIMENSION, 10, Map.of(WEST.chunk(), WEST_OWNER), old, mount(WEST, WEST)));
	}

	private static CompletedGroup settled(UUID lead, gladiatorsarius.coworld.server.ownership.OwnershipLedger.Owner owner,
			UUID... members) {
		var authority = new java.util.HashMap<UUID, gladiatorsarius.coworld.server.ownership.OwnershipLedger.Owner>();
		for (UUID member : members) authority.put(member, owner);
		return new CompletedGroup(lead, Set.of(members), authority);
	}

	private static Topology mount(Position vehicle, Position rider) {
		return EntityGroupMath.resolve(Map.of(A, vehicle, B, rider), Set.of(),
			List.of(new Riding(A, List.of(B))), List.of());
	}
}
