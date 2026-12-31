package gladiatorsarius.coworld.server.ownership;

import static gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer.INSTANCE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.*;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

class OwnershipLedgerTest {
	private static final Identifier OVERWORLD = Identifier.withDefaultNamespace("overworld");
	private static final Identifier NETHER = Identifier.withDefaultNamespace("the_nether");
	private static final ChunkPos WEST = new ChunkPos(-1, 3);
	private static final ChunkPos EAST = new ChunkPos(0, 3);
	private static final TransferUnit UNIT = new TransferUnit(OVERWORLD, Set.of(WEST, EAST));
	private static final SubServer ALICE = new SubServer(new UUID(0, 1));
	private static final SubServer BOB = new SubServer(new UUID(0, 2));
	private static final Boundary READY = boundary(30, 11, 20);
	private static final FinalState FINAL = new FinalState(stopAt(34), boundary(35, 14, 20), new UUID(0, 3));
	private static final Ownership SERVER_0 = new Ownership(INSTANCE, 0);
	private final OwnershipLedger ledger = new OwnershipLedger(10);

	@Test
	void aNonPositiveOfferTimeoutIsRefused() {
		assertThrows(IllegalArgumentException.class, () -> new OwnershipLedger(0));
		assertThrows(IllegalArgumentException.class, () -> new OwnershipLedger(-1));
	}

	@Test
	void theOfferIdBudgetAllowsAnEmptyBatchAndRefusesANegativeOne() {
		assertTrue(ledger.hasOfferIdCapacity(0));
		assertFalse(ledger.hasOfferIdCapacity(-1));
	}

	@Test
	void aCompletedTransferTellsTheCommitListenerOnce() {
		var commits = new java.util.ArrayList<Commit>();
		ledger.onCommit(commits::add);

		complete(offer(INSTANCE, ALICE, 100), READY, FINAL, 101);

		assertEquals(1, commits.size(), "the listener hears the one commit and nothing else");
		assertEquals(FINAL, commits.getFirst().installed());
	}

	@Test
	void aCompletedTransferMovesTheCommitCounter() {
		long before = ledger.commits();

		complete(offer(INSTANCE, ALICE, 100), READY, FINAL, 101);

		assertEquals(before + 1, ledger.commits());
	}

	@Test
	void exactAndOverlappingUnitsShareTheSameReservationButDimensionsDoNot() {
		offer(INSTANCE, ALICE, 100);

		assertTrue(ledger.offer(UNIT, INSTANCE, BOB, 100).isEmpty());
		assertTrue(ledger.offer(new TransferUnit(OVERWORLD, Set.of(WEST)), INSTANCE, BOB, 100).isEmpty());
		assertTrue(ledger.offer(new TransferUnit(NETHER, Set.of(WEST)), INSTANCE, BOB, 100).isPresent());
	}

	@Test
	void earlierReservationRemainsVisibleInLaterRounds() {
		var first = offer(INSTANCE, ALICE, 100);

		assertTrue(ledger.offer(UNIT, INSTANCE, BOB, 104).isEmpty());
		var view = ledger.view(UNIT, 104);

		assertEquals(UNIT, view.unit());
		var member = reserved(SERVER_0, first, ReservationStatus.ACTIVE);
		assertEquals(Map.of(WEST, member, EAST, member), view.members());
	}

	@Test
	void exactLiveOfferQualifiesForRevalidationWithoutHidingItsReservation() {
		var own = offer(INSTANCE, ALICE, 100);
		var exactCopy = new Offer(own.id(), own.unit(), own.source(), own.destination(), own.sourceGenerations(), own.offeredAt());

		var revalidation = ledger.revalidationView(UNIT, exactCopy, 109);

		assertEquals(ledger.view(UNIT, 109), revalidation.orElseThrow());
	}

	@Test
	void capturedViewRemainsImmutableAfterReservationRelease() {
		var own = offer(INSTANCE, ALICE, 100);
		var captured = ledger.view(UNIT, 101);
		assertTrue(ledger.abort(own).isPresent());

		assertThrows(UnsupportedOperationException.class, () -> captured.members().remove(WEST));
		assertEquals(reserved(SERVER_0, own, ReservationStatus.ACTIVE), captured.members().get(WEST));
		assertTrue(ledger.view(UNIT, 101).members().get(WEST).reservation().isEmpty());
	}

