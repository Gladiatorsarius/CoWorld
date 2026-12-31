package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.protocol.SnapshotPackets;
import gladiatorsarius.coworld.gametest.support.SnapshotTails;
import gladiatorsarius.coworld.server.handshake.SessionManager;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.sync.ServerChunkCaptures;
import gladiatorsarius.coworld.server.sync.ServerChunkEntities;
import gladiatorsarius.coworld.server.sync.ServerChunkMarks;
import gladiatorsarius.coworld.server.sync.ServerChunkRandoms;
import gladiatorsarius.coworld.server.sync.ServerChunkSeeds;
import gladiatorsarius.coworld.server.sync.ServerChunkSnapshotChain;
import gladiatorsarius.coworld.server.syncorder.BackgroundSyncQueue;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.status.ChunkStatus;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * A change of movement direction replaces the plan the session is working through.
 *
 * <p>{@code docs/sync.md} refreshes the pending queue when the player's chunk, their movement direction or the requested
 * areas change, and leaves a snapshot already under way alone. Only a running server can show it: the plan is a real
 * order of real chunks, every entry is captured from the live level at a completed tick, and the refresh has to happen
 * inside a tick without restarting the send that is in flight.
 *
 * <p>The case walks the player east after a few stationary ticks. The stationary order of a full ring sorts by signed
 * chunk X first, so it starts at the western column; the eastward order starts at the eastern column. A plan that was
 * not refreshed keeps sending the stationary order, which is exactly what the assertion rules out. Each snapshot is
 * read as the column its plan starts in rather than as one exact entry: a capture that declines drops its chunk from
 * the pass, so the first snapshot of a plan is its first readable entry.
 */
public final class ChunkSnapshotReplanGameTest {
	private static final CanonicalReader.Limits LIMITS = new CanonicalReader.Limits(16 * 1024 * 1024, 32, 4_000_000);
	/** A held chunk has to load before it can be captured, and the default limit is on the structure's setup. */
	private static final int VERDICT_TICKS = 300;
	/** How many snapshots the stationary plan gets before the player starts walking. */
	private static final int STATIONARY_SNAPSHOTS = 2;
	private static final TicketType HOLD = new TicketType(TicketType.NO_TIMEOUT, TicketType.FLAG_LOADING);


	/**
	 * One snapshot as these assertions need it. The packet's canonical bytes are deliberately not kept: a case runs
	 * hundreds of ticks, and holding every capture of the plan would spend the run's heap on data nothing reads.
	 */
	private record Sent(UUID sessionId, int x, int z, long completedTick) {
		private static Sent of(SnapshotPackets.Snapshot snapshot) {
			return new Sent(snapshot.sessionId(), snapshot.x(), snapshot.z(), snapshot.completedTick());
		}
	}

	@GameTest(maxTicks = VERDICT_TICKS)
	public void aChangeOfMovementDirectionReordersTheNextSnapshot(GameTestHelper helper) {
		var level = helper.getLevel();
		var dimension = level.dimension().identifier();
		var origin = helper.absolutePos(new BlockPos(0, 2, 0));
		// Four chunks away from the structure: the test framework's own mock player stands in the structure's chunk, a
		// player is an entity the adapter cannot save, and a chunk whose capture refuses would drop out of the plan and
		// shift the order this case reads.
		var away = origin.offset(64, 0, 64);
		var center = new ChunkPos(away.getX() >> 4, away.getZ() >> 4);
		var sessions = new SessionManager(1);
		var session = sessions.acceptSession(2, 1);
		var marks = new ServerChunkMarks();
		ServerChunkMarks.install(marks);
		// The turn is counted in snapshots, not ticks: a tick the chain declines (a capture that refuses, a tick whose
		// budget is spent) would otherwise move the turn under the plan and change which order the next snapshot reads.
		var sentCount = new AtomicInteger();
		var turnTick = new AtomicLong(Long.MAX_VALUE);
		var chain = new ServerChunkSnapshotChain(level::getGameTime,
			new ServerChunkCaptures(
				d -> level.getServer().getLevel(ResourceKey.create(Registries.DIMENSION, d)),
				new ServerChunkEntities(), new ServerChunkRandoms(new ServerChunkSeeds(RandomSource.create())), LIMITS),
			owning(dimension, session, ring(center, 1)), turning(dimension, away, sentCount, turnTick), marks);
		chain.join(session);
		var held = square(center, 1);
		var sent = new ArrayList<Sent>();
		var ready = new AtomicBoolean();
		var requested = new AtomicBoolean();
		var finished = new AtomicBoolean();
		var failed = new AtomicReference<Throwable>();
		// The tail is one the level's own capture guards are clear at (SnapshotTails). A capture that declined there
		// dropped its plan entry, so the turn and the assertions below are read off the column a plan starts in rather
		// than off one exact entry: a quiet tail is what keeps that rare instead of routine, not what makes it possible.
		SnapshotTails.open(level, VERDICT_TICKS, tail -> {
			if (finished.get() || failed.get() != null) return true;
			try {
				if (!requested.getAndSet(true)) request(level, held);
				if (!ready.get()) {
					ready.set(allLoaded(level, held));
					return false;
				}
				if (sent.size() < 3) {
					chain.tick((id, snapshot) -> {
						sent.add(Sent.of(snapshot));
						sentCount.incrementAndGet();
					});
				}
			} catch (Throwable thrown) {
				failed.set(thrown);
				return true;
			}
			return finished.get();
		});

		helper.runAfterDelay(VERDICT_TICKS - 20, () -> {
			finished.set(true);
			try {
				helper.assertTrue(failed.get() == null, "the chain failed: " + failed.get());
				helper.assertTrue(sent.size() >= 3, "expected three snapshots, received " + sent.size());
				assertColumn(helper, sent.get(0), center, -1, "the stationary plan");
				assertColumn(helper, sent.get(1), center, -1, "the stationary plan");
				assertColumn(helper, sent.get(2), center, +1, "the eastward plan");
			} finally {
				chain.stop();
				ServerChunkMarks.clear();
			}
			helper.succeed();
		});
	}

