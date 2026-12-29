package gladiatorsarius.coworld.common.hash;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Which block cells differ between two canonical chunk roots, walked section by section in the order the sectioned
 * {@code blocks} field carries them.
 *
 * <p>This exists because the resident snapshot install accepts one differing block slot and needs that slot as an
 * argument, and the destination is the only side that knows its own state. Two sections are compared by the canonical
 * key of the state each cell holds, so a palette in a different order cannot hide a difference and a difference in a
 * property is not mistaken for the same block.
 *
 * <p>It answers only what it can: the differing slots, up to a small bound. Anything else about the two roots -
 * entities, block entities, scheduled ticks, light - is the install's own comparison, which refuses when more than
 * the selected slot differs.
 */
public final class SnapshotSlotDiff {
	/** How many differing slots are worth finding; past this the answer is "too many to install". */
	public static final int REPORTED_LIMIT = 2;

	/** One slot that differs. */
	public record Difference(BlockPos slot) {
		public Difference {
			Objects.requireNonNull(slot, "slot");
		}
	}

	/**
	 * What the comparison found.
	 *
	 * <p>{@code differing} counts the differences found up to {@link #REPORTED_LIMIT}, so a value of that limit
	 * means "at least that many" and never an exact total.
	 */
	public record Result(List<Difference> differing) {
		public Result {
			differing = List.copyOf(differing);
		}

		/** The one slot that differs, when exactly one does. */
		public Optional<Difference> only() {
			return differing.size() == 1 ? Optional.of(differing.getFirst()) : Optional.empty();
		}

		public boolean none() {
			return differing.isEmpty();
		}

		public boolean tooMany() {
			return differing.size() >= REPORTED_LIMIT;
		}
	}

	private SnapshotSlotDiff() {
	}

	/**
	 * Compares the two block lists of one chunk. A list that is not a valid canonical section list is refused rather
	 * than compared.
	 */
	public static Result between(LevelHeightAccessor level, ChunkPos chunk, ListTag before, ListTag wanted) {
		Objects.requireNonNull(level, "level");
		Objects.requireNonNull(chunk, "chunk");
		Objects.requireNonNull(before, "before");
		Objects.requireNonNull(wanted, "wanted");
		int minY = level.getMinY();
		int sectionCount = level.getHeight() >>> 4;
		var left = BlockSectionFormat.decode(before, minY, sectionCount);
		var right = BlockSectionFormat.decode(wanted, minY, sectionCount);
		var differences = new ArrayList<Difference>(REPORTED_LIMIT);
		int leftAt = 0;
		int rightAt = 0;
		while (differences.size() < REPORTED_LIMIT && (leftAt < left.size() || rightAt < right.size())) {
			int y = Math.min(leftAt < left.size() ? left.get(leftAt).y() : Integer.MAX_VALUE,
				rightAt < right.size() ? right.get(rightAt).y() : Integer.MAX_VALUE);
			var leftSection = leftAt < left.size() && left.get(leftAt).y() == y ? left.get(leftAt++) : null;
			var rightSection = rightAt < right.size() && right.get(rightAt).y() == y ? right.get(rightAt++) : null;
			compareCells(chunk, y, leftSection, rightSection, differences);
		}
		return new Result(differences);
	}

	private static void compareCells(ChunkPos chunk, int sectionY, BlockSectionFormat.Section left,
			BlockSectionFormat.Section right, List<Difference> out) {
		List<String> leftKeys = keys(left);
		List<String> rightKeys = keys(right);
		int[] leftCells = cells(left);
		int[] rightCells = cells(right);
		for (int cell = 0; cell < BlockSectionFormat.CELLS && out.size() < REPORTED_LIMIT; cell++) {
			if (leftKeys.get(leftCells[cell]).equals(rightKeys.get(rightCells[cell]))) continue;
			out.add(new Difference(new BlockPos(chunk.getMinBlockX() + (cell & 15), sectionY + (cell >>> 8),
				chunk.getMinBlockZ() + ((cell >>> 4) & 15))));
		}
	}

	private static List<String> keys(BlockSectionFormat.Section section) {
		if (section == null) return List.of(BlockSectionFormat.AIR);
		var keys = new ArrayList<String>(section.palette().size());
		for (BlockSectionFormat.PaletteEntry entry : section.palette()) {
			keys.add(BlockSectionFormat.key(entry.state(), entry.properties()));
		}
		return keys;
	}

	private static int[] cells(BlockSectionFormat.Section section) {
		return section == null ? new int[BlockSectionFormat.CELLS] : section.cells();
	}
}
