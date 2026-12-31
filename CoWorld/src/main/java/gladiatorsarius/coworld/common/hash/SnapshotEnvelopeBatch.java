package gladiatorsarius.coworld.common.hash;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.PalettedContainer;

/** An exact-unit collection of owned envelope copies, not installed or fully validated chunk state. */
public final class SnapshotEnvelopeBatch {
	/** Boundary numbers describe the supplied root; they are not evidence of a current owner or attempt. */
	public record Envelope(ChunkPos position, long completedTick, long version, long generation, CompoundTag root) {
		public Envelope {
			Objects.requireNonNull(position, "position");
			Objects.requireNonNull(root, "root");
			if (completedTick < 0 || version < 0 || generation < 0) {
				throw new IllegalArgumentException("negative snapshot boundary");
			}
		}

		private Envelope copy() {
			return new Envelope(position, completedTick, version, generation, root.copy());
		}
	}

	private final TransferUnit unit;
	private final Map<ChunkPos, Envelope> envelopes;

	private SnapshotEnvelopeBatch(TransferUnit unit, Map<ChunkPos, Envelope> envelopes) {
		this.unit = unit;
		this.envelopes = Map.copyOf(envelopes);
	}

	/**
	 * Stage a list of already decoded and bounded roots against an independently supplied unit. The list
	 * and roots must not be changed during staging. Check inventory before copying or indexing any roots.
	 * The caller owns attempt identity, freshness, decode bounds and section validation before install.
	 */
	public static SnapshotEnvelopeBatch stage(TransferUnit expected, List<Envelope> records) {
		return stage(expected, records, true);
	}

	/**
	 * Stage roots taken without the published light, which the resident delta replay does: its substitution is
	 * light-neutral, so the unit it stages has no light rows to check and none to restore. Everything else - the
	 * member set, the scope, the shared sub-tick counter - is checked exactly as {@link #stage} checks it.
	 */
	public static SnapshotEnvelopeBatch stageWithoutPublishedLight(TransferUnit expected, List<Envelope> records) {
		return stage(expected, records, false);
	}

	private static SnapshotEnvelopeBatch stage(TransferUnit expected, List<Envelope> records, boolean publishedLight) {
		if (records.size() != expected.chunks().size()) throw new IllegalArgumentException("snapshot member count mismatch");
		var positions = new HashSet<ChunkPos>();
		for (var record : records) {
			if (!expected.chunks().contains(record.position())) throw new IllegalArgumentException("unexpected snapshot member");
			if (!positions.add(record.position())) throw new IllegalArgumentException("duplicate snapshot member");
		}
		var copies = new HashMap<ChunkPos, Envelope>();
		var roots = new HashMap<ChunkPos, CompoundTag>();
		for (var record : records) {
			var copy = record.copy();
			copies.put(copy.position(), copy);
			roots.put(copy.position(), copy.root());
		}
		if (publishedLight) {
			SnapshotAdapter.validateUnitEnvelopes(roots, expected);
		} else {
			SnapshotAdapter.validateUnitEnvelopesWithoutPublishedLight(roots, expected);
		}
		return new SnapshotEnvelopeBatch(expected, copies);
	}

	public TransferUnit unit() {
		return unit;
	}

	record TickRows(long completedTick, long subTickCount, ListTag blocks, ListTag fluids) {}

	/** Copies only native tick rows; the caller has already checked this member is in the expected unit. */
	TickRows copyTickRows(ChunkPos position) {
		var envelope = envelopes.get(position);
		var root = envelope.root();
		return new TickRows(envelope.completedTick(),
			root.getCompound("extra").orElseThrow().getLong("sub_tick_count").orElseThrow(),
			root.getList("block_ticks").orElseThrow().copy(), root.getList("fluid_ticks").orElseThrow().copy());
	}

	record BlockEventRows(long completedTick, ListTag events) {}

