package gladiatorsarius.coworld.server.handover;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

class LocalDestinationTest {
	private static final Identifier WORLD = Identifier.withDefaultNamespace("overworld");
	private static final ChunkPos WEST = new ChunkPos(-1, 3);
	private static final ChunkPos EAST = new ChunkPos(0, 3);
	private static final TransferUnit UNIT = new TransferUnit(WORLD, Set.of(WEST, EAST));
	private static final UUID SOURCE = new UUID(0, 1);
	private static final HandoverPackets.OwnerRef SESSION = new HandoverPackets.OwnerRef(SOURCE);

	private final List<CustomPacketPayload> sent = new ArrayList<>();
	private final LocalDestination destination = new LocalDestination(sent::add);

	@Test
	void anOfferAddressedToTheRealServerIsConsumedAndHeld() {
		assertTrue(destination.accept(offer(7, SESSION, HandoverPackets.OwnerRef.REAL_SERVER)));

		assertTrue(destination.holding(7));
		assertFalse(destination.ready(7));
		assertTrue(sent.isEmpty(), "holding an offer attests nothing");
	}

	@Test
	void anOfferForAnotherDestinationIsNotConsumed() {
		assertFalse(destination.accept(offer(7, HandoverPackets.OwnerRef.REAL_SERVER, SESSION)));
		assertFalse(destination.holding(7));
	}

	@Test
	void readinessIsSentOnceAfterTheStateIsInstalled() {
		destination.accept(offer(7, SESSION, HandoverPackets.OwnerRef.REAL_SERVER));

		assertTrue(destination.stateInstalled(7, boundary(40, 20)));
		assertFalse(destination.stateInstalled(7, boundary(41, 21)), "readiness is one attestation per attempt");

		assertEquals(1, sent.size());
		var ready = (HandoverPackets.Ready) sent.getFirst();
		assertEquals(7, ready.attemptId());
		assertEquals(boundary(40, 20), ready.installed());
	}

	@Test
	void aBoundaryThatDoesNotCoverTheUnitIsRefused() {
		destination.accept(offer(7, SESSION, HandoverPackets.OwnerRef.REAL_SERVER));

		assertFalse(destination.stateInstalled(7, new HandoverPackets.Boundary(Map.of(WEST,
			new HandoverPackets.Frontier(40, 20)))));
		assertTrue(sent.isEmpty());
	}

	@Test
	void installationIsAttestedOnlyAfterReadinessAndTheFinalState() {
		destination.accept(offer(7, SESSION, HandoverPackets.OwnerRef.REAL_SERVER));
		var finalState = finalState(45);
		destination.accept(new HandoverPackets.FinalMarker(7, finalState));

		assertFalse(destination.finalStateInstalled(7), "no readiness was given yet");
		assertTrue(destination.stateInstalled(7, boundary(40, 20)));

		assertTrue(destination.finalStateInstalled(7));

		assertEquals(2, sent.size());
		var installed = (HandoverPackets.Installed) sent.get(1);
		assertEquals(7, installed.attemptId());
		assertEquals(finalState, installed.state());
		assertFalse(destination.holding(7), "the attempt is done once installation is attested");
	}

	@Test
	void theRelayedFinalMarkerIsConsumedSoTheCoordinatorNeverReadsItAsTheSources() {
		destination.accept(offer(7, SESSION, HandoverPackets.OwnerRef.REAL_SERVER));

		assertTrue(destination.accept(new HandoverPackets.FinalMarker(7, finalState(45))));
		assertFalse(destination.accept(new HandoverPackets.FinalMarker(8, finalState(45))),
			"an attempt this destination does not hold stays the coordinator's");
	}

	@Test
	void aCommitOrAbortEndsTheAttempt() {
		destination.accept(offer(7, SESSION, HandoverPackets.OwnerRef.REAL_SERVER));
		destination.accept(offer(8, SESSION, HandoverPackets.OwnerRef.REAL_SERVER));

		assertTrue(destination.accept(new HandoverPackets.Commit(7, HandoverPackets.OwnerRef.REAL_SERVER, 2)));
		assertTrue(destination.accept(new HandoverPackets.Abort(8, true, null)));

		assertFalse(destination.holding(7));
		assertFalse(destination.holding(8));
		assertFalse(destination.accept(new HandoverPackets.Commit(9, HandoverPackets.OwnerRef.REAL_SERVER, 2)),
			"an attempt it does not hold is not consumed");
	}

	@Test
	void anUnknownAttemptAttestsNothing() {
		assertFalse(destination.stateInstalled(7, boundary(40, 20)));
		assertFalse(destination.finalStateInstalled(7));
		assertTrue(sent.isEmpty());
	}

	@Test
	void readinessWaitsForEveryMemberAndCarriesWhatEachOneReported() {
		destination.accept(offer(7, SESSION, HandoverPackets.OwnerRef.REAL_SERVER));

		assertFalse(destination.memberInstalled(7, WEST, new HandoverPackets.Frontier(40, 20)));
		assertTrue(sent.isEmpty(), "one member is not readiness for the unit");

		assertTrue(destination.memberInstalled(7, EAST, new HandoverPackets.Frontier(41, 21)));

		assertEquals(1, sent.size());
		var ready = (HandoverPackets.Ready) sent.getFirst();
		assertEquals(Map.of(WEST, new HandoverPackets.Frontier(40, 20), EAST, new HandoverPackets.Frontier(41, 21)),
			ready.installed().chunks());
	}

