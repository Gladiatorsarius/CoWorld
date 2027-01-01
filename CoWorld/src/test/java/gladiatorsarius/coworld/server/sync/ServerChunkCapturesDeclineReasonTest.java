package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A declined capture says why it declined.
 *
 * <p>A caller that reports the answer instead of acting on it - a game test, or a lane that logs what a unit did - has
 * only the {@code Captured} it was handed. Without the reason the best it can say is "no value present", which cannot
 * tell a chunk that is not loaded from a level handling a tick, a chunk outside scheduled dispatch or light the engine
 * has not published.
 */
class ServerChunkCapturesDeclineReasonTest {
	private static final Identifier DIMENSION = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final ChunkHashComparer.ChunkKey CHUNK = new ChunkHashComparer.ChunkKey(DIMENSION, new ChunkPos(4, 5));
	private static final ChunkSnapshotSender.Boundary BOUNDARY = new ChunkSnapshotSender.Boundary(100L, 1L, 0L);
	private static final CanonicalReader.Limits LIMITS = CanonicalReader.SNAPSHOT_LIMITS;

	@Test
	void aMissingLevelDeclinesWithItsReason() {
		var captures = new ServerChunkCaptures(dimension -> null, (level, position) -> List.of(),
			new ServerChunkRandoms(ignored -> {
				throw new AssertionError("a declined capture reads no random partition");
			}), LIMITS);

		var captured = captures.capture(CHUNK, BOUNDARY);

		assertTrue(captured.bytes().isEmpty(), "no level, no bytes");
		assertFalse(captured.spent(), "nothing was read, so the tick's capture may be given back");
		assertEquals(Optional.of("level missing"), captured.declinedBecause(),
			"the reason travels with the answer instead of being left in a log line");
	}

	@Test
	void aDeclineWithNothingRecordedSaysNothing() {
		var captured = ChunkSnapshotSender.Captures.Captured.declined(true);

		assertTrue(captured.declinedBecause().isEmpty());
		assertTrue(captured.spent(), "an attempt that read the chunk keeps the tick's budget spent");
	}

	@Test
	void aCaptureThatProducedBytesCarriesNoReason() {
		var captured = ChunkSnapshotSender.Captures.Captured.of(new byte[] {1, 2});

		assertArrayEquals(new byte[] {1, 2}, captured.bytes().orElseThrow());
		assertTrue(captured.declinedBecause().isEmpty(), "a capture that answered has no refusal to explain");
	}
}
