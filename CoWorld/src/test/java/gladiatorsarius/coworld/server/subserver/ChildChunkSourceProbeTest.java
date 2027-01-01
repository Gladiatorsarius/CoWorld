package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.RngCapture;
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

	private static RngCapture.PartitionState state() {
		var draws = new net.minecraft.nbt.CompoundTag();
		draws.putString("kind", RngCapture.State.LEGACY);
		draws.putLong("seed", 7L);
		draws.putByte("have_next_next_gaussian", (byte) 0);
		draws.putDouble("next_next_gaussian", 0.0);
		draws.putInt("position_state", 0);
		return RngCapture.PartitionState.read(draws);
	}

	@Test
	void aChunkTheChildInstalledAndVerifiedIsAnsweredFromItsOwnWorld() {
		// The files cannot answer for a child that has not saved yet, and a child asked about its world one second after
		// it started has nothing there: run 53147338590 asked about 64 chunks and every one came back unknown, so the
		// answer carried nothing. A chunk this child installed and verified is one it can still produce, so it is
		// answered from the world it holds rather than from the files it has not written.
		var scans = new java.util.concurrent.atomic.AtomicInteger();
		var randoms = new SubServerChunkRandoms();
		randoms.adopt(OVERWORLD, POSITION, state());
		var source = new ChildChunkSource(dimension -> null, (level, position) -> List.of(), randoms,
			(dimension, position) -> true, LIMITS, (dimension, position, visitor) -> {
				scans.incrementAndGet();
				return CompletableFuture.completedFuture(null);
			});

		assertEquals(ChildChunkHashes.Presence.PRESENT, source.exists(OVERWORLD, POSITION));
		assertEquals(0, scans.get(), "a chunk the child installed was asked of the files anyway");
	}

	@Test
	void aChunkTheChildDidNotInstallIsStillAskedOfTheFiles() {
		var scans = new java.util.concurrent.atomic.AtomicInteger();
		var randoms = new SubServerChunkRandoms();
		randoms.adopt(OVERWORLD, POSITION, state());
		var source = new ChildChunkSource(dimension -> null, (level, position) -> List.of(), randoms,
			(dimension, position) -> false, LIMITS, (dimension, position, visitor) -> {
				scans.incrementAndGet();
				return new CompletableFuture<>();
			});

		assertEquals(ChildChunkHashes.Presence.UNKNOWN, source.exists(OVERWORLD, POSITION));
		assertEquals(1, scans.get(), "a chunk the child did not install was never asked of the files");
	}

	@Test
	void anInstalledChunkWithoutItsPartitionIsNotAnswerable() {
		// The partition is what makes the digest reproducible: a chunk the child generated itself has none, and a digest
		// of it would describe terrain the real server never had. The installed anchor alone is not enough to answer.
		var randoms = new SubServerChunkRandoms();
		var source = new ChildChunkSource(dimension -> null, (level, position) -> List.of(), randoms,
			(dimension, position) -> true, LIMITS,
			(dimension, position, visitor) -> CompletableFuture.completedFuture(null));

		assertEquals(ChildChunkHashes.Presence.ABSENT, source.exists(OVERWORLD, POSITION));
	}

	@Test
	void aChunkForgottenAndThenVerifiedIsNotAnsweredFromTheStaleRecord() {
		// forget() records a chunk absent so the question does not wait on it for ever. A chunk installed and verified
		// afterwards must not keep answering from that record: the anchor is the newer fact, and a stale absent is a
		// false negative that costs the reuse the whole answer exists to find.
		var randoms = new SubServerChunkRandoms();
		var verified = new java.util.concurrent.atomic.AtomicBoolean();
		var source = new ChildChunkSource(dimension -> null, (level, position) -> List.of(), randoms,
			(dimension, position) -> verified.get(), LIMITS,
			(dimension, position, visitor) -> new CompletableFuture<>());

		assertEquals(ChildChunkHashes.Presence.UNKNOWN, source.exists(OVERWORLD, POSITION));
		source.forget(OVERWORLD, POSITION);
		assertEquals(ChildChunkHashes.Presence.ABSENT, source.exists(OVERWORLD, POSITION),
			"a forgotten chunk answers absent while nothing has verified it");

		verified.set(true);
		randoms.adopt(OVERWORLD, POSITION, state());

		assertEquals(ChildChunkHashes.Presence.PRESENT, source.exists(OVERWORLD, POSITION),
			"a chunk verified after it was forgotten still answered from the stale absent record");
	}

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
	void aScanThatRunsNoVisitorAnswersAbsentAndIsNotAskedAgain() {
		// The scanner runs no visitor for a chunk whose data is not there, so neither probe callback fires. That is the
		// answer visitEnd records for the same case, so the completion records it too: released without an answer, the
		// question would be asked again on the next tick, and on every tick after it.
		var scans = new java.util.concurrent.atomic.AtomicInteger();
		var source = new ChildChunkSource(dimension -> null, (level, position) -> List.of(),
			new SubServerChunkRandoms(), LIMITS, (dimension, position, visitor) -> {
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
			new SubServerChunkRandoms(), LIMITS, (dimension, position, visitor) -> {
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
			new SubServerChunkRandoms(), LIMITS, (dimension, position, visitor) -> null);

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
			new SubServerChunkRandoms(), LIMITS, (dimension, position, visitor) -> scan, () -> now[0]);

		assertEquals(ChildChunkHashes.Presence.UNKNOWN, source.exists(OVERWORLD, POSITION));
		now[0] += ChildChunkSource.PROBE_TIMEOUT_NANOS;

		assertEquals(ChildChunkHashes.Presence.ABSENT, source.exists(OVERWORLD, POSITION));
		assertEquals(0, source.asking(), "the question stayed held after its window passed");
	}
}