	/**
	 * The plan this snapshot came from, read off the column it starts in: the stationary order sorts by chunk X first, so
	 * it opens on the western column, and the eastward order opens on the eastern one.
	 *
	 * <p>The exact entry is deliberately not asserted. A capture that declines - the light engine publishing, the
	 * level's neighbor-update queue not empty at that tail, a column the engine cannot read - drops its chunk from the
	 * pass rather than keeping its turn ({@code ChunkSnapshotSender}), and the plan is not re-sorted while the player
	 * stays in one chunk facing the same way. So the first snapshot of a plan is the first entry of it that could be
	 * read, and a case that pinned the head entry failed on whichever run met a refusal there: this is the same shape
	 * as the capture repeatability case, and the answer is the same - assert what the plan is, not which of its entries
	 * happened to be readable.
	 */
	private static void assertColumn(GameTestHelper helper, Sent snapshot, ChunkPos center, int column, String which) {
		helper.assertTrue(snapshot.x() == center.x() + column && Math.abs(snapshot.z() - center.z()) <= 1,
			"the snapshot for " + which + " was " + snapshot.x() + "," + snapshot.z() + ", not a chunk of column x="
				+ (center.x() + column) + " in the ring around " + center.x() + "," + center.z());
	}

	private static ServerChunkSnapshotChain.Ownership owning(Identifier dimension, UUID session,
			List<ChunkPos> chunks) {
		Set<ChunkPos> owned = new HashSet<>(chunks);
		return new ServerChunkSnapshotChain.Ownership() {
			@Override
			public Optional<UUID> ownerSessionOf(Identifier at, ChunkPos position) {
				return dimension.equals(at) && owned.contains(position) ? Optional.of(session) : Optional.empty();
			}

			@Override
			public long generationOf(ChunkHashComparer.ChunkKey chunk) {
				return 0L;
			}
		};
	}

	/**
	 * A player who stands still until two snapshots have gone out, then walks one block east per tick.
	 *
	 * <p>The count is the whole point: {@code docs/sync.md} refreshes the plan when the movement direction changes, so
	 * the case has to know that the stationary plan was in force for exactly the snapshots it asserts on. A turn placed
	 * at a tick instead is at the mercy of every tick the chain declines, which is what made this case flaky.
	 */
	private static ServerChunkSnapshotChain.Sessions turning(Identifier dimension, BlockPos at,
			AtomicInteger sentCount, AtomicLong turnTick) {
		return new ServerChunkSnapshotChain.Sessions() {
			@Override
			public int ownershipRadius(UUID session) {
				return 1;
			}

			@Override
			public int viewDistance(UUID session) {
				return 0;
			}

			@Override
			public BackgroundSyncQueue.PlayerSample sampleOf(UUID session, long completedTick) {
				if (sentCount.get() < STATIONARY_SNAPSHOTS) {
					return new BackgroundSyncQueue.PlayerSample(completedTick, dimension, at.getX(), at.getZ(), false);
				}
				turnTick.compareAndSet(Long.MAX_VALUE, completedTick);
				double x = at.getX() + (completedTick - turnTick.get() + 1);
				return new BackgroundSyncQueue.PlayerSample(completedTick, dimension, x, at.getZ(), false);
			}
		};
	}

	/**
	 * The chunks one ring out from the centre, without the centre itself: the centre sorts before every ring, so a plan
	 * that owned it would start with the same chunk before and after the turn and hide which order is in force.
	 */
	private static List<ChunkPos> ring(ChunkPos center, int radius) {
		var positions = new ArrayList<ChunkPos>();
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				if (Math.max(Math.abs(dx), Math.abs(dz)) == radius) {
					positions.add(new ChunkPos(center.x() + dx, center.z() + dz));
				}
			}
		}
		return positions;
	}

	private static List<ChunkPos> square(ChunkPos center, int radius) {
		var positions = new ArrayList<ChunkPos>();
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				positions.add(new ChunkPos(center.x() + dx, center.z() + dz));
			}
		}
		return positions;
	}

	private static void request(ServerLevel level, List<ChunkPos> positions) {
		var source = level.getChunkSource();
		for (var position : positions) source.addTicketWithRadius(HOLD, position, 0);
	}

	private static boolean allLoaded(ServerLevel level, List<ChunkPos> positions) {
		var source = level.getChunkSource();
		for (var position : positions) {
			if (source.getChunk(position.x(), position.z(), ChunkStatus.FULL, false) == null) return false;
		}
		return true;
	}
}