	@Test
	void elapsedOfferStillReservesMembersUntilRetiredButCannotBeIgnored() {
		var own = offer(INSTANCE, ALICE, 100);

		assertTrue(ledger.revalidationView(UNIT, own, 110).isEmpty());
		assertEquals(reserved(SERVER_0, own, ReservationStatus.EXPIRED_PENDING_RETIREMENT), ledger.view(UNIT, 110).members().get(WEST));
		assertTrue(ledger.offer(UNIT, INSTANCE, BOB, 110).isEmpty());
		assertEquals(own, ledger.expire(110).getFirst().offer());
		assertEquals(new MemberView(SERVER_0, Optional.empty()), ledger.view(UNIT, 110).members().get(WEST));
	}

	@Test
	void revalidationCannotIgnoreAnOfferBeforeItsStartTick() {
		var own = offer(INSTANCE, ALICE, 100);

		assertTrue(ledger.revalidationView(UNIT, own, 99).isEmpty());
	}

	@Test
	void cancelingReservationCannotBeIgnoredAndLeavesCommittedSourceIntact() {
		complete(offer(INSTANCE, ALICE, 100), READY, FINAL, 101);
		var returning = offer(ALICE, INSTANCE, 104);
		assertTrue(ledger.ready(returning, INSTANCE, FINAL.boundary(), 105));
		assertTrue(ledger.requestStop(returning, true, 105));
		assertTrue(ledger.abort(returning).orElseThrow().cancelStop());

		assertTrue(ledger.revalidationView(UNIT, returning, 106).isEmpty());
		var source = new Ownership(ALICE, 1);
		var canceling = reserved(source, returning, ReservationStatus.CANCELING);
		assertEquals(Map.of(WEST, canceling, EAST, canceling), ledger.view(UNIT, 106).members());
		assertFalse(ledger.abortApplied(returning, INSTANCE));
		assertTrue(ledger.abortApplied(returning, ALICE));
		var released = new MemberView(source, Optional.empty());
		assertEquals(Map.of(WEST, released, EAST, released), ledger.view(UNIT, 106).members());

		var retry = offer(ALICE, INSTANCE, 106);
		var finalRetry = new FinalState(stopAt(36), boundary(37, 14, 20), new UUID(0, 4));
		complete(retry, FINAL.boundary(), finalRetry, 107);
		var committed = new MemberView(new Ownership(INSTANCE, 2), Optional.empty());
		assertEquals(Map.of(WEST, committed, EAST, committed), ledger.view(UNIT, 109).members());
	}

	@Test
	void staleOfferCannotIgnoreOrClearAReplacementReservation() {
		var stale = offer(INSTANCE, ALICE, 100);
		assertTrue(ledger.abort(stale).isPresent());
		var replacement = offer(INSTANCE, BOB, 101);

		assertTrue(ledger.revalidationView(UNIT, stale, 102).isEmpty());
		assertTrue(ledger.abort(stale).isEmpty());
		assertFalse(ledger.abortApplied(stale, INSTANCE));
		assertEquals(reserved(SERVER_0, replacement, ReservationStatus.ACTIVE), ledger.view(UNIT, 102).members().get(EAST));
	}

	@Test
	void mixedReservationsCannotBeIgnoredAsOneUnit() {
		var west = ledger.offer(new TransferUnit(OVERWORLD, Set.of(WEST)), INSTANCE, ALICE, 100).orElseThrow();
		var east = ledger.offer(new TransferUnit(OVERWORLD, Set.of(EAST)), INSTANCE, BOB, 100).orElseThrow();

		assertTrue(ledger.revalidationView(UNIT, west, 101).isEmpty());
		assertEquals(Map.of(WEST, reserved(SERVER_0, west, ReservationStatus.ACTIVE),
			EAST, reserved(SERVER_0, east, ReservationStatus.ACTIVE)), ledger.view(UNIT, 101).members());
	}

	@Test
	void otherDimensionOfferCannotBeIgnored() {
		var overworld = offer(INSTANCE, ALICE, 100);
		var nether = ledger.offer(new TransferUnit(NETHER, UNIT.chunks()), INSTANCE, BOB, 100).orElseThrow();

		assertTrue(ledger.revalidationView(UNIT, nether, 101).isEmpty());
		assertEquals(reserved(SERVER_0, overworld, ReservationStatus.ACTIVE), ledger.view(UNIT, 101).members().get(WEST));
	}

	@Test
	void sameIdWithDifferentFieldsCannotBeIgnored() {
		var own = offer(INSTANCE, ALICE, 100);
		var forged = new Offer(own.id(), UNIT, INSTANCE, BOB, own.sourceGenerations(), own.offeredAt());

		assertTrue(ledger.revalidationView(UNIT, forged, 101).isEmpty());
		assertEquals(reserved(SERVER_0, own, ReservationStatus.ACTIVE), ledger.view(UNIT, 101).members().get(WEST));
	}

