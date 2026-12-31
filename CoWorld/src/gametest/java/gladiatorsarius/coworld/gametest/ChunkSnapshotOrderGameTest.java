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
 * The order a session's snapshots go out in, driven through the real chain on a real server.
 *
 * <p>{@code docs/sync.md} fixes the order - ownership chunks before view chunks, and inside each class the nearest ring
 * first, then signed chunk X and Z - and the pieces that implement it ({@code SessionChunkSets},
 * {@code BackgroundSyncQueue}, {@code ChunkSnapshotSender}, {@code SessionSnapshots}) are all production classes with a
 * production caller. A unit test can order chunk positions, but only a running server can prove the chain that feeds
 * them: the sets are built from a real ownership answer, each chunk in the plan is captured from the real level at a
 * completed tick, and the packet that leaves names that chunk. A plan that never reaches the sender, a set built from
 * the wrong radius, or a capture refused for a chunk the plan expects would all leave a unit test green.
 *
 * <p>Every case runs inside the end-of-tick event, which is the boundary the capture applies at. The chunks a case
 * needs are held with a loading ticket and captured once they are loaded, because the capture reads a chunk that is
 * already resident rather than generating one.
 */
public final class ChunkSnapshotOrderGameTest {
	private static final CanonicalReader.Limits LIMITS = new CanonicalReader.Limits(16 * 1024 * 1024, 32, 4_000_000);
	/** A held chunk has to load before it can be captured, and the default limit is on the structure's setup. */
	private static final int VERDICT_TICKS = 300;
	/** The hold: load the chunk and keep it resident without simulating it, so its content cannot change. */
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
	public void ownershipChunksAreSentBeforeViewChunks(GameTestHelper helper) {
		var level = helper.getLevel();
		var dimension = level.dimension().identifier();
		var origin = helper.absolutePos(new BlockPos(0, 2, 0));
		// Four chunks away from the structure: the test framework's own mock player stands in the structure's
		// chunk, and a player is an entity the adapter cannot save, which refuses that chunk's capture.
		var away = origin.offset(64, 0, 64);
		var center = new ChunkPos(away.getX() >> 4, away.getZ() >> 4);
		var sessions = new SessionManager(1);
		var session = sessions.acceptSession(2, 1);
		var marks = new ServerChunkMarks();
		ServerChunkMarks.install(marks);
		var chain = chain(level, owning(dimension, session, List.of(center)), still(dimension, 1, 2, away), marks);
		chain.join(session);
		var held = square(center, 1);
		var sent = new ArrayList<Sent>();
		var ready = new AtomicBoolean();
		var requested = new AtomicBoolean();
		var finished = new AtomicBoolean();
		var failed = new AtomicReference<Throwable>();
		SnapshotTails.open(level, VERDICT_TICKS, tail -> {
			if (finished.get() || failed.get() != null) return true;
			try {
				if (!requested.getAndSet(true)) request(level, held);
				if (!ready.get()) {
					ready.set(allLoaded(level, held));
					return false;
				}
				if (sent.size() < 2) chain.tick((id, snapshot) -> sent.add(Sent.of(snapshot)));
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
				helper.assertTrue(sent.size() >= 2, "expected two snapshots, received " + sent.size());
				var first = sent.get(0);
				var second = sent.get(1);
				helper.assertTrue(session.equals(first.sessionId()), "the snapshot names another session");
				// A capture can refuse: a chunk holding an entity the adapter cannot save is refused for this pass
				// and returns on the next plan, so the owned chunk is the first owned chunk that was captured, and it
				// still comes before any chunk that is only in the view square.
				var ownedFirst = -1;
				var viewFirst = -1;
				for (int index = 0; index < sent.size(); index++) {
					var position = new ChunkPos(sent.get(index).x(), sent.get(index).z());
					if (ownedFirst < 0 && position.equals(center)) ownedFirst = index;
					if (viewFirst < 0 && !position.equals(center)) viewFirst = index;
				}
				helper.assertTrue(ownedFirst >= 0, "the owned chunk was never sent: " + ownedFirst);
				helper.assertTrue(ownedFirst < viewFirst || viewFirst < 0,
					"the owned chunk was not sent before the view chunk: owned=" + ownedFirst + " view=" + viewFirst);
				helper.assertTrue(second.completedTick() > first.completedTick(),
					"two snapshots went out in one tick");
			} finally {
				chain.stop();
				ServerChunkMarks.clear();
			}
			helper.succeed();
		});
	}

