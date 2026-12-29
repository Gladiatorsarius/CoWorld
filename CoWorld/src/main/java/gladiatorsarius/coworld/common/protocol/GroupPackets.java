package gladiatorsarius.coworld.common.protocol;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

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
	/**
	 * The largest group body one loopback link frame carries: the link's own frame bound less the one tag byte
	 * {@link GroupRelay} puts in front of it. A group bigger than this cannot travel at all, so the producer refuses
	 * it before it holds anything, rather than handing the destination a payload it can only fail to frame.
	 */
	public static final int GROUP_PAYLOAD_LIMIT = SubServerLink.MAX_FRAME_BYTES - 1;
	/**
	 * The most a group's own header and one member's framing add around the members' state bytes: the dimension's
	 * length, the boundaries, the member count, and one member's identity and length prefix, with room to spare.
	 */
	public static final int GROUP_FRAMING_BYTES = 512;
	/** One member's complete state; a member larger than this is refused rather than truncated. */
	public static final int MAX_MEMBER_BYTES = GROUP_PAYLOAD_LIMIT - GROUP_FRAMING_BYTES;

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

	/**
	 * The destination's answer to one group payload: whether that attempt's group is installed here.
	 *
	 * <p>The real server holds a group's members from the moment it sends them until this answer arrives, so the
	 * answer names the attempt, not just the group: an answer for an older attempt cannot end the hold a newer
	 * transfer owns.
	 */
	public record GroupInstalled(long attemptId, Identifier dimension, UUID lead, long generation, long completedTick,
			boolean installed) implements CustomPacketPayload {
		public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "entity_group_installed");
		public static final Type<GroupInstalled> TYPE = new Type<>(ID);
		public static final StreamCodec<FriendlyByteBuf, GroupInstalled> CODEC =
			StreamCodec.of(GroupInstalled::encode, GroupInstalled::decode);

		public GroupInstalled {
			Objects.requireNonNull(dimension, "dimension");
			Objects.requireNonNull(lead, "lead");
			if (attemptId < 0 || generation < 0 || completedTick < 0) {
				throw new IllegalArgumentException("negative install boundary");
			}
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}

		private static void encode(FriendlyByteBuf buf, GroupInstalled value) {
			buf.writeVarLong(value.attemptId());
			buf.writeUtf(value.dimension().toString(), MAX_DIMENSION_CHARS);
			buf.writeUUID(value.lead());
			buf.writeVarLong(value.generation());
			buf.writeVarLong(value.completedTick());
			buf.writeBoolean(value.installed());
		}

		private static GroupInstalled decode(FriendlyByteBuf buf) {
			return new GroupInstalled(buf.readVarLong(), Identifier.parse(buf.readUtf(MAX_DIMENSION_CHARS)),
				buf.readUUID(), buf.readVarLong(), buf.readVarLong(), buf.readBoolean());
		}
	}

	/** One group's whole state at one attempt, with its links inside each member's own state. */
	public record EntityGroupState(long attemptId, Identifier dimension, UUID lead, ChunkPos leadChunk, long generation,
			long completedTick, List<Member> members) implements CustomPacketPayload {
		public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "entity_group_state");
		public static final Type<EntityGroupState> TYPE = new Type<>(ID);
		public static final StreamCodec<FriendlyByteBuf, EntityGroupState> CODEC =
			StreamCodec.of(EntityGroupState::encode, EntityGroupState::decode);

		public EntityGroupState {
			Objects.requireNonNull(dimension, "dimension");
			Objects.requireNonNull(lead, "lead");
			// The lead's own position chunk is what the destination checks its ownership against, so it travels
			// with the group rather than being inferred from a member's state bytes.
			Objects.requireNonNull(leadChunk, "leadChunk");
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

		/**
		 * The bytes this group encodes to, which is what one link frame has to carry. It is computed rather than
		 * measured so the producer can refuse a group that cannot travel without encoding it twice, and it is the
		 * codec's own arithmetic: every field's wire width, added up.
		 */
		public int encodedSize() {
			// An identifier's charset is ASCII, so its characters are its UTF-8 bytes and the length is the width
			// writeUtf prefixes.
			int dimensionBytes = dimension.toString().length();
			int size = varLongBytes(attemptId) + varIntBytes(dimensionBytes) + dimensionBytes + 16
				+ varIntBytes(leadChunk.x()) + varIntBytes(leadChunk.z()) + varLongBytes(generation)
				+ varLongBytes(completedTick) + varIntBytes(members.size());
			for (Member member : members) {
				size += 16 + varIntBytes(member.data.length) + member.data.length;
			}
			return size;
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
			buf.writeVarInt(value.leadChunk().x());
			buf.writeVarInt(value.leadChunk().z());
			buf.writeVarLong(value.generation);
			buf.writeVarLong(value.completedTick);
			var ordered = value.ordered();
			buf.writeVarInt(ordered.size());
			for (Member member : ordered) {
				buf.writeUUID(member.uuid());
				// The field, not the accessor: the codec writes the bytes straight out, so a member is copied once
				// into the buffer instead of once into a clone and again into the buffer.
				buf.writeByteArray(member.data);
			}
		}

		/** How many bytes the codec writes for one variable-length long: seven bits per byte, and at least one. */
		static int varLongBytes(long value) {
			return Math.max(1, (64 - Long.numberOfLeadingZeros(value) + 6) / 7);
		}

		/** How many bytes the codec writes for one variable-length int, on the same rule. */
		static int varIntBytes(int value) {
			return Math.max(1, (32 - Integer.numberOfLeadingZeros(value) + 6) / 7);
		}

		private static EntityGroupState decode(FriendlyByteBuf buf) {
			long attemptId = buf.readVarLong();
			Identifier dimension = Identifier.parse(buf.readUtf(MAX_DIMENSION_CHARS));
			UUID lead = buf.readUUID();
			ChunkPos leadChunk = new ChunkPos(buf.readVarInt(), buf.readVarInt());
			long generation = buf.readVarLong();
			long completedTick = buf.readVarLong();
			int count = buf.readVarInt();
			if (count < 1 || count > MAX_MEMBERS) throw new IllegalArgumentException("invalid member count");
			var members = new ArrayList<Member>(count);
			for (int index = 0; index < count; index++) {
				members.add(new Member(buf.readUUID(), buf.readByteArray(MAX_MEMBER_BYTES)));
			}
			return new EntityGroupState(attemptId, dimension, lead, leadChunk, generation, completedTick, members);
		}
	}
}
