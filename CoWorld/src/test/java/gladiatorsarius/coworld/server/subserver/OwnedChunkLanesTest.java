package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OwnedChunkLanesTest {
	private static final Identifier DIMENSION = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final ChunkPos CHUNK_POS = new ChunkPos(4, 4);
	private static final ChunkHashComparer.ChunkKey CHUNK =
		new ChunkHashComparer.ChunkKey(DIMENSION, CHUNK_POS);
	private static final ChunkHashComparer.ChunkKey ELSEWHERE =
		new ChunkHashComparer.ChunkKey(DIMENSION, new ChunkPos(5, 4));
	private static final UUID SESSION = new UUID(0L, 101L);
	private static final UUID OTHER_SESSION = new UUID(0L, 102L);
	private static final long GENERATION = 7L;
	private static final long ATTEMPT = 3L;

	private static SubServerOwnership committed(long generation, UUID ownSession) {
		return committed(generation, ownSession, ownSession);
	}

	private static SubServerOwnership committed(long generation, UUID ownSession, UUID commitOwner) {
		var ownership = new SubServerOwnership(new SubServerOwnership.Tickets() {
			@Override public void retain(TransferUnit unit) { }

			@Override public void release(TransferUnit unit) { }
		});
		ownership.session(ownSession);
		var unit = new TransferUnit(DIMENSION, Set.of(CHUNK_POS));
		ownership.stopped(ATTEMPT, unit);
		ownership.committed(ATTEMPT, new gladiatorsarius.coworld.common.protocol.HandoverPackets.OwnerRef(commitOwner), generation);
		return ownership;
	}

	private static SubServerInputLane.WorldEdit edit() {
		return (chunk, update) -> { };
	}

	@Test
	void anOwnedChunkAtItsGenerationGetsALane() {
		var lanes = new OwnedChunkLanes(committed(GENERATION, SESSION), edit());

		var lane = lanes.laneFor(CHUNK, SESSION, GENERATION);

		assertTrue(lane.isPresent());
		assertEquals(CHUNK, lane.get().chunk());
	}

	@Test
	void aChunkThisChildDoesNotOwnGetsNoLane() {
		var lanes = new OwnedChunkLanes(committed(GENERATION, SESSION), edit());

		assertTrue(lanes.laneFor(ELSEWHERE, SESSION, GENERATION).isEmpty());
	}

	@Test
	void anotherSessionOrGenerationGetsNoLane() {
		var lanes = new OwnedChunkLanes(committed(GENERATION, SESSION), edit());

		assertTrue(lanes.laneFor(CHUNK, OTHER_SESSION, GENERATION).isEmpty());
		assertTrue(lanes.laneFor(CHUNK, SESSION, GENERATION + 1).isEmpty());
		assertTrue(lanes.laneFor(CHUNK, SESSION, GENERATION - 1).isEmpty());
	}

	@Test
	void aChildWithoutItsSessionGetsNoLane() {
		var ownership = new SubServerOwnership(new SubServerOwnership.Tickets() {
			@Override public void retain(TransferUnit unit) { }

			@Override public void release(TransferUnit unit) { }
		});
		var lanes = new OwnedChunkLanes(ownership, edit());

		assertTrue(lanes.laneFor(CHUNK, SESSION, GENERATION).isEmpty());
	}

	@Test
	void aUnitCommittedToAnotherSessionGetsNoLane() {
		var lanes = new OwnedChunkLanes(committed(GENERATION, SESSION, OTHER_SESSION), edit());

		assertTrue(lanes.laneFor(CHUNK, SESSION, GENERATION).isEmpty());
		assertTrue(lanes.laneFor(CHUNK, OTHER_SESSION, GENERATION).isEmpty());
	}

	@Test
	void refusesToWorkWithoutItsInputs() {
		assertThrows(NullPointerException.class,
			() -> new OwnedChunkLanes(null, edit()));
		assertThrows(NullPointerException.class,
			() -> new OwnedChunkLanes(committed(GENERATION, SESSION), null));
		var lanes = new OwnedChunkLanes(committed(GENERATION, SESSION), edit());
		assertThrows(NullPointerException.class, () -> lanes.laneFor(null, SESSION, GENERATION));
		assertThrows(NullPointerException.class, () -> lanes.laneFor(CHUNK, null, GENERATION));
	}
}
