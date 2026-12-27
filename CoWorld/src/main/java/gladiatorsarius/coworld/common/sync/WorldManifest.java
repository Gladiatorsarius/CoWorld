package gladiatorsarius.coworld.common.sync;

import java.util.List;

/**
 * One consistent revision of the selected world and player bootstrap files, in canonical order by
 * world root kind then unsigned UTF-8 path bytes. A root kind listed as absent was optional and is
 * recorded so an absent root is never indistinguishable from an unselected one.
 */
public record WorldManifest(List<WorldManifestEntry> entries, List<Integer> absentRoots, long totalStoredBytes) {
	public WorldManifest {
		if (entries == null || absentRoots == null || totalStoredBytes < 0) {
			throw new IllegalArgumentException("invalid world manifest");
		}
		entries = List.copyOf(entries);
		absentRoots = List.copyOf(absentRoots);
	}

	public int entryCount() {
		return entries.size();
	}
}
