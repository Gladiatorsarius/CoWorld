package gladiatorsarius.coworld.common.protocol;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets.ManifestEntry;

/**
 * Post-Accept execution-file admission exchange. These payloads only carry the execution-file
 * manifest and its verified bytes; they never start a sub-server, transfer world or player data,
 * or grant chunk ownership.
 */
public final class SyncPackets {
	public static final int MAX_PART_BYTES = 32 * 1024;
	public static final int SYNC_MANIFEST_LIMIT = 8 * 1024 * 1024;
	public static final int RUNTIME_NAME_BYTES = 255;
	public static final int HASH_BYTES = 32;
	public static final int PART_HEADER_BYTES = 2 * Long.BYTES + HASH_BYTES
		+ 2 * Integer.BYTES + 2 * Long.BYTES;

	public static final int REJECT_HASH_MISMATCH = 1;
	public static final int REJECT_INSUFFICIENT_ALLOWANCE = 2;
	public static final int REJECT_WRITE_FAILURE = 3;
	public static final int REJECT_UNSUPPORTED = 4;
	public static final int REJECT_PROTOCOL_VIOLATION = 5;
	public static final int REJECT_REVISION_CHANGED = 6;

	/** A world manifest's identity is hashed apart from an execution revision, so the two can never collide. */
	private static final byte[] WORLD_REVISION_SALT =
		"coworld-world-manifest-v1".getBytes(java.nio.charset.StandardCharsets.UTF_8);
	private static final byte[] REVISION_SALT =
		"coworld-sync-revision-1".getBytes(StandardCharsets.UTF_8);

	private SyncPackets() {
	}

	public record RuntimeArtifact(String name, long storedLength, byte[] sha256) {
		public RuntimeArtifact {
			if (name == null || name.isEmpty()
				|| name.getBytes(StandardCharsets.UTF_8).length > RUNTIME_NAME_BYTES
				|| name.contains("/")) {
				throw new IllegalArgumentException("invalid runtime artifact name");
			}
			CoWorldPackets.validateManifestPath(name);
			if (storedLength <= 0 || sha256 == null || sha256.length != HASH_BYTES) {
				throw new IllegalArgumentException("invalid runtime artifact");
			}
			sha256 = sha256.clone();
		}

		@Override
		public byte[] sha256() {
			return sha256.clone();
		}
	}

	public record SyncManifest(UUID sessionId, UUID serverUuid, UUID worldUuid, byte[] revisionId,
							   String coworldVersion, String minecraftVersion,
							   int cacheFormatVersion, int hashFormatVersion,
							   String schemaId, int schemaVersion,
							   RuntimeArtifact runtimeArtifact, List<ManifestEntry> manifest)
		implements CustomPacketPayload {
		public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "sync_manifest");
		public static final Type<SyncManifest> TYPE = new Type<>(ID);
		public static final StreamCodec<FriendlyByteBuf, SyncManifest> CODEC =
			StreamCodec.of(SyncManifest::encode, SyncManifest::decode);

		public SyncManifest(UUID sessionId, UUID serverUuid, UUID worldUuid,
							String coworldVersion, String minecraftVersion,
							int cacheFormatVersion, int hashFormatVersion,
							String schemaId, int schemaVersion,
							RuntimeArtifact runtimeArtifact, List<ManifestEntry> manifest) {
			this(sessionId, serverUuid, worldUuid,
				revisionIdOf(serverUuid, worldUuid, coworldVersion, minecraftVersion,
					cacheFormatVersion, hashFormatVersion, schemaId, schemaVersion,
					runtimeArtifact, manifest),
				coworldVersion, minecraftVersion, cacheFormatVersion, hashFormatVersion,
				schemaId, schemaVersion, runtimeArtifact, manifest);
		}

		public SyncManifest {
			if (sessionId == null || serverUuid == null || worldUuid == null) {
				throw new IllegalArgumentException("session and cache identities are required");
			}
			if (revisionId == null || revisionId.length != HASH_BYTES) {
				throw new IllegalArgumentException("invalid revision id");
			}
			CoWorldPackets.validateReleaseVersion(coworldVersion);
			CoWorldPackets.validateReleaseVersion(minecraftVersion);
			if (cacheFormatVersion < 0 || hashFormatVersion < 0) {
				throw new IllegalArgumentException("invalid cache format version");
			}
			CoWorldPackets.validateSchema(schemaId, schemaVersion);
			if (runtimeArtifact == null || manifest == null) {
				throw new IllegalArgumentException("invalid manifest");
			}
			checkEntryCount(manifest.size());
			manifest = List.copyOf(manifest);
			requireCanonicalOrder(manifest);
			requireNoAliasCollision(manifest);
			byte[] expected = revisionIdOf(serverUuid, worldUuid, coworldVersion, minecraftVersion,
				cacheFormatVersion, hashFormatVersion, schemaId, schemaVersion, runtimeArtifact, manifest);
			if (!Arrays.equals(expected, revisionId)) {
				throw new IllegalArgumentException("revision id does not match manifest content");
			}
			revisionId = revisionId.clone();
		}

