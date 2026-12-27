package gladiatorsarius.coworld.server.rejoin;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets.CacheDeclaration;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets.ManifestEntry;
import gladiatorsarius.coworld.common.sync.SyncIdentity;

/**
 * Compares the cache a client declares with this server's identity, versions and execution
 * revision, and says whether that cache may be reused instead of synced again.
 *
 * <p>The decision only chooses the sync path. A cache written by another server, another world or
 * another version is not authoritative and is replaced by initial sync (docs/sync.md); live
 * incompatibility that declines offloading at all is the handshake's decision, not this one. That
 * the cached files are intact is the client's own check, so this class compares only what the two
 * sides claim about the revision.
 */
public final class CacheCompatibilityValidator {
	/** The server's own values a declared cache is compared against. */
	public record Expectation(SyncIdentity identity, String coworldVersion, String minecraftVersion,
							  int cacheFormatVersion, int hashFormatVersion, String schemaId, int schemaVersion) {
		public Expectation {
			Objects.requireNonNull(identity);
			Objects.requireNonNull(coworldVersion);
			Objects.requireNonNull(minecraftVersion);
			Objects.requireNonNull(schemaId);
		}
	}

	/** Why a declared cache is or is not reusable. */
	public enum Reason {
		MATCH,
		NO_CACHE,
		OTHER_SERVER,
		OTHER_WORLD,
		OTHER_COWORLD_VERSION,
		OTHER_MINECRAFT_VERSION,
		OTHER_CACHE_FORMAT,
		OTHER_HASH_FORMAT,
		OTHER_SCHEMA,
		OTHER_CONTENT
	}

	public record Decision(Reason reason) {
		public Decision {
			Objects.requireNonNull(reason);
		}

		public boolean reusable() {
			return reason == Reason.MATCH;
		}
	}

	private CacheCompatibilityValidator() {
	}

	/**
	 * Identity, versions and schema only. Use it where the server has not built its execution
	 * revision yet; a reusable answer here still needs {@link #decide(CacheDeclaration, Expectation,
	 * List)} before any cached bytes are trusted.
	 */
	public static Decision decide(CacheDeclaration declared, Expectation expected) {
		Objects.requireNonNull(expected);
		if (declared == null) return new Decision(Reason.NO_CACHE);
		if (!expected.identity().serverId().equals(declared.serverUuid())) {
			return new Decision(Reason.OTHER_SERVER);
		}
		if (!expected.identity().worldId().equals(declared.worldUuid())) {
			return new Decision(Reason.OTHER_WORLD);
		}
		if (!expected.coworldVersion().equals(declared.coworldVersion())) {
			return new Decision(Reason.OTHER_COWORLD_VERSION);
		}
		if (!expected.minecraftVersion().equals(declared.minecraftVersion())) {
			return new Decision(Reason.OTHER_MINECRAFT_VERSION);
		}
		if (expected.cacheFormatVersion() != declared.cacheFormatVersion()) {
			return new Decision(Reason.OTHER_CACHE_FORMAT);
		}
		if (expected.hashFormatVersion() != declared.hashFormatVersion()) {
			return new Decision(Reason.OTHER_HASH_FORMAT);
		}
		if (!expected.schemaId().equals(declared.schemaId())
			|| expected.schemaVersion() != declared.schemaVersion()) {
			return new Decision(Reason.OTHER_SCHEMA);
		}
		return new Decision(Reason.MATCH);
	}

	/**
	 * The full comparison against this server's execution revision: the declared files, lengths and
	 * hashes must be this server's, in this server's order. The runtime artifact travels beside the
	 * manifest on the wire and is not part of a declaration, so it is covered by the revision the
	 * entries belong to, not compared here.
	 */
	public static Decision decide(CacheDeclaration declared, Expectation expected, List<ManifestEntry> entries) {
		Objects.requireNonNull(entries);
		Decision declaredFields = decide(declared, expected);
		if (!declaredFields.reusable()) return declaredFields;
		return sameEntries(declared.manifest(), entries)
			? declaredFields : new Decision(Reason.OTHER_CONTENT);
	}

	/**
	 * Manifest entries are compared field by field: their hash arrays are compared by content, not
	 * by array identity, and the order both sides sort into is the order that has to match.
	 */
	private static boolean sameEntries(List<ManifestEntry> declared, List<ManifestEntry> actual) {
		if (declared.size() != actual.size()) return false;
		for (int index = 0; index < declared.size(); index++) {
			ManifestEntry left = declared.get(index);
			ManifestEntry right = actual.get(index);
			if (left.rootKind() != right.rootKind()
				|| left.storedLength() != right.storedLength()
				|| !left.path().equals(right.path())
				|| !Arrays.equals(left.sha256(), right.sha256())) {
				return false;
			}
		}
		return true;
	}
}
