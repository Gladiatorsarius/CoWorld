package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.syncorder.BackgroundSyncQueue;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChunkSnapshotSenderTest {
	private static final Identifier DIMENSION = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final UUID SESSION = new UUID(0L, 121L);
	private static final ChunkPos OWNED = new ChunkPos(1, 1);
	private static final ChunkPos VIEWED = new ChunkPos(9, 9);
	private static final BackgroundSyncQueue.PlayerSample SAMPLE =
		new BackgroundSyncQueue.PlayerSample(10L, DIMENSION, 0.0, 0.0, false);

	private static ChunkSnapshotSender.Boundary boundary(long generation) {
		return new ChunkSnapshotSender.Boundary(10L, 3L, generation);
	}

	private static ChunkSnapshotSender sender(ChunkSnapshotSender.Boundaries boundaries,
			ChunkSnapshotSender.Captures captures) {
		return new ChunkSnapshotSender(boundaries, captures);
	}

	@Test
	void theOwnershipChunkIsSentBeforeTheViewChunk() {
		var order = new java.util.ArrayList<ChunkHashComparer.ChunkKey>();
		var sender = sender(
			chunk -> Optional.of(boundary(0L)),
			(chunk, at) -> {
				order.add(chunk);
				return Optional.of(new byte[]{1, 2, 3});
			});

		var first = sender.next(SESSION, null, SAMPLE, List.of(OWNED), List.of(VIEWED), Map.of());
		var second = sender.next(SESSION, null, SAMPLE, List.of(OWNED), List.of(VIEWED), Map.of());

		assertEquals(new ChunkHashComparer.ChunkKey(DIMENSION, OWNED),
			new ChunkHashComparer.ChunkKey(first.orElseThrow().dimension(),
				new ChunkPos(first.orElseThrow().x(), first.orElseThrow().z())));
		assertEquals(new ChunkHashComparer.ChunkKey(DIMENSION, VIEWED),
			new ChunkHashComparer.ChunkKey(second.orElseThrow().dimension(),
				new ChunkPos(second.orElseThrow().x(), second.orElseThrow().z())));
		assertEquals(2, order.size());
	}

	@Test
	void thePacketCarriesTheBoundaryTheRealServerStates() {
		var sender = sender(chunk -> Optional.of(boundary(4L)), (chunk, at) -> Optional.of(new byte[]{7, 8}));

		var snapshot = sender.next(SESSION, null, SAMPLE, List.of(OWNED), List.of(), Map.of()).orElseThrow();

		assertEquals(SESSION, snapshot.sessionId());
		assertEquals(DIMENSION, snapshot.dimension());
		assertEquals(OWNED.x(), snapshot.x());
		assertEquals(OWNED.z(), snapshot.z());
		assertEquals(10L, snapshot.completedTick());
		assertEquals(3L, snapshot.version());
		assertEquals(4L, snapshot.generation());
		assertEquals(2, snapshot.canonical().length);
	}

	@Test
	void aChunkWhoseBoundaryCannotBeStatedIsNotSent() {
		var sender = sender(chunk -> Optional.empty(), (chunk, at) -> Optional.of(new byte[]{1}));

		assertTrue(sender.next(SESSION, null, SAMPLE, List.of(OWNED), List.of(), Map.of()).isEmpty());
	}

	@Test
	void aChunkThatCannotBeCapturedIsNotSent() {
		var sender = sender(chunk -> Optional.of(boundary(0L)), (chunk, at) -> Optional.empty());

		assertTrue(sender.next(SESSION, null, SAMPLE, List.of(OWNED), List.of(), Map.of()).isEmpty());
	}

	@Test
	void aRefusedChunkDoesNotBlockTheNextOne() {
		var sender = sender(chunk -> Optional.of(boundary(0L)),
			(chunk, at) -> chunk.position().equals(OWNED) ? Optional.empty() : Optional.of(new byte[]{1}));

		assertTrue(sender.next(SESSION, null, SAMPLE, List.of(OWNED), List.of(VIEWED), Map.of()).isEmpty());
		var next = sender.next(SESSION, null, SAMPLE, List.of(OWNED), List.of(VIEWED), Map.of());

		assertEquals(VIEWED.x(), next.orElseThrow().x());
	}

	@Test
	void aSessionWithNothingPendingSendsNothing() {
		var sender = sender(chunk -> Optional.of(boundary(0L)), (chunk, at) -> Optional.of(new byte[]{1}));

		assertTrue(sender.next(SESSION, null, SAMPLE, List.of(), List.of(), Map.of()).isEmpty());
		assertEquals(1, sender.sessionCount());
	}

	@Test
	void retiringASessionDropsItsQueue() {
		var sender = sender(chunk -> Optional.of(boundary(0L)), (chunk, at) -> Optional.of(new byte[]{1}));
		sender.next(SESSION, null, SAMPLE, List.of(OWNED), List.of(), Map.of());

		sender.retire(SESSION);

		assertEquals(0, sender.sessionCount());
		assertTrue(sender.next(SESSION, null, SAMPLE, List.of(), List.of(), Map.of()).isEmpty());
	}

	@Test
	void eachSessionIsPlannedSeparately() {
		var sender = sender(chunk -> Optional.of(boundary(0L)), (chunk, at) -> Optional.of(new byte[]{1}));
		UUID other = new UUID(0L, 122L);

		sender.next(SESSION, null, SAMPLE, List.of(OWNED), List.of(), Map.of());
		sender.next(other, null, SAMPLE, List.of(OWNED), List.of(), Map.of());

		assertEquals(2, sender.sessionCount());
	}

	@Test
	void aBackgroundChunkIsSentAfterOwnershipAndView() {
		var order = new java.util.ArrayList<ChunkPos>();
		var sender = sender(chunk -> Optional.of(boundary(0L)),
			(chunk, at) -> {
				order.add(chunk.position());
				return Optional.of(new byte[]{1});
			});
		Map<Identifier, List<ChunkPos>> background = new HashMap<>();
		background.put(DIMENSION, List.of(new ChunkPos(20, 20)));

		sender.next(SESSION, null, SAMPLE, List.of(OWNED), List.of(VIEWED), background);
		sender.next(SESSION, null, SAMPLE, List.of(OWNED), List.of(VIEWED), background);
		sender.next(SESSION, null, SAMPLE, List.of(OWNED), List.of(VIEWED), background);

		assertEquals(List.of(OWNED, VIEWED, new ChunkPos(20, 20)), order);
	}

	@Test
	void refusesToWorkWithoutItsInputs() {
		assertThrows(NullPointerException.class, () -> new ChunkSnapshotSender(null,
			(chunk, at) -> Optional.of(new byte[]{1})));
		assertThrows(NullPointerException.class, () -> new ChunkSnapshotSender(chunk -> Optional.empty(), null));
		var sender = sender(chunk -> Optional.of(boundary(0L)), (chunk, at) -> Optional.of(new byte[]{1}));
		assertThrows(NullPointerException.class,
			() -> sender.next(null, null, SAMPLE, List.of(), List.of(), Map.of()));
		assertThrows(NullPointerException.class,
			() -> sender.next(SESSION, null, null, List.of(), List.of(), Map.of()));
		assertThrows(NullPointerException.class, () -> sender.retire(null));
	}

	@Test
	void aNegativeBoundaryIsRefused() {
		assertThrows(IllegalArgumentException.class, () -> new ChunkSnapshotSender.Boundary(-1L, 0L, 0L));
		assertThrows(IllegalArgumentException.class, () -> new ChunkSnapshotSender.Boundary(0L, -1L, 0L));
		assertThrows(IllegalArgumentException.class, () -> new ChunkSnapshotSender.Boundary(0L, 0L, -1L));
	}
}
