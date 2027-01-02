package gladiatorsarius.coworld.server.arbitration;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter.Claimant;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter.HandBackReason;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter.Owner;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter.Position;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter.Proposal;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter.State;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter.View;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClaimArbiterTest {
	private static final Identifier WORLD = Identifier.withDefaultNamespace("overworld");
	private static final Identifier NETHER = Identifier.withDefaultNamespace("the_nether");
	private static final ChunkPos CENTER = new ChunkPos(0, 0);
	private static final ChunkPos EAST = new ChunkPos(1, 0);
	private static final TransferUnit SINGLE = new TransferUnit(WORLD, Set.of(CENTER));
	private static final TransferUnit SET = new TransferUnit(WORLD, Set.of(CENTER, EAST));
	private static final UUID FIRST = new UUID(0, 1);
	private static final UUID SECOND = new UUID(0, 2);
	private static final UUID OLD = new UUID(0, 3);
	private static final State FREE = new State(Owner.REAL_SERVER, false, false);
	private static final State OCCUPIED = new State(Owner.REAL_SERVER, false, true);
	private static final State OLD_CLAIM = new State(new Owner(OLD), false, false);
	private static final State OLD_OCCUPIED = new State(new Owner(OLD), false, true);
	private static final ClaimArbiter POLICY = new ClaimArbiter(2, 12);

	@Test
	void aZeroLimitIsRefused() {
		assertThrows(IllegalArgumentException.class, () -> new ClaimArbiter(0, 12));
		assertThrows(IllegalArgumentException.class, () -> new ClaimArbiter(2, 0));
		new ClaimArbiter(1, 1);
	}

	@Test
	void ranksBySquaredBlockDistanceNotChunkOrAxisDistance() {
		var diagonal = claimant(FIRST, FIRST, 11, 11);
		var axis = claimant(SECOND, SECOND, 12, 8);

		assertEquals(List.of(SECOND, FIRST), ranked(freeView(), diagonal, axis));
	}

	@Test
	void breaksAnExactTieByUnsignedUuidHighBitsThenLowBits() {
		var highSignBit = claimant(FIRST, new UUID(Long.MIN_VALUE, 0), 8, 9);
		var lowSignBit = claimant(SECOND, new UUID(0, Long.MIN_VALUE), 7, 8);
		var lowPositive = claimant(OLD, new UUID(0, Long.MAX_VALUE), 9, 8);

		assertEquals(List.of(OLD, SECOND, FIRST), ranked(freeView(), highSignBit, lowSignBit, lowPositive));
	}

	@Test
	void closeButUnequalDistancesAreOrderedByPositionNotByUuid() {
		var farther = claimant(FIRST, FIRST, Math.nextUp(8.0), 9);
		var closer = claimant(SECOND, SECOND, 8, 9);

		assertEquals(List.of(SECOND, FIRST), ranked(freeView(), farther, closer));
	}

	@Test
	void aLiveReservationFromTheFirstRoundBlocksALaterCloserClaim() {
		var first = claimant(FIRST, FIRST, 0, 0);
		var later = claimant(SECOND, SECOND, 8, 8);
		var reserved = view(SINGLE, Map.of(CENTER, new State(Owner.REAL_SERVER, true, false)), null);

		assertEquals(List.of(FIRST), ranked(freeView(), first));
		assertEquals(List.of(), ranked(reserved, later));
	}

	@Test
	void aCommittedClaimIsNotReleasedByMovementOrAnAbortedReturn() {
		var oldMoved = view(SINGLE, Map.of(CENTER, OLD_CLAIM), new Position(WORLD, 400, 0));

		assertEquals(List.of(), ranked(oldMoved, claimant(FIRST, FIRST, 8, 8)));
	}

	@Test
	void aChunkIsClaimableAgainAfterTheLedgerRecordsHandBack() {
		var contender = claimant(FIRST, FIRST, 8, 8);
		var old = view(SINGLE, Map.of(CENTER, OLD_CLAIM), null);

		assertTrue(POLICY.allowsHandBack(WORLD, CENTER, old, HandBackReason.ROUTINE));
		assertEquals(List.of(), ranked(old, contender));
		assertEquals(List.of(FIRST), ranked(freeView(), contender));
	}

	@Test
	void clippingAnExistingClaimNeverOffersTheFreeFragment() {
		var mixed = view(SET, Map.of(CENTER, FREE, EAST, OLD_CLAIM), null);

		assertEquals(List.of(), ranked(mixed, claimant(FIRST, FIRST, 8, 8)));
	}

	@Test
	void anyReservedMemberBlocksTheCompleteSet() {
		var reserved = view(SET, Map.of(CENTER, FREE, EAST, new State(Owner.REAL_SERVER, true, false)), null);

		assertEquals(List.of(), ranked(reserved, claimant(FIRST, FIRST, 8, 8)));
	}

	@Test
	void offersWholeSetOutsideSquareAndRanksAgainstNearestMember() {
		var set = view(SET, Map.of(CENTER, FREE, EAST, FREE), null);
		var nearEast = claimant(FIRST, FIRST, 24, 8);
		var nearWest = claimant(SECOND, SECOND, -0.25, 8);

		assertEquals(List.of(new Proposal(SET, Owner.REAL_SERVER, FIRST), new Proposal(SET, Owner.REAL_SERVER, SECOND)),
			POLICY.rank(WORLD, CENTER, set, List.of(nearWest, nearEast)));
	}

	@Test
	void refusesSetsOverTheCap() {
		var set = view(SET, Map.of(CENTER, FREE, EAST, FREE), null);

		assertEquals(List.of(), new ClaimArbiter(1, 12).rank(WORLD, CENTER, set, List.of(claimant(FIRST, FIRST, 8, 8))));
	}

	@Test
	void rejectsIncompleteTopologyRatherThanAssumingAnIsolatedChunk() {
		assertEquals(List.of(), ranked(view(null, Map.of(CENTER, FREE), null), claimant(FIRST, FIRST, 8, 8)));
	}

	@Test
	void rejectsMissingCommittedOwnerRatherThanAssumingRealServer() {
		assertEquals(List.of(), ranked(view(SINGLE, Map.of(), null), claimant(FIRST, FIRST, 8, 8)));
	}

	@Test
	void clipsByFloorChunkCoordinatesAndIncludesTheSquareCorner() {
		var centeredOneChunkNorthWest = new Position(WORLD, -0.01, -0.01);
		var twoChunksWest = new Position(WORLD, -16.01, 0);

		assertTrue(ClaimArbiter.requests(SINGLE, centeredOneChunkNorthWest, 1));
		assertFalse(ClaimArbiter.requests(SINGLE, twoChunksWest, 1));
	}

	@Test
	void shrinkKeepsAWholeSetWhileItStillTouchesButZeroRequestsNothing() {
		var player = new Position(WORLD, -0.01, 8);
		var standingInside = new Position(WORLD, 8, 8);

		assertTrue(ClaimArbiter.requests(SET, player, 1));
		assertFalse(ClaimArbiter.requests(SET, player, 0));
		assertTrue(ClaimArbiter.requests(SET, standingInside, 1));
		assertFalse(ClaimArbiter.requests(SET, standingInside, 0),
			"a zero radius requests nothing even from inside a member, not just from outside the square");
	}

	@Test
	void rejectsCandidatesWithoutLiveSessionRunningDestinationAndVerifiedCatchUp() {
		var position = new Position(WORLD, 8, 8);
		var inactive = new Claimant(FIRST, FIRST, position, 1, false, true);
		var stopped = new Claimant(SECOND, SECOND, position, 1, true, false);
		var unready = claimant(OLD, OLD, 8, 8);
		var view = new Fixture(SINGLE, Map.of(CENTER, FREE), null, Set.of(FIRST, SECOND), Set.of());

		assertEquals(List.of(), ranked(view, inactive, stopped, unready));
	}

	@Test
	void rejectsCandidatesInOtherDimensions() {
		var differentDimension = new Claimant(FIRST, FIRST, new Position(NETHER, 8, 8), 8, true, true);

		assertEquals(List.of(), ranked(freeView(), differentDimension));
	}

	@Test
	void occupiedRealServerChunkNeverQualifiesThroughOldPlayerDistance() {
		var occupied = view(SINGLE, Map.of(CENTER, OCCUPIED), new Position(WORLD, 400, 0));

		assertEquals(List.of(), ranked(occupied, claimant(FIRST, FIRST, 8, 8)));
	}

	@Test
	void distanceOfExactlyTwelveKeepsOccupiedOldClaimButThirteenPermitsIt() {
		var twelve = view(SINGLE, Map.of(CENTER, OLD_OCCUPIED), new Position(WORLD, 12 * 16, 12 * 16));
		var thirteen = view(SINGLE, Map.of(CENTER, OLD_OCCUPIED), new Position(WORLD, 13 * 16, 12 * 16));
		var contender = claimant(FIRST, FIRST, 8, 8);

		assertEquals(List.of(), ranked(twelve, contender));
		assertEquals(List.of(FIRST), ranked(thirteen, contender));
		assertFalse(POLICY.allowsHandBack(WORLD, CENTER, twelve, HandBackReason.ROUTINE));
		assertTrue(POLICY.allowsHandBack(WORLD, CENTER, thirteen, HandBackReason.ROUTINE));
	}

	@Test
	void oldOwnerInAnotherDimensionDoesNotProveDistanceRelease() {
		var occupied = view(SINGLE, Map.of(CENTER, OLD_OCCUPIED), new Position(NETHER, 400, 0));

		assertEquals(List.of(), ranked(occupied, claimant(FIRST, FIRST, 8, 8)));
	}

	@Test
	void distanceMustReleaseEveryOccupiedMemberOfTheSet() {
		var occupied = view(SET, Map.of(CENTER, OLD_OCCUPIED, EAST, OLD_OCCUPIED), new Position(WORLD, 13 * 16, 0));

		assertEquals(List.of(), ranked(occupied, claimant(FIRST, FIRST, 8, 8)));
	}

	@ParameterizedTest
	@EnumSource(value = HandBackReason.class, names = "ROUTINE", mode = EnumSource.Mode.EXCLUDE)
	void requiredHandBackBypassesVanillaOccupancy(HandBackReason reason) {
		var occupied = view(SINGLE, Map.of(CENTER, OLD_OCCUPIED), null);

		assertTrue(POLICY.allowsHandBack(WORLD, CENTER, occupied, reason));
	}

	@Test
	void requiredConsolidationIncludesMixedOwnersEvenAboveSubServerCap() {
		var mixed = view(SET, Map.of(CENTER, OCCUPIED, EAST, OLD_OCCUPIED), null);

		assertTrue(new ClaimArbiter(1, 12).allowsHandBack(WORLD, CENTER, mixed, HandBackReason.CONSOLIDATION));
		assertFalse(POLICY.allowsHandBack(WORLD, CENTER, mixed, HandBackReason.CLEAN_SHUTDOWN));
	}

	@Test
	void theWinnerIsTheProposalTheFullRankingPutsFirst() {
		var diagonal = claimant(FIRST, FIRST, 11, 11);
		var axis = claimant(SECOND, SECOND, 12, 8);
		var view = freeView();

		var ranked = POLICY.rank(WORLD, CENTER, view, List.of(diagonal, axis));
		var winner = POLICY.winner(WORLD, CENTER, view, List.of(diagonal, axis));

		assertEquals(ranked.getFirst(), winner);
	}

	@Test
	void theWinnerIsTheFirstOfTheRankingWhateverTheDistanceSpread() {
		var view = view(SINGLE, Map.of(CENTER, FREE), null);
		var near = claimant(FIRST, FIRST, 0, 0);
		var middle = claimant(SECOND, SECOND, 6, 0);
		var far = claimant(OLD, OLD, 0, 9);

		var candidates = List.of(far, near, middle);

		var ranked = POLICY.rank(WORLD, CENTER, view, candidates);
		var winner = POLICY.winner(WORLD, CENTER, view, candidates);

		assertEquals(List.of(OLD, SECOND, FIRST), ranked.stream().map(Proposal::destinationSessionId).toList());
		assertEquals(ranked.getFirst(), winner,
			"the winner is the ranking's first element, whatever the distances and however many are eligible");
	}

	@Test
	void anAwayClaimIsEligibleOnlyForTheSessionTheViewAllows() {
		var far = claimant(FIRST, FIRST, 400, 0);

		assertNull(POLICY.winner(WORLD, CENTER, freeView(), List.of(far)),
			"a claimant outside its square wins nothing at the default level");
		assertEquals(FIRST, POLICY.winner(WORLD, CENTER, awayView(FIRST), List.of(far)).destinationSessionId(),
			"an away claim makes the same unit eligible for the session the view allows");
		assertNull(POLICY.winner(WORLD, CENTER, awayView(SECOND), List.of(far)),
			"the permission belongs to one session, not to every claimant in the round");
	}

	@Test
	void aRoundWithNoEligibleCandidateHasNoWinner() {
		var occupied = view(SINGLE, Map.of(CENTER, OCCUPIED), null);

		assertNull(POLICY.winner(WORLD, CENTER, occupied, List.of(claimant(FIRST, FIRST, 8, 8))));
	}

	private static Claimant claimant(UUID session, UUID player, double x, double z) {
		return new Claimant(session, player, new Position(WORLD, x, z), 1, true, true);
	}

	@Test
	void aZeroRadiusIsAcceptedAndANegativeOneIsRefused() {
		assertEquals(0, new Claimant(FIRST, FIRST, new Position(WORLD, 0, 0), 0, true, true).radius());
		assertThrows(IllegalArgumentException.class,
				() -> new Claimant(FIRST, FIRST, new Position(WORLD, 0, 0), -1, true, true));
	}

	@Test
	void aViewWithoutAwayEvidenceAnswersNo() {
		View plain = new View() {
			@Override
			public TransferUnit completeUnit(Identifier dimension, ChunkPos member) { return SINGLE; }

			@Override
			public State state(Identifier dimension, ChunkPos chunk) { return FREE; }

			@Override
			public Position ownerPosition(UUID sessionId) { return null; }

			@Override
			public boolean caughtUp(UUID sessionId, TransferUnit unit) { return true; }
		};
		assertFalse(plain.awayClaimable(FIRST, SINGLE));
	}

	@Test
	void theEarlierOfTwoIdenticalClaimantsKeepsThePlace() {
		var first = new Claimant(FIRST, FIRST, new Position(WORLD, 8, 8), 1, true, true);
		var second = new Claimant(SECOND, FIRST, new Position(WORLD, 8, 8), 1, true, true);
		assertEquals(List.of(FIRST, SECOND), ranked(freeView(), first, second));
		assertEquals(FIRST, POLICY.winner(WORLD, CENTER, freeView(), List.of(first, second)).destinationSessionId());
	}

	@Test
	void aPositionAtTheChunkCoordinateEdgesIsAcceptedAndOneBeyondIsRefused() {
		double highest = 16.0 * Integer.MAX_VALUE;
		double lowest = 16.0 * Integer.MIN_VALUE;
		assertEquals(highest, new Position(WORLD, highest, lowest).x());
		assertEquals(lowest, new Position(WORLD, highest, lowest).z());
		assertThrows(IllegalArgumentException.class, () -> new Position(WORLD, highest + 16, 0));
		assertThrows(IllegalArgumentException.class, () -> new Position(WORLD, 0, lowest - 16));
	}

	@Test
	void aPositionWestOfTheMemberMeasuresItsDistanceToTheWest() {
		assertEquals(8L, ClaimArbiter.chunkDistance(new ChunkPos(3, 0), new Position(WORLD, -80, 0)));
		assertEquals(3L, ClaimArbiter.chunkDistance(new ChunkPos(0, -2), new Position(WORLD, 0, 16)));
	}

	@Test
	void anExactTieIsBrokenByTheCentreOnEitherAxisNotByTheChunkCorner() {
		// Both claimants are 20 blocks from the centre of chunk (0,0), so their doubles are exactly equal and the exact
		// arithmetic decides. One sits on the centre column, the other 12 blocks east and 16 north: only the exact x
		// offset tells them apart, and it must say the centre column is nearer. The second pair mirrors the axes.
		var column = claimant(FIRST, SECOND, 8, 28);
		var diagonal = claimant(SECOND, FIRST, 20, 24);
		assertEquals(List.of(SECOND, FIRST), ranked(freeView(), column, diagonal));

		var row = claimant(FIRST, SECOND, 28, 8);
		var mirrored = claimant(SECOND, FIRST, 24, 20);
		assertEquals(List.of(SECOND, FIRST), ranked(freeView(), row, mirrored));
	}

	@Test
	void theChunkCentreIsEightBlocksInFromItsCorner() {
		var west = new Claimant(FIRST, FIRST, new Position(WORLD, -8, 8), 1, true, true);
		var centre = new Claimant(SECOND, SECOND, new Position(WORLD, 8, 8), 1, true, true);
		assertEquals(List.of(SECOND, FIRST), ranked(freeView(), west, centre));
	}

	private static View freeView() {
		return view(SINGLE, Map.of(CENTER, FREE), null);
	}

	private static View view(TransferUnit unit, Map<ChunkPos, State> states, Position oldPosition) {
		return new Fixture(unit, states, oldPosition, Set.of(FIRST, SECOND, OLD), Set.of());
	}

	/** A view in which the named sessions may claim the unit away from their own square. */
	private static View awayView(UUID... sessions) {
		return new Fixture(SINGLE, Map.of(CENTER, FREE), null, Set.of(FIRST, SECOND, OLD), Set.of(sessions));
	}

	private static List<UUID> ranked(View view, Claimant... candidates) {
		return POLICY.rank(WORLD, CENTER, view, List.of(candidates)).stream().map(Proposal::destinationSessionId).toList();
	}

	private record Fixture(TransferUnit unit, Map<ChunkPos, State> states, Position oldPosition, Set<UUID> ready,
						  Set<UUID> away) implements View {
		@Override
		public TransferUnit completeUnit(Identifier dimension, ChunkPos member) { return unit; }

		@Override
		public State state(Identifier dimension, ChunkPos chunk) { return states.get(chunk); }

		@Override
		public Position ownerPosition(UUID sessionId) { return oldPosition; }

		@Override
		public boolean caughtUp(UUID sessionId, TransferUnit unit) { return ready.contains(sessionId); }

		@Override
		public boolean awayClaimable(UUID sessionId, TransferUnit unit) { return away.contains(sessionId); }
	}
}
