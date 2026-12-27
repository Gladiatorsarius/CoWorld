package gladiatorsarius.coworld.common.sync;

import java.util.Arrays;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets;
import gladiatorsarius.coworld.common.protocol.SyncPackets;

/**
 * One selected world file: world root kind, normalized relative path, stored byte length and
 * SHA-256 content hash. This is not the V1 wire manifest entry; its root kinds are not part of the
 * wire enum yet.
 *
 * <p>Two entries for the same stored file are equal: equality and hash code compare the hash by
 * content, never by array identity.
 */
public record WorldManifestEntry(int rootKind, String path, long storedLength, byte[] sha256) {
	public WorldManifestEntry {
		if (rootKind < WorldRoot.WORLD || rootKind > WorldRoot.STATISTICS) {
			throw new IllegalArgumentException("invalid world root kind");
		}
		if (path == null || path.isEmpty()) {
			throw new IllegalArgumentException("world manifest path is required");
		}
		CoWorldPackets.validateManifestPath(path);
		if (storedLength < 0 || sha256 == null || sha256.length != SyncPackets.HASH_BYTES) {
			throw new IllegalArgumentException("invalid world manifest entry");
		}
		sha256 = sha256.clone();
	}

	@Override
	public byte[] sha256() {
		return sha256.clone();
	}

	@Override
	public boolean equals(Object other) {
		if (this == other) {
			return true;
		}
		if (!(other instanceof WorldManifestEntry entry)) {
			return false;
		}
		return rootKind == entry.rootKind && storedLength == entry.storedLength
			&& path.equals(entry.path) && Arrays.equals(sha256, entry.sha256);
	}

	@Override
	public int hashCode() {
		int hash = Integer.hashCode(rootKind);
		hash = 31 * hash + path.hashCode();
		hash = 31 * hash + Long.hashCode(storedLength);
		return 31 * hash + Arrays.hashCode(sha256);
	}
}
