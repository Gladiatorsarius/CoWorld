package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.ChunkSnapshotCapture;
import gladiatorsarius.coworld.common.hash.ResidentChunkBlockRestore;
import gladiatorsarius.coworld.common.hash.ResidentChunkSnapshotInstall;
import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.common.hash.SnapshotAdapter;
import gladiatorsarius.coworld.common.hash.SnapshotSlotDiff;
import gladiatorsarius.coworld.common.protocol.SnapshotPackets;
import gladiatorsarius.coworld.common.sync.ChunkCatchUp;
import gladiatorsarius.coworld.common.sync.ChunkCatchUpSession;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Installs one snapshot the real server sent into this child's copy of a chunk it owns.
 *
 * <p>The order is refusal first: the child must own the unit at exactly the generation the snapshot names, the level
 * must not be handling a tick, and the chunk must be a plain {@code LevelChunk}. Only then is any state touched.
 *
 * <p>The install primitive accepts one differing block slot, so the destination finds that slot itself: the child
 * captures its own chunk, compares it with the incoming bytes, and asks {@link SnapshotSlotDiff} - which uses the
 * install's own index arithmetic - for the one slot. Equal bytes mean nothing to write and any slot will do; more
 * than one difference is refused, because the primitive would refuse it anyway and a refusal is not an install.
 *
 * <p>The chunk's random state comes from the snapshot's own {@code random} root, which the capture wrote from a
 * {@code RngCapture.PartitionState} and which reads back as one. Adopting the source's stream is what a destination
 * continuing the source's simulation does; inventing one would change the simulation.
 *
 * <p>Server thread only, at a paused tail, like the primitive it calls.
 */
public final class SubServerSnapshotInstall {
	/** What one install attempt did. Only {@link #INSTALLED} means any state changed. */
	public enum Outcome {
		INSTALLED,
		/** The child does not own this unit at the generation the snapshot names. */
		REFUSED_NOT_OWNED,
		/** The level is handling a tick, so there is no paused tail to install at. */
		REFUSED_NOT_PAUSED,
		/** The chunk is not a plain level chunk; a mod's chunk subclass is not something this slice installs into. */
		REFUSED_NOT_A_PLAIN_CHUNK,
		/** The chunk differs from the snapshot in more than one block slot, or in something other than one slot. */
		REFUSED_NOT_ONE_SLOT,
		/** The one differing slot is a block pair the one-slot restore does not handle. */
		REFUSED_UNSUPPORTED_PAIR,
		/** The arguments or the snapshot's own bytes are unusable. */
		REFUSED_MALFORMED,
		/** The primitive threw; it installs all of a cycle or none of it, so nothing is installed. */
		FAILED
	}

	/** The boundary this child's copy of the chunk now continues from. */
	public record Anchor(ChunkPos position, long completedTick, long version, long generation) {
		public Anchor {
			Objects.requireNonNull(position, "position");
		}
	}

	/** One attempt's answer: the outcome, and the anchor only when something was installed. */
	public record Result(Outcome outcome, Anchor anchor) {
		public Result {
			Objects.requireNonNull(outcome, "outcome");
		}

		public boolean installed() {
			return outcome == Outcome.INSTALLED && anchor != null;
		}
	}

	private SubServerSnapshotInstall() {
	}

