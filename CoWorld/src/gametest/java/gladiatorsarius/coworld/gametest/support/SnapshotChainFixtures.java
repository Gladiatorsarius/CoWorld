package gladiatorsarius.coworld.gametest.support;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.protocol.SnapshotPackets;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.sync.ServerChunkCaptures;
import gladiatorsarius.coworld.server.sync.ServerChunkEntities;
import gladiatorsarius.coworld.server.sync.ServerChunkMarks;
import gladiatorsarius.coworld.server.sync.ServerChunkRandoms;
import gladiatorsarius.coworld.server.sync.ServerChunkSeeds;
import gladiatorsarius.coworld.server.sync.ServerChunkSnapshotChain;
import gladiatorsarius.coworld.server.syncorder.BackgroundSyncQueue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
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

/**
 * The chain a chunk snapshot case drives, and the two answers that chain asks a fixture for.
 *
 * <p>{@code ServerChunkSnapshotChain} asks who owns a chunk and where the player is. A case answers both with a fixed
 * map and a player that does not move, so the order it reads is the plan's and not the level's, and those two answers,
 * the hold it takes on the chunks it captures and the chain built over them are the same in every snapshot case. They
 * live here once instead of once per case; what a case decides for itself is the shape it hands the chain and what it
 * asserts on what comes out. The one exception is the delivery case, which seeds its own randoms and reads the server's
 * tick count so its two captures are comparable.
 */
public final class SnapshotChainFixtures {
	/**
	 * The hold a case takes on a chunk it captures: load it and keep it resident without simulating it, so its content
	 * cannot change. No timeout, because a case releases nothing and the end of its run ends the hold with it.
	 */
	public static final TicketType HOLD = new TicketType(TicketType.NO_TIMEOUT, TicketType.FLAG_LOADING);

	/**
	 * One snapshot as these assertions need it. The packet's canonical bytes are deliberately not kept: a case runs
	 * hundreds of ticks, and holding every capture of the plan would spend the run's heap on data nothing reads.
	 */
	public record Sent(UUID sessionId, int x, int z, long completedTick) {
		public static Sent of(SnapshotPackets.Snapshot snapshot) {
			return new Sent(snapshot.sessionId(), snapshot.x(), snapshot.z(), snapshot.completedTick());
		}
	}

	private SnapshotChainFixtures() {
	}

	/** The chain a case drives: it captures from this level, at the tick the case's own step names. */
	public static ServerChunkSnapshotChain chain(ServerLevel level, ServerChunkSnapshotChain.Ownership ownership,
			ServerChunkSnapshotChain.Sessions sessions, ServerChunkMarks marks) {
		return new ServerChunkSnapshotChain(level::getGameTime,
			new ServerChunkCaptures(
				d -> level.getServer().getLevel(ResourceKey.create(Registries.DIMENSION, d)),
				new ServerChunkEntities(), new ServerChunkRandoms(new ServerChunkSeeds(RandomSource.create())),
				CanonicalReader.SNAPSHOT_LIMITS),
			ownership, sessions, marks);
	}

	/** The session owns exactly these chunks, at generation zero. */
	public static ServerChunkSnapshotChain.Ownership owning(Identifier dimension, UUID session,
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
	public static ServerChunkSnapshotChain.Sessions still(Identifier dimension, int ownershipRadius,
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

	/** Every chunk of the square of this radius around the centre, the centre included. */
	public static List<ChunkPos> square(ChunkPos center, int radius) {
		var positions = new ArrayList<ChunkPos>();
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				positions.add(new ChunkPos(center.x() + dx, center.z() + dz));
			}
		}
		return positions;
	}

	/**
	 * The chunks one ring out from the centre, without the centre itself: the centre sorts before every ring, so a plan
	 * that owned it would start with the same chunk before and after a turn and hide which order is in force.
	 */
	public static List<ChunkPos> ring(ChunkPos center, int radius) {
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

	/** Hold every one of these chunks, so a capture finds it resident. */
	public static void request(ServerLevel level, List<ChunkPos> positions) {
		var source = level.getChunkSource();
		for (var position : positions) source.addTicketWithRadius(HOLD, position, 0);
	}

	/** Whether every one of these chunks is resident now, which is what a capture of it needs. */
	public static boolean allLoaded(ServerLevel level, List<ChunkPos> positions) {
		var source = level.getChunkSource();
		for (var position : positions) {
			if (source.getChunk(position.x(), position.z(), ChunkStatus.FULL, false) == null) return false;
		}
		return true;
	}
}