	@Test
	void sameOwnerNeedsNoTransfer() {
		assertTrue(ledger.offer(UNIT, INSTANCE, INSTANCE, 100).isEmpty());
		assertTrue(ledger.offer(UNIT, INSTANCE, ALICE, 100).isPresent());
	}

	@Test
	void readinessIsDestinationAttestationNotAuthorityAndStopRequiresEligibility() {
		var offer = offer(INSTANCE, ALICE, 100);

		assertFalse(ledger.requestStop(offer, true, 100));
		assertFalse(ledger.ready(offer, BOB, READY, 101));
		assertTrue(ledger.ready(offer, ALICE, READY, 101));
		assertFalse(ledger.requestStop(offer, false, 101));
		assertEquals(SERVER_0, ledger.ownership(OVERWORLD, WEST));
		assertEquals(SERVER_0, ledger.ownership(OVERWORLD, EAST));
		assertTrue(ledger.requestStop(offer, true, 102));
		assertFalse(ledger.requestStop(offer, true, 103));
	}

	@Test
	void finalRequiresExplicitNextCompletedTickAfterTheSourceReceivesStop() {
		var offer = offer(INSTANCE, ALICE, 100);
		assertTrue(ledger.ready(offer, ALICE, READY, 101));
		assertFalse(ledger.sourceStopped(offer, INSTANCE, FINAL, 101));
		assertTrue(ledger.requestStop(offer, true, 102));

		assertFalse(ledger.sourceStopped(offer, BOB, FINAL, 103));
		assertFalse(ledger.sourceStopped(offer, INSTANCE, new FinalState(stopAt(32), FINAL.boundary(), FINAL.stateId()), 103));
		assertFalse(ledger.sourceStopped(offer, INSTANCE, new FinalState(stopAt(29), READY, FINAL.stateId()), 103));
		assertTrue(ledger.sourceStopped(offer, INSTANCE, FINAL, 103));
		assertFalse(ledger.sourceStopped(offer, INSTANCE, FINAL, 103));
		assertEquals(SERVER_0, ledger.ownership(OVERWORLD, WEST));
	}

	@Test
	void aCommitNamesTheUnitForEveryMember() {
		var offer = offer(INSTANCE, ALICE, 100);
		stop(offer, 101);
		assertTrue(ledger.sourceStopped(offer, INSTANCE, FINAL, 102));
		assertTrue(ledger.destinationInstalled(offer, ALICE, FINAL, 103).isPresent());

		assertEquals(java.util.Optional.of(UNIT), ledger.unitAt(OVERWORLD, WEST));
		assertEquals(java.util.Optional.of(UNIT), ledger.unitAt(OVERWORLD, EAST),
			"every member of the committed unit is named, not only the one that was asked about");
		assertTrue(ledger.unitAt(NETHER, WEST).isEmpty(), "the same position in another dimension is another chunk");
		// The crossing seam reads the same map, so lane D fills in nothing.
		assertEquals(java.util.Optional.of(UNIT),
			gladiatorsarius.coworld.server.playerborder.PlayerBorderMoves.unitsOf(ledger).unitAt(OVERWORLD, EAST));
	}

	@Test
	void anAbortLeavesTheEntryAnEarlierCommitMade() {
		var first = offer(INSTANCE, ALICE, 100);
		stop(first, 101);
		assertTrue(ledger.sourceStopped(first, INSTANCE, FINAL, 102));
		assertTrue(ledger.destinationInstalled(first, ALICE, FINAL, 103).isPresent());
		assertEquals(java.util.Optional.of(UNIT), ledger.unitAt(OVERWORLD, WEST));

		// The unit the player would leave next: ALICE owns it now, so it may offer it on.
		var second = ledger.offer(UNIT, ALICE, BOB, 110).orElseThrow();
		assertTrue(ledger.abort(second).isPresent());

		assertEquals(java.util.Optional.of(UNIT), ledger.unitAt(OVERWORLD, WEST),
			"an aborted offer writes no unit, so the one the commit made stands");
		assertEquals(java.util.Optional.of(UNIT), ledger.unitAt(OVERWORLD, EAST));
	}

