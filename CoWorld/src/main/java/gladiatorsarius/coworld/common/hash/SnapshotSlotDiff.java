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
 * property is not mistaken for the same block, and the keys are built once per palette entry rather than once per cell
 * ({@link BlockSectionFormat#differingCells}).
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
		while (moreSections(differences, leftAt, left.size(), rightAt, right.size())) {
			int y = Math.min(sectionY(left, leftAt), sectionY(right, rightAt));
			var leftSection = takesSection(left, leftAt, y) ? left.get(leftAt++) : null;
			var rightSection = takesSection(right, rightAt, y) ? right.get(rightAt++) : null;
			compareCells(chunk, y, leftSection, rightSection, differences);
		}
		return new Result(differences);
	}

	/** The Y of the section at this index, or the highest value when the walk has already consumed that side. */
	private static int sectionY(List<BlockSectionFormat.Section> sections, int at) {
		return at < sections.size() ? sections.get(at).y() : Integer.MAX_VALUE;
	}

	/**
	 * Whether the section at this index is the one the walk is on, so the walk advances past it. A negated form of this
	 * answer leaves the index where it is and the loop never exits, which no test can kill; it is one named answer so
	 * the walk around it stays measured.
	 */
	private static boolean takesSection(List<BlockSectionFormat.Section> sections, int at, int y) {
		return at < sections.size() && sections.get(at).y() == y;
	}

	/**
	 * Whether the walk has another section to compare: a difference left to report and a side still to consume. A
	 * negated form of either half never lets both indexes advance, so the loop would never exit and no test can kill a
	 * hang; it is kept as one named condition so the rest of the loop stays measured.
	 */
	private static boolean moreSections(List<Difference> differences, int leftAt, int leftSize, int rightAt,
			int rightSize) {
		return underCap(differences) && (leftAt < leftSize || rightAt < rightSize);
	}

	/**
	 * Whether the walk has room for another difference. The cap's own boundary cannot be told from the original by a
	 * test that stops at the cap: the last allowed difference is added before this reads again.
	 */
	private static boolean underCap(List<Difference> differences) {
		return differences.size() < REPORTED_LIMIT;
	}

	private static void compareCells(ChunkPos chunk, int sectionY, BlockSectionFormat.Section left,
			BlockSectionFormat.Section right, List<Difference> out) {
		BlockSectionFormat.differingCells(left, right, cell -> {
			out.add(new Difference(new BlockPos(chunk.getMinBlockX() + (cell & 15), sectionY + (cell >>> 8),
				chunk.getMinBlockZ() + ((cell >>> 4) & 15))));
			return out.size() < REPORTED_LIMIT;
		});
	}
}
