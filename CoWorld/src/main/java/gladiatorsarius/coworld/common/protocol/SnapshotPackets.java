package gladiatorsarius.coworld.common.protocol;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.List;
import java.util.UUID;

/**
 * One chunk snapshot as the real server sends it to a client's child, designed in docs/rejoin.md.
 *
 * <p>The content is the format-1 canonical byte encoding and nothing else. The boundary numbers - completed tick,
 * version and owner generation - travel beside it, not inside it, because rejoin.md excludes versions, generations
 * and boundary tick envelopes from the hashed content: the bytes must hash the same on both sides, and the
 * boundary is what catch-up needs to continue from.
 *
 * <p>Nothing here installs or validates chunk state. The receiver supplies the envelope it measured and decides
 * whether the snapshot is the one it asked for.
 */
public final class SnapshotPackets {
	/** One snapshot is one chunk's complete state; a chunk that does not fit this is not transportable here. */
	public static final int SNAPSHOT_LIMIT = 16 * 1024 * 1024;
	/** The most one part may carry, the same bound the sync file parts use. */
	public static final int MAX_PART_BYTES = 32 * 1024;
	/** Parts one snapshot may be split into, so a total cannot be used to ask for unbounded state. */
	public static final int MAX_PARTS = SNAPSHOT_LIMIT / MAX_PART_BYTES + 1;
	public static final int MAX_DIMENSION_CHARS = 256;
	/**
	 * How many member identities one snapshot may name for its unit. Generous against what a unit carries - the runs
	 * this was added for carried six - and a hard refusal past it rather than a truncation: a truncated member list
	 * would make the destination drop references to members it was never told about.
	 */
	public static final int MAX_UNIT_MEMBERS = 1024;

	private SnapshotPackets() {
	}

	/**
	 * One part of a snapshot that was too large to send as one packet.
	 *
	 * <p>The boundary travels in every part, not only the first: a part that disagrees with the assembly's boundary
	 * is refused on its own rather than discovered at the end, and a duplicate is refused by its index. A snapshot
	 * is complete only when every index arrived exactly once and the parts add up to what the boundary allows.
	 */
	public record SnapshotPart(UUID sessionId, long snapshotId, int index, int total, Identifier dimension,
							   int x, int z, long completedTick, long version, long generation,
							   byte[] part, List<UUID> unitMembers) implements CustomPacketPayload, PartAssemblies.Part {

		/** A part that names no unit members, which is what a sender that does not know them yet writes. */
		public SnapshotPart(UUID sessionId, long snapshotId, int index, int total, Identifier dimension,
							int x, int z, long completedTick, long version, long generation, byte[] part) {
			this(sessionId, snapshotId, index, total, dimension, x, z, completedTick, version, generation, part,
				List.of());
		}
		public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "chunk_snapshot_part");
		public static final Type<SnapshotPart> TYPE = new Type<>(ID);
		public static final StreamCodec<FriendlyByteBuf, SnapshotPart> CODEC = StreamCodec.of(
			SnapshotPart::encode, SnapshotPart::decode);

		public SnapshotPart {
			if (sessionId == null || dimension == null) throw new IllegalArgumentException("missing snapshot identity");
			if (total < 1 || total > MAX_PARTS) throw new IllegalArgumentException("invalid part count");
			if (index < 0 || index >= total) throw new IllegalArgumentException("part index outside its count");
			if (part == null || part.length == 0 || part.length > MAX_PART_BYTES) {
				throw new IllegalArgumentException("invalid part size");
			}
			if (completedTick < 0 || version < 0 || generation < 0) {
				throw new IllegalArgumentException("negative snapshot boundary");
			}
			unitMembers = unitMembers == null ? List.of() : List.copyOf(unitMembers);
			if (unitMembers.size() > MAX_UNIT_MEMBERS) {
				throw new IllegalArgumentException("snapshot names more unit members than the bound allows");
			}
			part = part.clone();
		}

		@Override
		public byte[] part() {
			return part.clone();
		}

		/** The part's own bytes, for this package's assembler: it only stores and reads them. */
		@Override
		public byte[] partBytes() {
			return part;
		}

		/** How long the part is, without copying it: the send path pays the bucket for exactly this many bytes. */
		public int partLength() {
			return part.length;
		}

		@Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

		private static void encode(FriendlyByteBuf buf, SnapshotPart value) {
			buf.writeUUID(value.sessionId);
			buf.writeVarLong(value.snapshotId);
			buf.writeVarInt(value.index);
			buf.writeVarInt(value.total);
			buf.writeUtf(value.dimension.toString(), MAX_DIMENSION_CHARS);
			buf.writeInt(value.x);
			buf.writeInt(value.z);
			buf.writeVarLong(value.completedTick);
			buf.writeVarLong(value.version);
			buf.writeVarLong(value.generation);
			buf.writeByteArray(value.part);
			buf.writeVarInt(value.unitMembers.size());
			for (UUID member : value.unitMembers) buf.writeUUID(member);
		}