	@Test
	void onlyExactFinalInstallCommitsTheWholeUnit() {
		var offer = offer(INSTANCE, ALICE, 100);
		stop(offer, 101);
		assertTrue(ledger.destinationInstalled(offer, ALICE, FINAL, 102).isEmpty());
		assertTrue(ledger.sourceStopped(offer, INSTANCE, FINAL, 102));

		assertTrue(ledger.destinationInstalled(offer, BOB, FINAL, 103).isEmpty());
		var differentState = new FinalState(stopAt(34), FINAL.boundary(), new UUID(0, 99));
		assertTrue(ledger.destinationInstalled(offer, ALICE, differentState, 103).isEmpty());
		var differentVersion = new FinalState(stopAt(34), boundary(35, 13, 20), FINAL.stateId());
		assertTrue(ledger.destinationInstalled(offer, ALICE, differentVersion, 103).isEmpty());
		assertEquals(SERVER_0, ledger.ownership(OVERWORLD, EAST));
		var commit = ledger.destinationInstalled(offer, ALICE, FINAL, 103).orElseThrow();
		assertEquals(36L, commit.nextLogicalTick(WEST));
		assertEquals(new Ownership(ALICE, 1), ledger.ownership(OVERWORLD, WEST));
		assertEquals(new Ownership(ALICE, 1), ledger.ownership(OVERWORLD, EAST));
		assertEquals(SERVER_0, ledger.ownership(NETHER, WEST));
		assertTrue(ledger.destinationInstalled(offer, ALICE, FINAL, 103).isEmpty());
		assertTrue(ledger.abort(offer).isEmpty());
	}

	@Test
	void readinessAndFinalRejectWrongMembershipAndRegressingVersions() {
		var offer = offer(INSTANCE, ALICE, 100);
		assertFalse(ledger.ready(offer, ALICE, new Boundary(Map.of(WEST, new Frontier(30, 11))), 101));
		stop(offer, 101);

		var regressed = new FinalState(stopAt(34), boundary(35, 10, 20), FINAL.stateId());
		assertFalse(ledger.sourceStopped(offer, INSTANCE, regressed, 103));
		assertTrue(ledger.sourceStopped(offer, INSTANCE, FINAL, 103));
	}

	@Test
	void timeoutStartsAtOfferAndWinsAtTheDeadlineEvenBeforeTheExpirySweep() {
		var offer = offer(INSTANCE, ALICE, 100);
		stop(offer, 107);
		assertFalse(ledger.ready(offer, ALICE, READY, 108));
		assertFalse(ledger.requestStop(offer, true, 108));
		assertTrue(ledger.sourceStopped(offer, INSTANCE, FINAL, 109));
		assertTrue(ledger.expire(109).isEmpty());

		assertTrue(ledger.destinationInstalled(offer, ALICE, FINAL, 110).isEmpty());
		var abort = ledger.expire(110).getFirst();
		assertEquals(offer, abort.offer());
		assertTrue(abort.cancelStop());
		assertEquals(FINAL, abort.stopped().orElseThrow());
		assertEquals(SERVER_0, ledger.ownership(OVERWORLD, WEST));
		assertTrue(ledger.expire(111).isEmpty());
	}

	@Test
	void aPreparationThatNeverBecomesReadyAlsoExpires() {
		var offer = offer(INSTANCE, ALICE, 100);

		assertFalse(ledger.ready(offer, ALICE, READY, 110));
		var abort = ledger.expire(110).getFirst();
		assertFalse(abort.cancelStop());
		assertTrue(abort.stopped().isEmpty());
		assertEquals(SERVER_0, ledger.ownership(OVERWORLD, WEST));
	}

	@Test
	void abortCancelsAnInFlightStopAndStaleMessagesCannotAffectARetry() {
		var offer = offer(INSTANCE, ALICE, 100);
		stop(offer, 101);
		var aborted = ledger.abort(offer).orElseThrow();
		assertTrue(aborted.cancelStop());
		assertTrue(aborted.stopped().isEmpty());
		assertTrue(ledger.offer(UNIT, INSTANCE, ALICE, 102).isEmpty());
		assertFalse(ledger.abortApplied(offer, ALICE));
		assertFalse(ledger.sourceStopped(offer, INSTANCE, FINAL, 102));
		assertTrue(ledger.abortApplied(offer, INSTANCE));
		var retry = offer(INSTANCE, ALICE, 102);

		assertNotEquals(offer.id(), retry.id());
		assertFalse(ledger.ready(offer, ALICE, READY, 103));
		assertFalse(ledger.sourceStopped(offer, INSTANCE, FINAL, 103));
		assertTrue(ledger.destinationInstalled(offer, ALICE, FINAL, 103).isEmpty());
		assertTrue(ledger.abort(offer).isEmpty());
		stop(retry, 103);
		assertFalse(ledger.abortApplied(offer, INSTANCE));
		assertTrue(ledger.sourceStopped(retry, INSTANCE, FINAL, 104));
		assertTrue(ledger.destinationInstalled(retry, ALICE, FINAL, 105).isPresent());
		assertEquals(new Ownership(ALICE, 1), ledger.ownership(OVERWORLD, WEST));
	}

