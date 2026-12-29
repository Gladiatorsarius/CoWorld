package gladiatorsarius.coworld.server.entity;

import gladiatorsarius.coworld.common.protocol.GroupPackets.Member;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Installs one entity group at the destination as one step.
 *
 * <p>[Entity handover](../../../../../docs/entity-handover.md) has the destination install the whole group before any
 * member starts the next tick, and it has the real server reject superseded entity authority. So this creates the
 * group, takes out the entities the destination held that the group does not carry, and puts the destination back
 * exactly as it found it if any of that fails: a half-installed group is neither the old authority nor the new one.
 *
 * <p>The group is created through one call, because creating members one at a time cannot restore what links them: an
 * entity's saved data holds its passengers, not a pointer to its vehicle, so the destination has to create every
 * member first and attach vehicles before passengers - the same order the snapshot entity restore already
 * implements. This class owns the order of the whole operation and its rollback; the seam owns the entity format.
 *
 * <p>Server thread only.
 */
public final class EntityGroupInstall {
	/** What one created group can be taken back with. */
	public interface Undo {
		/** Put back everything the create replaced, and remove everything it created. */
		void undo();
	}

	/** Where one group's members land, and what they replace. */
	public interface Slots {
		/**
		 * Create every member, attaching vehicles before passengers, and return the handle that undoes exactly this.
		 * A failure leaves the destination as it was: this call is all or nothing on its own.
		 */
		Undo install(List<Member> members);

		/** Whether the destination holds this member at all, which is cheaper than reading its state. */
		boolean holds(UUID member);

		/** The complete state this member has here now, or empty when the destination does not hold it. */
		Optional<byte[]> resident(UUID member);

		/** Take one member out, because the group does not carry it. */
		void remove(UUID member);

		/** Put back a member {@link #remove} took out, with the state it had. */
		void restore(UUID member, byte[] state);
	}

	/** How one group install ended. */
	public enum Outcome {
		/** Every member is in, and everything the group does not carry is gone. */
		INSTALLED,
		/** Nothing changed: a step failed and every earlier step was undone. */
		FAILED,
		/** A step failed and the undo failed too, so the destination holds neither state. */
		FAILED_ROLLBACK
	}

	private EntityGroupInstall() {
	}

	/**
	 * Install one group.
	 *
	 * @param members the group's members in the order they must be written, lead included
	 * @param residents the entities the destination holds, so the ones the group does not carry can leave
	 */
	public static Outcome install(Slots slots, List<Member> members, Set<UUID> residents) {
		Objects.requireNonNull(slots, "slots");
		Objects.requireNonNull(members, "members");
		Objects.requireNonNull(residents, "residents");
		if (members.isEmpty()) throw new IllegalArgumentException("a group has at least one member");
		var carried = new HashSet<UUID>();
		for (Member member : members) {
			// A malformed group is refused before anything is written, not installed and then undone.
			if (!carried.add(member.uuid())) throw new IllegalArgumentException("member twice in one group");
		}
		Undo created;
		try {
			created = slots.install(members);
		} catch (RuntimeException failure) {
			return Outcome.FAILED;
		}
		var removed = new ArrayList<UUID>();
		var previous = new ArrayList<byte[]>();
		try {
			for (UUID resident : residents) {
				if (carried.contains(resident)) continue;
				var state = slots.resident(resident);
				if (state.isEmpty()) continue;
				slots.remove(resident);
				removed.add(resident);
				previous.add(state.get());
			}
			return Outcome.INSTALLED;
		} catch (RuntimeException failure) {
			return undo(slots, created, removed, previous) ? Outcome.FAILED : Outcome.FAILED_ROLLBACK;
		}
	}

	/** Put the destination back the way it was, in the reverse order of what changed. */
	private static boolean undo(Slots slots, Undo created, List<UUID> removed, List<byte[]> previous) {
		try {
			for (int index = removed.size() - 1; index >= 0; index--) {
				slots.restore(removed.get(index), previous.get(index));
			}
			created.undo();
			return true;
		} catch (RuntimeException rollbackFailure) {
			return false;
		}
	}
}
