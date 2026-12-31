package gladiatorsarius.coworld.common.protocol;

import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The two messages that verify a committed handover at its own boundary: the real server asks the new owner for the
 * canonical digest of every member as of the completed tick the commit installed, and the new owner answers with one
 * digest per member.
 *
 * <p>docs/handover.md compares a shadow at matching completed ticks, never at arrival times. The rejoin hash exchange
 * cannot carry that: a digest there is of whatever a cache holds when it is hashed, so a comparison built on it would
 * compare two different ticks and a false mismatch would start a recovery. These payloads therefore name their
 * boundary per member, and the destination hashes each member at its own tick tail for exactly that boundary.
 *
 * <p>Only digests travel while a shadow is compared. A mismatch selects a recovery, which is its own message
 * ({@link ShadowRecovery}) because the boundary it commits on is the compared one and not a source's stop tick, so
 * nothing here installs, commits or grants anything.
 *
 * <p>Encodings are canonical and fail closed like the handover payloads: members travel sorted by chunk X and then Z,
 * a boundary or a report that does not cover exactly the members it names is refused, a digest is exactly
 * {@link #HASH_BYTES} bytes, and trailing bytes refuse the message whole.
 */
public final class HandoverShadowPackets {
	/** One canonical chunk hash is one SHA-256 digest, the same size the rejoin exchange uses. */
	public static final int HASH_BYTES = RejoinPackets.HASH_BYTES;
	/** The most members one message may name, bounded like a handover unit. */
	public static final int MAX_MEMBERS = HandoverPackets.MAX_UNIT_CHUNKS;
	/** The wire bound on an encoded dimension identifier, shared with the handover payloads. */
	public static final int MAX_DIMENSION_BYTES = HandoverPackets.MAX_DIMENSION_BYTES;

	private static final Comparator<ChunkPos> CHUNK_ORDER =
		Comparator.comparingInt(ChunkPos::x).thenComparingInt(ChunkPos::z);

	private HandoverShadowPackets() {
	}

	/**
	 * Real server to destination: hash every member of this unit as of this completed boundary. The boundary names a
	 * completed tick and a version per member, which is the pair a shadow comparison has to agree on.
	 */
	public record ShadowHashRequest(long attemptId, TransferUnit unit, Map<ChunkPos, HandoverPackets.Frontier> boundary)
		implements CustomPacketPayload {
		public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "handover_shadow_hashes");
		public static final Type<ShadowHashRequest> TYPE = new Type<>(ID);
		public static final StreamCodec<FriendlyByteBuf, ShadowHashRequest> CODEC =
			StreamCodec.of(ShadowHashRequest::encode, ShadowHashRequest::decode);

		public ShadowHashRequest {
			if (attemptId <= 0) throw new IllegalArgumentException("non-positive shadow attempt");
			Objects.requireNonNull(unit, "unit");
			Objects.requireNonNull(boundary, "boundary");
			if (unit.chunks().isEmpty() || unit.chunks().size() > MAX_MEMBERS) {
				throw new IllegalArgumentException("shadow boundary outside its member bound");
			}
			if (!unit.chunks().equals(boundary.keySet())) {
				throw new IllegalArgumentException("shadow boundary does not cover the unit");
			}
			boundary = Map.copyOf(boundary);
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}

		private static void encode(FriendlyByteBuf buf, ShadowHashRequest value) {
			buf.writeLong(value.attemptId);
			writeMembers(buf, value.unit.dimension(), value.unit.chunks());
			writeBoundary(buf, value.unit.chunks(), value.boundary);
		}

		private static ShadowHashRequest decode(FriendlyByteBuf buf) {
			try {
				long attemptId = buf.readLong();
				var members = readMembers(buf);
				var boundary = readBoundary(buf, members.chunks());
				requireFullyRead(buf, "handover shadow request");
				return new ShadowHashRequest(attemptId, members, boundary);
			} catch (CharacterCodingException exception) {
				throw new IllegalArgumentException("invalid handover shadow request encoding", exception);
			}
		}
	}

	/**
	 * Destination to real server: the canonical digest of each member at the boundary the request named. A report that
	 * does not answer every member it was asked for is refused rather than treated as a partial match.
	 */
	public record ShadowHashReport(long attemptId, Map<ChunkPos, byte[]> digests) implements CustomPacketPayload {
		public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "handover_shadow_report");
		public static final Type<ShadowHashReport> TYPE = new Type<>(ID);
		public static final StreamCodec<FriendlyByteBuf, ShadowHashReport> CODEC =
			StreamCodec.of(ShadowHashReport::encode, ShadowHashReport::decode);

		public ShadowHashReport {
			if (attemptId <= 0) throw new IllegalArgumentException("non-positive shadow attempt");
			Objects.requireNonNull(digests, "digests");
			if (digests.isEmpty() || digests.size() > MAX_MEMBERS) {
				throw new IllegalArgumentException("shadow report outside its member bound");
			}
			var copied = new HashMap<ChunkPos, byte[]>(digests.size());
			for (var entry : digests.entrySet()) {
				Objects.requireNonNull(entry.getKey(), "member");
				var digest = entry.getValue();
				if (digest == null || digest.length != HASH_BYTES) {
					throw new IllegalArgumentException("a shadow digest is exactly " + HASH_BYTES + " bytes");
				}
				copied.put(entry.getKey(), digest.clone());
			}
			digests = Map.copyOf(copied);
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}

		/** The digest this report carries for one member, or null when it did not answer for it. */
		public byte[] digest(ChunkPos member) {
			var digest = digests.get(member);
			return digest == null ? null : digest.clone();
		}

		private static void encode(FriendlyByteBuf buf, ShadowHashReport value) {
			buf.writeLong(value.attemptId);
			var members = new ArrayList<>(value.digests.keySet());
			members.sort(CHUNK_ORDER);
			buf.writeVarInt(members.size());
			for (var member : members) {
				buf.writeInt(member.x());
				buf.writeInt(member.z());
				buf.writeBytes(value.digests.get(member));
			}
		}

		private static ShadowHashReport decode(FriendlyByteBuf buf) {
			long attemptId = buf.readLong();
			int count = buf.readVarInt();
			if (count <= 0 || count > MAX_MEMBERS) {
				throw new IllegalArgumentException("shadow report outside its member bound");
			}
			var digests = new HashMap<ChunkPos, byte[]>(count);
			for (int index = 0; index < count; index++) {
				int x = buf.readInt();
				int z = buf.readInt();
				var member = new ChunkPos(x, z);
				if (digests.containsKey(member)) {
					throw new IllegalArgumentException("shadow report repeats a member");
				}
				var digest = new byte[HASH_BYTES];
				buf.readBytes(digest);
				digests.put(member, digest);
			}
			requireFullyRead(buf, "handover shadow report");
			return new ShadowHashReport(attemptId, digests);
		}
	}

	/**
	 * Real server to the current owner: the shadow compared at this boundary did not agree, so the state the real
	 * server held at that boundary is installed there and this owner's generation for the unit is revoked.
	 *
	 * <p>The owner drops the unit and publishes nothing for it again. The boundary is the compared one, which is why
	 * this is not a hand-back: a hand-back commits the source's stop tick, and a recovery installs the state behind the
	 * tick the comparison was made at, at a version newer than any this unit published.
	 */
	public record ShadowRecovery(long attemptId, TransferUnit unit, Map<ChunkPos, HandoverPackets.Frontier> boundary,
			long revokedGeneration) implements CustomPacketPayload {
		public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "handover_shadow_recovery");
		public static final Type<ShadowRecovery> TYPE = new Type<>(ID);
		public static final StreamCodec<FriendlyByteBuf, ShadowRecovery> CODEC =
			StreamCodec.of(ShadowRecovery::encode, ShadowRecovery::decode);

		public ShadowRecovery {
			if (attemptId <= 0) throw new IllegalArgumentException("non-positive shadow attempt");
			Objects.requireNonNull(unit, "unit");
			Objects.requireNonNull(boundary, "boundary");
			if (revokedGeneration < 0) throw new IllegalArgumentException("negative revoked generation");
			if (unit.chunks().isEmpty() || unit.chunks().size() > MAX_MEMBERS) {
				throw new IllegalArgumentException("shadow recovery outside its member bound");
			}
			if (!unit.chunks().equals(boundary.keySet())) {
				throw new IllegalArgumentException("shadow recovery boundary does not cover the unit");
			}
			boundary = Map.copyOf(boundary);
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}

		private static void encode(FriendlyByteBuf buf, ShadowRecovery value) {
			buf.writeLong(value.attemptId);
			writeMembers(buf, value.unit.dimension(), value.unit.chunks());
			writeBoundary(buf, value.unit.chunks(), value.boundary);
			buf.writeVarLong(value.revokedGeneration);
		}

		private static ShadowRecovery decode(FriendlyByteBuf buf) {
			try {
				long attemptId = buf.readLong();
				var members = readMembers(buf);
				var boundary = readBoundary(buf, members.chunks());
				long revoked = buf.readVarLong();
				requireFullyRead(buf, "handover shadow recovery");
				return new ShadowRecovery(attemptId, members, boundary, revoked);
			} catch (CharacterCodingException exception) {
				throw new IllegalArgumentException("invalid handover shadow recovery encoding", exception);
			}
		}
	}

	/** The unit's dimension and its members in canonical order. */
	private static void writeMembers(FriendlyByteBuf buf, Identifier dimension, java.util.Set<ChunkPos> members) {
		var name = dimension.toString();
		var bytes = name.getBytes(StandardCharsets.UTF_8);
		if (bytes.length > MAX_DIMENSION_BYTES) {
			throw new IllegalArgumentException("dimension identifier exceeds the wire bound");
		}
		buf.writeVarInt(bytes.length);
		buf.writeBytes(bytes);
		var sorted = new ArrayList<>(members);
		sorted.sort(CHUNK_ORDER);
		buf.writeVarInt(sorted.size());
		for (var member : sorted) {
			buf.writeInt(member.x());
			buf.writeInt(member.z());
		}
	}

	private static TransferUnit readMembers(FriendlyByteBuf buf) throws CharacterCodingException {
		int length = buf.readVarInt();
		if (length <= 0 || length > MAX_DIMENSION_BYTES) {
			throw new IllegalArgumentException("dimension identifier outside the wire bound");
		}
		var name = buf.readCharSequence(length, StandardCharsets.UTF_8).toString();
		int count = buf.readVarInt();
		if (count <= 0 || count > MAX_MEMBERS) {
			throw new IllegalArgumentException("shadow unit outside its member bound");
		}
		var members = new java.util.LinkedHashSet<ChunkPos>();
		for (int index = 0; index < count; index++) {
			var member = new ChunkPos(buf.readInt(), buf.readInt());
			if (!members.add(member)) {
				throw new IllegalArgumentException("shadow unit repeats a member");
			}
		}
		return new TransferUnit(Identifier.parse(name), members);
	}

	private static void writeBoundary(FriendlyByteBuf buf, java.util.Set<ChunkPos> members,
			Map<ChunkPos, HandoverPackets.Frontier> boundary) {
		var sorted = new ArrayList<>(members);
		sorted.sort(CHUNK_ORDER);
		for (var member : sorted) {
			var frontier = boundary.get(member);
			buf.writeLong(frontier.completedTick());
			buf.writeLong(frontier.version());
		}
	}

	private static Map<ChunkPos, HandoverPackets.Frontier> readBoundary(FriendlyByteBuf buf,
			java.util.Set<ChunkPos> members) {
		var sorted = new ArrayList<>(members);
		sorted.sort(CHUNK_ORDER);
		var boundary = new HashMap<ChunkPos, HandoverPackets.Frontier>(sorted.size());
		for (var member : sorted) {
			boundary.put(member, new HandoverPackets.Frontier(buf.readLong(), buf.readLong()));
		}
		return boundary;
	}

	private static void requireFullyRead(FriendlyByteBuf buf, String what) {
		if (buf.isReadable()) throw new IllegalArgumentException(what + " carries trailing bytes");
	}
}
