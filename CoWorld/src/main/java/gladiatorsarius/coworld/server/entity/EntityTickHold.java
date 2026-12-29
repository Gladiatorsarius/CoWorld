package gladiatorsarius.coworld.server.entity;

import java.util.Objects;
import java.util.UUID;

/**
 * The one place the entity tick asks whether a group in flight is holding an entity.
 *
 * <p>{@code docs/entity-handover.md} has the source stop every member of a group after its final tick N and the
 * destination install the whole group before any member starts tick N+1, so a member of a group on its way must not
 * tick. This is that rule on the entity path: {@link EntityGroupInstalls} is the bookkeeping and this is the single
 * static the mixin consults, so the cost of an ordinary entity tick is one volatile read and one lookup that finds
 * nothing.
 *
 * <p>Armed once, by the real server that owns the coordinator, and cleared when that server stops. While it is armed
 * the answer is one lookup in the installs object's concurrent map of held members, which does not take the monitor a
 * transfer holds; while nothing is in flight that map is empty, so the lookup finds nothing and the tick goes on.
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
