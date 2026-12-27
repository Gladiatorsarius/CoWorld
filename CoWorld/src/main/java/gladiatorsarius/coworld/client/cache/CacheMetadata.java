package gladiatorsarius.coworld.client.cache;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets.CacheDeclaration;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets.ManifestEntry;
import gladiatorsarius.coworld.common.protocol.SyncPackets;
import gladiatorsarius.coworld.common.protocol.SyncPackets.RuntimeArtifact;
import gladiatorsarius.coworld.common.sync.SyncIdentity;

/**
 * The compatibility record of one cache directory: the server address it was written for, the
 * stable identity, the versions and schema it was verified under, and the exact execution revision
 * the client holds there.
 *
 * <p>It is written only after a revision has been published and verified, so it is the client's
 * record of completed, matching content rather than a claim about files it has not checked. The
 * address is only the key that finds the record again on the next join; the server compares the
 * identity, versions and manifest it carries and never trusts the address.
 *
 * <p>The file starts with everything a lookup needs, so finding a record by address does not read
 * its manifest.
 */
public record CacheMetadata(String serverAddress, SyncIdentity identity, String coworldVersion,
							String minecraftVersion, int cacheFormatVersion, int hashFormatVersion,
							String schemaId, int schemaVersion, byte[] revisionId,
							RuntimeArtifact artifact, List<ManifestEntry> entries) {
	static final int FORMAT = 0x43574D31; // CWM1
	static final int MAX_ADDRESS_BYTES = 255;
	private static final int MAX_VERSION_BYTES = 64;
	private static final int MAX_PATH_BYTES = 4096;
	private static final String DEFAULT_PORT = ":25565";

	public CacheMetadata {
		serverAddress = normalizeAddress(serverAddress);
		Objects.requireNonNull(identity);
		validateText(coworldVersion, MAX_VERSION_BYTES);
		validateText(minecraftVersion, MAX_VERSION_BYTES);
		validateText(schemaId, MAX_VERSION_BYTES);
		Objects.requireNonNull(artifact);
		if (cacheFormatVersion < 0 || hashFormatVersion < 0 || schemaVersion < 0) {
			throw new IllegalArgumentException("invalid cache metadata version");
		}
		if (revisionId == null || revisionId.length != SyncPackets.HASH_BYTES) {
			throw new IllegalArgumentException("invalid cache metadata revision");
		}
		if (entries == null || entries.size() > CoWorldPackets.MAX_MANIFEST_ENTRIES) {
			throw new IllegalArgumentException("invalid cache metadata manifest");
		}
		revisionId = revisionId.clone();
		entries = List.copyOf(entries);
	}

	@Override
	public byte[] revisionId() {
		return revisionId.clone();
	}

	/** The revision is a byte array, so equality compares it by content, never by array identity. */
	@Override
	public boolean equals(Object other) {
		if (this == other) return true;
		if (!(other instanceof CacheMetadata metadata)) return false;
		return serverAddress.equals(metadata.serverAddress) && identity.equals(metadata.identity)
			&& coworldVersion.equals(metadata.coworldVersion)
			&& minecraftVersion.equals(metadata.minecraftVersion)
			&& cacheFormatVersion == metadata.cacheFormatVersion
			&& hashFormatVersion == metadata.hashFormatVersion
			&& schemaId.equals(metadata.schemaId) && schemaVersion == metadata.schemaVersion
			&& Arrays.equals(revisionId, metadata.revisionId) && sameArtifact(artifact, metadata.artifact)
			&& sameEntries(entries, metadata.entries);
	}

	@Override
	public int hashCode() {
		return Objects.hash(serverAddress, identity, coworldVersion, minecraftVersion, cacheFormatVersion,
			hashFormatVersion, schemaId, schemaVersion, Arrays.hashCode(revisionId), artifact.name(),
			artifact.storedLength(), Arrays.hashCode(artifact.sha256()), entryHashes(entries));
	}

	/** A manifest entry holds its hash in an array, so the entries are compared field by field. */
	private static boolean sameEntries(List<ManifestEntry> left, List<ManifestEntry> right) {
		if (left.size() != right.size()) return false;
		for (int index = 0; index < left.size(); index++) {
			ManifestEntry first = left.get(index);
			ManifestEntry second = right.get(index);
			if (first.rootKind() != second.rootKind() || first.storedLength() != second.storedLength()
				|| !first.path().equals(second.path())
				|| !Arrays.equals(first.sha256(), second.sha256())) {
				return false;
			}
		}
		return true;
	}

	/** A runtime artifact holds its hash in an array, so it is compared by content. */
	private static boolean sameArtifact(RuntimeArtifact left, RuntimeArtifact right) {
		return left.name().equals(right.name()) && left.storedLength() == right.storedLength()
			&& Arrays.equals(left.sha256(), right.sha256());
	}

	/** What Hello reports about this cache. The revision and artifact stay local to the record. */
	public CacheDeclaration declaration() {
		return new CacheDeclaration(identity.serverId(), identity.worldId(), coworldVersion,
			minecraftVersion, cacheFormatVersion, hashFormatVersion, schemaId, schemaVersion, entries);
	}

	/** Everything a lookup needs, without the manifest. */
	public Header header() {
		return new Header(serverAddress, identity, coworldVersion, minecraftVersion, cacheFormatVersion,
			hashFormatVersion, schemaId, schemaVersion, revisionId, artifact, entries.size());
	}

	/**
	 * The lookup key. Host names are case-insensitive and the default port is the same server, so
	 * both are normalized away; nothing else about the address is interpreted.
	 */
	public static String normalizeAddress(String address) {
		if (address == null) throw new IllegalArgumentException("cache metadata needs an address");
		String normalized = address.trim().toLowerCase(Locale.ROOT);
		if (normalized.isEmpty() || normalized.getBytes(StandardCharsets.UTF_8).length > MAX_ADDRESS_BYTES) {
			throw new IllegalArgumentException("invalid cache metadata address");
		}
		return normalized.endsWith(DEFAULT_PORT)
			? normalized.substring(0, normalized.length() - DEFAULT_PORT.length()) : normalized;
	}

	void writeTo(DataOutputStream out) throws IOException {
		out.writeInt(FORMAT);
		writeText(out, serverAddress);
		out.writeLong(identity.serverId().getMostSignificantBits());
		out.writeLong(identity.serverId().getLeastSignificantBits());
		out.writeLong(identity.worldId().getMostSignificantBits());
		out.writeLong(identity.worldId().getLeastSignificantBits());
		writeText(out, coworldVersion);
		writeText(out, minecraftVersion);
		out.writeInt(cacheFormatVersion);
		out.writeInt(hashFormatVersion);
		writeText(out, schemaId);
		out.writeInt(schemaVersion);
		out.write(revisionId);
		writeText(out, artifact.name());
		out.writeLong(artifact.storedLength());
		out.write(artifact.sha256());
		out.writeInt(entries.size());
		for (ManifestEntry entry : entries) {
			out.writeInt(entry.rootKind());
			writeText(out, entry.path());
			out.writeLong(entry.storedLength());
			out.write(entry.sha256());
		}
	}

	static Header readHeader(DataInputStream in) throws IOException {
		if (in.readInt() != FORMAT) throw new IOException("unknown cache metadata format");
		String address = readText(in, MAX_ADDRESS_BYTES);
		SyncIdentity identity = new SyncIdentity(readUuid(in), readUuid(in));
		String coworldVersion = readText(in, MAX_VERSION_BYTES);
		String minecraftVersion = readText(in, MAX_VERSION_BYTES);
		int cacheFormat = in.readInt();
		int hashFormat = in.readInt();
		String schemaId = readText(in, MAX_VERSION_BYTES);
		int schemaVersion = in.readInt();
		byte[] revisionId = readHash(in);
		String artifactName = readText(in, MAX_ADDRESS_BYTES);
		long artifactLength = in.readLong();
		byte[] artifactHash = readHash(in);
		int entryCount = in.readInt();
		if (entryCount < 0 || entryCount > CoWorldPackets.MAX_MANIFEST_ENTRIES) {
			throw new IOException("invalid cache metadata entry count");
		}
		try {
			return new Header(address, identity, coworldVersion, minecraftVersion, cacheFormat, hashFormat,
				schemaId, schemaVersion, revisionId,
				new RuntimeArtifact(artifactName, artifactLength, artifactHash), entryCount);
		} catch (IllegalArgumentException invalid) {
			throw new IOException("invalid cache metadata header", invalid);
		}
	}

	static CacheMetadata read(DataInputStream in) throws IOException {
		Header header = readHeader(in);
		var entries = new ArrayList<ManifestEntry>(Math.min(header.entryCount(), 1024));
		for (int index = 0; index < header.entryCount(); index++) {
			int rootKind = in.readInt();
			String path = readText(in, MAX_PATH_BYTES);
			long storedLength = in.readLong();
			entries.add(new ManifestEntry(rootKind, path, storedLength, readHash(in)));
		}
		if (in.read() != -1) throw new IOException("trailing bytes in cache metadata");
		try {
			return new CacheMetadata(header.serverAddress(), header.identity(), header.coworldVersion(),
				header.minecraftVersion(), header.cacheFormatVersion(), header.hashFormatVersion(),
				header.schemaId(), header.schemaVersion(), header.revisionId(), header.artifact(), entries);
		} catch (IllegalArgumentException invalid) {
			throw new IOException("invalid cache metadata", invalid);
		}
	}

	private static UUID readUuid(DataInputStream in) throws IOException {
		return new UUID(in.readLong(), in.readLong());
	}

	private static byte[] readHash(DataInputStream in) throws IOException {
		byte[] value = new byte[SyncPackets.HASH_BYTES];
		in.readFully(value);
		return value;
	}

	private static int entryHashes(List<ManifestEntry> entries) {
		int hash = entries.size();
		for (ManifestEntry entry : entries) {
			hash = 31 * hash + Objects.hash(entry.rootKind(), entry.path(), entry.storedLength(),
				Arrays.hashCode(entry.sha256()));
		}
		return hash;
	}

	private static void writeText(DataOutputStream out, String value) throws IOException {
		byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
		out.writeInt(bytes.length);
		out.write(bytes);
	}

	/** Strict UTF-8 with an explicit byte cap, so a corrupt file cannot ask for a huge allocation. */
	private static String readText(DataInputStream in, int maxBytes) throws IOException {
		int length = in.readInt();
		if (length < 0 || length > maxBytes) throw new IOException("invalid cache metadata text length");
		byte[] bytes = new byte[length];
		in.readFully(bytes);
		try {
			return StandardCharsets.UTF_8.newDecoder()
				.onMalformedInput(CodingErrorAction.REPORT)
				.onUnmappableCharacter(CodingErrorAction.REPORT)
				.decode(ByteBuffer.wrap(bytes)).toString();
		} catch (CharacterCodingException invalid) {
			throw new IOException("invalid cache metadata text", invalid);
		}
	}

	private static void validateText(String value, int maxBytes) {
		if (value == null || value.getBytes(StandardCharsets.UTF_8).length > maxBytes) {
			throw new IllegalArgumentException("invalid cache metadata text");
		}
	}

	/** Encodes this record, so a store can write exactly the bytes it measured. */
	byte[] encoded() {
		var bytes = new ByteArrayOutputStream();
		try (var out = new DataOutputStream(bytes)) {
			writeTo(out);
		} catch (IOException impossible) {
			throw new IllegalStateException("cache metadata encoding failed", impossible);
		}
		return bytes.toByteArray();
	}

	/** The lookup result: a record's identity and revision without its manifest. */
	public record Header(String serverAddress, SyncIdentity identity, String coworldVersion,
						 String minecraftVersion, int cacheFormatVersion, int hashFormatVersion,
						 String schemaId, int schemaVersion, byte[] revisionId, RuntimeArtifact artifact,
						 int entryCount) {
		public Header {
			Objects.requireNonNull(serverAddress);
			Objects.requireNonNull(identity);
			Objects.requireNonNull(artifact);
			if (revisionId == null || revisionId.length != SyncPackets.HASH_BYTES) {
				throw new IllegalArgumentException("invalid cache metadata revision");
			}
			revisionId = revisionId.clone();
		}

		@Override
		public byte[] revisionId() {
			return revisionId.clone();
		}

		@Override
		public boolean equals(Object other) {
			if (this == other) return true;
			if (!(other instanceof Header header)) return false;
			return serverAddress.equals(header.serverAddress) && identity.equals(header.identity)
				&& coworldVersion.equals(header.coworldVersion)
				&& minecraftVersion.equals(header.minecraftVersion)
				&& cacheFormatVersion == header.cacheFormatVersion
				&& hashFormatVersion == header.hashFormatVersion
				&& schemaId.equals(header.schemaId) && schemaVersion == header.schemaVersion
				&& Arrays.equals(revisionId, header.revisionId)
				&& sameArtifact(artifact, header.artifact) && entryCount == header.entryCount;
		}

		@Override
		public int hashCode() {
			return Objects.hash(serverAddress, identity, coworldVersion, minecraftVersion,
				cacheFormatVersion, hashFormatVersion, schemaId, schemaVersion, Arrays.hashCode(revisionId),
				artifact.name(), artifact.storedLength(), Arrays.hashCode(artifact.sha256()), entryCount);
		}

	}
}
