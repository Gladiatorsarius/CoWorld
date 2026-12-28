package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.protocol.SnapshotPackets;
import gladiatorsarius.coworld.server.handshake.SessionManager;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.sync.ServerChunkCaptures;
import gladiatorsarius.coworld.server.sync.ServerChunkEntities;
import gladiatorsarius.coworld.server.sync.ServerChunkMarks;
import gladiatorsarius.coworld.server.sync.ServerChunkRandoms;
import gladiatorsarius.coworld.server.sync.ServerChunkSeeds;
import gladiatorsarius.coworld.server.sync.ServerChunkSnapshotChain;
import gladiatorsarius.coworld.server.syncorder.BackgroundSyncQueue;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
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
	/** A held chunk has to generate and load before it can be captured, and the default limit is on the structure. */
	private static final int VERDICT_TICKS = 300;
	/** How far the far chunk sits from the structure, in chunks. Far enough that nothing has loaded it yet. */
	private static final int FAR = 48;
	/** How many ticks the plan gets to reach the far chunk while it is still not loaded. */
	private static final int QUIET_TICKS = 8;
	private static final TicketType HOLD = new TicketType(TicketType.NO_TIMEOUT, TicketType.FLAG_LOADING);

	@GameTest(maxTicks = VERDICT_TICKS)
	public void aChunkThatCannotBeCapturedIsNotSentAndReturnsOnceItCan(GameTestHelper helper) {
		var level = helper.getLevel();
		var dimension = level.dimension().identifier();
		var origin = helper.absolutePos(new BlockPos(0, 2, 0));
		var center = new ChunkPos(origin.getX() >> 4, origin.getZ() >> 4);
		var far = new ChunkPos(center.x() + FAR, center.z());
		var sessions = new SessionManager(1);
		var session = sessions.acceptSession(2, 1);
		var marks = new ServerChunkMarks();
		ServerChunkMarks.install(marks);
		var chain = new ServerChunkSnapshotChain(level.getServer()::getTickCount,
			new ServerChunkCaptures(
				d -> level.getServer().getLevel(ResourceKey.create(Registries.DIMENSION, d)),
				new ServerChunkEntities(), new ServerChunkRandoms(new ServerChunkSeeds(RandomSource.create())), LIMITS),
			owning(dimension, session, List.of(center, far)), still(dimension, FAR, origin), marks);
		chain.join(session);
		var sent = new ArrayList<SnapshotPackets.Snapshot>();
		var sentWhileUnloaded = new AtomicBoolean();
		var sentAfterHolding = new AtomicBoolean();
		var holding = new AtomicBoolean();
		var finished = new AtomicBoolean();
		var failed = new AtomicReference<Throwable>();
		var ticks = new AtomicInteger();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (finished.get() || failed.get() != null) return;
			try {
				chain.tick((id, snapshot) -> {
					sent.add(snapshot);
					if (snapshot.x() != far.x() || snapshot.z() != far.z()) return;
					if (holding.get()) sentAfterHolding.set(true);
					else sentWhileUnloaded.set(true);
				});
				if (ticks.incrementAndGet() == QUIET_TICKS && !holding.getAndSet(true)) {
					level.getChunkSource().addTicketWithRadius(HOLD, far, 0);
				}
			} catch (Throwable thrown) {
				failed.set(thrown);
			}
		});

		helper.runAfterDelay(VERDICT_TICKS - 20, () -> {
			finished.set(true);
			try {
				helper.assertTrue(failed.get() == null, "the chain failed: " + failed.get());
				helper.assertTrue(!sent.isEmpty(), "the plan sent nothing at all");
				helper.assertFalse(sentWhileUnloaded.get(), "a chunk that was not resident was captured and sent");
				helper.assertTrue(sentAfterHolding.get(),
					"the chunk that could not be captured never came back once it was held");
			} finally {
				chain.stop();
				ServerChunkMarks.clear();
			}
			helper.succeed();
		});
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
