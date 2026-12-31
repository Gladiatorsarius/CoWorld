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
 * A chunk the server cannot capture is not sent, and comes back once it can be.
 *
 * <p>{@code docs/sync.md} requires that a chunk "whose capture produces nothing is dropped without a packet and returns
 * on the next plan rather than being sent with a guessed boundary". Both halves need a running server: the capture
 * refuses a chunk that is not resident ({@code ServerChunkCaptures} asks the chunk source for the chunk that is loaded
 * now), and only a real plan can show that the dropped chunk comes back instead of being lost for the session.
 *
 * <p>The far chunk is held with a loading ticket only after the plan has already reached it, so the first part of the
 * test is the refusal and the second is the return.
 */
public final class ChunkSnapshotRefusalGameTest {
	private static final CanonicalReader.Limits LIMITS = new CanonicalReader.Limits(16 * 1024 * 1024, 32, 4_000_000);
	/**
	 * A held chunk has to generate and load before it can be captured, and a batch of fifty tests generating their own
	 * chunks at the same time is what decides how many ticks that takes, so the window is wide on purpose.
	 */
	private static final int VERDICT_TICKS = 600;
	/** How far the far chunk may sit from the structure, in chunks. Far enough that nothing has loaded it yet. */
	private static final int FAR = 48;
	/** How many ticks the plan gets to reach the far chunk while it is still not loaded. */
	private static final int HOLD_TICKS = 8;
	private static final TicketType HOLD = new TicketType(TicketType.NO_TIMEOUT, TicketType.FLAG_LOADING);

	@GameTest(maxTicks = VERDICT_TICKS)
	public void aChunkThatCannotBeCapturedIsNotSentAndReturnsOnceItCan(GameTestHelper helper) {
		var level = helper.getLevel();
		var dimension = level.dimension().identifier();
		var origin = helper.absolutePos(new BlockPos(0, 2, 0));
		var center = new ChunkPos(origin.getX() >> 4, origin.getZ() >> 4);
		// Not "a chunk FAR away", but "a chunk FAR away that is not resident": the case is only about a capture that
		// refuses because the chunk is not loaded, and a chunk something else already loaded would be captured and
		// sent, which is a red run about the fixture rather than about the code.
		var far = unloaded(level, center);
		var sessions = new SessionManager(1);
		var session = sessions.acceptSession(2, 1);
		var marks = new ServerChunkMarks();
		ServerChunkMarks.install(marks);
		var chain = new ServerChunkSnapshotChain(level::getGameTime,
			new ServerChunkCaptures(
				d -> level.getServer().getLevel(ResourceKey.create(Registries.DIMENSION, d)),
				new ServerChunkEntities(), new ServerChunkRandoms(new ServerChunkSeeds(RandomSource.create())), LIMITS),
			owning(dimension, session, List.of(center, far)), still(dimension, FAR, origin), marks);
		chain.join(session);
		var sentAnything = new AtomicBoolean();
		var sentWhileUnloaded = new AtomicBoolean();
		var sentAfterHolding = new AtomicBoolean();
		var sends = new AtomicInteger();
		var holding = new AtomicBoolean();
		var finished = new AtomicBoolean();
		var failed = new AtomicReference<Throwable>();
		var startedAt = new AtomicLong(-1L);
		// Every tail, not only a quiet one: this case provokes a refusal on purpose and waits for the capture to come
		// back once it holds the chunk, so it needs ticks rather than a clean capture (SnapshotTails.openEveryTail).
		SnapshotTails.openEveryTail(level, VERDICT_TICKS, tail -> {
			if (finished.get() || failed.get() != null) return true;
			try {
				chain.tick((id, snapshot) -> {
					sends.incrementAndGet();
					sentAnything.set(true);
					if (snapshot.x() != far.x() || snapshot.z() != far.z()) return;
					if (holding.get()) sentAfterHolding.set(true);
					else sentWhileUnloaded.set(true);
				});
				// The hold goes in after a fixed number of the level's own ticks, not after a number of tails this step
				// happened to see: a count of tails is not a count of ticks once anything filters them.
				if (startedAt.get() < 0L) startedAt.set(level.getGameTime());
				if (level.getGameTime() - startedAt.get() >= HOLD_TICKS && !holding.getAndSet(true)) {
					level.getChunkSource().addTicketWithRadius(HOLD, far, 0);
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
				helper.assertTrue(sentAnything.get(), "the plan sent nothing at all");
				helper.assertFalse(sentWhileUnloaded.get(), "a chunk that was not resident was captured and sent");
				helper.assertTrue(sentAfterHolding.get(),
					"the chunk that could not be captured never came back once it was held: holding=" + holding.get()
						+ " resident=" + (level.getChunkSource().getChunk(far.x(), far.z(), ChunkStatus.FULL, false)
							!= null) + " sends=" + sends.get());
			} finally {
				chain.stop();
				ServerChunkMarks.clear();
			}
			helper.succeed();
		});
	}

	/**
	 * The furthest chunk from the centre, inside the ownership square, that the chunk source does not have loaded now.
	 *
	 * <p>The square is the ownership radius, so a candidate here is one the plan can reach; walking inward only keeps
	 * the case's own claim - a chunk that is not resident is not sent - true of the chunk it actually uses.
	 */
	private static ChunkPos unloaded(ServerLevel level, ChunkPos center) {
		var source = level.getChunkSource();
		for (int distance = FAR; distance > 0; distance--) {
			var candidate = new ChunkPos(center.x() + distance, center.z());
			if (source.getChunk(candidate.x(), candidate.z(), ChunkStatus.FULL, false) == null) return candidate;
		}
		throw new AssertionError("every chunk out to " + FAR + " is loaded, so nothing here can be refused");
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

	private static ServerChunkSnapshotChain.Sessions still(Identifier dimension, int ownershipRadius, BlockPos at) {
		return new ServerChunkSnapshotChain.Sessions() {
			@Override
			public int ownershipRadius(UUID session) {
				return ownershipRadius;
			}

			@Override
			public int viewDistance(UUID session) {
				return 0;
			}

			@Override
			public BackgroundSyncQueue.PlayerSample sampleOf(UUID session, long completedTick) {
				return new BackgroundSyncQueue.PlayerSample(completedTick, dimension, at.getX(), at.getZ(), false);
			}
		};
	}
}
