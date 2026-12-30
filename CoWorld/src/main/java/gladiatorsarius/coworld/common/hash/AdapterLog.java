package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.log.CoWorldLog;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.Identifier;

/**
 * The adapter's own log lines, in the shape docs/adapter.md's logging plan states: the {@code [adapter]} tag, and
 * counts, class names, versions and reasons only.
 *
 * <p>Each line is logged with a literal format string at the call site, so {@code LoggingCatalogTest} can compare it
 * with docs/loggingmessages.md; a message built elsewhere would be invisible to that check. The unit is named by its
 * dimension, never by a chunk coordinate: adapter.md forbids logging positions, and a snapshot's counts say what was
 * read without saying where it was.
 *
 * <p>Every method returns before it formats anything when debug is off, so a normal-level server allocates nothing for
 * these lines.
 */
public final class AdapterLog {
	private AdapterLog() {
	}

	public static void logCaptureStart(Identifier dimension, long tick) {
		if (!CoWorldLog.isDebugEnabled()) return;
		CoWorldLog.debug("[adapter] capture start unit={} tick={}", dimension, tick);
	}

	public static void logCaptureEnd(Identifier dimension, long tick, int blocks, int blockEntities, int entities,
			int blockTicks, int fluidTicks, long elapsedMicros) {
		if (!CoWorldLog.isDebugEnabled()) return;
		CoWorldLog.debug("[adapter] capture end unit={} tick={} blocks={} block_entities={} entities={}"
			+ " block_ticks={} fluid_ticks={} elapsed_us={}", dimension, tick, blocks, blockEntities, entities,
			blockTicks, fluidTicks, elapsedMicros);
	}

	public static void logRestoreStart(Identifier dimension, long tick) {
		if (!CoWorldLog.isDebugEnabled()) return;
		CoWorldLog.debug("[adapter] restore start unit={} tick={}", dimension, tick);
	}

	public static void logRestoreEnd(Identifier dimension, long tick, int[] counts, long elapsedMicros) {
		if (!CoWorldLog.isDebugEnabled()) return;
		CoWorldLog.debug("[adapter] restore end unit={} tick={} blocks={} block_entities={} entities={}"
			+ " block_ticks={} fluid_ticks={} elapsed_us={}", dimension, tick, counts[0], counts[1], counts[2],
			counts[3], counts[4], elapsedMicros);
	}

	/**
	 * The line for a unit the adapter refused whole. Debug, not normal: a level that is frozen declines a unit per unit
	 * per tick here, so at normal this would be the loudest line the adapter has.
	 */
	public static void logDeclined(Identifier dimension, String reason) {
		if (!CoWorldLog.isDebugEnabled()) return;
		CoWorldLog.debug("[adapter] declined unit={} reason={}", dimension, reason);
	}

	/** The counts an incoming root carries, in the order the restore lines name them. */
	public static int[] countsOf(CompoundTag root) {
		return new int[] {sizeOf(root, "blocks"), sizeOf(root, "block_entities"), sizeOf(root, "entities"),
			sizeOf(root, "block_ticks"), sizeOf(root, "fluid_ticks")};
	}

	private static int sizeOf(CompoundTag root, String list) {
		return root.getList(list).map(ListTag::size).orElse(0);
	}
}
