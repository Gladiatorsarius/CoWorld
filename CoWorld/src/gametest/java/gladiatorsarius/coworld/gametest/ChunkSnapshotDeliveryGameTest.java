package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.common.protocol.SnapshotPackets;
import gladiatorsarius.coworld.gametest.support.SnapshotTails;
import gladiatorsarius.coworld.server.handshake.SessionManager;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.sync.ChunkSnapshotSender;
import gladiatorsarius.coworld.server.sync.ServerChunkCaptures;
import gladiatorsarius.coworld.server.sync.ServerChunkEntities;
import gladiatorsarius.coworld.server.sync.ServerChunkMarks;
import gladiatorsarius.coworld.server.sync.ServerChunkRandoms;
import gladiatorsarius.coworld.server.sync.ServerChunkSnapshotChain;
import gladiatorsarius.coworld.server.syncorder.BackgroundSyncQueue;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * A session really receives a snapshot: the chain captures the real chunk at a completed tick, the packet carries
 * exactly that capture, and a block change made between ticks advances the version the next snapshot names.
 *
 * <p>A unit test cannot reach this. The capture reads a loaded chunk and refuses while the level is handling a tick, so
 * every step runs inside the end-of-tick event; the change marks are a mixin, so only a real block write can prove the
 * chain installed them. The structure's positions are relative, so the block is placed relative and the chunk key is
 * built from the absolute position. Installing, exercising and clearing the marks inside one test keeps another test's
 * own marks out of the way.
 */
public final class ChunkSnapshotDeliveryGameTest {
	private static final CanonicalReader.Limits LIMITS = CanonicalReader.SNAPSHOT_LIMITS;
	/**
	 * The window the case waits in for the tails its two captures need. A quiet tail is what the pair needs and the
	 * batch decides how often one comes, so the window is the case's own rather than the framework's default.
	 */
	private static final int WINDOW_TICKS = 200;

	/** One fixed seed, so a second capture of the same chunk at the same tick is comparable byte for byte. */
	private static final long SEED = 4711L;

	private static RngCapture.PartitionState seed() {
		var draws = new CompoundTag();
		draws.putString("kind", RngCapture.State.LEGACY);
		draws.putLong("seed", SEED);
		draws.putByte("have_next_next_gaussian", (byte) 0);
		draws.putDouble("next_next_gaussian", 0.0);
		draws.putInt("position_state", 0);
		return RngCapture.PartitionState.read(draws);
	}

