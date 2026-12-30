package gladiatorsarius.coworld.server.deltasync;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Change;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Frontier;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Header;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Target;
import gladiatorsarius.coworld.common.hash.PlainSlotState;
import gladiatorsarius.coworld.common.hash.ResidentChangeRecord;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.sync.ServerChunkVersions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Where one accepted owner cycle lands on the real server: the block each record carries, and the boundary every
 * frontier chunk reaches.
 *
 * <p>docs/delta-sync.md makes the install all-or-none: "If any record fails validation, install none of that cycle. A
 * cycle affecting several owned chunks cannot be partially visible as an accepted result." So this class works in two
 * phases. {@link #plan} reads the cycle and refuses anything it cannot stand behind - an undecodable payload, a record
 * whose position is not in its own chunk, an entity-group record this path does not carry - and produces the exact
 * writes and boundary anchors, touching nothing. {@link #apply} then performs them, and a failure at any point rolls
 * every write of that cycle back before it reports the refusal.
 *
 * <p>The write is silent on purpose. The real server is not the owner: it must not fire neighbour updates, schedule
 * ticks, wake block entities or run redstone for a chunk a child simulates. {@link PlainSlotState} already refuses the
 * states whose change would need more than this one write (a block entity, a light source, a heightmap class change),
 * so the section write is the whole effect of the change. The chunk is marked unsaved so the authoritative stored copy
 * keeps the result.
 *
 * <p>The boundary is the same cycle's frontier: each chunk's completed tick and version are anchored in
 * {@link ServerChunkVersions}, which refuses a boundary older than the one the chunk already has. That anchor is what
 * makes the server's next snapshot or delta name the right base.
 *
 * <p>This installs state the caller has already admitted. It does not decide ownership or generation (the admission
 * did), decode the frontier's meaning, prove a digest, or send anything.
 */
public final class ServerChunkInstall {
	/**
	 * Where one planned write lands and how it is taken back. The live implementation is the real server's own level;
	 * a test supplies a fake, so the ordering, the rollback and every refusal are provable without a running game.
	 */
	public interface Slots {
		/** Write one slot, or throw {@link Refused} when it cannot be written. */
		void write(Write write);

		/** Put back the state a successful write replaced. */
		void restore(Write write);
	}

	/** Why one cycle cannot be installed. Every one of these installs nothing. */
	public enum Refusal {
		/** The record's payload is not one this version understands. */
		UNDECODABLE_RECORD,
		/** A record's target is an entity group, which the block path does not carry. */
		GROUP_RECORD,
		/** A record's position is not inside the chunk the record names. */
		OUTSIDE_CHUNK,
		/** A frontier names an entity group, which this path cannot install. */
		ENTITY_GROUPS_UNSUPPORTED,
		/** The server has no level for the record's dimension. */
		NO_LEVEL,
		/** The chunk is not loaded on the real server, so there is nothing to write and nothing to keep in step. */
		CHUNK_NOT_LOADED,
		/** The level is handling a tick; a cycle installs at a completed boundary, not inside one. */
		LEVEL_TICKING,
		/** A state string is not a state this server's block registry knows. */
		UNKNOWN_STATE,
		/** The change would need more than one write (a block entity, light, or a heightmap class change). */
		NOT_ONE_WRITE,
		/** The slot does not hold the state the record says it held, so the cycle was computed on other state. */
		STATE_MISMATCH,
		/** The chunk's boundary would not move forward, so the server cannot stand behind this version. */
		VERSION_REFUSED,
		/** A write failed and could not be undone; the chunk needs a fresh snapshot. */
		ROLLBACK_FAILED
	}

	/** One cycle that cannot be installed, with the step that refused it. */
	public static final class Refused extends RuntimeException {
		private final Refusal refusal;

		public Refused(Refusal refusal, String detail) {
			super(refusal + ": " + detail);
			this.refusal = Objects.requireNonNull(refusal, "refusal");
		}

		public Refusal refusal() {
			return refusal;
		}
	}

	/** One block a cycle carries: the chunk it belongs to, the slot, and the state it holds and must hold. */
	public record Write(Chunk chunk, BlockPos position, PlainSlotState from, PlainSlotState to) {
		public Write {
			Objects.requireNonNull(chunk, "chunk");
			position = Objects.requireNonNull(position, "position").immutable();
			Objects.requireNonNull(from, "from");
			Objects.requireNonNull(to, "to");
		}
	}

	/** One frontier chunk's completed tick and version, which the server's bookkeeping takes over. */
	public record Anchor(Chunk chunk, long tick, long version) {
		public Anchor {
			Objects.requireNonNull(chunk, "chunk");
			if (tick < 0 || version < 0) throw new IllegalArgumentException("negative chunk boundary");
		}
	}

	/** Everything one cycle installs, decided before anything is touched. */
	public record Plan(List<Write> writes, List<Anchor> anchors) {
		public Plan {
			writes = List.copyOf(writes);
			anchors = List.copyOf(anchors);
		}
	}

	private final Slots slots;
	private final ServerChunkVersions versions;

	public ServerChunkInstall(Slots slots, ServerChunkVersions versions) {
		this.slots = Objects.requireNonNull(slots, "slots");
		this.versions = Objects.requireNonNull(versions, "versions");
	}

	/**
	 * Read one admitted cycle and decide what it installs, or refuse it without touching anything. Only structural
	 * checks happen here; the states are parsed by the slots seam in {@link #apply}, where the live level supplies the
	 * registry to parse them against.
	 */
	public static Plan plan(Header header, Map<Target, Change> records) {
		Objects.requireNonNull(header, "header");
		Objects.requireNonNull(records, "records");
		var writes = new ArrayList<Write>();
		for (var entry : records.entrySet()) {
			if (!(entry.getKey() instanceof Chunk chunk)) throw new Refused(Refusal.GROUP_RECORD, "entity group record");
			var change = entry.getValue();
			var payload = ResidentChangeRecord.decode(change.encoded())
				.orElseThrow(() -> new Refused(Refusal.UNDECODABLE_RECORD, "record payload"));
			for (var slot : payload.slots()) {
				var position = slot.position();
				if (position.getX() >> 4 != chunk.x() || position.getZ() >> 4 != chunk.z()) {
					throw new Refused(Refusal.OUTSIDE_CHUNK, "position " + position + " in " + chunk);
				}
				writes.add(new Write(chunk, position, slot.from(), slot.to()));
			}
		}
		var anchors = new ArrayList<Anchor>();
		for (Frontier frontier : header.frontiers().values()) {
			if (!frontier.entityGroups().isEmpty()) {
				throw new Refused(Refusal.ENTITY_GROUPS_UNSUPPORTED, frontier.entityGroups().size() + " groups");
			}
			for (var entry : frontier.chunks().entrySet()) {
				anchors.add(new Anchor(entry.getKey(), frontier.tick(), entry.getValue().version()));
			}
		}
		return new Plan(writes, anchors);
	}

	/**
	 * Perform one planned cycle. Every write happens first and every boundary anchor second, because an anchor is the
	 * server's promise that the state it stores is the state that version names: a write that fails after the anchor
	 * would leave the promise false. A failure anywhere undoes every write of the cycle before it is reported.
	 */
	public void apply(Plan plan) {
		Objects.requireNonNull(plan, "plan");
		var undo = new ArrayList<Undo>();
		try {
			for (Write write : plan.writes()) {
				undo.add(write(write));
			}
			for (Anchor anchor : plan.anchors()) {
				var key = new ChunkHashComparer.ChunkKey(Identifier.parse(anchor.chunk().dimension()),
					new ChunkPos(anchor.chunk().x(), anchor.chunk().z()));
				if (!versions.anchor(key, anchor.tick(), anchor.version())) {
					throw new Refused(Refusal.VERSION_REFUSED, "boundary " + anchor.tick() + "/" + anchor.version());
				}
			}
		} catch (RuntimeException failure) {
			for (int index = undo.size() - 1; index >= 0; index--) {
				try {
					undo.get(index).apply();
				} catch (RuntimeException rollback) {
					var refused = new Refused(Refusal.ROLLBACK_FAILED, "cycle write could not be undone");
					if (failure != rollback) refused.addSuppressed(rollback);
					throw refused;
				}
			}
			throw failure;
		}
	}

	/** One slot written, and the state it held, so the cycle can be undone as a whole. */
	private record Undo(Runnable undo) {
		void apply() {
			undo.run();
		}
	}

	private Undo write(Write write) {
		slots.write(write);
		return new Undo(() -> slots.restore(write));
	}

}
