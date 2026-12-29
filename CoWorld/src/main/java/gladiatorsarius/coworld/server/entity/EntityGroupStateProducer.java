package gladiatorsarius.coworld.server.entity;

import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Group;
import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Leash;
import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Riding;
import gladiatorsarius.coworld.common.protocol.GroupPackets.Member;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Reads one entity group out of the source level as the payload the destination installs.
 *
 * <p>[Entity handover](../../../../../docs/entity-handover.md) has the source send each member once with all its
 * links, in one transfer unit, so this walks the group in the order {@link EntityGroupOrder} works out and reads every
 * member's complete transferable state. It is all or nothing: a member that is no longer in the level refuses the
 * whole group, because a group sent short would install a destination that is neither the old authority nor the new
 * one, and the caller has to plan the transfer again from a fresh topology.
 *
 * <p>Reading a member's state is the caller's seam, so this is provable without a level. Server thread only.
 */
public final class EntityGroupStateProducer {
	/** Where one member's complete state comes from. */
	public interface States {
		/** The complete transferable state of one member, or empty when the source no longer holds it. */
		Optional<byte[]> state(UUID member);
	}

	/** A member whose captured state is larger than one link frame carries, which no retry can change. */
	public static final class MemberTooLarge extends RuntimeException {
		private MemberTooLarge(java.util.UUID member, RuntimeException cause) {
			super("member state too large: " + member, cause);
		}
	}

	/**
	 * One group, ready to send. The order here is {@link EntityGroupOrder}'s topological one, which proves the group
	 * has no cycle and lost no member; the wire carries the members in UUID order, so the destination writes them in
	 * that order instead.
	 */
	public record Produced(Group group, List<Member> members) {
		public Produced {
			Objects.requireNonNull(group, "group");
			members = List.copyOf(members);
		}

		public UUID lead() {
			return group.lead();
		}
	}

	private EntityGroupStateProducer() {
	}

	/**
	 * Read one group.
	 *
	 * @return the payload's members in the order the topology check worked out, or empty when the group cannot be
	 *     sent whole
	 * @throws IllegalArgumentException when the group itself is malformed
	 */
	public static Optional<Produced> produce(Group group, List<Riding> riding, List<Leash> leashes, States states) {
		Objects.requireNonNull(group, "group");
		Objects.requireNonNull(riding, "riding");
		Objects.requireNonNull(leashes, "leashes");
		Objects.requireNonNull(states, "states");
		if (group.members().isEmpty()) throw new IllegalArgumentException("a group has at least one member");
		if (!group.members().contains(group.lead())) throw new IllegalArgumentException("the lead is a member of its group");
		var order = EntityGroupOrder.of(group, riding, leashes);
		if (order.size() != group.members().size()) throw new IllegalStateException("order lost a member of the group");
		var members = new ArrayList<Member>(order.size());
		for (UUID member : order) {
			var state = states.state(member);
			// One missing member refuses the group: a short group is not a transfer.
			if (state.isEmpty()) return Optional.empty();
			try {
				members.add(new Member(member, state.get()));
			} catch (IllegalArgumentException tooLarge) {
				// The captured state is larger than one frame can carry. No retry can shrink it, so the caller must
				// refuse the group as too large instead of counting it against the momentary-unreadable budget.
				throw new MemberTooLarge(member, tooLarge);
			}
		}
		return Optional.of(new Produced(group, members));
	}
}
