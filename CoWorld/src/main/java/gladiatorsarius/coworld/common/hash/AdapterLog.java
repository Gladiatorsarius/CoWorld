package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.log.CoWorldLog;
import net.minecraft.resources.Identifier;

/**
 * The adapter's own log lines, in the shape docs/adapter.md's logging plan states: the {@code [adapter]} tag, and
 * counts, class names, versions and reasons only.
 *
 * <p>The two capture lines name the unit by its dimension, never by a chunk coordinate: adapter.md forbids logging
 * positions, and a snapshot's counts say what was read without saying where it was. The messages are built by a
 * separate pure method so a unit test can assert the exact line without a log appender.
 */
public final class AdapterLog {
	private AdapterLog() {
	}

	/** The line a capture writes before it reads anything. */
	public static String captureStart(Identifier dimension, long tick) {
		return "[adapter] capture start unit=" + dimension + " tick=" + tick;
	}

	/** The line a capture writes once the root is encoded, with what each section carried and how long it took. */
	public static String captureEnd(Identifier dimension, long tick, int blocks, int blockEntities, int entities,
			int blockTicks, int fluidTicks, long elapsedMicros) {
		return "[adapter] capture end unit=" + dimension + " tick=" + tick
			+ " blocks=" + blocks + " block_entities=" + blockEntities + " entities=" + entities
			+ " block_ticks=" + blockTicks + " fluid_ticks=" + fluidTicks + " elapsed_us=" + elapsedMicros;
	}

	public static void logCaptureStart(Identifier dimension, long tick) {
		if (!CoWorldLog.isDebugEnabled()) return;
		CoWorldLog.debug(captureStart(dimension, tick));
	}

	public static void logCaptureEnd(Identifier dimension, long tick, int blocks, int blockEntities, int entities,
			int blockTicks, int fluidTicks, long elapsedMicros) {
		if (!CoWorldLog.isDebugEnabled()) return;
		CoWorldLog.debug(captureEnd(dimension, tick, blocks, blockEntities, entities, blockTicks, fluidTicks,
			elapsedMicros));
	}
}