	@GameTest(maxTicks = WINDOW_TICKS)
	public void aSessionReceivesTheSnapshotOfItsChunk(GameTestHelper helper) {
		var level = helper.getLevel();
		var origin = helper.absolutePos(new BlockPos(0, 2, 0));
		var chunkPos = new ChunkPos(origin.getX() >> 4, origin.getZ() >> 4);
		var dimension = level.dimension().identifier();
		var chunk = new ChunkHashComparer.ChunkKey(dimension, chunkPos);
		var sessions = new SessionManager(1);
		var session = sessions.acceptSession(2, 1);
		var marks = new ServerChunkMarks();
		ServerChunkMarks.install(marks);
		var chain = new ServerChunkSnapshotChain(level.getServer()::getTickCount,
			new ServerChunkCaptures(
				d -> level.getServer().getLevel(ResourceKey.create(Registries.DIMENSION, d)),
				new ServerChunkEntities(), new ServerChunkRandoms(ignored -> seed()), LIMITS),
			new ServerChunkSnapshotChain.Ownership() {
				@Override
				public Optional<UUID> ownerSessionOf(Identifier at, ChunkPos position) {
					return dimension.equals(at) && chunkPos.equals(position)
						? Optional.of(session) : Optional.empty();
				}

				@Override
				public long generationOf(ChunkHashComparer.ChunkKey at) {
					return 0L;
				}
			},
			new ServerChunkSnapshotChain.Sessions() {
				@Override
				public int ownershipRadius(UUID id) {
					return 1;
				}

				@Override
				public int viewDistance(UUID id) {
					return 0;
				}

				@Override
				public BackgroundSyncQueue.PlayerSample sampleOf(UUID id, long completedTick) {
					return new BackgroundSyncQueue.PlayerSample(completedTick, dimension, origin.getX(),
						origin.getZ(), false);
				}
			}, marks);
		chain.join(session);

		var sent = new ArrayList<SnapshotPackets.Snapshot>();
		var direct = new AtomicReference<byte[]>();
		var step = new AtomicInteger();
		var failed = new AtomicReference<Throwable>();
		// The tail is one the level's own capture guards are clear at (SnapshotTails), and the two captures of one
		// boundary happen inside it: a boundary is only capturable at the tick it names, so a declined direct capture
		// cannot be retried later - the whole pair is taken again at the next quiet tail instead.
		var probe = SnapshotTails.open(level, WINDOW_TICKS, tail -> {
			if (failed.get() != null) return true;
			try {
				switch (step.get()) {
					case 0 -> {
						chain.tick((id, snapshot) -> sent.add(snapshot));
						if (sent.isEmpty()) return false;
						SnapshotPackets.Snapshot first = sent.get(0);
						var bytes = new ServerChunkCaptures(
							d -> tail.getServer().getLevel(ResourceKey.create(Registries.DIMENSION, d)),
							new ServerChunkEntities(), new ServerChunkRandoms(ignored -> seed()), LIMITS)
							.capture(chunk, new ChunkSnapshotSender.Boundary(first.completedTick(), first.version(),
								first.generation()))
							.bytes();
						if (bytes.isEmpty()) {
							// The light engine published between the chain's capture and this one, which a quiet tail
							// narrows but the worker's own thread can still do. Nothing is proven by this pair, so it is
							// dropped whole and taken again at the next tail.
							sent.remove(sent.size() - 1);
							return false;
						}
						direct.set(bytes.get());
						step.set(1);
					}
					case 1 -> {
						// Every game test in the batch shares the installed marks, so this instance is installed again
						// for the one write that has to be seen, and no other test can have replaced it in between.
						ServerChunkMarks.install(marks);
						level.setBlock(new BlockPos(chunkPos.getMinBlockX() + 2, origin.getY(),
							chunkPos.getMinBlockZ() + 2), Blocks.DIRT.defaultBlockState(), 3);
						step.set(2);
					}
					case 2 -> {
						chain.tick((id, snapshot) -> sent.add(snapshot));
						// Both snapshots are out, so the chain and the installed marks are cleared before the check can
						// pass: the next test in the batch must not inherit either.
						chain.stop();
						ServerChunkMarks.clear();
						step.set(3);
					}
					default -> {
						return true;
					}
				}
			} catch (Throwable thrown) {
				failed.set(thrown);
				chain.stop();
				ServerChunkMarks.clear();
				return true;
			}
			return step.get() >= 3;
		});

		helper.succeedWhen(() -> {
			probe.assertNoFailure(helper);
			helper.assertTrue(failed.get() == null, "the chain failed: " + failed.get());
			helper.assertTrue(sent.size() == 2, "expected two snapshots, received " + sent.size());
			SnapshotPackets.Snapshot first = sent.get(0);
			SnapshotPackets.Snapshot second = sent.get(1);
			helper.assertTrue(session.equals(first.sessionId()), "the snapshot names another session");
			helper.assertTrue(dimension.equals(first.dimension()) && first.x() == chunkPos.x()
					&& first.z() == chunkPos.z(),
				"the snapshot names another chunk: " + first.dimension() + " " + first.x() + "," + first.z());
			helper.assertTrue(first.version() == 0L,
				"the first snapshot did not start at version zero: " + first.version());
			helper.assertTrue(Arrays.equals(direct.get(), first.canonical()),
				"the snapshot is not the real chunk's capture at that tick");
			helper.assertTrue(second.completedTick() > first.completedTick(),
				"the next snapshot did not move its completed tick");
			helper.assertTrue(second.version() == 1L,
				"a block change did not advance the version the next snapshot names: " + second.version());
			helper.assertFalse(Arrays.equals(first.canonical(), second.canonical()),
				"the changed chunk captured the same bytes");
		});
	}
}
