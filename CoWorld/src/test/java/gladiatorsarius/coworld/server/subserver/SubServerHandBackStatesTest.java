package gladiatorsarius.coworld.server.subserver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.protocol.SnapshotRelay;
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
	private final List<Long> capturedGenerations = new ArrayList<>();
	private final List<byte[]> frames = new ArrayList<>();
	private final SubServerHandBackStates states = new SubServerHandBackStates(() -> SESSION,
		(dimension, chunk, completedTick, generation) -> {
			capturedTicks.add(completedTick);
			capturedGenerations.add(generation);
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

		assertEquals(1, states.stopped(stops.frozenAt(40L), 40L));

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
	void aPreparationStateIsCapturedAtTheTailItRunsAt() {
		assertTrue(states.offered(offer(HandoverPackets.OwnerRef.REAL_SERVER)));

		assertEquals(1, states.prepare(55L));

		assertEquals(List.of(55L), capturedTicks);
		assertEquals(55L, SnapshotRelay.payload(frames.getFirst()).completedTick(),
			"the preparation describes the tick it was taken at");
		assertEquals(List.of(GENERATION), capturedGenerations, "the generation is the one the offer recorded");
	}

	@Test
	void anOfferForAnotherDestinationIsNotTaken() {
		assertFalse(states.offered(offer(new HandoverPackets.OwnerRef(OTHER))));

		assertEquals(0, states.prepare(55L));
		assertTrue(frames.isEmpty());
	}

	@Test
	void aMemberWithoutAGenerationIsNotSent() {
		assertTrue(states.offered(new HandoverPackets.Offer(ATTEMPT, UNIT, new HandoverPackets.OwnerRef(SESSION),
			HandoverPackets.OwnerRef.REAL_SERVER, Map.of())));

		assertEquals(0, states.prepare(55L));

		assertTrue(capturedTicks.isEmpty(), "nothing is captured for a member this child was offered no generation for");
		assertTrue(frames.isEmpty());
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
