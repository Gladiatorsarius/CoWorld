package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.gametest.support.TickProbe;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.sync.ChunkSnapshotSender;
import gladiatorsarius.coworld.server.sync.ServerChunkCaptures;
import gladiatorsarius.coworld.server.sync.ServerChunkRandoms;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StreamTagVisitor;
import net.minecraft.nbt.TagType;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

/**
 * What a child may hold for a rejoin question, against a live level.
 *
 * <p>The child answers a rejoin question only for a chunk whose content it can reproduce exactly, and the two things
 * that decides cannot be reached from a unit test: whether the canonical capture runs on a chunk that is loaded but
 * never ticks, and whether asking the region file about a chunk that is not there creates it.
 *
 * <p>Both cases therefore do their work inside the end-of-tick event, which is the boundary the capture applies at.
 */
public final class HeldChunkCaptureGameTest {
	private static final CanonicalReader.Limits LIMITS = new CanonicalReader.Limits(16 * 1024 * 1024, 32, 4_000_000);
	/**
	 * How long each case may take. A held chunk has to generate and load before it can be captured, and the default
	 * twenty ticks is a limit on the structure's setup, not on a chunk that is being loaded for the first time.
	 */
	private static final int VERDICT_TICKS = 200;

	/**
	 * The hold a child takes on a chunk it means to hash: it loads the chunk and keeps it resident, and it does not
	 * simulate it, so the content being hashed cannot change under the capture.
	 */
	private static final TicketType HOLD = new TicketType(TicketType.NO_TIMEOUT, TicketType.FLAG_LOADING);

	private static RngCapture.PartitionState seed(long value) {
		var draws = new CompoundTag();
		draws.putString("kind", RngCapture.State.LEGACY);
		draws.putLong("seed", value);
		draws.putByte("have_next_next_gaussian", (byte) 0);
		draws.putDouble("next_next_gaussian", 0.0);
		draws.putInt("position_state", 0);
		return RngCapture.PartitionState.read(draws);
	}

	@GameTest(maxTicks = VERDICT_TICKS)
	public void aChunkHeldWithoutTickingCapturesTheSameBytesTwice(GameTestHelper helper) {
		var origin = helper.absolutePos(new BlockPos(0, 1, 0));
		var held = new ChunkPos((origin.getX() >> 4) + 48, (origin.getZ() >> 4) + 48);
		var result = new AtomicReference<String>();
		var ticks = new int[1];
		var probe = TickProbe.open(VERDICT_TICKS, server -> {
			if (result.get() != null) return true;
			try {
				var level = helper.getLevel();
				var source = level.getChunkSource();
				if (ticks[0]++ == 0) {
					source.addTicketWithRadius(HOLD, held, 0);
					return false;
				}
				var chunk = source.getChunk(held.getMinBlockX() >> 4, held.getMinBlockZ() >> 4, ChunkStatus.FULL,
					false);
				if (chunk == null) {
					if (ticks[0] > VERDICT_TICKS - 40) result.set("the held chunk never loaded");
					return result.get() != null;
				}
				if (!(chunk instanceof net.minecraft.world.level.chunk.LevelChunk full)) {
					result.set("the held chunk is not a full chunk");
					return true;
				}
				result.set(full.getFullStatus().isOrAfter(net.minecraft.server.level.FullChunkStatus.BLOCK_TICKING)
					? "the held chunk is ticking, so the hold is wrong"
					: captures(level, held));
				return true;
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
				return true;
			}
		});

		// The answer arrives as soon as the held chunk has loaded, so the check waits for it instead of for the end of
		// the budget: the test used to sit at tick 180 whatever the chunk did. maxTicks is still the ceiling.
		helper.succeedWhen(() -> {
			probe.assertNoFailure(helper);
			var answer = result.get();
			helper.assertTrue(answer != null && answer.startsWith("same:"),
				"a held chunk that does not tick did not capture twice: " + answer);
		});
	}

	private static String captures(net.minecraft.server.level.ServerLevel level, ChunkPos position) {
		var key = new ChunkHashComparer.ChunkKey(level.dimension().identifier(), position);
		var randoms = new ServerChunkRandoms(ignored -> seed(9L));
		var captures = new ServerChunkCaptures(dimension -> level, (at, pos) -> List.of(), randoms, LIMITS);
		var boundary = new ChunkSnapshotSender.Boundary(level.getGameTime(), 1L, 0L);
		var first = captures.capture(key, boundary);
		var second = captures.capture(key, boundary);
		if (first.isEmpty() || second.isEmpty()) return "one capture came back empty: " + first.isPresent() + "/"
			+ second.isPresent();
		return Arrays.equals(first.get(), second.get()) ? "same:" + first.get().length : "different";
	}

