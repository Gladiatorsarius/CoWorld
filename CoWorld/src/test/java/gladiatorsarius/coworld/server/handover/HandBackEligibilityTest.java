package gladiatorsarius.coworld.server.handover;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.handover.HandBackEligibility.Reason;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

class HandBackEligibilityTest {
	private static final Identifier WORLD = Identifier.withDefaultNamespace("overworld");
	private static final ChunkPos WEST = new ChunkPos(0, 0);
	private static final ChunkPos EAST = new ChunkPos(1, 0);
	private static final TransferUnit UNIT = new TransferUnit(WORLD, Set.of(WEST, EAST));
	private static final OwnershipLedger.SubServer ALICE = new OwnershipLedger.SubServer(new UUID(0, 1));
	private static final OwnershipLedger.SubServer BOB = new OwnershipLedger.SubServer(new UUID(0, 2));

	private final OwnershipLedger ledger = new OwnershipLedger(10);
	private final Map<ChunkPos, Boolean> occupied = new HashMap<>();
	private ChunkPos ownerChunk;

	@Test
	void aUnitStillCommittedToTheSourceAtItsGenerationIsEligible() {
		var offer = handBack();

		assertTrue(rule(Reason.ROUTINE).stillEligible(offer));
	}

	@Test
	void aMemberNoLongerCommittedToTheSourceRefusesTheStop() {
		var offer = handBack();
		commitToBob();

		assertFalse(rule(Reason.ROUTINE).stillEligible(offer));
	}

	@Test
	void anOccupiedMemberPinsARoutineHandBack() {
		var offer = handBack();
		occupied.put(EAST, true);
		ownerChunk = new ChunkPos(4, 4);

		assertFalse(rule(Reason.ROUTINE).stillEligible(offer));
	}

	@Test
	void theDistanceExceptionReleasesAnOccupiedMemberOnlyBeyondTheConfiguredDistance() {
		var offer = handBack();
		occupied.put(WEST, true);

		ownerChunk = new ChunkPos(12, 0);
		assertFalse(rule(Reason.ROUTINE).stillEligible(offer), "exactly the configured distance stays protected");

		ownerChunk = new ChunkPos(13, 0);
		assertTrue(rule(Reason.ROUTINE).stillEligible(offer));
	}

	@Test
	void theDistanceExceptionMeasuresEachAxisFromTheOwnersOwnChunk() {
		// A member away from the origin is what tells a difference from a sum: at x == 0 or z == 0 the two
		// readings of the same pair agree, so the guard's own arithmetic is only observable off the axes.
		var member = new ChunkPos(3, 4);
		var offer = handBack(new TransferUnit(WORLD, Set.of(member)));
		occupied.put(member, true);

		ownerChunk = new ChunkPos(15, 4);
		assertFalse(rule(Reason.ROUTINE).stillEligible(offer),
			"exactly the configured distance on x stays protected");

		ownerChunk = new ChunkPos(3, 16);
		assertFalse(rule(Reason.ROUTINE).stillEligible(offer),
			"exactly the configured distance on z stays protected");
	}

	@Test
	void aReleaseDistanceOfZeroIsRefused() {
		assertThrows(IllegalArgumentException.class,
			() -> new HandBackEligibility(ledger, facts(), Reason.ROUTINE, 0),
			"a zero distance would release nothing, so it is not a configuration this rule accepts");
	}

	@Test
	void aMemberTheAttemptRecordedNoGenerationForRefusesTheStop() {
		// The generation map is what the attempt recorded per member; a member missing from it cannot be compared,
		// and an uncomparable member is not one still committed to the source. The state has to be one where the
		// source really owns both members, or the ownership check on the other member refuses first and the arm
		// never decides anything.
		handBack();
		assertEquals(ALICE, ledger.ownership(WORLD, WEST).owner(), "the fixture must leave the members with the source");
		assertEquals(ALICE, ledger.ownership(WORLD, EAST).owner(), "the fixture must leave the members with the source");
		var partial = new OwnershipLedger.Offer(99L, UNIT, ALICE, OwnershipLedger.RealServer.INSTANCE,
			Map.of(WEST, ledger.ownership(WORLD, WEST).generation()), 100);

		assertFalse(rule(Reason.ROUTINE).stillEligible(partial));
	}

	@Test
	void anUnknownOwnerPositionRefusesRatherThanGuesses() {
		var offer = handBack();
		occupied.put(WEST, true);
		ownerChunk = null;

		assertFalse(rule(Reason.ROUTINE).stillEligible(offer));
	}

