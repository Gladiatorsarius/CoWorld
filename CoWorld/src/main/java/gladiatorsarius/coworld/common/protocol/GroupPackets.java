package gladiatorsarius.coworld.common.protocol;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * The complete state of one entity group on its way to another owner.
 *
 * <p>[Entity handover](../../../../../docs/entity-handover.md) sends a group once with all its links, and the
 * destination installs the whole group before any member starts the next tick, so this carries every member's
 * complete transferable state - the same bytes a chunk snapshot carries for an entity - rather than a delta. A
 * member whose position lies in another owner's chunk travels here, not in that chunk's snapshot, so nothing is
 * carried twice.
 */
public final class GroupPackets {
	public static final int MAX_DIMENSION_CHARS = 256;
	/** One group is one connected riding/leash component, so a bound this size is a refusal, not a limit to tune. */
	public static final int MAX_MEMBERS = 512;
	/** One member's complete state; a member larger than this is refused rather than truncated. */
	public static final int MAX_MEMBER_BYTES = 1024 * 1024;
	/**
	 * A group's ceiling, which is the sub-server link's frame ceiling: a group state always crosses that link on its
	 * way to the child, so a group bigger than one frame could never arrive and must be refused where it is produced
	 * rather than dropped on the way.
	 */
	public static final int GROUP_PAYLOAD_LIMIT = SubServerLink.MAX_FRAME_BYTES;

	/** The canonical order of a group's members and of a unit's groups: unsigned 128-bit, as the rest of the wire uses. */
	public static final Comparator<UUID> ORDER = (left, right) -> {
		int high = Long.compareUnsigned(left.getMostSignificantBits(), right.getMostSignificantBits());
		return high != 0 ? high : Long.compareUnsigned(left.getLeastSignificantBits(), right.getLeastSignificantBits());
	};

	private GroupPackets() {
	}

	/** One member of a group: its identity and the complete state that continues it. */
	public record Member(UUID uuid, byte[] data) {
		public Member {
			Objects.requireNonNull(uuid, "uuid");
			if (data == null || data.length == 0 || data.length > MAX_MEMBER_BYTES) {
				throw new IllegalArgumentException("invalid member state size");
			}
			data = data.clone();
		}

		@Override
		public byte[] data() {
			return data.clone();
		}
	}

	/** One group's whole state at one attempt, with its links inside each member's own state. */
	public record EntityGroupState(long attemptId, Identifier dimension, UUID lead, long generation,
			long completedTick, List<Member> members) implements CustomPacketPayload {
		public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "entity_group_state");
		public static final Type<EntityGroupState> TYPE = new Type<>(ID);
		public static final StreamCodec<FriendlyByteBuf, EntityGroupState> CODEC =
			StreamCodec.of(EntityGroupState::encode, EntityGroupState::decode);

		public EntityGroupState {
			Objects.requireNonNull(dimension, "dimension");
			Objects.requireNonNull(lead, "lead");
			if (attemptId < 0 || generation < 0 || completedTick < 0) {
				throw new IllegalArgumentException("negative group boundary");
			}
			if (members == null || members.isEmpty() || members.size() > MAX_MEMBERS) {
				throw new IllegalArgumentException("invalid member count");
			}
			members = List.copyOf(members);
			var seen = new HashSet<UUID>();
			boolean carriesLead = false;
			for (Member member : members) {
				if (!seen.add(member.uuid())) throw new IllegalArgumentException("member twice in one group");
				carriesLead |= member.uuid().equals(lead);
			}
			if (!carriesLead) throw new IllegalArgumentException("the lead is a member of its group");
		}

		/** The members in one canonical order, which is what the wire carries. */
		public List<Member> ordered() {
			var ordered = new ArrayList<>(members);
			ordered.sort((left, right) -> ORDER.compare(left.uuid(), right.uuid()));
			return ordered;
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}

		private static void encode(FriendlyByteBuf buf, EntityGroupState value) {
			buf.writeVarLong(value.attemptId);
			buf.writeUtf(value.dimension.toString(), MAX_DIMENSION_CHARS);
			buf.writeUUID(value.lead);
			buf.writeVarLong(value.generation);
			buf.writeVarLong(value.completedTick);
			var ordered = value.ordered();
			buf.writeVarInt(ordered.size());
			for (Member member : ordered) {
				buf.writeUUID(member.uuid());
				buf.writeByteArray(member.data());
			}
		}

		private static EntityGroupState decode(FriendlyByteBuf buf) {
			long attemptId = buf.readVarLong();
			Identifier dimension = Identifier.parse(buf.readUtf(MAX_DIMENSION_CHARS));
			UUID lead = buf.readUUID();
			long generation = buf.readVarLong();
			long completedTick = buf.readVarLong();
			int count = buf.readVarInt();
			if (count < 1 || count > MAX_MEMBERS) throw new IllegalArgumentException("invalid member count");
			var members = new ArrayList<Member>(count);
			for (int index = 0; index < count; index++) {
				members.add(new Member(buf.readUUID(), buf.readByteArray(MAX_MEMBER_BYTES)));
			}
			return new EntityGroupState(attemptId, dimension, lead, generation, completedTick, members);
		}
	}

	/**
	 * The answer to one group transfer: the destination holds the whole group, or the group was not taken.
	 *
	 * <p>[Entity handover](../../../../../docs/entity-handover.md) has the source keep its authoritative instances until
	 * the destination holds the whole group, and only then remove them. This is that answer. It names the exact
	 * attempt, lead, generation and completed tick the source sent, so a confirmation for an older transfer cannot
	 * release the instances a newer one is still sending.
	 *
	 * <p>{@code accepted} says which answer it is. Accepted means the group is installed at the destination, so the
	 * sender may drop its copy. Not accepted means the group was refused - the destination could not install it, or an
	 * owner offered it back and the real server would not take it - so the sender keeps its copy and offers it again
	 * later. Every transfer gets one answer, which is what stops a group waiting on an answer nobody sends.
	 */
	public record EntityGroupInstalled(long attemptId, Identifier dimension, UUID lead, long generation,
			long completedTick, boolean accepted) implements CustomPacketPayload {
		public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "entity_group_installed");
		public static final Type<EntityGroupInstalled> TYPE = new Type<>(ID);
		public static final StreamCodec<FriendlyByteBuf, EntityGroupInstalled> CODEC =
			StreamCodec.of(EntityGroupInstalled::encode, EntityGroupInstalled::decode);

		public EntityGroupInstalled {
			Objects.requireNonNull(dimension, "dimension");
			Objects.requireNonNull(lead, "lead");
			if (attemptId <= 0 || generation < 0 || completedTick < 0) {
				throw new IllegalArgumentException("invalid group install confirmation");
			}
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}

		private static void encode(FriendlyByteBuf buf, EntityGroupInstalled value) {
			buf.writeVarLong(value.attemptId);
			buf.writeUtf(value.dimension.toString(), MAX_DIMENSION_CHARS);
			buf.writeUUID(value.lead);
			buf.writeVarLong(value.generation);
			buf.writeVarLong(value.completedTick);
			buf.writeBoolean(value.accepted());
		}

		private static EntityGroupInstalled decode(FriendlyByteBuf buf) {
			long attemptId = buf.readVarLong();
			Identifier dimension = Identifier.parse(buf.readUtf(MAX_DIMENSION_CHARS));
			UUID lead = buf.readUUID();
			long generation = buf.readVarLong();
			long completedTick = buf.readVarLong();
			boolean accepted = buf.readBoolean();
			return new EntityGroupInstalled(attemptId, dimension, lead, generation, completedTick, accepted);
		}
	}
}