	/**
	 * Installs the snapshot into this child's chunk at a paused tail.
	 *
	 * @param entities the chunk's own entities, which the capture compares as part of the chunk
	 */
	public static Result install(ServerLevel level, SubServerOwnership ownership, SnapshotPackets.Snapshot snapshot,
								 ChunkCatchUpSession session, CanonicalReader.Limits limits,
								 List<? extends Entity> entities) {
		if (level == null || ownership == null || snapshot == null || session == null || limits == null
				|| entities == null) {
			return new Result(Outcome.REFUSED_MALFORMED, null);
		}
		var position = new ChunkPos(snapshot.x(), snapshot.z());
		var unit = new TransferUnit(snapshot.dimension(), Set.of(position));
		if (ownership.generation(unit).orElse(Long.MIN_VALUE) != snapshot.generation()) {
			return refuse(Outcome.REFUSED_NOT_OWNED, snapshot, "not owned at this generation");
		}
		if (!level.dimension().identifier().equals(snapshot.dimension())) {
			return refuse(Outcome.REFUSED_MALFORMED, snapshot, "another dimension");
		}
		if (level.isHandlingTick()) {
			return refuse(Outcome.REFUSED_NOT_PAUSED, snapshot, "the level is handling a tick");
		}
		LevelChunk chunk = level.getChunk(position.x(), position.z());
		if (chunk.getClass() != LevelChunk.class) {
			return refuse(Outcome.REFUSED_NOT_A_PLAIN_CHUNK, snapshot, "not a plain level chunk");
		}
		if (session.state() != ChunkCatchUpSession.State.AWAITING_SNAPSHOT) {
			return refuse(Outcome.REFUSED_MALFORMED, snapshot, "the session is not awaiting a snapshot");
		}
		try {
			var boundary = new ChunkCatchUp.Boundary(snapshot.completedTick(), snapshot.version());
			var scope = new ChunkCatchUp.Scope(session.attempt(), snapshot.dimension(), position, snapshot.generation());
			byte[] wanted = snapshot.canonical();
			var wantedRoot = SnapshotAdapter.decodeRoot(wanted, limits, snapshot.dimension(), position);
			var partition = RngCapture.PartitionState.read(wantedRoot.getCompound("random")
				.orElseThrow(() -> new IllegalArgumentException("the snapshot carries no random root")));
			var partitions = new RngCapture.Partitions();
			partitions.install(position, partition);
			var before = ChunkSnapshotCapture.captureAtTickTail(level, chunk, snapshot.completedTick(), entities,
				partitions);
			BlockPos slot;
			if (Arrays.equals(before, wanted)) {
				slot = new BlockPos(position.getMinBlockX(), level.getMinY(), position.getMinBlockZ());
			} else {
				var beforeRoot = SnapshotAdapter.decodeRoot(before, limits, snapshot.dimension(), position);
				var wantedBlocks = wantedRoot.getList("blocks")
					.orElseThrow(() -> new IllegalArgumentException("the snapshot carries no block list"));
				var beforeBlocks = beforeRoot.getList("blocks")
					.orElseThrow(() -> new IllegalArgumentException("the chunk capture carries no block list"));
				var only = SnapshotSlotDiff.between(level, position, beforeBlocks, wantedBlocks).only().orElse(null);
				if (only == null) {
					return refuse(Outcome.REFUSED_NOT_ONE_SLOT, snapshot, "more than one block slot differs");
				}
				slot = only.slot();
			}
			var expected = new ResidentChunkSnapshotInstall.ExpectedBaseline(session.attempt(), scope, boundary, slot,
				chunk.getBlockState(slot));
			ResidentChunkSnapshotInstall.installFirstAtPausedTickTail(level, chunk, session, expected,
				snapshot.generation(), boundary, wanted, limits, entities, partitions);
			return new Result(Outcome.INSTALLED,
				new Anchor(position, snapshot.completedTick(), snapshot.version(), snapshot.generation()));
		} catch (ResidentChunkBlockRestore.UnsupportedBlockPairException unsupported) {
			return refuse(Outcome.REFUSED_UNSUPPORTED_PAIR, snapshot,
				"the one-slot restore does not handle this block pair");
		} catch (RuntimeException failure) {
			CoWorldLog.debug("[subserver] snapshot install failed chunk={} reason={}",
				position.x() + "," + position.z(), failure.getMessage());
			return new Result(Outcome.FAILED, null);
		}
	}

	private static Result refuse(Outcome outcome, SnapshotPackets.Snapshot snapshot, String reason) {
		CoWorldLog.debug("[subserver] snapshot refused chunk={} reason={}", snapshot.x() + "," + snapshot.z(), reason);
		return new Result(outcome, null);
	}
}