	@GameTest(maxTicks = VERDICT_TICKS)
	public void aChunkThatIsNotOnDiskIsLeftAlone(GameTestHelper helper) {
		var absent = new ChunkPos(200_000, 200_000);
		var result = new AtomicReference<String>();
		var probe = new PresenceProbe();
		var scan = new AtomicReference<CompletableFuture<Void>>();
		var ticks = new int[1];
		var regionFilesBefore = new TreeSet<String>();
		var scanProbe = TickProbe.open(VERDICT_TICKS, server -> {
			if (result.get() != null) return true;
			try {
				var level = helper.getLevel();
				var source = level.getChunkSource();
				if (ticks[0]++ == 0) {
					regionFilesBefore.addAll(regionFiles(server));
					scan.set(source.chunkScanner().scanChunk(absent, probe));
					return false;
				}
				if (!scan.get().isDone()) {
					if (ticks[0] > VERDICT_TICKS - 40) result.set("the scan never finished");
					return result.get() != null;
				}
				if (scan.get().isCompletedExceptionally()) {
					result.set("the scan failed: " + scan.get().exceptionNow());
					return true;
				}
				var loaded = source.getChunk(absent.getMinBlockX() >> 4, absent.getMinBlockZ() >> 4,
					ChunkStatus.FULL, false) != null;
				var created = new TreeSet<String>();
				created.addAll(regionFiles(server));
				created.removeAll(regionFilesBefore);
				if (probe.seen) result.set("a chunk that is not on disk was reported present");
				else if (loaded) result.set("a chunk that is not on disk was loaded");
				else if (!created.isEmpty()) result.set("the question wrote to disk: " + created);
				else result.set("absent");
				return true;
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
				return true;
			}
		});

		// The scan answers within a few ticks, so the check waits for the answer instead of for tick 180.
		helper.succeedWhen(() -> {
			scanProbe.assertNoFailure(helper);
			helper.assertTrue("absent".equals(result.get()),
				"a chunk that is not on disk was not left alone: " + result.get());
		});
	}

	private static Set<String> regionFiles(net.minecraft.server.MinecraftServer server) {
		var root = server.getWorldPath(LevelResource.ROOT);
		var found = new TreeSet<String>();
		if (!Files.isDirectory(root)) return found;
		try (Stream<Path> paths = Files.walk(root, 4)) {
			paths.filter(path -> path.getFileName().toString().endsWith(".mca"))
				.forEach(path -> found.add(root.relativize(path).toString()));
		} catch (IOException unreadable) {
			found.add("unreadable: " + unreadable);
		}
		return found;
	}

	/**
	 * Whether the region file holds anything at all for a position. The scanner only calls a visitor once it has opened
	 * a chunk's own data, so the root entry being announced is the whole answer, and halting there reads nothing more.
	 */
	private static final class PresenceProbe implements StreamTagVisitor {
		private boolean seen;

		@Override
		public ValueResult visitRootEntry(TagType<?> type) {
			seen = true;
			return ValueResult.HALT;
		}

		@Override
		public ValueResult visitEnd() {
			return ValueResult.CONTINUE;
		}

		@Override
		public ValueResult visit(String name) {
			return ValueResult.CONTINUE;
		}

		@Override
		public ValueResult visit(byte value) {
			return ValueResult.CONTINUE;
		}

		@Override
		public ValueResult visit(short value) {
			return ValueResult.CONTINUE;
		}

		@Override
		public ValueResult visit(int value) {
			return ValueResult.CONTINUE;
		}

		@Override
		public ValueResult visit(long value) {
			return ValueResult.CONTINUE;
		}

		@Override
		public ValueResult visit(float value) {
			return ValueResult.CONTINUE;
		}

		@Override
		public ValueResult visit(double value) {
			return ValueResult.CONTINUE;
		}

		@Override
		public ValueResult visit(byte[] value) {
			return ValueResult.CONTINUE;
		}

		@Override
		public ValueResult visit(int[] value) {
			return ValueResult.CONTINUE;
		}

		@Override
		public ValueResult visit(long[] value) {
			return ValueResult.CONTINUE;
		}

		@Override
		public ValueResult visitList(TagType<?> type, int size) {
			return ValueResult.CONTINUE;
		}

		@Override
		public EntryResult visitEntry(TagType<?> type) {
			return EntryResult.ENTER;
		}

		@Override
		public EntryResult visitEntry(TagType<?> type, String name) {
			return EntryResult.ENTER;
		}

		@Override
		public EntryResult visitElement(TagType<?> type, int index) {
			return EntryResult.ENTER;
		}

		@Override
		public ValueResult visitContainerEnd() {
			return ValueResult.CONTINUE;
		}
	}
}