	@GameTest(maxTicks = VERDICT_TICKS)
	public void thePlanGoesNearestRingFirstAndThenByCoordinates(GameTestHelper helper) {
		var level = helper.getLevel();
		var dimension = level.dimension().identifier();
		var origin = helper.absolutePos(new BlockPos(0, 2, 0));
		// Four chunks away from the structure: the test framework's own mock player stands in the structure's
		// chunk, and a player is an entity the adapter cannot save, which refuses that chunk's capture.
		var away = origin.offset(64, 0, 64);
		var center = new ChunkPos(away.getX() >> 4, away.getZ() >> 4);
		var ringOne = new ChunkPos(center.x() - 1, center.z() - 1);
		var ringTwoLowX = new ChunkPos(center.x() - 2, center.z());
		var ringTwoHighX = new ChunkPos(center.x() + 2, center.z() + 2);
		var sessions = new SessionManager(1);
		var session = sessions.acceptSession(2, 1);
		var marks = new ServerChunkMarks();
		ServerChunkMarks.install(marks);
		var chain = chain(level,
			owning(dimension, session, List.of(center, ringOne, ringTwoLowX, ringTwoHighX)),
			still(dimension, 2, 0, away), marks);
		chain.join(session);
		var held = List.of(center, ringOne, ringTwoLowX, ringTwoHighX);
		var sent = new ArrayList<Sent>();
		var ready = new AtomicBoolean();
		var requested = new AtomicBoolean();
		var finished = new AtomicBoolean();
		var failed = new AtomicReference<Throwable>();
		SnapshotTails.open(level, VERDICT_TICKS, tail -> {
			if (finished.get() || failed.get() != null) return true;
			try {
				if (!requested.getAndSet(true)) request(level, held);
				if (!ready.get()) {
					ready.set(allLoaded(level, held));
					return false;
				}
				if (sent.size() < 4) chain.tick((id, snapshot) -> sent.add(Sent.of(snapshot)));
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
				helper.assertTrue(sent.size() >= 4, "expected four snapshots, received " + sent.size());
				// A capture can refuse: an entity a chunk holds that the adapter cannot save refuses that chunk for
				// this pass, and the chunk returns on the next plan. So the claim is the order of the held chunks that
				// were captured - a strict subsequence of the ring order, starting at the centre - and not that every
				// one of them arrives on its first turn.
				var expected = List.of(center, ringOne, ringTwoLowX, ringTwoHighX);
				var positions = new ArrayList<ChunkPos>();
				for (var one : sent) {
					var position = new ChunkPos(one.x(), one.z());
					if (expected.contains(position)) positions.add(position);
				}
				helper.assertTrue(positions.size() >= 3,
					"fewer than three of the held chunks were captured: " + positions);
				helper.assertTrue(expected.get(0).equals(positions.get(0)),
					"the centre ring was not first: " + positions);
				for (int index = 1; index < positions.size(); index++) {
					helper.assertTrue(expected.indexOf(positions.get(index)) > expected.indexOf(positions.get(index - 1)),
						"the plan went out of ring order: " + positions);
				}
			} finally {
				chain.stop();
				ServerChunkMarks.clear();
			}
			helper.succeed();
		});
	}