	/** Copies only the staged member's block events for native queue installation. */
	BlockEventRows copyBlockEventRows(ChunkPos position) {
		var envelope = envelopes.get(position);
		return new BlockEventRows(envelope.completedTick(),
			envelope.root().getCompound("extra").orElseThrow().getList("block_events").orElseThrow().copy());
	}

	record LightRows(long completedTick, boolean correct, ListTag layers) {}

	LightRows copyLightRows(ChunkPos position) {
		var envelope = envelopes.get(position);
		var extra = envelope.root().getCompound("extra").orElseThrow();
		return new LightRows(envelope.completedTick(), extra.getBoolean("light_correct").orElseThrow(),
			extra.getList("light").orElseThrow().copy());
	}

	long blockRowsTick(ChunkPos position) {
		return envelopes.get(position).completedTick();
	}

	/** Checks just the selected block-entity position; the caller validates the complete block_entities field. */
	List<PalettedContainer<BlockState>> stageBlockPalettesLive(ChunkPos position, BlockPos selected, LevelHeightAccessor target) {
		return stageBlockPalettesLive(position, List.of(selected), target);
	}

	/** Stages the block palettes, refusing a snapshot block entity at any slot the caller is about to replace. */
	List<PalettedContainer<BlockState>> stageBlockPalettesLive(ChunkPos position, Collection<BlockPos> selected,
			LevelHeightAccessor target) {
		var root = envelopes.get(position).root();
		for (var node : root.getList("block_entities").orElseThrow()) {
			if (!(node instanceof CompoundTag row)) continue;
			for (var slot : selected) {
				if (IntTag.valueOf(slot.getX()).equals(row.get("x")) && IntTag.valueOf(slot.getY()).equals(row.get("y"))
					&& IntTag.valueOf(slot.getZ()).equals(row.get("z"))) {
					throw new IllegalArgumentException("native block restore source slot has a snapshot block entity");
				}
			}
		}
		return BlockSnapshotRestore.stage(root.getList("blocks").orElseThrow(), target);
	}

	record ResidentMetadata(long completedTick, long inhabitedTime, ListTag heightmaps) {}

	/** Copies only the existing-chunk metadata needed by the paused heightmap/time restore. */
	ResidentMetadata copyResidentMetadata(ChunkPos position) {
		var envelope = envelopes.get(position);
		var extra = envelope.root().getCompound("extra").orElseThrow();
		return new ResidentMetadata(envelope.completedTick(), extra.getLong("inhabited_time").orElseThrow(),
			extra.getList("heightmaps").orElseThrow().copy());
	}

	record SelectedBlockEntityRow(long completedTick, ListTag rows) {}

	/** Selects exactly one absolute position without copying or interpreting the other block entities. */
	SelectedBlockEntityRow copySelectedBlockEntityRowLive(ChunkPos chunk, BlockPos position) {
		var envelope = envelopes.get(chunk);
		var selected = new ListTag();
		for (var node : envelope.root().getList("block_entities").orElseThrow()) {
			if (!(node instanceof CompoundTag row) || !IntTag.valueOf(position.getX()).equals(row.get("x"))
				|| !IntTag.valueOf(position.getY()).equals(row.get("y")) || !IntTag.valueOf(position.getZ()).equals(row.get("z"))) continue;
			if (!selected.isEmpty()) throw new IllegalArgumentException("duplicate selected snapshot block entity");
			selected.add(row.copy());
		}
		if (selected.isEmpty()) throw new IllegalArgumentException("selected snapshot block entity missing");
		return new SelectedBlockEntityRow(envelope.completedTick(), selected);
	}

	/** Copy only the validated entity list, without copying unrelated terrain sections. */
	ListTag entityRowsCopy(ChunkPos position) {
		return envelopes.get(position).root().getList("entities").orElseThrow().copy();
	}

	/** The returned root may be changed without changing staged data. */
	public Optional<Envelope> copyRecord(ChunkPos position) {
		return Optional.ofNullable(envelopes.get(position)).map(Envelope::copy);
	}
}
