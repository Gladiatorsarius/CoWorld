package gladiatorsarius.coworld.common.hash;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * How many times one column's light has been re-queued, bounded, so a difference that survives the bound is called the
 * destination's own light rather than a busy engine.
 *
 * <p>The count belongs to one install into one column: it is cleared when that install's verdict arrives, when a newer
 * install into the column starts, and when the intake drops the install it belonged to. Two reads of the same
 * verification spend one bound between them, which is why the counter lives here rather than at a call site.
 *
 * <p>Keyed by dimension and position and safe from any thread: the verification runs on the server thread, and the
 * intake drops counts from the link thread.
 */
final class LightRequeueBudget {
	/** A difference that survives this many re-queues is the destination's light, not a busy engine. */
	static final int MAX = 3;

	private record Column(String dimension, int x, int z) {
	}

	private final Map<Column, Integer> counts = new ConcurrentHashMap<>();

	/**
	 * Counts one re-queue for this column.
	 *
	 * @return how many re-queues the column has spent, this one included
	 */
	int spend(String dimension, int x, int z) {
		return counts.merge(new Column(dimension, x, z), 1, Integer::sum);
	}

	/** Forgets a column's count, for an install that ended without a verdict. */
	void forget(String dimension, int x, int z) {
		counts.remove(new Column(dimension, x, z));
	}

	/** Forgets every count, for a session that stopped or a commit that supersedes its installs. */
	void forgetAll() {
		counts.clear();
	}
}
