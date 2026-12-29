package gladiatorsarius.coworld.common.entityhandover;

import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Group;
import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Leash;
import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Ownership;
import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Position;
import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Riding;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EntityGroupMathTest {
	private static final UUID A = new UUID(0, 1);
	private static final UUID B = new UUID(0, 2);
	private static final UUID C = new UUID(0, 3);
	private static final UUID D = new UUID(0, 4);
	private static final UUID PLAYER = new UUID(0, 5);
	private static final Position WEST_POSITION = new Position(-1, 0);
	private static final Position EAST_POSITION = new Position(16, 0);
	private static final ChunkPos WEST = new ChunkPos(-1, 0);
	private static final ChunkPos EAST = new ChunkPos(1, 0);
	private static final Map<ChunkPos, String> OWNERS = Map.of(WEST, "west", EAST, "east");

	@Test
	void connectsTransitiveRidingAndLeashLinksAndKeepsRiderOrder() {
		var positions = Map.of(A, WEST_POSITION, B, EAST_POSITION, C, EAST_POSITION, D, EAST_POSITION);
		var riding = List.of(new Riding(D, List.of(C, B)));
		var leashes = List.of(new Leash(B, A));

		var topology = EntityGroupMath.resolve(positions, Set.of(), riding, leashes);

		assertEquals(Map.of(A, new Group(A, WEST, Set.of(A, B, C, D))), topology.groups());
		assertEquals(riding, topology.riding());
		assertEquals(leashes, topology.leashes());
	}

	@Test
	void neitherInputLinkOrderNorComponentRootChangesTheLead() {
		var positions = Map.of(A, WEST_POSITION, B, EAST_POSITION, C, EAST_POSITION, D, EAST_POSITION);
		var mount = new Riding(D, List.of(B));
		var nested = new Riding(B, List.of(C));
		var leash = new Leash(C, A);
		var first = EntityGroupMath.resolve(positions, Set.of(), List.of(mount, nested), List.of(leash));

		var reordered = EntityGroupMath.resolve(positions, Set.of(), List.of(nested, mount), List.of(leash));

		assertEquals(first.groups(), reordered.groups());
	}

	@Test
	void nestedVehicleIsNotALeadCandidateByRidingAlone() {
		var positions = Map.of(A, EAST_POSITION, B, EAST_POSITION, D, WEST_POSITION);
		var riding = List.of(new Riding(D, List.of(A)), new Riding(A, List.of(B)));

		var topology = EntityGroupMath.resolve(positions, Set.of(), riding, List.of());

		assertEquals(Map.of(D, new Group(D, WEST, Set.of(A, B, D))), topology.groups());
	}

	@Test
	void candidateFreeRidingCycleFallsBackToLowestUnsignedMemberAcrossBothHalves() {
		var highMost = new UUID(Long.MIN_VALUE, 0);
		var highLeast = new UUID(0, Long.MIN_VALUE);
		var positions = Map.of(highMost, WEST_POSITION, highLeast, WEST_POSITION, D, EAST_POSITION);
		var riding = List.of(new Riding(highMost, List.of(highLeast)), new Riding(highLeast, List.of(D)),
			new Riding(D, List.of(highMost)));

		var topology = EntityGroupMath.resolve(positions, Set.of(), riding, List.of());

		assertEquals(Map.of(D, new Group(D, EAST, Set.of(highMost, highLeast, D))), topology.groups());
	}

	@Test
	void choosesTheLowestUnsignedCandidateRatherThanTheLowestMember() {
		var high = new UUID(Long.MIN_VALUE, 0);
		var positions = Map.of(A, WEST_POSITION, D, EAST_POSITION, high, WEST_POSITION);

		var topology = EntityGroupMath.resolve(positions, Set.of(), List.of(new Riding(high, List.of(A))),
			List.of(new Leash(A, D)));

		assertEquals(Map.of(D, new Group(D, EAST, Set.of(A, D, high))), topology.groups());
	}

	@Test
	void playersNeverBridgeRidingOrLeashEdgesAndReferencesSurvive() {
		var positions = Map.of(A, WEST_POSITION, B, EAST_POSITION, C, EAST_POSITION);
		var riding = List.of(new Riding(A, List.of(PLAYER)), new Riding(PLAYER, List.of(B)));
		var leashes = List.of(new Leash(B, PLAYER), new Leash(C, PLAYER));

		var topology = EntityGroupMath.resolve(positions, Set.of(PLAYER), riding, leashes);

		assertEquals(Map.of(A, new Group(A, WEST, Set.of(A)), B, new Group(B, EAST, Set.of(B)),
			C, new Group(C, EAST, Set.of(C))), topology.groups());
		assertEquals(riding, topology.riding());
		assertEquals(leashes, topology.leashes());
	}

	@Test
	void playerVehicleParentDoesNotDisqualifyANonPlayerLead() {
		var positions = Map.of(A, WEST_POSITION, B, EAST_POSITION, C, EAST_POSITION);
		var riding = List.of(new Riding(PLAYER, List.of(A)), new Riding(A, List.of(B)));

		var topology = EntityGroupMath.resolve(positions, Set.of(PLAYER), riding, List.of(new Leash(A, C)));

		assertEquals(Map.of(A, new Group(A, WEST, Set.of(A, B, C))), topology.groups());
	}

	@Test
	void coversNegativeJustBelowZeroAndExactChunkBoundaries() {
		assertEquals(new ChunkPos(-1, 1), new Position(-16, 16).chunk());
		assertEquals(new ChunkPos(-2, 0), new Position(Math.nextDown(-16.0), Math.nextDown(16.0)).chunk());
		assertEquals(new ChunkPos(-1, 0), new Position(-Double.MIN_VALUE, -0.0).chunk());
	}


	@Test
	void coversTheEdgesOfTheChunkCoordinateRangeAndRefusesPastThem() {
		assertEquals(new ChunkPos(Integer.MAX_VALUE, Integer.MIN_VALUE),
			new Position(16.0 * Integer.MAX_VALUE, 16.0 * Integer.MIN_VALUE).chunk());

		assertThrows(IllegalArgumentException.class,
			() -> new Position(16.0 * (Integer.MAX_VALUE + 1L), 0).chunk());
		assertThrows(IllegalArgumentException.class,
			() -> new Position(16.0 * Integer.MIN_VALUE - 1, 0).chunk());
	}

	@Test
	void refusesANonFiniteCoordinateInsteadOfCastingItToAChunk() {
		assertThrows(IllegalArgumentException.class, () -> new Position(Double.NaN, 0).chunk());
		assertThrows(IllegalArgumentException.class, () -> new Position(0, Double.POSITIVE_INFINITY).chunk());
		assertThrows(IllegalArgumentException.class, () -> new Position(Double.NEGATIVE_INFINITY, 0).chunk());
	}

	@Test
	void nonLeadCrossingDoesNotChangeAuthority() {
		var topology = EntityGroupMath.resolve(Map.of(A, WEST_POSITION, B, EAST_POSITION), Set.of(),
			List.of(new Riding(A, List.of(B))), List.of());

		var group = topology.ownership(OWNERS::get, Map.of(A, "west", B, "west")).get(A);

		assertEquals(new Ownership<>(new Group(A, WEST, Set.of(A, B)), "west", Map.of()), group);
	}

	@Test
	void leadCrossingChangesAuthorityForTheWholeGroup() {
		var topology = EntityGroupMath.resolve(Map.of(A, EAST_POSITION, B, WEST_POSITION), Set.of(),
			List.of(new Riding(A, List.of(B))), List.of());

		var group = topology.ownership(OWNERS::get, Map.of(A, "west", B, "west")).get(A);

		assertEquals(new Ownership<>(new Group(A, EAST, Set.of(A, B)), "east", Map.of(A, "west", B, "west")), group);
	}

	@Test
	void crossingBetweenChunksOfTheSameOwnerNeedsNoHandover() {
		var topology = EntityGroupMath.resolve(Map.of(A, EAST_POSITION), Set.of(), List.of(), List.of());

		var group = topology.ownership(chunk -> "west", Map.of(A, "west")).get(A);

		assertEquals(new Ownership<>(new Group(A, EAST, Set.of(A)), "west", Map.of()), group);
	}

	@Test
	void relationSplitReconcilesOnlyTheDetachedGroup() {
		var topology = EntityGroupMath.resolve(Map.of(A, WEST_POSITION, B, EAST_POSITION), Set.of(), List.of(), List.of());

		var groups = topology.ownership(OWNERS::get, Map.of(A, "west", B, "west"));

		assertEquals(Map.of(A, new Ownership<>(new Group(A, WEST, Set.of(A)), "west", Map.of()),
			B, new Ownership<>(new Group(B, EAST, Set.of(B)), "east", Map.of(B, "west"))), groups);
	}

	@Test
	void relationMergeReconcilesMembersFromTheirCurrentOwners() {
		var topology = EntityGroupMath.resolve(Map.of(A, WEST_POSITION, B, EAST_POSITION, C, EAST_POSITION), Set.of(),
			List.of(new Riding(B, List.of(C))), List.of(new Leash(B, A)));

		var groups = topology.ownership(OWNERS::get, Map.of(A, "west", B, "east", C, "third"));

		assertEquals(Map.of(A, new Ownership<>(new Group(A, WEST, Set.of(A, B, C)), "west",
			Map.of(B, "east", C, "third"))), groups);
	}

	@Test
	void rejectsUnclassifiedRelationshipEndpointsRatherThanTreatingThemAsPlayers() {
		assertThrows(IllegalArgumentException.class, () -> EntityGroupMath.resolve(Map.of(A, WEST_POSITION),
			Set.of(), List.of(), List.of(new Leash(A, B))));
	}

	@Test
	void rejectsTwoVehicleClaimsForTheSameRider() {
		assertThrows(IllegalArgumentException.class, () -> EntityGroupMath.resolve(
			Map.of(A, WEST_POSITION, B, EAST_POSITION, C, EAST_POSITION), Set.of(),
			List.of(new Riding(A, List.of(B)), new Riding(C, List.of(B))), List.of()));
	}

	@Test
	void refusesToInferMissingCurrentAuthorityFromPhysicalChunk() {
		var topology = EntityGroupMath.resolve(Map.of(A, WEST_POSITION), Set.of(), List.of(), List.of());

		assertThrows(IllegalArgumentException.class, () -> topology.ownership(OWNERS::get, Map.<UUID, String>of()));
	}
}