	@GameTest(maxTicks = VERDICT_TICKS)
	public void aSessionThatLeavesReceivesNothingMore(GameTestHelper helper) {
		var level = helper.getLevel();
		var dimension = level.dimension().identifier();
		var origin = helper.absolutePos(new BlockPos(0, 2, 0));
		// Four chunks away from the structure: the test framework's own mock player stands in the structure's
		// chunk, and a player is an entity the adapter cannot save, which refuses that chunk's capture.
		var away = origin.offset(64, 0, 64);
		var center = new ChunkPos(away.getX() >> 4, away.getZ() >> 4);
		var sessions = new SessionManager(1);
		var session = sessions.acceptSession(2, 1);
		var marks = new ServerChunkMarks();
		ServerChunkMarks.install(marks);
		var chain = chain(level, owning(dimension, session, List.of(center)), still(dimension, 1, 0, away), marks);
		chain.join(session);
		var held = List.of(center);
		var sent = new ArrayList<Sent>();
		var received = new AtomicInteger();
		var ready = new AtomicBoolean();
		var requested = new AtomicBoolean();
		var left = new AtomicBoolean();
		var leftAtTick = new AtomicLong();
		var finished = new AtomicBoolean();
		var failed = new AtomicReference<Throwable>();
		SnapshotTails.open(level, VERDICT_TICKS, tail -> {
			if (finished.get() || failed.get() != null) return true;
			try {
				if (!requested.getAndSet(true)) request(level, held);
				if (!ready.get()) {
					ready.set(allLoaded(level, held));
					return false;
				}
				if (left.get()) {
					// The ticks the session is given after leaving are the level's own, not the number of tails this
					// step saw: a quiet tail is what a capture needs, and the claim here is about elapsed time.
					leftAtTick.compareAndSet(0L, level.getGameTime());
					chain.tick((id, snapshot) -> record(received, sent, snapshot));
					return false;
				}
				chain.tick((id, snapshot) -> record(received, sent, snapshot));
				if (received.get() > 0) {
					left.set(true);
					chain.leave(session);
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
				helper.assertTrue(level.getGameTime() - leftAtTick.get() > 4, "the session was not given ticks to stay "
					+ "quiet: " + (level.getGameTime() - leftAtTick.get()));
				helper.assertTrue(received.get() == 1,
					"a session that left still received snapshots: " + received.get());
			} finally {
				chain.stop();
				ServerChunkMarks.clear();
			}
			helper.succeed();
		});
	}

	private static void record(AtomicInteger received, List<Sent> kept, SnapshotPackets.Snapshot snapshot) {
		received.incrementAndGet();
		if (kept.isEmpty()) kept.add(Sent.of(snapshot));
	}

	private static ServerChunkSnapshotChain chain(ServerLevel level, ServerChunkSnapshotChain.Ownership ownership,
			ServerChunkSnapshotChain.Sessions sessions, ServerChunkMarks marks) {
		return new ServerChunkSnapshotChain(level::getGameTime,
			new ServerChunkCaptures(
				d -> level.getServer().getLevel(ResourceKey.create(Registries.DIMENSION, d)),
				new ServerChunkEntities(), new ServerChunkRandoms(new ServerChunkSeeds(RandomSource.create())), LIMITS),
			ownership, sessions, marks);
	}

	/** The session owns exactly these chunks, at generation zero. */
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

	/** A player that does not move: the same block position at every completed tick. */
	private static ServerChunkSnapshotChain.Sessions still(Identifier dimension, int ownershipRadius,
			int viewDistance, BlockPos at) {
		return new ServerChunkSnapshotChain.Sessions() {
			@Override
			public int ownershipRadius(UUID session) {
				return ownershipRadius;
			}

			@Override
			public int viewDistance(UUID session) {
				return viewDistance;
			}

			@Override
			public BackgroundSyncQueue.PlayerSample sampleOf(UUID session, long completedTick) {
				return new BackgroundSyncQueue.PlayerSample(completedTick, dimension, at.getX(), at.getZ(), false);
			}
		};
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