	@Test
	void sameIdWithWrongSourceGenerationCannotAdvanceLiveOffer() {
		var offer = offer(INSTANCE, ALICE, 100);
		var stale = new Offer(offer.id(), UNIT, INSTANCE, ALICE, Map.of(WEST, 1L, EAST, 0L), 100);

		assertFalse(ledger.ready(stale, ALICE, READY, 101));
		assertTrue(ledger.ready(offer, ALICE, READY, 101));
	}

	@Test
	void realSourceRemoteRelayAndRealDestinationUseIdenticalAttestations() {
		complete(offer(INSTANCE, ALICE, 100), READY, FINAL, 101);
		assertEquals(new Ownership(ALICE, 1), ledger.ownership(OVERWORLD, EAST));
		assertTrue(ledger.offer(UNIT, INSTANCE, BOB, 104).isEmpty());
		var remoteFinal = new FinalState(stopAt(36), boundary(37, 14, 20), new UUID(0, 4));
		complete(offer(ALICE, BOB, 104), FINAL.boundary(), remoteFinal, 105);
		assertEquals(new Ownership(BOB, 2), ledger.ownership(OVERWORLD, EAST));
		var serverFinal = new FinalState(stopAt(38), boundary(39, 14, 20), new UUID(0, 5));
		complete(offer(BOB, INSTANCE, 108), remoteFinal.boundary(), serverFinal, 109);
		assertEquals(new Ownership(INSTANCE, 3), ledger.ownership(OVERWORLD, EAST));
	}

	@Test
	void retryFromNewOwnerCannotReuseABoundaryOlderThanItsCommit() {
		complete(offer(INSTANCE, ALICE, 100), READY, FINAL, 101);
		var offer = offer(ALICE, BOB, 104);

		assertFalse(ledger.ready(offer, BOB, READY, 105));
		assertTrue(ledger.ready(offer, BOB, FINAL.boundary(), 106));
	}

	@Test
	void wholeSetRetainsDifferentLogicalHistoriesUnderTheSameOwner() {
		var offer = offer(INSTANCE, ALICE, 100);
		var ready = new Boundary(Map.of(WEST, new Frontier(30, 11), EAST, new Frontier(38, 20)));
		assertTrue(ledger.ready(offer, ALICE, ready, 101));
		assertTrue(ledger.requestStop(offer, true, 101));
		var atStop = Map.of(WEST, 34L, EAST, 39L);
		var boundary = new Boundary(Map.of(WEST, new Frontier(35, 14), EAST, new Frontier(40, 20)));
		var stopped = new FinalState(atStop, boundary, FINAL.stateId());
		assertFalse(ledger.sourceStopped(offer, INSTANCE, new FinalState(stopAt(34), boundary, FINAL.stateId()), 102));
		assertTrue(ledger.sourceStopped(offer, INSTANCE, stopped, 102));

		var commit = ledger.destinationInstalled(offer, ALICE, stopped, 103).orElseThrow();
		assertEquals(36L, commit.nextLogicalTick(WEST));
		assertEquals(41L, commit.nextLogicalTick(EAST));
		var handBack = offer(ALICE, INSTANCE, 104);
		assertFalse(ledger.ready(handBack, INSTANCE, boundary(35, 14, 20), 105));
		assertTrue(ledger.ready(handBack, INSTANCE, boundary, 105));
	}

	@Test
	void expiryDoesNotTouchLaterOfferAndDoesNotReleaseAStoppedUnit() {
		var first = offer(INSTANCE, ALICE, 100);
		stop(first, 101);
		var laterUnit = new TransferUnit(NETHER, Set.of(WEST, EAST));
		var later = ledger.offer(laterUnit, INSTANCE, BOB, 105).orElseThrow();

		assertEquals(first, ledger.expire(110).getFirst().offer());
		assertTrue(ledger.ready(later, BOB, READY, 110));
		assertTrue(ledger.offer(UNIT, INSTANCE, ALICE, 110).isEmpty());
		assertTrue(ledger.abortApplied(first, INSTANCE));
		assertTrue(ledger.offer(UNIT, INSTANCE, ALICE, 110).isPresent());
	}

	@Test
	void reconnectCannotReportOnPreviousSessionOffer() {
		var offer = offer(INSTANCE, ALICE, 100);
		var reconnected = new SubServer(new UUID(0, 99));

		assertFalse(ledger.ready(offer, reconnected, READY, 101));
		assertTrue(ledger.ready(offer, ALICE, READY, 101));
	}

