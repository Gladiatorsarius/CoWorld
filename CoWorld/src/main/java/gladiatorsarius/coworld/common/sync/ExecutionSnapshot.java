package gladiatorsarius.coworld.common.sync;

import java.util.List;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets.ManifestEntry;
import gladiatorsarius.coworld.common.protocol.SyncPackets.RuntimeArtifact;

/** One consistent revision of the selected execution files. */
public record ExecutionSnapshot(List<ManifestEntry> manifest, RuntimeArtifact artifact, long totalStoredBytes) {
	public ExecutionSnapshot {
		if (manifest == null || artifact == null || totalStoredBytes < 0) {
			throw new IllegalArgumentException("invalid execution snapshot");
		}
		manifest = List.copyOf(manifest);
	}

	public int entryCount() {
		return manifest.size() + 1;
	}
}
