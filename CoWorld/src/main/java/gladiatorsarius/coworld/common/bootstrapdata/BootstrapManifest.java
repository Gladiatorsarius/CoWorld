package gladiatorsarius.coworld.common.bootstrapdata;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets;
import gladiatorsarius.coworld.common.sync.SyncIdentity;

/** A complete offer for one saved world generation. Not a packet or an authentication token. */
public record BootstrapManifest(SyncIdentity identity, long generation, List<Entry> entries) {
	static final int MAX_ENTRIES = 65_536;
	private static final int MAX_PATH_INDEX_CHARS = 8 * 1024 * 1024;
	private static final Pattern SHA256 = Pattern.compile("[0-9a-f]{64}");

	public BootstrapManifest {
		Objects.requireNonNull(identity);
		if (generation < 0 || entries.size() > MAX_ENTRIES) {
			throw new IllegalArgumentException("invalid world bootstrap generation or entry count");
		}
		entries = entries.stream().sorted(Comparator.comparing(Entry::path)).toList();
		Map<String, String> spellings = new HashMap<>();
		Set<String> files = new HashSet<>();
		Set<String> directoryPackMetadata = new HashSet<>();
		int indexChars = 0;
		for (Entry entry : entries) {
			String path = entry.path();
			if (path.startsWith("datapacks/")) {
				int packEnd = path.indexOf('/', "datapacks/".length());
				if (packEnd != -1) directoryPackMetadata.add(path.substring(0, packEnd) + "/pack.mcmeta");
			}
			if (!files.add(path)) {
				throw new IllegalArgumentException("duplicate world bootstrap path");
			}
			for (int slash = path.indexOf('/'); slash >= 0; slash = path.indexOf('/', slash + 1)) {
				String parent = path.substring(0, slash);
				if (files.contains(parent)) {
					throw new IllegalArgumentException("world bootstrap file also used as a directory");
				}
				indexChars = checkAlias(spellings, parent, indexChars);
			}
			indexChars = checkAlias(spellings, path, indexChars);
		}
		if (!files.containsAll(directoryPackMetadata)) {
			throw new IllegalArgumentException("world bootstrap directory pack is missing pack.mcmeta");
		}
		if (!files.containsAll(BootstrapLayout.REQUIRED)) {
			throw new IllegalArgumentException("world bootstrap offer has no level metadata");
		}
	}

	private static int checkAlias(Map<String, String> spellings, String path, int indexChars) {
		String key = CoWorldPackets.platformAliasKey(path);
		String previous = spellings.putIfAbsent(key, path);
		if (previous != null && !previous.equals(path)) {
			throw new IllegalArgumentException("world bootstrap paths alias on another platform");
		}
		if (previous == null) indexChars += key.length() + path.length();
		if (indexChars > MAX_PATH_INDEX_CHARS) throw new IllegalArgumentException("world bootstrap path index is too large");
		return indexChars;
	}

	public record Entry(String path, long bytes, String sha256) {
		public Entry {
			BootstrapLayout.validateFile(path);
			if (bytes < 0 || (bytes == 0 && !path.startsWith("datapacks/")) || !SHA256.matcher(sha256).matches()) {
				throw new IllegalArgumentException("invalid world bootstrap entry length or digest");
			}
		}
	}
}