	@Test
	void aCleanShutdownMayMoveAnOccupiedMember() {
		var offer = handBack();
		occupied.put(WEST, true);
		ownerChunk = new ChunkPos(0, 0);

		assertTrue(rule(Reason.CLEAN_SHUTDOWN).stillEligible(offer));
	}

	@Test
	void anAttemptTheRealServerDidNotSourceIsRefused() {
		handBack();

		assertFalse(rule(Reason.CLEAN_SHUTDOWN).stillEligible(null));
	}


	@Test
	void anOfferTheRealServerSourcesIsNotAHandBackAndIsRefused() {
		// A claim offer can be sourced by the real server; a hand-back can only come from the child it moves
		// authority away from, so the rule must not answer for the other kind.
		var claim = ledger.offer(UNIT, OwnershipLedger.RealServer.INSTANCE, ALICE, 10).orElseThrow();

		assertFalse(rule(Reason.ROUTINE).stillEligible(claim));
	}

	private HandBackEligibility rule(Reason reason) {
		return new HandBackEligibility(ledger, facts(), reason, 12);
	}

	private HandBackEligibility.Facts facts() {
		return new HandBackEligibility.Facts() {
			@Override
			public ChunkPos ownerChunk(UUID sessionId, Identifier dimension) {
				return dimension.equals(WORLD) ? ownerChunk : null;
			}

			@Override
			public boolean unmoddedPlayerAt(Identifier dimension, ChunkPos chunk) {
				return dimension.equals(WORLD) && occupied.getOrDefault(chunk, false);
			}
		};
	}

	/** Commits the unit to ALICE and opens the hand-back attempt ALICE to the real server at tick 100. */
	private OwnershipLedger.Offer handBack() {
		return handBack(UNIT);
	}

	/** The same attempt for any unit, so a test can pick members off the axes. */
	private OwnershipLedger.Offer handBack(TransferUnit unit) {
		var out = ledger.offer(unit, OwnershipLedger.RealServer.INSTANCE, ALICE, 10).orElseThrow();
		var ready = new OwnershipLedger.Boundary(frontiers(unit, 30, 11));
		var stopped = new OwnershipLedger.FinalState(ticks(unit, 34L),
			new OwnershipLedger.Boundary(frontiers(unit, 35, 14)), new UUID(0, 3));
		assertTrue(ledger.ready(out, ALICE, ready, 10));
		assertTrue(ledger.requestStop(out, true, 10));
		assertTrue(ledger.sourceStopped(out, OwnershipLedger.RealServer.INSTANCE, stopped, 11));
		assertTrue(ledger.destinationInstalled(out, ALICE, stopped, 12).isPresent());
		return ledger.offer(unit, ALICE, OwnershipLedger.RealServer.INSTANCE, 100).orElseThrow();
	}

	private static Map<ChunkPos, OwnershipLedger.Frontier> frontiers(TransferUnit unit, long tick, long generation) {
		var out = new HashMap<ChunkPos, OwnershipLedger.Frontier>();
		for (var chunk : unit.chunks()) out.put(chunk, new OwnershipLedger.Frontier(tick, generation));
		return out;
	}

	private static Map<ChunkPos, Long> ticks(TransferUnit unit, long tick) {
		var out = new HashMap<ChunkPos, Long>();
		for (var chunk : unit.chunks()) out.put(chunk, tick);
		return out;
	}

	/** Moves both members to BOB, so the attempt's source no longer owns them. */
	private void commitToBob() {
		// The hand-back attempt reserves both members, so it is retired before another attempt can start.
		ledger.expire(110);
		var out = ledger.offer(UNIT, ALICE, BOB, 111).orElseThrow();
		var ready = new OwnershipLedger.Boundary(Map.of(WEST, new OwnershipLedger.Frontier(40, 20),
			EAST, new OwnershipLedger.Frontier(40, 20)));
		var stopped = new OwnershipLedger.FinalState(Map.of(WEST, 45L, EAST, 45L),
			new OwnershipLedger.Boundary(Map.of(WEST, new OwnershipLedger.Frontier(46, 21),
				EAST, new OwnershipLedger.Frontier(46, 21))), new UUID(0, 7));
		assertTrue(ledger.ready(out, BOB, ready, 111));
		assertTrue(ledger.requestStop(out, true, 111));
		assertTrue(ledger.sourceStopped(out, ALICE, stopped, 112));
		assertTrue(ledger.destinationInstalled(out, BOB, stopped, 113).isPresent());
	}
}