		@Override
		public byte[] revisionId() {
			return revisionId.clone();
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}

		private static void encode(FriendlyByteBuf buf, SyncManifest value) {
			int start = buf.writerIndex();
			buf.writeUUID(value.sessionId);
			buf.writeUUID(value.serverUuid);
			buf.writeUUID(value.worldUuid);
			buf.writeBytes(value.revisionId);
			CoWorldPackets.writeIntLengthUtf(buf, value.coworldVersion, 32);
			CoWorldPackets.writeIntLengthUtf(buf, value.minecraftVersion, 32);
			buf.writeInt(value.cacheFormatVersion);
			buf.writeInt(value.hashFormatVersion);
			CoWorldPackets.writeNullableUtf(buf, value.schemaId, 128);
			buf.writeInt(value.schemaVersion);
			writeArtifact(buf, value.runtimeArtifact);
			writeManifest(buf, value.manifest, start);
		}

		private static SyncManifest decode(FriendlyByteBuf buf) {
			try {
				if (buf.readableBytes() > SYNC_MANIFEST_LIMIT) {
					throw new IllegalArgumentException("sync manifest exceeds 8 MiB");
				}
				UUID sessionId = buf.readUUID();
				UUID serverUuid = buf.readUUID();
				UUID worldUuid = buf.readUUID();
				byte[] revisionId = new byte[HASH_BYTES];
				buf.readBytes(revisionId);
				String coworldVersion = CoWorldPackets.readIntLengthUtf(buf, 32);
				String minecraftVersion = CoWorldPackets.readIntLengthUtf(buf, 32);
				int cacheFormatVersion = buf.readInt();
				int hashFormatVersion = buf.readInt();
				String schemaId = CoWorldPackets.readNullableUtf(buf, 128);
				int schemaVersion = buf.readInt();
				RuntimeArtifact artifact = readArtifact(buf);
				List<ManifestEntry> manifest = readManifest(buf);
				if (buf.isReadable()) {
					throw new IllegalArgumentException("trailing sync manifest bytes");
				}
				return new SyncManifest(sessionId, serverUuid, worldUuid, revisionId,
					coworldVersion, minecraftVersion, cacheFormatVersion, hashFormatVersion,
					schemaId, schemaVersion, artifact, manifest);
			} catch (CharacterCodingException exception) {
				throw new IllegalArgumentException("invalid sync manifest encoding", exception);
			}
		}
	}

	/** One file of the world save: its world root kind, its path inside that root, and its verified bytes. */
	public record WorldManifestEntry(int rootKind, String path, long storedLength, byte[] sha256) {
		public WorldManifestEntry {
			if (rootKind < WorldManifest.WORLD_ROOT_WORLD || rootKind > WorldManifest.WORLD_ROOT_STATISTICS) {
				throw new IllegalArgumentException("invalid world manifest root");
			}
			CoWorldPackets.validateManifestPath(path);
			if (storedLength < 0) {
				throw new IllegalArgumentException("invalid world manifest length");
			}
			if (sha256 == null || sha256.length != HASH_BYTES) {
				throw new IllegalArgumentException("invalid world manifest hash");
			}
			sha256 = sha256.clone();
		}

		@Override
		public byte[] sha256() {
			return sha256.clone();
		}
	}

	/**
	 * The real server's world save as its own manifest: the world metadata, datapacks and player data a child needs
	 * before any chunk it ticks ([syncing-order](../../../../../docs/syncing-order.md) step 4), with its own identity so
	 * a saved player or a written level never moves the execution revision ([sync](../../../../../docs/sync.md)).
	 *
	 * <p>Its entries are the five world roots only - never an execution root - and its revision id is the hash of the
	 * identity, the save generation and the entries, so a client can tell a manifest it already staged from one that
	 * moved. Region files are not in it: chunks keep arriving as snapshots.
	 */
	public record WorldManifest(UUID sessionId, UUID serverUuid, UUID worldUuid, long generation, byte[] revisionId,
								List<WorldManifestEntry> manifest) implements CustomPacketPayload {
		public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "world_manifest");
		public static final Type<WorldManifest> TYPE = new Type<>(ID);
		public static final StreamCodec<FriendlyByteBuf, WorldManifest> CODEC =
			StreamCodec.of(WorldManifest::encode, WorldManifest::decode);
		/** The world root kinds of the syncing order; these are not execution roots. */
		public static final int WORLD_ROOT_WORLD = 5;
		public static final int WORLD_ROOT_STATISTICS = 9;

		public WorldManifest(UUID sessionId, UUID serverUuid, UUID worldUuid, long generation,
							 List<WorldManifestEntry> manifest) {
			this(sessionId, serverUuid, worldUuid, generation,
				revisionIdOf(serverUuid, worldUuid, generation, manifest), manifest);
		}

		public WorldManifest {
			if (sessionId == null || serverUuid == null || worldUuid == null) {
				throw new IllegalArgumentException("session and cache identities are required");
			}
			if (generation < 0) {
				throw new IllegalArgumentException("invalid save generation");
			}
			if (revisionId == null || revisionId.length != HASH_BYTES) {
				throw new IllegalArgumentException("invalid revision id");
			}
			if (manifest == null || manifest.isEmpty()) {
				throw new IllegalArgumentException("invalid world manifest");
			}
			checkEntryCount(manifest.size());
			manifest = List.copyOf(manifest);
			requireWorldCanonicalOrder(manifest);
			requireWorldNoAliasCollision(manifest);
			byte[] expected = revisionIdOf(serverUuid, worldUuid, generation, manifest);
			if (!java.util.Arrays.equals(revisionId, expected)) {
				throw new IllegalArgumentException("world revision does not match its entries");
			}
		}

		@Override
		public byte[] revisionId() {
			return revisionId.clone();
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}

		private static void encode(FriendlyByteBuf buf, WorldManifest value) {
			int start = buf.writerIndex();
			buf.writeUUID(value.sessionId);
			buf.writeUUID(value.serverUuid);
			buf.writeUUID(value.worldUuid);
			buf.writeLong(value.generation);
			buf.writeBytes(value.revisionId);
			writeWorldManifest(buf, value.manifest, start);
		}

		private static WorldManifest decode(FriendlyByteBuf buf) {
			try {
				if (buf.readableBytes() > SYNC_MANIFEST_LIMIT) {
					throw new IllegalArgumentException("world manifest exceeds 8 MiB");
				}
				UUID sessionId = buf.readUUID();
				UUID serverUuid = buf.readUUID();
				UUID worldUuid = buf.readUUID();
				long generation = buf.readLong();
				byte[] revisionId = new byte[HASH_BYTES];
				buf.readBytes(revisionId);
				List<WorldManifestEntry> manifest = readWorldManifest(buf);
				if (buf.isReadable()) {
					throw new IllegalArgumentException("trailing world manifest bytes");
				}
				return new WorldManifest(sessionId, serverUuid, worldUuid, generation, revisionId, manifest);
			} catch (CharacterCodingException exception) {
				throw new IllegalArgumentException("invalid world manifest encoding", exception);
			}
		}
	}

	/**
	 * The client's answer to a {@link WorldManifest}: the entry indexes it holds bytes of, each with how many of that
	 * entry's stored bytes it has, verified against the hash the manifest names for it. Only the rest of the world is
	 * sent, so a relaunch re-sends nothing that is unchanged.
	 *
	 * <p>{@code entryIndexes} is strictly ascending and inside the manifest's entry range, so the server can walk the
	 * manifest and this answer together without building a set, and {@code heldBytes} is the same length as it, one
	 * count per entry. A count that is the entry's whole stored length is a held entry and travels no more; a smaller
	 * one is an entry that arrived only in part, which is what a repeated answer names when one answer's byte budget
	 * cut inside it, and it is where the next answer starts. An empty answer means the client holds nothing.
	 *
	 * <p>Part of the world transfer, which travels at {@code ProtocolVersion.V3}. The manifest is offered only to a
	 * peer that announced that version, so a session that carries this answer carries the version with it.
	 */
	public record SyncWorldHave(UUID sessionId, byte[] revisionId, int[] entryIndexes, long[] heldBytes)
		implements CustomPacketPayload {
		public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "sync_world_have");
		public static final Type<SyncWorldHave> TYPE = new Type<>(ID);
		public static final StreamCodec<FriendlyByteBuf, SyncWorldHave> CODEC =
			StreamCodec.of(SyncWorldHave::encode, SyncWorldHave::decode);

		public SyncWorldHave {
			if (sessionId == null || revisionId == null || revisionId.length != HASH_BYTES) {
				throw new IllegalArgumentException("invalid world have session or revision");
			}
			if (entryIndexes == null || entryIndexes.length > CoWorldPackets.MAX_MANIFEST_ENTRIES) {
				throw new IllegalArgumentException("invalid world have count");
			}
			if (heldBytes == null || heldBytes.length != entryIndexes.length) {
				throw new IllegalArgumentException("invalid world have byte counts");
			}
			int previous = -1;
			for (int position = 0; position < entryIndexes.length; position++) {
				int index = entryIndexes[position];
				if (index < 0 || index >= CoWorldPackets.MAX_MANIFEST_ENTRIES || index <= previous) {
					throw new IllegalArgumentException("invalid world have entry index");
				}
				if (heldBytes[position] < 0) {
					throw new IllegalArgumentException("invalid world have byte count");
				}
				previous = index;
			}
			revisionId = revisionId.clone();
			entryIndexes = entryIndexes.clone();
			heldBytes = heldBytes.clone();
		}

		@Override
		public byte[] revisionId() {
			return revisionId.clone();
		}

		@Override
		public int[] entryIndexes() {
			return entryIndexes.clone();
		}

		@Override
		public long[] heldBytes() {
			return heldBytes.clone();
		}

		/** The answer as the transfer reads it, without the session and revision this packet adds. */
		public gladiatorsarius.coworld.common.sync.WorldHave have() {
			return new gladiatorsarius.coworld.common.sync.WorldHave(entryIndexes, heldBytes);
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}

		private static void encode(FriendlyByteBuf buf, SyncWorldHave have) {
			buf.writeUUID(have.sessionId);
			buf.writeBytes(have.revisionId);
			buf.writeVarInt(have.entryIndexes.length);
			for (int position = 0; position < have.entryIndexes.length; position++) {
				buf.writeVarInt(have.entryIndexes[position]);
				buf.writeVarLong(have.heldBytes[position]);
			}
		}

		private static SyncWorldHave decode(FriendlyByteBuf buf) {
			UUID sessionId = buf.readUUID();
			byte[] revisionId = new byte[HASH_BYTES];
			buf.readBytes(revisionId);
			int count = buf.readVarInt();
			// Two varints per entry is the least one entry can take, so a count larger than what is left cannot be.
			if (count < 0 || count > CoWorldPackets.MAX_MANIFEST_ENTRIES || count > buf.readableBytes() / 2) {
				throw new IllegalArgumentException("invalid world have count");
			}
			int[] entryIndexes = new int[count];
			long[] heldBytes = new long[count];
			for (int position = 0; position < count; position++) {
				entryIndexes[position] = buf.readVarInt();
				heldBytes[position] = buf.readVarLong();
			}
			if (buf.isReadable()) {
				throw new IllegalArgumentException("trailing world have bytes");
			}
			return new SyncWorldHave(sessionId, revisionId, entryIndexes, heldBytes);
		}
	}

	/**
	 * One part of one world manifest entry's bytes.
	 *
	 * <p>This is the world's own transfer, not the execution one: its {@code revisionId} is the
	 * {@link WorldManifest} revision, and it is a separate payload from {@link SyncFilePart} so a part of a world file
	 * can never be taken for a part of an execution-environment file, whose revision is the compatibility identity. A
	 * part names the world revision it belongs to, and a client that has moved to another manifest revision refuses it
	 * rather than writing it into the wrong staging directory.
	 *
	 * <p>Part of the world transfer, which travels at {@code ProtocolVersion.V3}: the manifest that names this part's
	 * entry is offered only to a peer that announced that version, so a session that carries a part carries the
	 * version with it.
	 */
	public record SyncWorldPart(UUID sessionId, byte[] revisionId, int entryIndex,
								long offset, long totalLength, byte[] data)
		implements CustomPacketPayload {
		public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "sync_world_part");
		public static final Type<SyncWorldPart> TYPE = new Type<>(ID);
		public static final StreamCodec<FriendlyByteBuf, SyncWorldPart> CODEC =
			StreamCodec.of(SyncWorldPart::encode, SyncWorldPart::decode);

		public SyncWorldPart {
			if (sessionId == null || revisionId == null || revisionId.length != HASH_BYTES) {
				throw new IllegalArgumentException("invalid world part session or revision");
			}
			if (entryIndex < 0 || entryIndex >= CoWorldPackets.MAX_MANIFEST_ENTRIES) {
				throw new IllegalArgumentException("invalid world part entry index");
			}
			if (offset < 0) {
				throw new IllegalArgumentException("negative world part offset");
			}
			if (data == null || data.length == 0 || data.length > MAX_PART_BYTES) {
				throw new IllegalArgumentException("invalid world part size");
			}
			if (offset + data.length > totalLength) {
				throw new IllegalArgumentException("world part exceeds declared length");
			}
			revisionId = revisionId.clone();
			data = data.clone();
		}

		@Override
		public byte[] revisionId() {
			return revisionId.clone();
		}

		@Override
		public byte[] data() {
			return data.clone();
		}

		/** Declared payload size without copying the payload. */
		public int length() {
			return data.length;
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}

		private static void encode(FriendlyByteBuf buf, SyncWorldPart value) {
			buf.writeUUID(value.sessionId);
			buf.writeBytes(value.revisionId);
			buf.writeInt(value.entryIndex);
			buf.writeLong(value.offset);
			buf.writeLong(value.totalLength);
			buf.writeInt(value.data.length);
			buf.writeBytes(value.data);
		}

		private static SyncWorldPart decode(FriendlyByteBuf buf) {
			UUID sessionId = buf.readUUID();
			byte[] revisionId = new byte[HASH_BYTES];
			buf.readBytes(revisionId);
			int entryIndex = buf.readInt();
			long offset = buf.readLong();
			long totalLength = buf.readLong();
			int length = buf.readInt();
			if (length <= 0 || length > MAX_PART_BYTES || length > buf.readableBytes()) {
				throw new IllegalArgumentException("invalid world part length");
			}
			byte[] data = new byte[length];
			buf.readBytes(data);
			if (buf.isReadable()) {
				throw new IllegalArgumentException("trailing world part bytes");
			}
			return new SyncWorldPart(sessionId, revisionId, entryIndex, offset, totalLength, data);
		}
	}

	public record SyncFilePart(UUID sessionId, byte[] revisionId, int entryIndex,
							   long offset, long totalLength, byte[] data)
		implements CustomPacketPayload {
		public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "sync_part");
		public static final Type<SyncFilePart> TYPE = new Type<>(ID);
		public static final StreamCodec<FriendlyByteBuf, SyncFilePart> CODEC =
			StreamCodec.of(SyncFilePart::encode, SyncFilePart::decode);

		public SyncFilePart {
			if (sessionId == null || revisionId == null || revisionId.length != HASH_BYTES) {
				throw new IllegalArgumentException("invalid session or revision");
			}
			if (entryIndex < 0 || entryIndex > CoWorldPackets.MAX_MANIFEST_ENTRIES) {
				throw new IllegalArgumentException("invalid entry index");
			}
			if (offset < 0) {
				throw new IllegalArgumentException("negative part offset");
			}
			if (data == null || data.length == 0 || data.length > MAX_PART_BYTES) {
				throw new IllegalArgumentException("invalid part size");
			}
			if (offset + data.length > totalLength) {
				throw new IllegalArgumentException("part exceeds declared length");
			}
			revisionId = revisionId.clone();
			data = data.clone();
		}

		@Override
		public byte[] revisionId() {
			return revisionId.clone();
		}

		@Override
		public byte[] data() {
			return data.clone();
		}

		/** Declared payload size without copying the payload. */
		public int length() {
			return data.length;
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}

		private static void encode(FriendlyByteBuf buf, SyncFilePart value) {
			buf.writeUUID(value.sessionId);
			buf.writeBytes(value.revisionId);
			buf.writeInt(value.entryIndex);
			buf.writeLong(value.offset);
			buf.writeLong(value.totalLength);
			buf.writeInt(value.data.length);
			buf.writeBytes(value.data);
		}

		private static SyncFilePart decode(FriendlyByteBuf buf) {
			UUID sessionId = buf.readUUID();
			byte[] revisionId = new byte[HASH_BYTES];
			buf.readBytes(revisionId);
			int entryIndex = buf.readInt();
			long offset = buf.readLong();
			long totalLength = buf.readLong();
			int length = buf.readInt();
			if (length <= 0 || length > MAX_PART_BYTES || length > buf.readableBytes()) {
				throw new IllegalArgumentException("invalid part length");
			}
			byte[] data = new byte[length];
			buf.readBytes(data);
			if (buf.isReadable()) {
				throw new IllegalArgumentException("trailing sync part bytes");
			}
			return new SyncFilePart(sessionId, revisionId, entryIndex, offset, totalLength, data);
		}
	}

	/** Client decision on a manifest, before any file bytes may be sent. */
	public record SyncCacheStatus(UUID sessionId, byte[] revisionId, boolean cached)
		implements CustomPacketPayload {
		public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "sync_cache_status");
		public static final Type<SyncCacheStatus> TYPE = new Type<>(ID);
		public static final StreamCodec<FriendlyByteBuf, SyncCacheStatus> CODEC =
			StreamCodec.of(SyncCacheStatus::encode, SyncCacheStatus::decode);

		public SyncCacheStatus {
			if (sessionId == null || revisionId == null || revisionId.length != HASH_BYTES) {
				throw new IllegalArgumentException("invalid cache status session or revision");
			}
			revisionId = revisionId.clone();
		}

		@Override
		public byte[] revisionId() {
			return revisionId.clone();
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}

		private static void encode(FriendlyByteBuf buf, SyncCacheStatus status) {
			buf.writeUUID(status.sessionId);
			buf.writeBytes(status.revisionId);
			buf.writeBoolean(status.cached);
		}

		private static SyncCacheStatus decode(FriendlyByteBuf buf) {
			UUID session = buf.readUUID();
			byte[] revision = new byte[HASH_BYTES];
			buf.readBytes(revision);
			return switch (buf.readUnsignedByte()) {
				case 0 -> finish(buf, session, revision, false);
				case 1 -> finish(buf, session, revision, true);
				default -> throw new IllegalArgumentException("invalid cache status flag");
			};
		}

		private static SyncCacheStatus finish(FriendlyByteBuf buf, UUID session, byte[] revision,
										  boolean cached) {
			if (buf.isReadable()) {
				throw new IllegalArgumentException("trailing cache status bytes");
			}
			return new SyncCacheStatus(session, revision, cached);
		}
	}

	public record SyncAdmissionResult(UUID sessionId, byte[] revisionId, boolean accepted, int reason)
		implements CustomPacketPayload {
		public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "sync_admission");
		public static final Type<SyncAdmissionResult> TYPE = new Type<>(ID);
		public static final StreamCodec<FriendlyByteBuf, SyncAdmissionResult> CODEC =
			StreamCodec.of(SyncAdmissionResult::encode, SyncAdmissionResult::decode);

		public SyncAdmissionResult {
			if (sessionId == null || revisionId == null || revisionId.length != HASH_BYTES) {
				throw new IllegalArgumentException("invalid session or revision");
			}
			if (accepted ? reason != 0 : reason < REJECT_HASH_MISMATCH || reason > REJECT_REVISION_CHANGED) {
				throw new IllegalArgumentException("invalid admission reason");
			}
			revisionId = revisionId.clone();
		}

		public static SyncAdmissionResult accept(UUID sessionId, byte[] revisionId) {
			return new SyncAdmissionResult(sessionId, revisionId, true, 0);
		}

		public static SyncAdmissionResult reject(UUID sessionId, byte[] revisionId, int reason) {
			return new SyncAdmissionResult(sessionId, revisionId, false, reason);
		}

		@Override
		public byte[] revisionId() {
			return revisionId.clone();
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}

		public String reasonName() {
			return switch (reason) {
				case 0 -> "accepted";
				case REJECT_HASH_MISMATCH -> "hash mismatch";
				case REJECT_INSUFFICIENT_ALLOWANCE -> "insufficient allowance";
				case REJECT_WRITE_FAILURE -> "write failure";
				case REJECT_UNSUPPORTED -> "unsupported";
				case REJECT_PROTOCOL_VIOLATION -> "protocol violation";
				case REJECT_REVISION_CHANGED -> "revision changed";
				default -> throw new IllegalStateException("invalid admission reason");
			};
		}

		private static void encode(FriendlyByteBuf buf, SyncAdmissionResult value) {
			buf.writeUUID(value.sessionId);
			buf.writeBytes(value.revisionId);
			buf.writeBoolean(value.accepted);
			buf.writeByte(value.reason);
		}

		private static SyncAdmissionResult decode(FriendlyByteBuf buf) {
			UUID sessionId = buf.readUUID();
			byte[] revisionId = new byte[HASH_BYTES];
			buf.readBytes(revisionId);
			boolean accepted = buf.readBoolean();
			int reason = buf.readUnsignedByte();
			if (buf.isReadable()) {
				throw new IllegalArgumentException("trailing sync admission bytes");
			}
			return new SyncAdmissionResult(sessionId, revisionId, accepted, reason);
		}
	}

	static void checkEntryCount(int count) {
		if (count < 0 || count > CoWorldPackets.MAX_MANIFEST_ENTRIES) {
			throw new IllegalArgumentException("invalid manifest count");
		}
	}

	private static final java.util.Comparator<ManifestEntry> CANONICAL_ORDER = (left, right) -> {
		int root = Integer.compare(left.rootKind(), right.rootKind());
		if (root != 0) {
			return root;
		}
		return CoWorldPackets.comparedBytes(left.path(), right.path());
	};

	/** The manifest must already be in canonical order; a sorted copy is compared by value. */
	static void requireCanonicalOrder(List<ManifestEntry> manifest) {
		List<ManifestEntry> sorted = new ArrayList<>(manifest);
		sorted.sort(CANONICAL_ORDER);
		if (!sorted.equals(manifest)) {
			throw new IllegalArgumentException("manifest entries are not canonical");
		}
	}

	/**
	 * Refuses duplicate, platform-colliding and file-versus-directory paths before any entry can be
	 * written, so two entries can never resolve to the same cache location.
	 */
	static void requireNoAliasCollision(List<ManifestEntry> manifest) {
		java.util.HashSet<String> files = new java.util.HashSet<>();
		java.util.HashMap<String, String> directories = new java.util.HashMap<>();
		for (ManifestEntry entry : manifest) {
			String key = entry.rootKind() + ":" + CoWorldPackets.platformAliasKey(entry.path());
			if (!files.add(key)) {
				throw new IllegalArgumentException("duplicate or platform-colliding manifest path");
			}
			if (directories.containsKey(key)) {
				throw new IllegalArgumentException("manifest path is also a directory");
			}
			String[] segments = entry.path().split("/");
			StringBuilder prefix = new StringBuilder().append(entry.rootKind()).append(':');
			StringBuilder spelling = new StringBuilder();
			for (int i = 0; i < segments.length - 1; i++) {
				prefix.append(CoWorldPackets.platformAliasKey(segments[i]));
				String directory = prefix.toString();
				if (files.contains(directory)) {
					throw new IllegalArgumentException("manifest path is also a directory");
				}
				spelling.append(segments[i]).append('/');
				String previous = directories.putIfAbsent(directory, spelling.toString());
				if (previous != null && !previous.equals(spelling.toString())) {
					throw new IllegalArgumentException("two directory spellings share one platform alias");
				}
				prefix.append('/');
			}
		}
	}


	static byte[] revisionIdOf(UUID serverUuid, UUID worldUuid, String coworldVersion,
							   String minecraftVersion, int cacheFormatVersion, int hashFormatVersion,
							   String schemaId, int schemaVersion, RuntimeArtifact artifact,
							   List<ManifestEntry> manifest) {
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			digest.update(REVISION_SALT);
			ByteArrayOutputStream bytes = new ByteArrayOutputStream();
			DataOutputStream out = new DataOutputStream(bytes);
			writeDigestUuid(out, serverUuid);
			writeDigestUuid(out, worldUuid);
			writeDigestString(out, coworldVersion);
			writeDigestString(out, minecraftVersion);
			out.writeInt(cacheFormatVersion);
			out.writeInt(hashFormatVersion);
			out.writeBoolean(schemaId != null);
			if (schemaId != null) writeDigestString(out, schemaId);
			out.writeInt(schemaVersion);
			out.writeBoolean(artifact != null);
			if (artifact != null) {
				writeDigestString(out, artifact.name());
				out.writeLong(artifact.storedLength());
				out.write(artifact.sha256());
			}
			out.writeInt(manifest == null ? 0 : manifest.size());
			for (ManifestEntry entry : manifest == null ? List.<ManifestEntry>of() : manifest) {
				out.writeByte(entry.rootKind());
				writeDigestString(out, entry.path());
				out.writeLong(entry.storedLength());
				out.write(entry.sha256());
			}
			digest.update(bytes.toByteArray());
			return digest.digest();
		} catch (IOException exception) {
			throw new UncheckedIOException(exception);
		} catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException("SHA-256 is unavailable", exception);
		}
	}

	/** The world manifest's own identity: this save's files at this generation, and nothing about the execution set. */
	static byte[] revisionIdOf(UUID serverUuid, UUID worldUuid, long generation,
							   List<WorldManifestEntry> manifest) {
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			digest.update(WORLD_REVISION_SALT);
			ByteArrayOutputStream bytes = new ByteArrayOutputStream();
			DataOutputStream out = new DataOutputStream(bytes);
			writeDigestUuid(out, serverUuid);
			writeDigestUuid(out, worldUuid);
			out.writeLong(generation);
			out.writeInt(manifest == null ? 0 : manifest.size());
			for (WorldManifestEntry entry : manifest == null ? List.<WorldManifestEntry>of() : manifest) {
				out.writeByte(entry.rootKind());
				writeDigestString(out, entry.path());
				out.writeLong(entry.storedLength());
				out.write(entry.sha256());
			}
			digest.update(bytes.toByteArray());
			return digest.digest();
		} catch (IOException exception) {
			throw new UncheckedIOException(exception);
		} catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException("SHA-256 is unavailable", exception);
		}
	}

	private static void writeDigestUuid(DataOutputStream out, UUID value) throws IOException {
		out.writeBoolean(value != null);
		if (value != null) {
			out.writeLong(value.getMostSignificantBits());
			out.writeLong(value.getLeastSignificantBits());
		}
	}

	private static void writeDigestString(DataOutputStream out, String value) throws IOException {
		byte[] encoded = value.getBytes(StandardCharsets.UTF_8);
		out.writeInt(encoded.length);
		out.write(encoded);
	}

	private static void writeArtifact(FriendlyByteBuf buf, RuntimeArtifact artifact) {
		CoWorldPackets.writeIntLengthUtf(buf, artifact.name(), RUNTIME_NAME_BYTES);
		buf.writeLong(artifact.storedLength());
		buf.writeBytes(artifact.sha256());
	}

	private static RuntimeArtifact readArtifact(FriendlyByteBuf buf) throws CharacterCodingException {
		String name = CoWorldPackets.readIntLengthUtf(buf, RUNTIME_NAME_BYTES);
		long storedLength = buf.readLong();
		byte[] hash = new byte[HASH_BYTES];
		buf.readBytes(hash);
		return new RuntimeArtifact(name, storedLength, hash);
	}

	public static int manifestEntryBytes(String path) {
		return 1 + Integer.BYTES + CoWorldPackets.encodedLength(path) + Long.BYTES + HASH_BYTES;
	}

	private static void writeWorldManifest(FriendlyByteBuf buf, List<WorldManifestEntry> manifest, int start) {
		buf.writeInt(manifest.size());
		for (WorldManifestEntry entry : manifest) {
			buf.writeByte(entry.rootKind());
			byte[] path = entry.path().getBytes(StandardCharsets.UTF_8);
			buf.writeInt(path.length);
			buf.writeBytes(path);
			buf.writeLong(entry.storedLength());
			buf.writeBytes(entry.sha256());
			if (buf.writerIndex() - start > SYNC_MANIFEST_LIMIT) {
				throw new IllegalArgumentException("manifest exceeds the world manifest limit");
			}
		}
	}

	private static List<WorldManifestEntry> readWorldManifest(FriendlyByteBuf buf) throws CharacterCodingException {
		int count = buf.readInt();
		checkEntryCount(count);
		List<WorldManifestEntry> manifest = new ArrayList<>(count);
		for (int i = 0; i < count; i++) {
			int rootKind = buf.readUnsignedByte();
			String path = CoWorldPackets.readIntLengthUtf(buf, 4096);
			long storedLength = buf.readLong();
			byte[] hash = new byte[HASH_BYTES];
			buf.readBytes(hash);
			manifest.add(new WorldManifestEntry(rootKind, path, storedLength, hash));
		}
		return manifest;
	}

	private static final java.util.Comparator<WorldManifestEntry> WORLD_CANONICAL_ORDER = (left, right) -> {
		int root = Integer.compare(left.rootKind(), right.rootKind());
		return root != 0 ? root : CoWorldPackets.comparedBytes(left.path(), right.path());
	};

	private static void requireWorldCanonicalOrder(List<WorldManifestEntry> manifest) {
		List<WorldManifestEntry> sorted = new ArrayList<>(manifest);
		sorted.sort(WORLD_CANONICAL_ORDER);
		if (!sorted.equals(manifest)) {
			throw new IllegalArgumentException("world manifest entries are not canonical");
		}
	}

	private static void requireWorldNoAliasCollision(List<WorldManifestEntry> manifest) {
		java.util.HashSet<String> files = new java.util.HashSet<>();
		for (WorldManifestEntry entry : manifest) {
			if (!files.add(entry.rootKind() + ":" + CoWorldPackets.platformAliasKey(entry.path()))) {
				throw new IllegalArgumentException("duplicate or platform-colliding world manifest path");
			}
		}
	}

	private static void writeManifest(FriendlyByteBuf buf, List<ManifestEntry> manifest, int start) {
		buf.writeInt(manifest.size());
		for (ManifestEntry entry : manifest) {
			buf.writeByte(entry.rootKind());
			byte[] path = entry.path().getBytes(StandardCharsets.UTF_8);
			buf.writeInt(path.length);
			buf.writeBytes(path);
			buf.writeLong(entry.storedLength());
			buf.writeBytes(entry.sha256());
			if (buf.writerIndex() - start > SYNC_MANIFEST_LIMIT) {
				throw new IllegalArgumentException("manifest exceeds the sync manifest limit");
			}
		}
	}

	private static List<ManifestEntry> readManifest(FriendlyByteBuf buf) throws CharacterCodingException {
		int count = buf.readInt();
		checkEntryCount(count);
		List<ManifestEntry> manifest = new ArrayList<>(count);
		for (int i = 0; i < count; i++) {
			int rootKind = buf.readUnsignedByte();
			String path = CoWorldPackets.readIntLengthUtf(buf, 4096);
			long storedLength = buf.readLong();
			byte[] hash = new byte[HASH_BYTES];
			buf.readBytes(hash);
			manifest.add(new ManifestEntry(rootKind, path, storedLength, hash));
		}
		return manifest;
	}
}
