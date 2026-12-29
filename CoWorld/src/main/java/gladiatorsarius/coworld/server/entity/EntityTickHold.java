package gladiatorsarius.coworld.server.entity;

import java.util.Objects;
import java.util.UUID;

/**
 * The one place the entity tick asks whether a group in flight is holding an entity.
 *
 * <p>{@code docs/entity-handover.md} has the source stop every member of a group after its final tick N and the
 * destination install the whole group before any member starts tick N+1, so a member of a group on its way must not
 * tick. This is that rule on the entity path: {@link EntityGroupInstalls} is the bookkeeping and this is the single
 * static the mixin consults, which makes the ordinary case - nothing in flight anywhere - one volatile read and no map
 * lookup at all.
 *
 * <p>Armed only while a transfer is in flight, by the real server that took the hold, and disarmed when it lets go.
 * A hold released by one transfer never lifts another transfer's, because the installs object is compared, not just
 * cleared.
 *
 * <p>Server thread only, like the holds it reads.
 */
public final class EntityTickHold {
	private static volatile EntityGroupInstalls armed;

	private EntityTickHold() {
	}

	/** Answer for the holds of this installs object from now on. */
	public static void arm(EntityGroupInstalls installs) {
		armed = Objects.requireNonNull(installs, "installs");
	}

	/** Stop answering for the holds that are armed, when it is this object: another transfer's hold is left alone. */
	public static void release(EntityGroupInstalls installs) {
		if (armed == installs) armed = null;
	}

	/** Stop answering, whatever is armed: the server is stopping, so nothing is in flight anywhere. */
	public static void clear() {
		armed = null;
	}

	/** Whether this entity must not tick because a group holding it is on its way to another owner. */
	public static boolean blocks(UUID entity) {
		var installs = armed;
		return installs != null && !installs.mayTick(entity);
	}
}