		private static SnapshotPart decode(FriendlyByteBuf buf) {
			UUID session = buf.readUUID();
			long snapshotId = buf.readVarLong();
			int index = buf.readVarInt();
			int total = buf.readVarInt();
			Identifier dimension = Identifier.parse(buf.readUtf(MAX_DIMENSION_CHARS));
			int x = buf.readInt();
			int z = buf.readInt();
			long completedTick = buf.readVarLong();
			long version = buf.readVarLong();
			long generation = buf.readVarLong();
			int length = buf.readVarInt();
			if (length < 1 || length > MAX_PART_BYTES) throw new IllegalArgumentException("invalid part size");
			byte[] part = new byte[length];
			buf.readBytes(part);
			int members = buf.readVarInt();
			if (members < 0 || members > MAX_UNIT_MEMBERS) {
				throw new IllegalArgumentException("snapshot names more unit members than the bound allows");
			}
			var unitMembers = new java.util.ArrayList<UUID>(members);
			for (int at = 0; at < members; at++) unitMembers.add(buf.readUUID());
			if (buf.isReadable()) throw new IllegalArgumentException("trailing snapshot part bytes");
			return new SnapshotPart(session, snapshotId, index, total, dimension, x, z, completedTick, version,
				generation, part, unitMembers);
		}
	}

	/** One chunk's canonical state at one boundary. */
	public record Snapshot(UUID sessionId, Identifier dimension, int x, int z, long completedTick, long version,
						   long generation, byte[] canonical, List<UUID> unitMembers) implements CustomPacketPayload {

		/** A snapshot that names no unit members, which is what a sender that does not know them yet writes. */
		public Snapshot(UUID sessionId, Identifier dimension, int x, int z, long completedTick, long version,
						long generation, byte[] canonical) {
			this(sessionId, dimension, x, z, completedTick, version, generation, canonical, List.of());
		}
		public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "chunk_snapshot");
		public static final Type<Snapshot> TYPE = new Type<>(ID);
		public static final StreamCodec<FriendlyByteBuf, Snapshot> CODEC = StreamCodec.of(
			Snapshot::encode, Snapshot::decode);

		public Snapshot {
			if (sessionId == null || dimension == null) throw new IllegalArgumentException("missing snapshot identity");
			if (canonical == null || canonical.length == 0 || canonical.length > SNAPSHOT_LIMIT) {
				throw new IllegalArgumentException("invalid snapshot size");
			}
			if (completedTick < 0 || version < 0 || generation < 0) {
				throw new IllegalArgumentException("negative snapshot boundary");
			}
			unitMembers = unitMembers == null ? List.of() : List.copyOf(unitMembers);
			if (unitMembers.size() > MAX_UNIT_MEMBERS) {
				throw new IllegalArgumentException("snapshot names more unit members than the bound allows");
			}
			canonical = canonical.clone();
		}

		@Override
		public byte[] canonical() {
			return canonical.clone();
		}

		/**
		 * The snapshot's own bytes, for this package's splitter: it only reads them, and copying a whole
		 * snapshot before cutting it into parts doubles the largest allocation a handover makes.
		 */
		byte[] canonicalBytes() {
			return canonical;
		}

		@Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

		private static void encode(FriendlyByteBuf buf, Snapshot value) {
			buf.writeUUID(value.sessionId);
			buf.writeUtf(value.dimension.toString(), MAX_DIMENSION_CHARS);
			buf.writeInt(value.x);
			buf.writeInt(value.z);
			buf.writeVarLong(value.completedTick);
			buf.writeVarLong(value.version);
			buf.writeVarLong(value.generation);
			buf.writeByteArray(value.canonical);
			buf.writeVarInt(value.unitMembers.size());
			for (UUID member : value.unitMembers) buf.writeUUID(member);
		}

		private static Snapshot decode(FriendlyByteBuf buf) {
			UUID session = buf.readUUID();
			Identifier dimension = Identifier.parse(buf.readUtf(MAX_DIMENSION_CHARS));
			int x = buf.readInt();
			int z = buf.readInt();
			long completedTick = buf.readVarLong();
			long version = buf.readVarLong();
			long generation = buf.readVarLong();
			int length = buf.readVarInt();
			if (length < 1 || length > SNAPSHOT_LIMIT) throw new IllegalArgumentException("invalid snapshot size");
			byte[] canonical = new byte[length];
			buf.readBytes(canonical);
			int members = buf.readVarInt();
			if (members < 0 || members > MAX_UNIT_MEMBERS) {
				throw new IllegalArgumentException("snapshot names more unit members than the bound allows");
			}
			var unitMembers = new java.util.ArrayList<UUID>(members);
			for (int at = 0; at < members; at++) unitMembers.add(buf.readUUID());
			if (buf.isReadable()) throw new IllegalArgumentException("trailing snapshot bytes");
			return new Snapshot(session, dimension, x, z, completedTick, version, generation, canonical, unitMembers);
		}
	}
}
