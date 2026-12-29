package gladiatorsarius.coworld.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;

import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.handover.LocalDestination;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

/**
 * The order one locally received handover payload is handled in. Both halves have been wrong in opposite directions: a
 * forget gated on the destination's answer leaked a committed attempt, and a settle that ran before the destination
 * took the marker never saw the stop tick. This pins the order the wiring depends on.
 */
class CoWorldServerLocalRouteTest {
	private static final Identifier WORLD = Identifier.withDefaultNamespace("overworld");
	private static final ChunkPos MEMBER = new ChunkPos(0, 3);
	private static final TransferUnit UNIT = new TransferUnit(WORLD, Set.of(MEMBER));
	private static final UUID SESSION = new UUID(0, 1);

	private final List<CustomPacketPayload> attested = new ArrayList<>();
	private final LocalDestination destination = new LocalDestination(attested::add);
	private final List<Long> forgotten = new ArrayList<>();
	private final List<Long> stopped = new ArrayList<>();
	private final List<CustomPacketPayload> toCoordinator = new ArrayList<>();

	@Test
	void theMarkerIsHeldBeforeTheSeamIsToldOfTheStop() {
		held(7);

		// The seam reads the stop tick out of the destination, so this is what it can see at the moment it is told.
		var seenAtStop = new ArrayList<OptionalLong>();
		route(new HandoverPackets.FinalMarker(7, finalState(45)), attemptId ->
			seenAtStop.add(destination.stoppedTick(attemptId, MEMBER)));

		assertEquals(List.of(7L), stopped, "the seam was told which attempt stopped");
		assertEquals(List.of(OptionalLong.of(45)), seenAtStop,
			"and the destination already held it when the seam was told, which is the whole order");
		assertTrue(toCoordinator.isEmpty(), "a marker the destination consumed is not the coordinator's");
	}

	@Test
	void aCommitIsForgottenEvenWhenTheDestinationNoLongerHoldsIt() {
		held(7);
		// The installation attestation drops the attempt from the destination before the commit arrives.
		assertTrue(destination.memberInstalled(7, MEMBER, new HandoverPackets.Frontier(45, 21)));
		assertTrue(destination.accept(new HandoverPackets.FinalMarker(7, finalState(45))));
		assertTrue(destination.finalMemberInstalled(7, MEMBER));
		assertFalse(destination.holding(7));

		route(new HandoverPackets.Commit(7, HandoverPackets.OwnerRef.REAL_SERVER, 2), attemptId -> { });

		assertEquals(List.of(7L), forgotten, "the commit still ended the attempt for the seam and the buffer");
	}

	@Test
	void aPayloadTheDestinationConsumedIsNotTheCoordinators() {
		held(7);

		assertTrue(route(new HandoverPackets.FinalMarker(7, finalState(45)), attemptId -> { }));

		assertTrue(toCoordinator.isEmpty());
	}

	@Test
	void aPayloadTheDestinationDidNotConsumeIsTheCoordinators() {
		// No attempt held: a marker for one is not the destination's to consume.
		assertFalse(route(new HandoverPackets.FinalMarker(9, finalState(45)), attemptId -> { }));

		assertEquals(1, toCoordinator.size());
		assertTrue(toCoordinator.getFirst() instanceof HandoverPackets.FinalMarker);
		assertTrue(forgotten.isEmpty(), "a marker forgets nothing");
	}

	private boolean route(HandoverPackets.FinalMarker marker, java.util.function.LongConsumer onStopped) {
		return CoWorldServer.routeLocal(marker, destination, forgotten::add, attemptId -> {
			stopped.add(attemptId);
			onStopped.accept(attemptId);
		}, toCoordinator::add);
	}

	private boolean route(HandoverPackets.Commit commit, java.util.function.LongConsumer onStopped) {
		return CoWorldServer.routeLocal(commit, destination, forgotten::add, attemptId -> {
			stopped.add(attemptId);
			onStopped.accept(attemptId);
		}, toCoordinator::add);
	}

	/** The destination holds the attempt, which every attestation requires. */
	private void held(long attemptId) {
		assertTrue(destination.accept(new HandoverPackets.Offer(attemptId, UNIT,
			new HandoverPackets.OwnerRef(SESSION), HandoverPackets.OwnerRef.REAL_SERVER, Map.of(MEMBER, 1L))));
	}

	private static HandoverPackets.FinalState finalState(long tick) {
		return new HandoverPackets.FinalState(Map.of(MEMBER, tick),
			new HandoverPackets.Boundary(Map.of(MEMBER, new HandoverPackets.Frontier(tick + 1, 21))),
			new UUID(0, 9));
	}
}
