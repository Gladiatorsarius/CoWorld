package gladiatorsarius.coworld.common.hash;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

import java.util.List;
import java.util.Objects;

/**
 * Moves a chunk's scheduled block and fluid tick due times between the two clocks an install joins.
 *
 * <p>A canonical root states every scheduled tick's due time on the clock of the level that captured it, because the
 * native queue holds absolute times. A snapshot is captured on the real server's logical clock, while the child that
 * installs it ticks on its own clock, so the same tick is due at a different absolute time on each side. The
 * difference between the clocks is the chunk's offset, fixed when the snapshot is installed: logical = child tick +
 * offset. A tick due at logical {@code M + n} is therefore due {@code n} child ticks after the install, and a capture
 * on the child's clock reports it at {@code M + n} again.
 *
 * <p>This shifts the due times and nothing else, so the rest of the root - blocks, entities, block entities, extra
 * metadata - stays exactly as captured, and the canonical bytes of two sides that agree on state still match once
 * they are on the same clock. It does not reorder the queue, touch the dedup index, decide whether a tick is due, or
 * prove that the two roots describe the same chunk.
 */
public final class ScheduledTickClock {
	/** The two roots whose entries carry an absolute due time. */
	public static final List<String> ROOTS = List.of("block_ticks", "fluid_ticks");

	private ScheduledTickClock() {
	}

	/**
	 * The same canonical chunk root with every scheduled due time moved by {@code delta}: negative to bring a snapshot
	 * onto the child's clock, positive to report a child's capture on the logical clock.
	 */
	public static byte[] shifted(byte[] canonical, long delta, CanonicalReader.Limits limits) {
		Objects.requireNonNull(canonical, "canonical");
		Objects.requireNonNull(limits, "limits");
		if (delta == 0) return canonical.clone();
		CompoundTag root = CanonicalReader.decodeRoot(canonical, limits);
		if (!shift(root, delta)) return canonical.clone();
		return encode(root);
	}

	/** The canonical bytes of a root that is already decoded, for a caller that moved it in place. */
	public static byte[] encode(CompoundTag root) {
		Objects.requireNonNull(root, "root");
		var writer = new CanonicalWriter().rootCompound();
		CanonicalNbt.putAll(root, writer);
		return writer.end().toByteArray();
	}

	/**
	 * Shifts every due time in this root in place. A root without both lists is refused rather than guessed at.
	 *
	 * @return whether any due time actually moved, so a caller that only needs the bytes can keep the ones it has
	 */
	public static boolean shift(CompoundTag root, long delta) {
		Objects.requireNonNull(root, "root");
		boolean moved = false;
		for (String name : ROOTS) {
			ListTag ticks = root.getList(name)
				.orElseThrow(() -> new IllegalArgumentException("chunk root has no " + name));
			for (int index = 0; index < ticks.size(); index++) {
				CompoundTag entry = ticks.getCompound(index)
					.orElseThrow(() -> new IllegalArgumentException("scheduled tick is not a compound"));
				long due = entry.getLongOr("due_tick", Long.MIN_VALUE);
				if (due == Long.MIN_VALUE) {
					throw new IllegalArgumentException("scheduled tick has no due time");
				}
				if (delta != 0) {
					entry.putLong("due_tick", Math.addExact(due, delta));
					moved = true;
				}
			}
		}
		return moved;
	}
}
