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
			new SubServerChunkRandoms(), new SubServerChunkDigests(), LIMITS, (dimension, position, visitor) -> scan);

		assertEquals(ChildChunkHashes.Presence.UNKNOWN, source.exists(OVERWORLD, POSITION));
		assertEquals(1, source.asking(), "the question was released before its scan finished");

		scan.complete(null);
		assertEquals(0, source.asking(), "the question was never released");
	}

	@Test
	void aScanThatRunsNoVisitorAnswersAbsentAndIsNotAskedAgain() {
		// The scanner runs no visitor for a chunk whose data is not there, so neither probe callback fires. That is the
		// answer visitEnd records for the same case, so the completion records it too: released without an answer, the
		// question would be asked again on the next tick, and on every tick after it.
		var scans = new java.util.concurrent.atomic.AtomicInteger();
		var source = new ChildChunkSource(dimension -> null, (level, position) -> List.of(),
			new SubServerChunkRandoms(), new SubServerChunkDigests(), LIMITS, (dimension, position, visitor) -> {
				scans.incrementAndGet();
				return CompletableFuture.completedFuture(null);
			});

		assertEquals(ChildChunkHashes.Presence.UNKNOWN, source.exists(OVERWORLD, POSITION));
		assertEquals(0, source.asking(), "a scan that answered nothing left its question held");
		assertEquals(ChildChunkHashes.Presence.ABSENT, source.exists(OVERWORLD, POSITION),
			"a chunk whose scan ran no visitor was not remembered as absent");
		assertEquals(1, scans.get(), "the chunk was probed again after its scan answered nothing");
	}

	@Test
	void aChunkWhosePartitionIsGoneIsAnsweredAbsentRatherThanHeld() {
		// The child's own world generates chunks as well as installing them, and a generated chunk has no random
		// partition, so no canonical digest can be produced for it. A chunk this child cannot hash is not one it can
		// answer for: the question is answered absent at once - the real server sends the chunk - instead of the chunk
		// being held until its window runs out and the reply carrying nothing at all.
		var source = new ChildChunkSource(dimension -> null, (level, position) -> List.of(),
			new SubServerChunkRandoms(), new SubServerChunkDigests(), LIMITS, (dimension, position, visitor) -> {
				visitor.visitRootEntry(net.minecraft.nbt.CompoundTag.TYPE);
				return CompletableFuture.completedFuture(null);
			});

		assertEquals(ChildChunkHashes.Presence.UNKNOWN, source.exists(OVERWORLD, POSITION));
		assertEquals(ChildChunkHashes.Presence.ABSENT, source.exists(OVERWORLD, POSITION),
			"a chunk with no random partition was reported as present");
	}

	@Test
	void aChunkWithNoLevelIsAbsentAndNotHeld() {
		var source = new ChildChunkSource(dimension -> null, (level, position) -> List.of(),
			new SubServerChunkRandoms(), new SubServerChunkDigests(), LIMITS, (dimension, position, visitor) -> null);

		assertEquals(ChildChunkHashes.Presence.ABSENT, source.exists(OVERWORLD, POSITION));
		assertEquals(0, source.asking(), "a question about a missing level was held");
	}

	/**
	 * A scan that never finishes answers absent once its window has passed. The question is what a rejoin's answer
	 * hangs on: run 52927617638 asked twenty times about sixty-four chunks and every one came back UNKNOWN, so the
	 * answer could never carry them and the client declared nothing.
	 */
	@Test
	void aScanThatNeverFinishesIsAnsweredAbsentOnceItsWindowHasPassed() {
		var scan = new java.util.concurrent.CompletableFuture<Void>();
		long[] now = {0L};
		var source = new ChildChunkSource(dimension -> null, (level, position) -> List.of(),
			new SubServerChunkRandoms(), new SubServerChunkDigests(), LIMITS, (dimension, position, visitor) -> scan,
			() -> now[0]);

		assertEquals(ChildChunkHashes.Presence.UNKNOWN, source.exists(OVERWORLD, POSITION));
		now[0] += ChildChunkSource.PROBE_TIMEOUT_NANOS;

		assertEquals(ChildChunkHashes.Presence.ABSENT, source.exists(OVERWORLD, POSITION));
		assertEquals(0, source.asking(), "the question stayed held after its window passed");
	}
}
