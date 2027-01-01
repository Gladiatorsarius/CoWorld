package gladiatorsarius.coworld.server.handover;

import java.util.List;
import java.util.Objects;
import java.util.Set;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.ResidentChunkGeneralInstall;
import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.common.hash.ScheduledTickClock;
import gladiatorsarius.coworld.common.hash.SnapshotAdapter;
import gladiatorsarius.coworld.common.hash.SnapshotEnvelopeBatch;
import gladiatorsarius.coworld.server.sync.ChunkEntityLoad;
import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * Installs one member of a hand-back on the real server's own copy of that chunk.
 *
 * <p>This is the destination half of a hand-back: the state arrived from the committed source through {@link
 * HandBackSnapshotIntake} and was assembled by {@link HandBackSnapshotAssembly}, and this writes it where the chunk
 * lives, at a paused tick tail, and verifies the result by recapturing. It mirrors the child's install in the other
 * direction ({@code SubServerSnapshotInstall}): the state's scheduled due times sit on the source's clock, so they are
 * moved onto this level's clock by the offset between the boundary it was captured at and this level's own completed
 * tick, and the general install replaces terrain, block entities, metadata, scheduled queues, light, entities and the
 * random state together.
 *
 * <p>It refuses rather than guesses: a chunk that is not resident (the lookup never loads one), a level in the middle
 * of its tick, another dimension and a state the adapter cannot decode are each a refusal with its reason, and a
 * refusal installs nothing that the caller may attest. A chunk whose own saved entities are not in the level yet is
 * {@link Outcome#DEFERRED} instead: nothing is written, and the caller offers the member again at a later tail. {@link Outcome#PENDING_VERIFICATION} is not success either: the
 * engine publishes the queued light on its own thread, so the caller verifies at a later paused tail with {@link
 * #verify}.
 *
 * <p>Server thread only, like every install.
 */
public final class HandBackMemberInstall {
	/** What one member's install did. Only {@link #INSTALLED} may be attested to the coordinator. */
	public enum Outcome {
		INSTALLED,
		/** Written, with the light queued for the engine's own thread: verify at a later paused tail. */
		PENDING_VERIFICATION,
		/** The level is in the middle of its tick, so the chunk is not at a paused boundary. */
		NOT_PAUSED,
		/**
		 * Nothing was written: the chunk's own saved members are not in the level yet and the state carries members, so
		 * replacing the set now would read the chunk as holding nothing. The caller offers the same member again at a
		 * later paused tail; the question is {@link ChunkEntityLoad}'s, which the child's install asks too.
		 */
		DEFERRED,
		/** The chunk is not resident, so there is nothing to write into; nothing was loaded. */
		NOT_RESIDENT,
		/** The state names another dimension, or its payload does not decode. */
		MALFORMED,
		/** The general install refused or failed; the chunk may hold part of the state, which the caller reports. */
		REFUSED
	}

	/** One member's result, with the frontier to attest when it installed. */
	public record Result(Outcome outcome, HandoverPackets.Frontier frontier, String reason) {
		public Result {
			Objects.requireNonNull(outcome, "outcome");
		}

		public boolean installed() {
			return outcome == Outcome.INSTALLED;
		}

		public boolean pending() {
			return outcome == Outcome.PENDING_VERIFICATION;
		}

		/** Whether nothing was written and the same member may be offered again at a later tail. */
		public boolean deferred() {
			return outcome == Outcome.DEFERRED;
		}
	}

	private HandBackMemberInstall() {
	}

	/**
	 * Write one assembled member into its chunk and verify it.
	 *
	 * @param entities the destination chunk's own entities, which the verification capture compares as part of it
	 */
	public static Result install(ServerLevel level, HandBackSnapshotAssembly.Assembled state,
			CanonicalReader.Limits limits, List<? extends Entity> entities) {
		Objects.requireNonNull(level, "level");
		Objects.requireNonNull(state, "state");
		Objects.requireNonNull(limits, "limits");
		Objects.requireNonNull(entities, "entities");
		ChunkPos position = state.chunk();
		if (!level.dimension().identifier().equals(state.dimension())) {
			return refuse(Outcome.MALFORMED, "another dimension");
		}
		if (level.isHandlingTick()) return refuse(Outcome.NOT_PAUSED, "the level is handling a tick");
		LevelChunk chunk = level.getChunkSource().getChunkNow(position.x(), position.z());
		if (chunk == null || chunk.getClass() != LevelChunk.class) {
			return refuse(Outcome.NOT_RESIDENT, "not a resident plain level chunk");
		}
		try {
			// The state states its scheduled due times on the source's clock; this level reads them on its own, so
			// they move by the offset this install fixes: source tick = level tick + offset.
			long offset = Math.subtractExact(state.completedTick(), level.getGameTime());
			byte[] wanted = ScheduledTickClock.shifted(state.canonical(), -offset, limits);
			var root = SnapshotAdapter.decodeRoot(wanted, limits, state.dimension(), position);
			// The entity replace reads the level to decide which members leave, so a chunk whose own saved members are
			// still on their way into it looks like a chunk that holds nothing: the install would add this state's
			// members beside copies of the destination's own, and the verification would refuse the chunk for a count
			// it created itself. The child's install takes the same wait (`SubServerSnapshotInstall`), and both ask it
			// in `ChunkEntityLoad` so the ordering rule has one home. Nothing is written here, so the caller may offer
			// the member again at a later tail.
			if (ChunkEntityLoad.pending(level, position, root)) {
				CoWorldLog.info("[handover] hand-back member waits for the chunk's entities chunk={},{} tick={}",
					position.x(), position.z(), level.getGameTime());
				return refuse(Outcome.DEFERRED, "the chunk's own entities are not loaded");
			}
			var partition = RngCapture.PartitionState.read(root.getCompound("random")
				.orElseThrow(() -> new IllegalArgumentException("the state carries no random root")));
			var partitions = new RngCapture.Partitions();
			partitions.install(position, partition);
			var envelope = new SnapshotEnvelopeBatch.Envelope(position, level.getGameTime(), state.version(),
				state.generation(), root);
			var batch = SnapshotEnvelopeBatch.stage(new TransferUnit(state.dimension(), Set.of(position)),
				List.of(envelope));
			var outcome = ResidentChunkGeneralInstall.installAtPausedTickTail(level, chunk, root, wanted, batch,
				limits, entities, partitions);
			return switch (outcome) {
				case INSTALLED -> new Result(Outcome.INSTALLED,
					new HandoverPackets.Frontier(state.completedTick(), state.version()), null);
				case PENDING_VERIFICATION -> new Result(Outcome.PENDING_VERIFICATION,
					new HandoverPackets.Frontier(state.completedTick(), state.version()), null);
				default -> refuse(Outcome.REFUSED, outcome.name());
			};
		} catch (RuntimeException refused) {
			CoWorldLog.debug("[handover] hand-back member install refused chunk={},{} reason={}", position.x(),
				position.z(), refused.getMessage());
			return refuse(Outcome.MALFORMED, refused.getMessage());
		}
	}

	/**
	 * Verify a member that installed with the light still queued, at a later paused tail. The wanted bytes are rebuilt
	 * exactly as {@link #install} built them, so the comparison is against the state that was asked for.
	 */
	public static Result verify(ServerLevel level, HandBackSnapshotAssembly.Assembled state,
			CanonicalReader.Limits limits, List<? extends Entity> entities) {
		Objects.requireNonNull(level, "level");
		Objects.requireNonNull(state, "state");
		ChunkPos position = state.chunk();
		if (level.isHandlingTick()) return refuse(Outcome.NOT_PAUSED, "the level is handling a tick");
		LevelChunk chunk = level.getChunkSource().getChunkNow(position.x(), position.z());
		if (chunk == null || chunk.getClass() != LevelChunk.class) {
			return refuse(Outcome.NOT_RESIDENT, "not a resident plain level chunk");
		}
		try {
			long offset = Math.subtractExact(state.completedTick(), level.getGameTime());
			byte[] wanted = ScheduledTickClock.shifted(state.canonical(), -offset, limits);
			var root = SnapshotAdapter.decodeRoot(wanted, limits, state.dimension(), position);
			var partition = RngCapture.PartitionState.read(root.getCompound("random")
				.orElseThrow(() -> new IllegalArgumentException("the state carries no random root")));
			var partitions = new RngCapture.Partitions();
			partitions.install(position, partition);
			var envelope = new SnapshotEnvelopeBatch.Envelope(position, level.getGameTime(), state.version(),
				state.generation(), root);
			var batch = SnapshotEnvelopeBatch.stage(new TransferUnit(state.dimension(), Set.of(position)),
				List.of(envelope));
			var outcome = ResidentChunkGeneralInstall.verifyAtPausedTickTail(level, chunk, root, wanted, batch, limits,
				entities, partitions);
			return switch (outcome) {
				case INSTALLED -> new Result(Outcome.INSTALLED,
					new HandoverPackets.Frontier(state.completedTick(), state.version()), null);
				// A busy light engine, or light the engine has not published yet, is a tail to verify at later: the
				// caller asks again while the result is pending, which is what this outcome is for.
				case PENDING_VERIFICATION -> new Result(Outcome.PENDING_VERIFICATION, null, null);
				default -> refuse(Outcome.REFUSED, outcome.name());
			};
		} catch (RuntimeException refused) {
			return refuse(Outcome.MALFORMED, refused.getMessage());
		}
	}

	private static Result refuse(Outcome outcome, String reason) {
		return new Result(outcome, null, reason);
	}
}
