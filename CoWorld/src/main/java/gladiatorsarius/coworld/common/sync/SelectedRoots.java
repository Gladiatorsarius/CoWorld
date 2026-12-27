package gladiatorsarius.coworld.common.sync;

import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The four selected folders plus the one separately identified server runtime artifact. World
 * bootstrap data for {@code syncing-order.md} step 4 is a separate {@link WorldRoots} selection,
 * because its root kinds are not part of the V1 wire manifest.
 */
public record SelectedRoots(List<ExecutionRoot> roots, Path runtimeArtifact) {
	public SelectedRoots {
		if (roots == null || roots.size() != 4 || runtimeArtifact == null || !runtimeArtifact.isAbsolute()) {
			throw new IllegalArgumentException("invalid selected roots");
		}
		roots = List.copyOf(roots);
		Set<Integer> kinds = new HashSet<>();
		Set<Path> bases = new HashSet<>();
		for (ExecutionRoot root : roots) {
			if (!kinds.add(root.rootKind()) || !bases.add(root.base())) {
				throw new IllegalArgumentException("duplicate execution root");
			}
		}
		if (kinds.size() != 4) {
			throw new IllegalArgumentException("missing execution root");
		}
		runtimeArtifact = runtimeArtifact.normalize();
	}

	public ExecutionRoot root(int rootKind) {
		for (ExecutionRoot root : roots) {
			if (root.rootKind() == rootKind) return root;
		}
		throw new IllegalArgumentException("missing execution root");
	}
}
