package gladiatorsarius.coworld.common.hash;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Every block slot that differs between two canonical chunk roots of one chunk, with the plain state it held before
 * and the one it holds after, walked section by section in canonical order.
 *
 * <p>{@link SnapshotSlotDiff} answers the install's question - which one slot may be restored - and stops at two, so
 * it cannot describe a chunk that moved by more than that. This answers the other question: what changed, in full, in
 * the order the canonical format carries it.
 *
 * <p>Only the {@code blocks} field is compared. Entities, block entities, scheduled ticks, light and the rest of the
 * root are not slots and are not this class's answer; a caller that needs them compares them itself.
 *
 * <p>Two sections are compared by the canonical key of the state each cell holds, so a palette in a different order
 * cannot hide a difference and a property change is not mistaken for the same block, and the keys are built once per
 * palette entry rather than once per cell ({@link BlockSectionFormat#differingCells}). A section one side does not
 * carry is air on that side, which is how the format states an all-air section. The walk is section by section in
 * ascending section Y and, inside a section, cell by cell in the canonical (y, z, x) order {@link
 * BlockSectionFormat#cellIndex} defines.
 *
 * <p>A list that is not a valid canonical section list is refused rather than compared, and the answer is a list with
 * no cap: a delta that silently stopped at a bound would describe a chunk as smaller than it is. That refusal is the
 * decoder's, so it holds for every root the comparison decodes; a capture that is byte for byte the same section list
 * as the one it is compared with states no difference at all, and is answered without decoding either root (see
 * {@link #between(LevelHeightAccessor, ChunkPos, byte[], byte[], Identifier, CanonicalReader.Limits)}).
 */
public final class CanonicalChunkDelta {
	/** The state a cell holds in a section the root does not carry. */
	private static final BlockSectionFormat.PaletteEntry AIR =
		new BlockSectionFormat.PaletteEntry(BlockSectionFormat.AIR, new CompoundTag());

	/**
	 * One slot that differs.
	 *
	 * @param position the slot, in world block coordinates
	 * @param before the plain state the slot held in the first root
	 * @param after the plain state it holds in the second
	 */
	public record Slot(BlockPos position, PlainSlotState before, PlainSlotState after) {
		public Slot {
			Objects.requireNonNull(position, "position");
			Objects.requireNonNull(before, "before");
			Objects.requireNonNull(after, "after");
			if (before.equals(after)) throw new IllegalArgumentException("a slot that differs needs two states");
		}
	}

	private CanonicalChunkDelta() {
	}

	/**
	 * Compares the {@code blocks} field of two canonical roots of one chunk.
	 *
	 * @param level the height the two roots were captured at, which says which sections exist
	 * @param chunk the chunk both roots describe
	 * @param before the root the chunk held
	 * @param after the root it holds
	 * @return every differing slot, section by section in canonical order
	 */
	public static List<Slot> between(LevelHeightAccessor level, ChunkPos chunk, CompoundTag before, CompoundTag after) {
		Objects.requireNonNull(level, "level");
		Objects.requireNonNull(chunk, "chunk");
		Objects.requireNonNull(before, "before");
		Objects.requireNonNull(after, "after");
		return between(level, chunk, blocks(before), blocks(after));
	}

	/**
	 * The same comparison on the canonical bytes, decoded at the chunk they name.
	 *
	 * <p>A chunk that did not move is captured to the same section bytes twice, and a delta runs on every tracked chunk
	 * of a unit on every completed tick whether or not it moved. Two captures that carry the same {@code blocks} member
	 * hold the same rows, so no cell of theirs can differ and the answer is empty without either root being decoded.
	 * Only a chunk that moved is decoded, and there every rule of the format is checked exactly as before.
	 *
	 * <p>The member is compared in the bytes and refuses nothing: a root whose member this walk cannot read is decoded,
	 * so a malformed root is still refused by the decoder's own rules instead of being answered here.
	 */
	public static List<Slot> between(LevelHeightAccessor level, ChunkPos chunk, byte[] before, byte[] after,
			Identifier dimension, CanonicalReader.Limits limits) {
		Objects.requireNonNull(before, "before");
		Objects.requireNonNull(after, "after");
		if (CanonicalBlocksMember.identical(before, after)) return List.of();
		return between(level, chunk, SnapshotAdapter.decodeRoot(before, limits, dimension, chunk),
			SnapshotAdapter.decodeRoot(after, limits, dimension, chunk));
	}

	private static List<Slot> between(LevelHeightAccessor level, ChunkPos chunk, ListTag before, ListTag after) {
		int minY = level.getMinY();
		int sectionCount = level.getHeight() >>> 4;
		// Two identical lists hold the same rows, so no cell can differ and no section has to be built: the rules are
		// still every one of decode's, checked over the packed words, which writes no cell array at all. A per-tick
		// delta mostly runs on chunks that did not move, and the cell walk was its whole cost.
		if (before.equals(after)) {
			BlockSectionFormat.validate(before, minY, sectionCount);
			return List.of();
		}
		// A chunk that did move is still mostly rows that did not: only a row the two captures disagree about holds a
		// cell that can differ, so only those rows are built (see differingSections).
		var slots = new ArrayList<Slot>();
		BlockSectionFormat.differingSections(before, after, minY, sectionCount,
			(y, leftSection, rightSection) -> compareCells(chunk, y, leftSection, rightSection, slots));
		return List.copyOf(slots);
	}

	private static void compareCells(ChunkPos chunk, int sectionY, BlockSectionFormat.Section left,
			BlockSectionFormat.Section right, List<Slot> out) {
		List<BlockSectionFormat.PaletteEntry> leftPalette = entries(left);
		List<BlockSectionFormat.PaletteEntry> rightPalette = entries(right);
		int[] leftCells = cells(left);
		int[] rightCells = cells(right);
		BlockSectionFormat.differingCells(left, right, cell -> {
			out.add(new Slot(
				new BlockPos(chunk.getMinBlockX() + (cell & 15), sectionY + (cell >>> 8),
					chunk.getMinBlockZ() + ((cell >>> 4) & 15)),
				new PlainSlotState(stateId(leftPalette.get(leftCells[cell]))),
				new PlainSlotState(stateId(rightPalette.get(rightCells[cell])))));
			return true;
		});
	}

	/**
	 * The state as the parser reads it back: the state name, then its properties in name order. The format's own key
	 * separates names and values with a control character for comparison only, so it is not what travels here.
	 */
	private static String stateId(BlockSectionFormat.PaletteEntry entry) {
		var properties = new TreeMap<String, String>();
		var tag = entry.properties();
		for (String name : tag.keySet()) {
			if (!(tag.get(name) instanceof StringTag value)) {
				throw new IllegalArgumentException("snapshot block property is not a string");
			}
			properties.put(name, value.value());
		}
		if (properties.isEmpty()) return entry.state();
		var id = new StringBuilder(entry.state()).append('[');
		boolean first = true;
		for (var property : properties.entrySet()) {
			if (!first) id.append(',');
			id.append(property.getKey()).append('=').append(property.getValue());
			first = false;
		}
		return id.append(']').toString();
	}

	private static List<BlockSectionFormat.PaletteEntry> entries(BlockSectionFormat.Section section) {
		return section == null ? List.of(AIR) : section.palette();
	}

	private static int[] cells(BlockSectionFormat.Section section) {
		return section == null ? new int[BlockSectionFormat.CELLS] : section.cells();
	}

	private static ListTag blocks(CompoundTag root) {
		return root.getList("blocks")
			.orElseThrow(() -> new IllegalArgumentException("the root carries no block list"));
	}
}
