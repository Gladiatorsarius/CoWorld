package gladiatorsarius.coworld.server.entity;

import gladiatorsarius.coworld.common.protocol.GroupPackets.Member;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Installs one entity group's complete state at the destination, as one step.
 *
 * <p>[Entity handover](../../../../../docs/entity-handover.md) has the destination install the whole group before any
 * member starts the next tick, and it has the real server reject superseded entity authority. So this writes every
 * member the group carries, takes out the entities the destination held that the group does not carry, and puts the
 * destination back exactly as it found it if any write fails: a half-installed group is neither the old authority nor
 * the new one.
 *
 * <p>The member states are opaque here. They are written in the order they arrive, because a vehicle has to exist
 * before its passenger, and establishing that order belongs to whoever produces the state, since that is what reads
 * the links. Server thread only.
 */
public final class EntityGroupInstall {
	/** Where one group's members land, and what they replace. */
	public interface Slots {
		/** The complete state this member has here now, or empty when the destination does not hold it. */
		Optional<byte[]> resident(UUID member);

		/** Put one member's complete state in, replacing whatever held its identity. */
		void write(UUID member, byte[] state);

		/** Take one member out, because the group does not carry it. */
		void remove(UUID member);
	}

	/** How one group install ended. */
	public enum Outcome {
		/** Every member is in, and everything the group does not carry is gone. */
		INSTALLED,
		/** Nothing changed: a write failed and every earlier write was undone. */
		FAILED,
		/** A write failed and the undo failed too, so the destination holds neither state. */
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
		var undo = new ArrayList<UUID>();
		var replaced = new HashMap<UUID, byte[]>();
		try {
			for (Member member : members) {
				var previous = slots.resident(member.uuid());
				slots.write(member.uuid(), member.data());
				undo.add(member.uuid());
				previous.ifPresent(state -> replaced.put(member.uuid(), state));
			}
			for (UUID resident : residents) {
				if (carried.contains(resident)) continue;
				var previous = slots.resident(resident);
				if (previous.isEmpty()) continue;
				slots.remove(resident);
				undo.add(resident);
				replaced.put(resident, previous.get());
			}
			return Outcome.INSTALLED;
		} catch (RuntimeException failure) {
			return rollback(slots, undo, replaced) ? Outcome.FAILED : Outcome.FAILED_ROLLBACK;
		}
	}

	/** Put the destination back the way it was, in the reverse order of what changed. */
	private static boolean rollback(Slots slots, List<UUID> undo, Map<UUID, byte[]> replaced) {
		try {
			for (int index = undo.size() - 1; index >= 0; index--) {
				UUID member = undo.get(index);
				byte[] state = replaced.get(member);
				if (state == null) {
					slots.remove(member);
				} else {
					slots.write(member, state);
				}
			}
			return true;
		} catch (RuntimeException rollbackFailure) {
			return false;
		}
	}
}
