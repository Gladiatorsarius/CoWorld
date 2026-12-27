package gladiatorsarius.coworld.common.sync;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets;
import gladiatorsarius.coworld.common.protocol.SyncPackets;

/**
 * One selected world file: world root kind, normalized relative path, stored byte length and
 * SHA-256 content hash. This is not the V1 wire manifest entry; its root kinds are not part of the
 * wire enum yet.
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
}
