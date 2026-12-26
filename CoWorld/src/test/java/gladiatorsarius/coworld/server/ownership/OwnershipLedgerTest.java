package gladiatorsarius.coworld.server.ownership;

import static gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer.INSTANCE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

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
	private static final Boundary READY = new Boundary(30, Map.of(WEST, 11L, EAST, 20L));
	private static final FinalState FINAL = new FinalState(34, new Boundary(35, Map.of(WEST, 14L, EAST, 20L)), new UUID(0, 3));
	private static final Ownership SERVER_0 = new Ownership(INSTANCE, 0);
	private final OwnershipLedger ledger = new OwnershipLedger(10);

	@Test
	void exactAndOverlappingUnitsShareTheSameReservationButDimensionsDoNot() {
		offer(INSTANCE, ALICE, 100);

		assertTrue(ledger.offer(UNIT, INSTANCE, BOB, 100).isEmpty());
		assertTrue(ledger.offer(new TransferUnit(OVERWORLD, Set.of(WEST)), INSTANCE, BOB, 100).isEmpty());
		assertTrue(ledger.offer(new TransferUnit(NETHER, Set.of(WEST)), INSTANCE, BOB, 100).isPresent());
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
		assertFalse(ledger.sourceStopped(offer, INSTANCE, new FinalState(32, FINAL.boundary(), FINAL.stateId()), 103));
		assertFalse(ledger.sourceStopped(offer, INSTANCE, new FinalState(29, READY, FINAL.stateId()), 103));
		assertTrue(ledger.sourceStopped(offer, INSTANCE, FINAL, 103));
		assertFalse(ledger.sourceStopped(offer, INSTANCE, FINAL, 103));
		assertEquals(SERVER_0, ledger.ownership(OVERWORLD, WEST));
	}

	@Test
	void onlyExactFinalInstallCommitsTheWholeUnit() {
		var offer = offer(INSTANCE, ALICE, 100);
		stop(offer, 101);
		assertTrue(ledger.destinationInstalled(offer, ALICE, FINAL, 102).isEmpty());
		assertTrue(ledger.sourceStopped(offer, INSTANCE, FINAL, 102));

		assertTrue(ledger.destinationInstalled(offer, BOB, FINAL, 103).isEmpty());
		var differentState = new FinalState(34, FINAL.boundary(), new UUID(0, 99));
		assertTrue(ledger.destinationInstalled(offer, ALICE, differentState, 103).isEmpty());
		var differentVersion = new FinalState(34, new Boundary(35, Map.of(WEST, 13L, EAST, 20L)), FINAL.stateId());
		assertTrue(ledger.destinationInstalled(offer, ALICE, differentVersion, 103).isEmpty());
		assertEquals(SERVER_0, ledger.ownership(OVERWORLD, EAST));
		var commit = ledger.destinationInstalled(offer, ALICE, FINAL, 103).orElseThrow();
		assertEquals(36L, commit.nextLogicalTick());
		assertEquals(new Ownership(ALICE, 1), ledger.ownership(OVERWORLD, WEST));
		assertEquals(new Ownership(ALICE, 1), ledger.ownership(OVERWORLD, EAST));
		assertEquals(SERVER_0, ledger.ownership(NETHER, WEST));
		assertTrue(ledger.destinationInstalled(offer, ALICE, FINAL, 103).isEmpty());
		assertTrue(ledger.abort(offer).isEmpty());
	}

	@Test
	void readinessAndFinalRejectWrongMembershipAndRegressingVersions() {
		var offer = offer(INSTANCE, ALICE, 100);
		assertFalse(ledger.ready(offer, ALICE, new Boundary(30, Map.of(WEST, 11L)), 101));
		stop(offer, 101);

		var regressed = new FinalState(34, new Boundary(35, Map.of(WEST, 10L, EAST, 20L)), FINAL.stateId());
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
		var retry = offer(INSTANCE, ALICE, 102);

		assertNotEquals(offer.id(), retry.id());
		assertFalse(ledger.ready(offer, ALICE, READY, 103));
		assertFalse(ledger.sourceStopped(offer, INSTANCE, FINAL, 103));
		assertTrue(ledger.destinationInstalled(offer, ALICE, FINAL, 103).isEmpty());
		assertTrue(ledger.abort(offer).isEmpty());
		assertTrue(ledger.ready(retry, ALICE, READY, 103));
		assertEquals(SERVER_0, ledger.ownership(OVERWORLD, WEST));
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
		var remoteFinal = new FinalState(36, new Boundary(37, FINAL.boundary().versions()), new UUID(0, 4));
		complete(offer(ALICE, BOB, 104), FINAL.boundary(), remoteFinal, 105);
		assertEquals(new Ownership(BOB, 2), ledger.ownership(OVERWORLD, EAST));
		var serverFinal = new FinalState(38, new Boundary(39, FINAL.boundary().versions()), new UUID(0, 5));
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

	private Offer offer(Owner source, Owner destination, long tick) {
		return ledger.offer(UNIT, source, destination, tick).orElseThrow();
	}

	private void stop(Offer offer, long tick) {
		assertTrue(ledger.ready(offer, offer.destination(), READY, tick));
		assertTrue(ledger.requestStop(offer, true, tick));
	}

	private void complete(Offer offer, Boundary ready, FinalState stopped, long tick) {
		assertTrue(ledger.ready(offer, offer.destination(), ready, tick));
		assertTrue(ledger.requestStop(offer, true, tick));
		assertTrue(ledger.sourceStopped(offer, offer.source(), stopped, tick + 1));
		assertTrue(ledger.destinationInstalled(offer, offer.destination(), stopped, tick + 2).isPresent());
	}
}