	@Test
	void wholeSetGenerationExceedsEverySourceMemberGeneration() {
		var westUnit = new TransferUnit(OVERWORLD, Set.of(WEST));
		var readyWest = new Boundary(Map.of(WEST, new Frontier(30, 11)));
		var stoppedWest = new FinalState(Map.of(WEST, 34L),
			new Boundary(Map.of(WEST, new Frontier(35, 14))), FINAL.stateId());
		complete(ledger.offer(westUnit, INSTANCE, ALICE, 100).orElseThrow(), readyWest, stoppedWest, 101);
		assertTrue(ledger.offer(UNIT, INSTANCE, BOB, 104).isEmpty());
		var westBack = new FinalState(Map.of(WEST, 37L),
			new Boundary(Map.of(WEST, new Frontier(38, 14))), new UUID(0, 4));
		complete(ledger.offer(westUnit, ALICE, INSTANCE, 104).orElseThrow(), stoppedWest.boundary(), westBack, 105);
		var whole = offer(INSTANCE, BOB, 108);
		assertEquals(Map.of(WEST, 2L, EAST, 0L), whole.sourceGenerations());

		var finalWhole = new FinalState(stopAt(38), boundary(39, 14, 20), new UUID(0, 5));
		complete(whole, boundary(38, 14, 20), finalWhole, 109);
		assertEquals(new Ownership(BOB, 3), ledger.ownership(OVERWORLD, WEST));
		assertEquals(new Ownership(BOB, 3), ledger.ownership(OVERWORLD, EAST));
	}

	private static MemberView reserved(Ownership ownership, Offer offer, ReservationStatus status) {
		return new MemberView(ownership, Optional.of(new Reservation(offer, status)));
	}

	private static Boundary boundary(long tick, long westVersion, long eastVersion) {
		return new Boundary(Map.of(WEST, new Frontier(tick, westVersion), EAST, new Frontier(tick, eastVersion)));
	}

	private static Map<ChunkPos, Long> stopAt(long tick) {
		return Map.of(WEST, tick, EAST, tick);
	}

	private Offer offer(Owner source, Owner destination, long tick) {
		return ledger.offer(UNIT, source, destination, tick).orElseThrow();
	}

	private void stop(Offer offer, long tick) {
		assertTrue(ledger.ready(offer, offer.destination(), READY, tick));
		assertTrue(ledger.requestStop(offer, true, tick));
	}

	@Test
	void reclaimReturnsAVanishedSessionsChunksToTheRealServer() {
		complete(offer(INSTANCE, ALICE, 100), READY, FINAL, 101);
		long before = ledger.ownership(OVERWORLD, WEST).generation();

		var reclaim = ledger.reclaim(ALICE);

		assertEquals(Set.of(WEST, EAST), reclaim.reclaimed().stream().map(ReclaimedMember::position).collect(Collectors.toSet()));
		assertTrue(reclaim.kept().isEmpty());
		for (var position : List.of(WEST, EAST)) {
			var ownership = ledger.ownership(OVERWORLD, position);
			assertSame(INSTANCE, ownership.owner());
			assertEquals(before + 1, ownership.generation(), "the reclaim generation is newer than the session's own");
		}
		assertEquals(1, reclaim.reclaimed().stream().map(ReclaimedMember::dimension).distinct().count());
	}

	@Test
	void reclaimClearsTheUnitAChunkCameHomeUnder() {
		complete(offer(INSTANCE, ALICE, 100), READY, FINAL, 101);
		assertEquals(java.util.Optional.of(UNIT), ledger.unitAt(OVERWORLD, WEST));

		ledger.reclaim(ALICE);

		for (var position : List.of(WEST, EAST)) {
			assertSame(INSTANCE, ledger.ownership(OVERWORLD, position).owner());
			assertTrue(ledger.unitAt(OVERWORLD, position).isEmpty(),
				"a chunk the real server owns again is in no unit, so the crossing seam cannot hand it home twice");
		}
	}

	@Test
	void reclaimKeepsTheUnitOfAMemberItCouldNotTakeBack() {
		complete(offer(INSTANCE, ALICE, 100), READY, FINAL, 101);
		// A live attempt still fences both members, so the reclaim takes neither back and both keep their unit.
		ledger.offer(UNIT, ALICE, BOB, 110).orElseThrow();

		var reclaim = ledger.reclaim(ALICE);

		assertEquals(Set.of(WEST, EAST), reclaim.kept().stream().map(ReclaimedMember::position)
			.collect(Collectors.toSet()));
		for (var position : List.of(WEST, EAST)) {
			assertEquals(java.util.Optional.of(UNIT), ledger.unitAt(OVERWORLD, position),
				"a member the reclaim kept is still in the unit its session owns");
		}
	}

