package gladiatorsarius.coworld.common.sync;

import java.util.UUID;

/** Stable installation and world identities used as cache identity, never as authentication. */
public record SyncIdentity(UUID serverId, UUID worldId) {
	public SyncIdentity {
		requireVersion4(serverId, "server");
		requireVersion4(worldId, "world");
	}

	private static void requireVersion4(UUID value, String label) {
		if (value == null || value.version() != 4) {
			throw new IllegalArgumentException("invalid " + label + " identity");
		}
	}
}
