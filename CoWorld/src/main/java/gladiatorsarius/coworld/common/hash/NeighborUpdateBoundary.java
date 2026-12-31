package gladiatorsarius.coworld.common.hash;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.redstone.CollectingNeighborUpdater;

import java.util.ArrayDeque;
import java.util.List;

/**
 * Site 8: the neighbor-update queue at the completed tick boundary, read from the pinned native updater.
 *
 * <p>adapter.md's invariant is that {@code CollectingNeighborUpdater} is empty at the completed boundary: {@code stack}
 * and {@code addedThisLayer} empty and {@code count} zero. On 26.3 that cannot fail: a cascade is pushed and drained
 * inside the same tick and {@code count} returns to zero as the outermost cascade unwinds, so the queue holds state only
 * while a cascade runs. Capture reads it anyway and declines a root when it is not empty, so a version that left the
 * queue populated across a tick fails closed instead of publishing state that dropped the pending updates. V1 defines no
 * encoding for the queue, so that refusal is terminal for the unit.
 *
 * <p>This is a read-only check on the capture path. It is not a pause, an eligibility proof or a claim that the tail is
 * quiet, and it runs once per capture rather than per tick. Server thread only. Every member is declared exactly and
 * verified at startup; a member that is missing or of another type declines the adapter rather than reporting an empty
 * queue.
 */
public final class NeighborUpdateBoundary {
	public static final int SITE = 8;

	private static AdapterAccessor.FieldAccessor updater;
	private static AdapterAccessor.FieldAccessor stack;
	private static AdapterAccessor.FieldAccessor addedThisLayer;
	private static AdapterAccessor.FieldAccessor count;
	private static volatile boolean verified;

	/** What one check read: the two queue sizes and the native chain count. */
	public record Counts(int stack, int addedThisLayer, long count) {
		public boolean empty() {
			return stack == 0 && addedThisLayer == 0 && count == 0L;
		}
	}

	private NeighborUpdateBoundary() {
	}

	public static synchronized void verifySites() throws AdapterAccessor.Mismatch {
		if (verified) return;
		updater = AdapterAccessor.field(SITE, Level.class, "neighborUpdater", CollectingNeighborUpdater.class);
		stack = AdapterAccessor.field(SITE, CollectingNeighborUpdater.class, "stack", ArrayDeque.class);
		addedThisLayer = AdapterAccessor.field(SITE, CollectingNeighborUpdater.class, "addedThisLayer", List.class);
		count = AdapterAccessor.field(SITE, CollectingNeighborUpdater.class, "count", int.class);
		verified = true;
	}

	/** The queue sizes at this instant. Throws rather than reporting an empty queue it could not read. */
	public static Counts counts(ServerLevel level) {
		if (!verified) throw new IllegalStateException("neighbor update boundary accessors unavailable");
		Object instance = updater.get(level);
		if (instance == null) throw new IllegalStateException("the level holds no neighbor updater");
		return new Counts(((ArrayDeque<?>) stack.get(instance)).size(),
			((List<?>) addedThisLayer.get(instance)).size(),
			((Number) count.get(instance)).longValue());
	}

	/** Declines the unit when the queue is not empty at the boundary capture reads it at. */
	public static void requireEmpty(ServerLevel level) {
		requireEmpty(counts(level));
	}

	static void requireEmpty(Counts counts) {
		if (!counts.empty()) throw new Pending(counts);
	}

	/**
	 * The boundary refusal, distinct from an adapter or callback failure: this unit cannot be captured at this
	 * boundary, and the caller declines it instead of failing the tick it runs in. Public because the server sender
	 * that turns it into a decline is in another package.
	 */
	public static final class Pending extends IllegalStateException {
		private final Counts counts;

		private Pending(Counts counts) {
			super("neighbor updates are pending at the boundary: stack=" + counts.stack() + " addedThisLayer="
				+ counts.addedThisLayer() + " count=" + counts.count());
			this.counts = counts;
		}

		/** What the refusal read, for the caller's log line. */
		public Counts counts() {
			return counts;
		}
	}
}
