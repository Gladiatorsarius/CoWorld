package gladiatorsarius.coworld.common.hash;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;

import java.util.Objects;
import java.util.Optional;

/**
 * Which block slots differ between two canonical chunk roots, in the flat block-list order the canonical format uses.
 *
 * <p>This exists because the resident snapshot install accepts one differing block slot and needs that slot and its
 * old state as arguments, and the destination is the only side that knows its own state. The index arithmetic is
 * {@link ResidentChunkSnapshotInstall#blockIndex}, not a copy: the install compares at that index, so a caller that
 * found its slot any other way could agree with the install by accident and disagree in fact.
 *
 * <p>It answers only what it can: the differing slots, up to a small bound. Anything else about the two roots -
 * entities, block entities, scheduled ticks, light - is the install's own comparison, which refuses when more than
 * the selected slot differs.
 */
public final class SnapshotSlotDiff {
	/** How many differing slots are worth finding; past this the answer is "too many to install". */
	public static final int REPORTED_LIMIT = 2;

	/** One slot that differs, with the old state's block-list index for a caller that wants to log it. */
	public record Difference(BlockPos slot, int index) {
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
	public record Result(java.util.List<Difference> differing) {
		public Result {
			differing = java.util.List.copyOf(differing);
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
	 * Compares two block lists of one chunk. A size mismatch is reported as {@link #REPORTED_LIMIT} differences
	 * because the roots cannot describe the same chunk and the install would refuse them anyway.
	 */
	public static Result between(LevelHeightAccessor level, ChunkPos chunk, ListTag before, ListTag wanted) {
		Objects.requireNonNull(level, "level");
		Objects.requireNonNull(chunk, "chunk");
		Objects.requireNonNull(before, "before");
		Objects.requireNonNull(wanted, "wanted");
		if (before.size() != wanted.size()) {
			var differences = new java.util.ArrayList<Difference>(REPORTED_LIMIT);
			for (int index = 0; index < REPORTED_LIMIT; index++) {
				differences.add(new Difference(ResidentChunkSnapshotInstall.slotOf(level, chunk, index), index));
			}
			return new Result(differences);
		}
		var differences = new java.util.ArrayList<Difference>(REPORTED_LIMIT);
		for (int index = 0; index < before.size() && differences.size() < REPORTED_LIMIT; index++) {
			Tag left = before.get(index);
			Tag right = wanted.get(index);
			if (!Objects.equals(left, right)) {
				differences.add(new Difference(ResidentChunkSnapshotInstall.slotOf(level, chunk, index), index));
			}
		}
		return new Result(differences);
	}
}
