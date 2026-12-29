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
 * <p>Armed once, by the real server that owns the coordinator, and cleared when that server stops. Being armed costs
 * one volatile read per entity tick and nothing more: the answer comes from the installs object's own concurrent map
 * of held members, which is empty whenever nothing is in flight.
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

	/** Stop answering: the server is stopping, so nothing is in flight anywhere. */
	public static void clear() {
		armed = null;
	}

	/** What is armed, so a caller that has to put back what it found - a game test - can. */
	public static EntityGroupInstalls armed() {
		return armed;
	}

	/** Whether this entity must not tick because a group holding it is on its way to another owner. */
	public static boolean blocks(UUID entity) {
		var installs = armed;
		return installs != null && !installs.mayTick(entity);
	}
}
