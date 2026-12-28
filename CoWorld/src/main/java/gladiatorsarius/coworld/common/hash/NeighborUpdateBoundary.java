package gladiatorsarius.coworld.common.hash;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.redstone.CollectingNeighborUpdater;

import java.util.ArrayDeque;
import java.util.List;

/**
 * The empty-at-boundary invariant for adapter.md's site 8, read from the pinned neighbor updater.
 *
 * <p>adapter.md intends {@code CollectingNeighborUpdater} to be empty at the completed boundary: {@code stack} and
 * {@code addedThisLayer} empty and {@code count} zero. A game test asserts that and capture itself does not, and
 * accessor category 8 is enabled only if a test shows the invariant can fail. Nothing asserted it before, so the gate
 * the doc describes could never fire.
 *
 * <p>This is a diagnostic read, never on the capture path, so it costs nothing per tick or per chunk. Every member is
 * declared and verified at startup like any other site, and a member that is missing or of another type fails closed
 * rather than reporting an empty queue.
 *
 * <p>Server thread only.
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

	public static synchronized void verify() {
		if (verified) return;
		try {
			updater = AdapterAccessor.field(SITE, Level.class, "neighborUpdater", CollectingNeighborUpdater.class);
			stack = AdapterAccessor.field(SITE, CollectingNeighborUpdater.class, "stack", ArrayDeque.class);
			addedThisLayer = AdapterAccessor.field(SITE, CollectingNeighborUpdater.class, "addedThisLayer",
				List.class);
			count = AdapterAccessor.field(SITE, CollectingNeighborUpdater.class, "count", int.class);
		} catch (AdapterAccessor.Mismatch mismatch) {
			throw new IllegalStateException("neighbor update accessor mismatch site=" + mismatch.site()
				+ " target=" + mismatch.target() + " member=" + mismatch.member(), mismatch);
		}
		verified = true;
	}

	/** The queue sizes at this instant. Throws rather than reporting an empty queue it could not read. */
	public static Counts counts(ServerLevel level) {
		ensureVerified();
		Object instance = updater.get(level);
		if (instance == null) throw new IllegalStateException("the level holds no neighbor updater");
		return new Counts(((ArrayDeque<?>) stack.get(instance)).size(),
			((List<?>) addedThisLayer.get(instance)).size(),
			((Number) count.get(instance)).longValue());
	}

	/** The doc's invariant, as an assertion a test or a debug build can make. */
	public static void requireEmpty(ServerLevel level) {
		Counts counts = counts(level);
		if (!counts.empty()) {
			throw new IllegalStateException("neighbor updates are pending at the boundary: stack=" + counts.stack()
				+ " addedThisLayer=" + counts.addedThisLayer() + " count=" + counts.count());
		}
	}

	private static void ensureVerified() {
		if (verified) return;
		verify();
	}
}
