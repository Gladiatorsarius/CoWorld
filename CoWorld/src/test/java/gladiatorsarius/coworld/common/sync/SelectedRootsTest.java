package gladiatorsarius.coworld.common.sync;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SelectedRootsTest {
	@Test
	void acceptsTheRootsAnInstallationHas(@TempDir Path install) {
		Path mods = install.resolve("mods");

		SelectedRoots roots = new SelectedRoots(List.of(new ExecutionRoot(ExecutionRoot.MODS, mods)),
			install.resolve("server.jar"));

		assertEquals(1, roots.roots().size());
		assertEquals(mods, roots.root(ExecutionRoot.MODS).base());
	}

	@Test
	void refusesTwoRootsOfTheSameKind(@TempDir Path install) {
		List<ExecutionRoot> roots = List.of(new ExecutionRoot(ExecutionRoot.MODS, install.resolve("mods")),
			new ExecutionRoot(ExecutionRoot.MODS, install.resolve("other")));

		assertThrows(IllegalArgumentException.class,
			() -> new SelectedRoots(roots, install.resolve("server.jar")));
	}

	@Test
	void refusesAnEmptySelection(@TempDir Path install) {
		assertThrows(IllegalArgumentException.class,
			() -> new SelectedRoots(List.of(), install.resolve("server.jar")));
	}
}
