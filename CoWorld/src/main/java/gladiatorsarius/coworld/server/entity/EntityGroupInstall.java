package gladiatorsarius.coworld.server.entity;

import gladiatorsarius.coworld.common.protocol.GroupPackets.Member;
import net.minecraft.nbt.CompoundTag;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Installs one entity group at the destination as one step.
 *
 * <p>[Entity handover](../../../../../docs/entity-handover.md) has the destination install the whole group before any
 * member starts the next tick, and it has the real server reject superseded entity authority. So this creates the
 * group and puts the destination back exactly as it found it if any of that fails: a half-installed group is
 * neither the old authority nor the new one. The group replaces only the members it carries - every other entity in
 * the chunk is another group of its own - so nothing here removes an entity the group does not name.
 *
 * <p>The group is created through one call, because creating members one at a time cannot restore what links them: an
 * entity's saved data holds its passengers, not a pointer to its vehicle, so the destination has to create every
 * member first and attach vehicles before passengers - the same order the snapshot entity restore already
 * implements. The seam owns both the entity format and that order, for the install and for the restore alike; this
 * class owns the decision to install and what a failure means.
 *
 * <p>Server thread only.
 */
public final class EntityGroupInstall {
	/** Where one group's members land, and what they replace. */
	public interface Slots {
		/**
		 * Read every member's state once, and refuse a member that must never be here - a payload naming a player is
		 * refused here, before anything is created. Nothing is written, so the caller can refuse a group before it
		 * removes anything, and the states it returns are what {@link #install} creates, so no member is read twice.
		 */
		List<CompoundTag> admit(List<Member> members);

		/**
		 * Create every admitted member, attaching vehicles before passengers. A failure leaves the destination as it was:
		 * this call is all or nothing on its own, and it undoes what it created before it throws.
		 */
		void install(List<Member> members, List<CompoundTag> admitted);

		/**
		 * Whether the destination holds this member at all, which is cheaper than reading its state. A player is not a
		 * member: it answers false here, so a group that would replace one is never reported as already installed.
		 */
		boolean holds(UUID member);

		/**
		 * Whether the destination holds a player under this member's identity. A player is never a group's to remove and
		 * cannot be restored from a group's bytes, so a group that names one is refused before anything is removed. The
		 * question is about what the destination holds, not what the payload claims: a forged payload naming another
		 * type would otherwise take the player out.
		 */
		boolean holdsPlayer(UUID member);

		/** The complete state this member has here now, or empty when the destination does not hold it. */
		Optional<byte[]> resident(UUID member);

		/**
		 * Take one member out. Only the member: a passenger it carries is not this group's to delete, and a player
		 * riding it stays in the level.
		 */
		void remove(UUID member);

		/**
		 * Put back the members {@link #remove} took out, with the state each had. Every member is created before any
		 * link is attached: an entity can only ride one the level already holds, so a per-member restore in map order
		 * would leave a passenger that came back before its vehicle riderless.
		 */
		void restoreAll(Map<UUID, byte[]> states);
	}

	/** How one group install ended. */
	public enum Outcome {
		/** Every member is in the level; nothing else was touched. */
		INSTALLED,
		/** Nothing changed: the create failed and was undone by the seam that owns it. */
		FAILED
	}

	private EntityGroupInstall() {
	}

	/**
	 * Install one group.
	 *
	 * @param members the group's members; the wire carries them in UUID order, and every member is created before any
	 *     link is attached, so the order this receives is not the order the destination writes them in
	 */
	public static Outcome install(Slots slots, List<Member> members) {
		Objects.requireNonNull(slots, "slots");
		Objects.requireNonNull(members, "members");
		requireWellFormed(members);
		try {
			return install(slots, members, slots.admit(members));
		} catch (RuntimeException failure) {
			return Outcome.FAILED;
		}
	}

	/**
	 * Install a group whose members were already read by {@link Slots#admit}. The states are handed back so a caller
	 * that has to refuse before removing anything reads every member once.
	 */
	public static Outcome install(Slots slots, List<Member> members, List<CompoundTag> admitted) {
		Objects.requireNonNull(slots, "slots");
		Objects.requireNonNull(members, "members");
		Objects.requireNonNull(admitted, "admitted");
		requireWellFormed(members);
		try {
			slots.install(members, admitted);
		} catch (RuntimeException failure) {
			return Outcome.FAILED;
		}
		return Outcome.INSTALLED;
	}

	/**
	 * A malformed group is refused before anything is written, not installed and then undone. Both entry points ask,
	 * because a caller that admitted the members itself would otherwise skip the shape of the group it hands over.
	 */
	private static void requireWellFormed(List<Member> members) {
		if (members.isEmpty()) throw new IllegalArgumentException("a group has at least one member");
		var carried = new HashSet<UUID>();
		for (Member member : members) {
			if (!carried.add(member.uuid())) throw new IllegalArgumentException("member twice in one group");
		}
	}
}