	@Test
	void installationWaitsForEveryMembersFinalState() {
		destination.accept(offer(7, SESSION, HandoverPackets.OwnerRef.REAL_SERVER));
		destination.memberInstalled(7, WEST, new HandoverPackets.Frontier(40, 20));
		destination.memberInstalled(7, EAST, new HandoverPackets.Frontier(40, 20));
		var finalState = finalState(45);
		destination.accept(new HandoverPackets.FinalMarker(7, finalState));

		assertFalse(destination.finalMemberInstalled(7, WEST));
		assertEquals(1, sent.size(), "readiness only so far");

		assertTrue(destination.finalMemberInstalled(7, EAST));

		assertEquals(2, sent.size());
		assertEquals(finalState, ((HandoverPackets.Installed) sent.get(1)).state());
		assertFalse(destination.holding(7));
	}

	@Test
	void aMemberWhoseLightIsStillQueuedIsNotInstalledAndAttestsNothing() {
		destination.accept(offer(7, SESSION, HandoverPackets.OwnerRef.REAL_SERVER));

		destination.memberWritten(7, WEST);

		assertEquals(Set.of(WEST), destination.awaitingVerification(7));
		assertEquals(Set.of(EAST), destination.pendingMembers(7), "a written member needs no second write");
		assertTrue(sent.isEmpty());
	}

	@Test
	void theUnitOfAHeldAttemptIsReadableAndEmptyForAnUnknownOne() {
		destination.accept(offer(7, SESSION, HandoverPackets.OwnerRef.REAL_SERVER));

		assertEquals(UNIT, destination.unit(7));
		assertNull(destination.unit(8));
		assertTrue(destination.pendingMembers(8).isEmpty());
		assertTrue(destination.awaitingVerification(8).isEmpty());
	}

	@Test
	void theInstallationIsAttestedOnceTheFinalStateIsHeldAndTheMembersMatchIt() {
		destination.accept(offer(7, SESSION, HandoverPackets.OwnerRef.REAL_SERVER));
		destination.memberInstalled(7, WEST, new HandoverPackets.Frontier(40, 20));
		destination.memberInstalled(7, EAST, new HandoverPackets.Frontier(40, 20));
		// The final state's boundary is the one the members were installed at.
		var finalState = new HandoverPackets.FinalState(Map.of(WEST, 45L, EAST, 45L), boundary(40, 20), new UUID(0, 9));
		destination.accept(new HandoverPackets.FinalMarker(7, finalState));

		assertTrue(destination.attestFinalWhereInstalled(7));

		assertEquals(2, sent.size());
		assertEquals(finalState, ((HandoverPackets.Installed) sent.get(1)).state());
	}

	@Test
	void aMemberInstalledBehindTheFinalStateIsNotCountedYet() {
		destination.accept(offer(7, SESSION, HandoverPackets.OwnerRef.REAL_SERVER));
		destination.memberInstalled(7, WEST, new HandoverPackets.Frontier(40, 20));
		destination.memberInstalled(7, EAST, new HandoverPackets.Frontier(40, 20));
		var finalState = finalState(45);
		destination.accept(new HandoverPackets.FinalMarker(7, finalState));

		assertFalse(destination.attestFinalWhereInstalled(7), "the members are behind the final state");
		assertEquals(1, sent.size(), "readiness only");
	}

	@Test
	void aMemberOutsideTheUnitIsIgnored() {
		destination.accept(offer(7, SESSION, HandoverPackets.OwnerRef.REAL_SERVER));

		assertFalse(destination.memberInstalled(7, new ChunkPos(40, 40), new HandoverPackets.Frontier(40, 20)));
		assertFalse(destination.finalMemberInstalled(7, new ChunkPos(40, 40)));
		assertTrue(sent.isEmpty());
	}

	@Test
	void clearingForgetsEveryHeldAttempt() {
		destination.accept(offer(7, SESSION, HandoverPackets.OwnerRef.REAL_SERVER));

		destination.clear();

		assertEquals(0, destination.held());
	}

	private static HandoverPackets.Offer offer(long attemptId, HandoverPackets.OwnerRef source,
			HandoverPackets.OwnerRef destination) {
		return new HandoverPackets.Offer(attemptId, UNIT, source, destination,
			Map.of(WEST, 1L, EAST, 1L));
	}

	private static HandoverPackets.Boundary boundary(long tick, long version) {
		return new HandoverPackets.Boundary(Map.of(WEST, new HandoverPackets.Frontier(tick, version),
			EAST, new HandoverPackets.Frontier(tick, version)));
	}

	private static HandoverPackets.FinalState finalState(long tick) {
		return new HandoverPackets.FinalState(Map.of(WEST, tick, EAST, tick), boundary(tick + 1, 21),
			new UUID(0, 9));
	}
}
