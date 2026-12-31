package gladiatorsarius.coworld.server.subserver;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.protocol.PartAssemblies;
import gladiatorsarius.coworld.common.protocol.SnapshotPackets;
import gladiatorsarius.coworld.common.protocol.SnapshotParts;
import gladiatorsarius.coworld.common.protocol.SnapshotRelay;
import gladiatorsarius.coworld.common.protocol.SubServerLink;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

/**
 * The child's hand-back states without a server: what tick each one is captured at, and what the wire says about it.
 *
 * <p>The first assertion is the one the receiving side depends on: the installation state is captured at the completed
 * tick the stop named, never at the stopped boundary one tick past it. A state captured at the boundary would name a
 * tick the marker cannot describe, and the seam that installs it would attest a state nothing compared.
 */
class SubServerHandBackStatesTest {
	private static final Identifier WORLD = Identifier.parse("minecraft:overworld");
	private static final ChunkPos CHUNK = new ChunkPos(2, 3);
	private static final ChunkHashComparer.ChunkKey KEY = new ChunkHashComparer.ChunkKey(WORLD, CHUNK);
	private static final TransferUnit UNIT = new TransferUnit(WORLD, Set.of(CHUNK));
	private static final UUID SESSION = new UUID(0L, 0xC0FFEEL);
	private static final UUID OTHER = new UUID(0L, 0xBEEFL);
	private static final long ATTEMPT = 7L;
	private static final long GENERATION = 3L;
	private static final long VERSION = 21L;

	private final List<Long> capturedTicks = new ArrayList<>();
	/** How many captures this test's child refuses before it answers, per chunk, so a refusal is provable. */
	private final java.util.Map<ChunkPos, Integer> refusals = new java.util.HashMap<>();
	private final List<byte[]> frames = new ArrayList<>();
	private final SubServerHandBackStates states = new SubServerHandBackStates(() -> SESSION,
		(dimension, chunk, completedTick) -> {
			capturedTicks.add(completedTick);
			Integer left = refusals.get(chunk);
			if (left != null && left > 0) {
				refusals.put(chunk, left - 1);
				return null;
			}
			return new SubServerHandBackStates.State(new byte[]{1, 2, 3}, VERSION);
		},
		frame -> {
			frames.add(frame);
			return true;
		});

	@Test
	void aStopStateIsCapturedAtTheStopTickNotTheBoundaryOnePastIt() {
		var versions = new SubServerChunkVersions();
		assertTrue(versions.anchor(WORLD, CHUNK, 39L, 20L));
		var stops = new SubServerStops();
		assertEquals(SubServerStops.Admission.NEW, stops.stop(ATTEMPT, UNIT));
		// The member reached tick 40 and its cycles advertised it; the reply's boundary is one past it.
		assertEquals(1, stops.capture((dimension, position) -> Optional.of(
			new SubServerChunkVersions.Boundary(40L, VERSION)), versions::installedAnchor, channel(), 40L));
		assertTrue(states.offered(offer(HandoverPackets.OwnerRef.REAL_SERVER)));

		assertEquals(1, states.stopped(stops.frozenAt(40L)));

		assertEquals(List.of(40L), capturedTicks, "the state names the stop tick, not the boundary one past it");
		assertEquals(1, frames.size());
		var snapshot = SnapshotRelay.payload(frames.getFirst());
		assertEquals(40L, snapshot.completedTick());
		assertEquals(VERSION, snapshot.version());
		assertEquals(GENERATION, snapshot.generation());
		assertEquals(SESSION, snapshot.sessionId());
		assertEquals(CHUNK, new ChunkPos(snapshot.x(), snapshot.z()));
	}

	@Test
	void aStopAfterAPreparationStillHasItsGenerations() {
		assertTrue(states.offered(offer(HandoverPackets.OwnerRef.REAL_SERVER)));
		assertEquals(1, states.prepare(55L), "the preparation goes out while the child ticks");
		assertEquals(1, frames.size());

		// The ordinary path: the stop only comes after readiness, so the unit's preparation is already complete.
		var versions = new SubServerChunkVersions();
		assertTrue(versions.anchor(WORLD, CHUNK, 58L, 20L));
		var stops = new SubServerStops();
		assertEquals(SubServerStops.Admission.NEW, stops.stop(ATTEMPT, UNIT));
		assertEquals(1, stops.capture((dimension, position) -> Optional.of(
			new SubServerChunkVersions.Boundary(59L, VERSION)), versions::installedAnchor, channel(), 59L));

		assertEquals(1, states.stopped(stops.frozenAt(59L)), "the state at the stop tick still goes out");
		assertEquals(2, frames.size());
		var stop = SnapshotRelay.payload(frames.get(1));
		assertEquals(59L, stop.completedTick(), "captured at the stop tick");
		assertEquals(GENERATION, stop.generation(), "at the generation the offer recorded");
		assertEquals(0, states.prepare(60L), "and nothing is prepared for the unit again");
	}

