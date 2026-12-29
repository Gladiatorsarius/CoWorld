package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.types.TransferUnit;

import java.util.Objects;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Consumer;

/**
 * The units a commit took away, waiting for the tail that drops what this child held for them.
 *
 * <p>A commit arrives on the link reader, and everything a release touches belongs to the server thread: the input
 * lane, the chunk's boundary, its random partition and the producing driver's own track, whose maps a tail iterates
 * while it produces. Dropping a chunk from the reader is a concurrent modification inside the child's tick, which
 * ends the tick loop rather than one delivery. So the reader only queues the unit here and the next tail takes it,
 * the same shape as the lanes a refused reply puts back.
 *
 * <p>A unit queued twice is dropped twice, which is harmless: every step of a drop is a remove that answers whether
 * there was anything to remove.
 */
public final class SubServerReleases {
	private final Queue<TransferUnit> queued = new ConcurrentLinkedQueue<>();

	/** Queues a unit a commit took away. Called from the link reader, which must not drop anything itself. */
	public void release(TransferUnit unit) {
		queued.add(Objects.requireNonNull(unit, "unit"));
	}

	/**
	 * Takes every unit queued since the last call and drops each one through the caller's own server-thread drop.
	 *
	 * @return how many units were dropped
	 */
	public int drain(Consumer<TransferUnit> drop) {
		Objects.requireNonNull(drop, "drop");
		int dropped = 0;
		TransferUnit unit;
		while ((unit = queued.poll()) != null) {
			drop.accept(unit);
			dropped++;
		}
		return dropped;
	}
}
