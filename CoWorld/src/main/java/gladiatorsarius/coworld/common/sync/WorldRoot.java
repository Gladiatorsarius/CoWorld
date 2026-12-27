package gladiatorsarius.coworld.common.sync;

import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets;

/**
 * One explicitly selected part of the world save for the mandatory world/player bootstrap of
 * {@code docs/syncing-order.md} step 4. A whole root selects its base directory; a named selection
 * selects only those top-level entries, so a world root can share the save directory with the
 * separately selected player, advancement, statistic and datapack roots. Use {@link #whole} or
 * {@link #entries}; the named factory never produces an empty selection. These kinds are not V1
 * wire manifest kinds; the wire enum still carries only mods, config, versions and libraries.
 */
public record WorldRoot(int rootKind, Path base, List<String> selectedEntries, boolean required) {
	public static final int WORLD = 5;
	public static final int DATAPACKS = 6;
	public static final int PLAYERS = 7;
	public static final int ADVANCEMENTS = 8;
	public static final int STATISTICS = 9;

	public WorldRoot {
		if (rootKind < WORLD || rootKind > STATISTICS) {
			throw new IllegalArgumentException("invalid world root kind");
		}
		if (base == null || !base.isAbsolute()) {
			throw new IllegalArgumentException("world root must be an absolute path");
		}
		base = base.normalize();
		if (selectedEntries == null) {
			throw new IllegalArgumentException("invalid world root selection");
		}
		selectedEntries = List.copyOf(selectedEntries);
		HashSet<String> names = new HashSet<>();
		for (String entry : selectedEntries) {
			if (entry == null || entry.isEmpty() || entry.indexOf('/') >= 0 || entry.indexOf('\\') >= 0) {
				throw new IllegalArgumentException("invalid world root entry");
			}
			CoWorldPackets.validateManifestPath(entry);
			if (!names.add(entry)) {
				throw new IllegalArgumentException("duplicate world root entry");
			}
		}
	}

	/**
	 * Selects every regular file under the base directory. An empty named selection is never built
	 * this way, so a caller that computes an empty set cannot silently select the whole base.
	 */
	public static WorldRoot whole(int rootKind, Path base, boolean required) {
		return new WorldRoot(rootKind, base, List.of(), required);
	}

	/** Selects only the named top-level entries of the base directory; the names are required and each must exist. */
	public static WorldRoot entries(int rootKind, Path base, List<String> names, boolean required) {
		if (names == null || names.isEmpty()) {
			throw new IllegalArgumentException("named world root selection is required");
		}
		return new WorldRoot(rootKind, base, names, required);
	}
}
