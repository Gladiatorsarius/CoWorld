package gladiatorsarius.coworld.server.entity;

import java.util.Objects;
import java.util.UUID;

/**
 * The one place the entity tick gate asks whether a group is holding an entity.
 *
 * <p>{@code docs/entity-handover.md} has the source stop every member after its final tick and the destination install
 * the whole group before any member starts the next one, so a member of a group mid-transfer must not tick. The gate
 * is installed while a transfer is in flight and cleared when none is, which makes the ordinary case a single volatile
 * read per entity tick and no map lookup at all.
 *
 * <p>Server thread only, like the holds it reads.
 */
public final class EntityTickGate {
	private static volatile EntityGroupInstalls holds;

	private EntityTickGate() {
	}

	/** Answer for the holds of the transfer that is starting. */
	public static void install(EntityGroupInstalls gate) {
		holds = Objects.requireNonNull(gate, "gate");
	}

	/**
	 * Stop answering for the gate that is armed, when it is this one. A gate armed by anything else is left alone:
	 * a transfer that finishes must not lift the hold another transfer put on an entity.
	 */
	public static void release(EntityGroupInstalls gate) {
		if (holds == gate) holds = null;
	}

	/** Stop answering, whatever is armed: the server is stopping, so nothing is in flight anywhere. */
	public static void clear() {
		holds = null;
	}

	/** Whether this entity must not tick because a group holding it is on its way to another owner. */
	public static boolean blocks(UUID entity) {
		var gate = holds;
		return gate != null && !gate.mayTick(entity);
	}
}
