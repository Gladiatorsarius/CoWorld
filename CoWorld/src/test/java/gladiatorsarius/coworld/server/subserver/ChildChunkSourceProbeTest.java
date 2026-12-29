package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.protocol.SnapshotPackets;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Proves a chunk question is held until its scan finishes, and released when it does.
 *
 * <p>The scanner reads a region file off the server thread, so the question is outstanding after it is asked. The key
 * that stops the same chunk being asked about twice has to live exactly as long as the scan: released when the scan is
 * queued, every tick queues another one for the same chunk; never released, the chunk answers "unknown" for ever and
 * is never asked about again. The seam holds the scan, so both ends are asserted here rather than inferred.
 */
class ChildChunkSourceProbeTest {
	private static final Identifier OVERWORLD = Identifier.withDefaultNamespace("overworld");
	private static final ChunkPos POSITION = new ChunkPos(3, 4);
	private static final CanonicalReader.Limits LIMITS =
		new CanonicalReader.Limits(SnapshotPackets.SNAPSHOT_LIMIT, 32, 4_000_000);

	@Test
	void aQuestionIsHeldUntilItsScanFinishes() {
		var scan = new CompletableFuture<Void>();
		var source = new ChildChunkSource(dimension -> null, (level, position) -> List.of(),
			new SubServerChunkRandoms(), LIMITS, (dimension, position, visitor) -> scan);

		assertEquals(ChildChunkHashes.Presence.UNKNOWN, source.exists(OVERWORLD, POSITION));
		assertEquals(1, source.asking(), "the question was released before its scan finished");

		scan.complete(null);
		assertEquals(0, source.asking(), "the question was never released");
	}

	@Test
	void aScanThatCompletesWithNoAnswerIsReleasedToo() {
		// The scanner runs no visitor for a chunk it never opens, so neither probe callback fires: the release has to
		// come from the scan's completion, not from the probe.
		var source = new ChildChunkSource(dimension -> null, (level, position) -> List.of(),
			new SubServerChunkRandoms(), LIMITS, (dimension, position, visitor) -> CompletableFuture.completedFuture(null));

		assertEquals(ChildChunkHashes.Presence.UNKNOWN, source.exists(OVERWORLD, POSITION));
		assertEquals(0, source.asking(), "a scan that answered nothing left its question held");
		assertEquals(ChildChunkHashes.Presence.UNKNOWN, source.exists(OVERWORLD, POSITION),
			"a chunk with no answer was never asked about again");
	}

	@Test
	void aChunkWithNoLevelIsAbsentAndNotHeld() {
		var source = new ChildChunkSource(dimension -> null, (level, position) -> List.of(),
			new SubServerChunkRandoms(), LIMITS, (dimension, position, visitor) -> null);

		assertEquals(ChildChunkHashes.Presence.ABSENT, source.exists(OVERWORLD, POSITION));
		assertEquals(0, source.asking(), "a question about a missing level was held");
	}
}
