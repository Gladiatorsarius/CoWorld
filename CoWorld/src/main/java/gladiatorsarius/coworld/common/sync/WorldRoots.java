package gladiatorsarius.coworld.common.sync;

import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * The five explicitly selected world roots of {@code docs/syncing-order.md} step 4, sorted by root
 * kind. Bases are distinct, and one base must not contain another root's base unless it selects only
 * named top-level entries that exclude it, so no file is selected by two roots.
 */
public record WorldRoots(List<WorldRoot> roots) {
	public WorldRoots {
		if (roots == null) {
			throw new IllegalArgumentException("invalid world roots");
		}
		roots = List.copyOf(roots);
		Map<Integer, WorldRoot> byKind = new TreeMap<>();
		Set<Path> bases = new HashSet<>();
		for (WorldRoot root : roots) {
			if (byKind.put(root.rootKind(), root) != null) {
				throw new IllegalArgumentException("duplicate world root");
			}
			if (!bases.add(root.base())) {
				throw new IllegalArgumentException("duplicate world root base");
			}
		}
		for (int kind = WorldRoot.WORLD; kind <= WorldRoot.STATISTICS; kind++) {
			if (!byKind.containsKey(kind)) {
				throw new IllegalArgumentException("missing world root");
			}
		}
		for (WorldRoot root : roots) {
			for (WorldRoot other : roots) {
				if (other.base().equals(root.base()) || !other.base().startsWith(root.base())) {
					continue;
				}
				if (root.selectedEntries().isEmpty()) {
					throw new IllegalArgumentException("nested world root");
				}
				if (root.selectedEntries().contains(root.base().relativize(other.base()).getName(0).toString())) {
					throw new IllegalArgumentException("overlapping world root selection");
				}
			}
		}
		roots = List.copyOf(byKind.values());
	}

	public WorldRoot root(int rootKind) {
		for (WorldRoot root : roots) {
			if (root.rootKind() == rootKind) return root;
		}
		throw new IllegalArgumentException("missing world root");
	}

	/**
	 * Selects the vanilla save layout. {@code players/} is the layout named by
	 * {@code syncing-order.md}; {@code playerdata/} is the equivalent older spelling, and a save with
	 * both or neither declines instead of guessing. A save with another layout supplies its roots
	 * explicitly. {@code data/} is selected only when present, so a save without it records no
	 * registry files; only optional root kinds are recorded as absent. Other top-level save entries
	 * stay unselected: chunk state belongs to snapshots and deltas, and backups, locks, logs and
	 * unrelated files are never implicitly included.
	 */
	public static WorldRoots forSave(Path saveDirectory) throws SyncFailure {
		if (saveDirectory == null || !saveDirectory.isAbsolute()) {
			throw new IllegalArgumentException("world save must be an absolute path");
		}
		Path save = saveDirectory.normalize();
		requireDirectory(save, "world save");
		Path level = save.resolve("level.dat");
		if (Files.isSymbolicLink(level) || !Files.isRegularFile(level, LinkOption.NOFOLLOW_LINKS)) {
			throw SyncFailure.unsupported("world save has no plain level.dat: " + save);
		}
		List<String> metadata = new ArrayList<>();
		metadata.add("level.dat");
		if (plainDirectory(save.resolve("data"))) {
			metadata.add("data");
		}
		return new WorldRoots(List.of(
			WorldRoot.entries(WorldRoot.WORLD, save, metadata, true),
			optional(WorldRoot.DATAPACKS, save.resolve("datapacks")),
			WorldRoot.whole(WorldRoot.PLAYERS, playerData(save), true),
			optional(WorldRoot.ADVANCEMENTS, save.resolve("advancements")),
			optional(WorldRoot.STATISTICS, save.resolve("stats"))));
	}

	private static Path playerData(Path save) throws SyncFailure {
		Path players = save.resolve("players");
		Path playerdata = save.resolve("playerdata");
		boolean hasPlayers = Files.exists(players, LinkOption.NOFOLLOW_LINKS);
		boolean hasPlayerdata = Files.exists(playerdata, LinkOption.NOFOLLOW_LINKS);
		if (hasPlayers && hasPlayerdata) {
			throw SyncFailure.unsupported("ambiguous player data layout: " + save);
		}
		if (!hasPlayers && !hasPlayerdata) {
			throw SyncFailure.unsupported("world save has no player data directory: " + save);
		}
		Path chosen = hasPlayers ? players : playerdata;
		requireDirectory(chosen, "player data");
		return chosen;
	}

	private static WorldRoot optional(int rootKind, Path base) throws SyncFailure {
		return WorldRoot.whole(rootKind, base, plainDirectory(base));
	}

	private static boolean plainDirectory(Path directory) throws SyncFailure {
		if (Files.isSymbolicLink(directory)) {
			throw SyncFailure.unsupported("world root is a symbolic link: " + directory);
		}
		if (Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)) {
			return true;
		}
		if (Files.exists(directory, LinkOption.NOFOLLOW_LINKS)) {
			throw SyncFailure.unsupported("world root is not a plain directory: " + directory);
		}
		return false;
	}

	private static void requireDirectory(Path directory, String what) throws SyncFailure {
		if (Files.isSymbolicLink(directory) || !Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)) {
			throw SyncFailure.unsupported(what + " is not a plain directory: " + directory);
		}
	}
}
