package gladiatorsarius.coworld.build;

import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The three lists the build writes, pinned against a tree that is checked in rather than against the real sources. The
 * selector and the entrypoint filter work from this text, so a change in what the scan writes has to be a change here.
 */
class GameTestListsTest {
	private static final String MOD = "coworld-gametest";

	@Test
	void theThreeListsArePinnedForTheFixtureTree() throws IOException, URISyntaxException {
		Path root = Path.of(GameTestListsTest.class.getResource("/gametest-fixtures").toURI());
		List<File> sources = new ArrayList<>();
		try (var files = Files.walk(root)) {
			files.filter(Files::isRegularFile).filter(file -> file.toString().endsWith(".java"))
				.forEach(file -> sources.add(file.toFile()));
		}

		GameTestScan.Result found = GameTestScan.scan(root, sources, MOD);

		assertEquals(List.of("fixtures.ChildGameTest", "fixtures.PlainGameTest"), found.server());
		assertEquals(List.of("fixtures.WrappedClientGameTest"), found.client());
		assertEquals(List.of("coworld-gametest:child_game_test_a_child_test",
			"coworld-gametest:plain_game_test_a_chest_insert_marks_its_chunk"), found.ids());
	}
}