	@Test
	void reclaimKeepsTheFrontierTheRealServerAlreadyInstalled() {
		complete(offer(INSTANCE, ALICE, 100), READY, FINAL, 101);
		var installed = ledger.view(UNIT, 101);

		ledger.reclaim(ALICE);

		var after = ledger.view(UNIT, 101);
		for (var position : List.of(WEST, EAST)) {
			assertEquals(installed.members().get(position).ownership().generation() + 1,
				after.members().get(position).ownership().generation());
			assertTrue(after.members().get(position).reservation().isEmpty());
		}
	}

	@Test
	void reclaimOfASessionThatOwnsNothingChangesNothing() {
		complete(offer(INSTANCE, ALICE, 100), READY, FINAL, 101);

		var reclaim = ledger.reclaim(BOB);

		assertTrue(reclaim.reclaimed().isEmpty());
		assertTrue(reclaim.kept().isEmpty());
		assertEquals(ALICE, ledger.ownership(OVERWORLD, WEST).owner());
	}

	@Test
	void reclaimingOneMemberTakesThatChunkBackAndLeavesTheRestOfTheUnit() {
		complete(offer(INSTANCE, ALICE, 100), READY, FINAL, 101);
		long before = ledger.ownership(OVERWORLD, WEST).generation();

		var reclaimed = ledger.reclaimMember(ALICE, OVERWORLD, WEST).orElseThrow();

		assertEquals(WEST, reclaimed.position());
		assertEquals(before + 1, reclaimed.generation());
		assertSame(INSTANCE, ledger.ownership(OVERWORLD, WEST).owner());
		assertTrue(ledger.unitAt(OVERWORLD, WEST).isEmpty(),
			"a chunk the real server owns again is in no unit, so the seam cannot hand it home twice");
		assertSame(ALICE, ledger.ownership(OVERWORLD, EAST).owner(), "the member it did not release stays its own");
		assertEquals(before, ledger.ownership(OVERWORLD, EAST).generation());
		assertEquals(java.util.Optional.of(UNIT), ledger.unitAt(OVERWORLD, EAST));
	}

	@Test
	void reclaimingOneMemberMovesTheCommitCounterOnce() {
		complete(offer(INSTANCE, ALICE, 100), READY, FINAL, 101);
		long before = ledger.commits();

		assertTrue(ledger.reclaimMember(ALICE, OVERWORLD, WEST).isPresent());
		assertEquals(before + 1, ledger.commits());
		assertTrue(ledger.reclaimMember(ALICE, OVERWORLD, WEST).isEmpty(),
			"the chunk is the real server's now, so the same release twice moves nothing");
		assertEquals(before + 1, ledger.commits());
	}

	@Test
	void reclaimingAMemberAnotherSessionOwnsChangesNothing() {
		complete(offer(INSTANCE, ALICE, 100), READY, FINAL, 101);

		assertTrue(ledger.reclaimMember(BOB, OVERWORLD, WEST).isEmpty());
		assertSame(ALICE, ledger.ownership(OVERWORLD, WEST).owner());
	}

	@Test
	void reclaimingAMemberALiveAttemptFencesChangesNothing() {
		complete(offer(INSTANCE, ALICE, 100), READY, FINAL, 101);
		// A live attempt still fences both members, so neither can come home under it.
		ledger.offer(UNIT, ALICE, BOB, 110).orElseThrow();

		assertTrue(ledger.reclaimMember(ALICE, OVERWORLD, WEST).isEmpty());
		assertSame(ALICE, ledger.ownership(OVERWORLD, WEST).owner());
		assertEquals(java.util.Optional.of(UNIT), ledger.unitAt(OVERWORLD, WEST));
	}

	@Test
	void aMemberAFencedAttemptStillHoldsIsKept() {
		complete(offer(INSTANCE, ALICE, 100), READY, FINAL, 101);
		assertTrue(ledger.offer(UNIT, ALICE, BOB, 104).isPresent());

		var reclaim = ledger.reclaim(ALICE);

		assertTrue(reclaim.reclaimed().isEmpty(), "a live attempt still fences every member");
		assertEquals(Set.of(WEST, EAST), reclaim.kept().stream().map(ReclaimedMember::position).collect(Collectors.toSet()));
		assertEquals(ALICE, ledger.ownership(OVERWORLD, WEST).owner());
	}

