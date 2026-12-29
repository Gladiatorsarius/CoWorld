package gladiatorsarius.coworld.common.sync;

import gladiatorsarius.coworld.common.protocol.SyncPackets;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Objects;
import java.util.UUID;

/**
 * Turns one captured world manifest into the wire manifest a client stages from.
 *
 * <p>The capture side ({@link ManifestBuilder#buildWorld}) orders and hashes the files of one consistent save
 * revision; the wire side carries the same entries under the session that will stage them, with its own identity so
 * a saved player never moves the execution revision. Entries are sorted here rather than trusted: the wire type
 * refuses a manifest that is not canonical, and a caller that handed over a differently ordered list would otherwise
 * fail at the far end instead of here.
 */
public final class WorldManifestWire {
	private static final Comparator<SyncPackets.WorldManifestEntry> CANONICAL_ORDER = (left, right) -> {
		int root = Integer.compare(left.rootKind(), right.rootKind());
		if (root != 0) return root;
		// The wire's order is unsigned UTF-8 bytes, the same rule the capture side sorts by.
		return java.util.Arrays.compareUnsigned(left.path().getBytes(java.nio.charset.StandardCharsets.UTF_8),
			right.path().getBytes(java.nio.charset.StandardCharsets.UTF_8));
	};

	private WorldManifestWire() {
	}

	/**
	 * The captured form of a manifest that arrived on the wire, which is what the transfer plans its parts from.
	 *
	 * <p>The wire carries the entries and the revision, not which optional roots were absent, so the absent list is
	 * empty here: planning a transfer needs entry indexes, lengths and hashes, and never the absent roots. Nothing that
	 * was absent can be asked for, because an absent root contributes no entry.
	 */
	public static WorldManifest fromWire(SyncPackets.WorldManifest wire) {
		java.util.Objects.requireNonNull(wire, "wire manifest");
		var entries = new java.util.ArrayList<WorldManifestEntry>(wire.manifest().size());
		long total = 0;
		for (SyncPackets.WorldManifestEntry entry : wire.manifest()) {
			entries.add(new WorldManifestEntry(entry.rootKind(), entry.path(), entry.storedLength(),
				entry.sha256()));
			total += entry.storedLength();
		}
		return new WorldManifest(entries, java.util.List.of(), total);
	}

	/**
	 * The manifest of this save revision for this session. An empty capture is refused: a world manifest with no
	 * entries would tell a client it has everything while there is nothing to stage.
	 */
	public static SyncPackets.WorldManifest forSession(WorldManifest manifest, UUID sessionId, UUID serverUuid,
													   UUID worldUuid, long generation) {
		Objects.requireNonNull(manifest, "manifest");
		Objects.requireNonNull(sessionId, "session id");
		Objects.requireNonNull(serverUuid, "server id");
		Objects.requireNonNull(worldUuid, "world id");
		if (manifest.entries().isEmpty()) {
			throw new IllegalArgumentException("a world manifest carries at least one entry");
		}
		var entries = new ArrayList<SyncPackets.WorldManifestEntry>(manifest.entries().size());
		for (WorldManifestEntry entry : manifest.entries()) {
			entries.add(new SyncPackets.WorldManifestEntry(entry.rootKind(), entry.path(), entry.storedLength(),
				entry.sha256()));
		}
		entries.sort(CANONICAL_ORDER);
		return new SyncPackets.WorldManifest(sessionId, serverUuid, worldUuid, generation, entries);
	}
}