	@Test
	void aStateTooLargeForOneFrameTravelsAsPartsThatReassemble() {
		byte[] state = new byte[SubServerLink.MAX_FRAME_BYTES + 4096];
		for (int index = 0; index < state.length; index++) state[index] = (byte) (index * 31);
		var parts = new ArrayList<byte[]>();
		var big = new SubServerHandBackStates(() -> SESSION,
			(dimension, chunk, completedTick) -> new SubServerHandBackStates.State(state, VERSION),
			frame -> {
				parts.add(frame);
				return true;
			});
		assertTrue(big.offered(offer(HandoverPackets.OwnerRef.REAL_SERVER)));

		assertEquals(1, big.prepare(55L), "a state the link cannot hold still goes out");

		assertTrue(parts.size() > 1, "a state too large for one frame travels as parts");
		var assembler = new SnapshotParts.Assembler(60_000_000_000L, System::nanoTime);
		SnapshotPackets.Snapshot completed = null;
		for (var frame : parts) {
			assertTrue(SnapshotRelay.isStatePartFrame(frame), "every frame of a split state is a state part");
			var part = SnapshotRelay.statePartPayload(frame);
			assertEquals(parts.size(), part.total(), "every part names the whole set");
			assertEquals(55L, part.completedTick(), "every part names the boundary the state was captured at");
			assertEquals(VERSION, part.version());
			assertEquals(GENERATION, part.generation(), "every part names the generation the offer recorded");
			var result = assembler.accept(part);
			if (result.outcome() == PartAssemblies.Outcome.COMPLETE) completed = result.snapshot();
		}

		assertNotNull(completed, "the parts reassemble into the state that was captured");
		assertEquals(55L, completed.completedTick());
		assertEquals(VERSION, completed.version());
		assertEquals(GENERATION, completed.generation());
		assertArrayEquals(state, completed.canonical(), "no part of the state is lost or reordered");
	}

	@Test
	void aPartStreamThatStopsHalfwayLeavesTheMemberUnsent() {
		byte[] state = new byte[SubServerLink.MAX_FRAME_BYTES + 4096];
		var sent = new ArrayList<byte[]>();
		var parts = new int[] {0};
		var big = new SubServerHandBackStates(() -> SESSION,
			(dimension, chunk, completedTick) -> new SubServerHandBackStates.State(state, VERSION),
			frame -> {
				// The third part never reaches the link, so the set the real server holds stays incomplete.
				if (++parts[0] == 3) return false;
				sent.add(frame);
				return true;
			});
		assertTrue(big.offered(offer(HandoverPackets.OwnerRef.REAL_SERVER)));

		assertEquals(0, big.prepare(55L), "a set that stopped halfway is not a member sent");
		assertEquals(2, sent.size());

		assertEquals(1, big.prepare(56L), "the next tail asks again and the whole state goes out");
		assertTrue(sent.size() > 2);
	}

	@Test
	void aPreparationStateIsCapturedAtTheTailItRunsAt() {
		assertTrue(states.offered(offer(HandoverPackets.OwnerRef.REAL_SERVER)));

		assertEquals(1, states.prepare(55L));

		assertEquals(List.of(55L), capturedTicks);
		assertEquals(55L, SnapshotRelay.payload(frames.getFirst()).completedTick(),
			"the preparation describes the tick it was taken at");
		assertEquals(GENERATION, SnapshotRelay.payload(frames.getFirst()).generation(),
			"the generation is the one the offer recorded");
	}

	@Test
	void anOfferForAnotherDestinationIsNotTaken() {
		assertFalse(states.offered(offer(new HandoverPackets.OwnerRef(OTHER))));

		assertEquals(0, states.prepare(55L));
		assertTrue(frames.isEmpty());
	}

	@Test
	void aRefusedCaptureIsAskedAgainAtTheNextTail() {
		refusals.put(CHUNK, 1);
		assertTrue(states.offered(offer(HandoverPackets.OwnerRef.REAL_SERVER)));

		assertEquals(0, states.prepare(55L), "the light gate was busy, so nothing was sent");
		assertTrue(frames.isEmpty());
		assertEquals(1, states.prepare(56L), "the next tail asks again and the state goes out");
		assertEquals(List.of(55L, 56L), capturedTicks);
		assertEquals(56L, SnapshotRelay.payload(frames.getFirst()).completedTick(),
			"the state describes the tick that captured it");
	}

	@Test
	void aMemberAlreadySentIsNotSentAgain() {
		assertTrue(states.offered(offer(HandoverPackets.OwnerRef.REAL_SERVER)));

		assertEquals(1, states.prepare(55L));
		assertEquals(0, states.prepare(56L), "a completed preparation leaves the queue");
		assertEquals(1, frames.size());
	}

	@Test
	void aMemberThatKeepsRefusingKeepsTheAttemptQueued() {
		refusals.put(CHUNK, 3);
		assertTrue(states.offered(offer(HandoverPackets.OwnerRef.REAL_SERVER)));

		for (int tail = 0; tail < 3; tail++) {
			assertEquals(0, states.prepare(55L + tail), "the attempt stays queued while the capture refuses");
		}
		assertEquals(1, states.prepare(60L), "and goes out once the capture answers");

		assertTrue(frames.size() == 1);
	}

	@Test
	void forgettingAnAttemptDropsItsPreparation() {
		assertTrue(states.offered(offer(HandoverPackets.OwnerRef.REAL_SERVER)));

		states.forget(ATTEMPT);

		assertEquals(0, states.prepare(55L));
		assertTrue(frames.isEmpty());
	}

	/** A channel with no lane for the member: the reply travels without bookkeeping, which is all this test needs. */
	private static SubServerInputChannel channel() {
		return new SubServerInputChannel(new SubServerInputChannel.Lanes() {
			@Override
			public Optional<SubServerInputLane> laneFor(ChunkHashComparer.ChunkKey chunk, UUID ownerSession,
					long generation) {
				return Optional.empty();
			}

			@Override
			public boolean owns(ChunkHashComparer.ChunkKey chunk, UUID ownerSession, long generation) {
				return chunk.equals(KEY) && SESSION.equals(ownerSession) && generation == GENERATION;
			}
		});
	}

	private static HandoverPackets.Offer offer(HandoverPackets.OwnerRef destination) {
		return new HandoverPackets.Offer(ATTEMPT, UNIT, new HandoverPackets.OwnerRef(SESSION), destination,
			Map.of(CHUNK, GENERATION));
	}
}