	@Test
	void aReclaimMovesTheCommitCounterTheReconcileGatesOn() {
		complete(offer(INSTANCE, ALICE, 100), READY, FINAL, 101);
		long before = ledger.commits();

		var reclaim = ledger.reclaim(ALICE);

		assertFalse(reclaim.reclaimed().isEmpty());
		assertEquals(before + 1, ledger.commits(),
			"a reclaim moves committed ownership, and the gate that asks for levels reads this counter");
		assertTrue(ledger.reclaim(ALICE).reclaimed().isEmpty());
		assertEquals(before + 1, ledger.commits(), "a reclaim that moved nothing moves no counter");
	}

	@Test
	void ownedChunksListsTheSessionsCommittedChunksPerDimensionInUnitOrder() {
		complete(offer(INSTANCE, ALICE, 100), READY, FINAL, 101);

		assertEquals(Map.of(OVERWORLD, List.of(WEST, EAST)), ledger.ownedChunks(ALICE));
		assertTrue(ledger.ownedChunks(BOB).isEmpty(), "a session that owns nothing has nothing to return");
	}

	@Test
	void aFencedAttemptOfAVanishedSourceIsRetiredSoItsMembersCanBeReclaimed() {
		complete(offer(INSTANCE, ALICE, 100), READY, FINAL, 101);
		var attempt = offer(ALICE, BOB, 104);
		assertEquals(Set.of(WEST, EAST), Set.copyOf(ledger.reclaim(ALICE).kept().stream()
			.map(ReclaimedMember::position).collect(Collectors.toSet())), "the attempt still fences every member");

		var retired = ledger.abandonSource(ALICE);
		var reclaim = ledger.reclaim(ALICE);

		assertEquals(List.of(attempt), retired);
		assertTrue(ledger.abandonSource(ALICE).isEmpty(), "a retired attempt is not retired a second time");
		assertEquals(Set.of(WEST, EAST), reclaim.reclaimed().stream().map(ReclaimedMember::position)
			.collect(Collectors.toSet()));
		assertSame(INSTANCE, ledger.ownership(OVERWORLD, WEST).owner());
		assertSame(INSTANCE, ledger.ownership(OVERWORLD, EAST).owner());
	}

	@Test
	void aStoppedAttemptOfAVanishedSourceIsRetiredAndItsCancelReleased() {
		complete(offer(INSTANCE, ALICE, 100), READY, FINAL, 101);
		var stopped = offer(ALICE, BOB, 104);
		var ready = boundary(40, 20, 30);
		assertTrue(ledger.ready(stopped, BOB, ready, 104));
		assertTrue(ledger.requestStop(stopped, true, 104));
		assertTrue(ledger.sourceStopped(stopped, ALICE,
			new FinalState(stopAt(45), boundary(46, 21, 31), new UUID(0, 7)), 105));
		assertEquals(1, ledger.expire(114).size(), "the attempt expires into a cancel a gone source cannot confirm");
		assertEquals(Set.of(WEST, EAST), Set.copyOf(ledger.reclaim(ALICE).kept().stream()
			.map(ReclaimedMember::position).collect(Collectors.toSet())), "the unconfirmed cancel keeps the fence");

		var retired = ledger.abandonSource(ALICE);

		assertEquals(List.of(stopped), retired);
		assertTrue(ledger.abandonSource(ALICE).isEmpty(), "a released cancel is not released a second time");
		assertEquals(Set.of(WEST, EAST), ledger.reclaim(ALICE).reclaimed().stream()
			.map(ReclaimedMember::position).collect(Collectors.toSet()));
		assertSame(INSTANCE, ledger.ownership(OVERWORLD, WEST).owner());
	}

	@Test
	void abandonSourceLeavesAnAttemptThatOnlyNamesTheSessionAsDestination() {
		complete(offer(INSTANCE, BOB, 100), READY, FINAL, 101);
		var inbound = offer(BOB, ALICE, 104);

		assertTrue(ledger.abandonSource(ALICE).isEmpty(), "an inbound attempt is the offer timeout's to abort");
		assertEquals(BOB, ledger.ownership(OVERWORLD, WEST).owner(), "the live source keeps its chunks");
		assertTrue(ledger.abort(inbound).isPresent(), "the attempt is still live");
	}

	private void complete(Offer offer, Boundary ready, FinalState stopped, long tick) {
		assertTrue(ledger.ready(offer, offer.destination(), ready, tick));
		assertTrue(ledger.requestStop(offer, true, tick));
		assertTrue(ledger.sourceStopped(offer, offer.source(), stopped, tick + 1));
		assertTrue(ledger.destinationInstalled(offer, offer.destination(), stopped, tick + 2).isPresent());
	}
}
