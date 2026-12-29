package gladiatorsarius.coworld.build;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GameTestSelectorTest {
	private static final List<String> IDS = List.of(
		"coworld-gametest:chunk_snapshot_capture_game_test_an_unloaded_chunk_is_not_captured",
		"coworld-gametest:chunk_snapshot_capture_game_test_two_captures_at_the_same_tick_are_identical",
		"coworld-gametest:chunk_entity_marks_game_test_an_added_entity_marks_its_chunk",
		"coworld-gametest:snapshot_install_game_test_an_exact_snapshot_installs_at_the_tick_end",
		"coworld-gametest:tick_tail_game_test_a_tick_tail_reports_the_end_of_the_tick");

	@Test
	void aSelectorKeepsTheCharactersTheServerReads() {
		assertEquals("coworld-gametest:*", GameTestSelector.pattern("coworld-gametest:*"));
		assertEquals("minecraft:*", GameTestSelector.pattern("*"));
		assertEquals("minecraft:stone", GameTestSelector.pattern("stone"));
	}

	@Test
	void aSelectorStopsAtTheFirstCharacterTheServerDoesNotRead() {
		assertEquals("coworld-gametest:", GameTestSelector.pattern("coworld-gametest:Chunk*"));
		assertEquals("coworld-gametest:chunk_*", GameTestSelector.pattern("coworld-gametest:chunk_*,coworld-gametest:tick_*"));
	}

	@Test
	void aWildcardPatternBecomesAFullMatch() {
		assertEquals("coworld-gametest:.*", GameTestSelector.glob("coworld-gametest:*"));
		assertEquals("coworld-gametest:chunk_.", GameTestSelector.glob("coworld-gametest:chunk_?"));
		assertEquals("coworld-gametest:a\\.b", GameTestSelector.glob("coworld-gametest:a.b"));
	}

	@Test
	void everyIdMatchesTheAllPattern() {
		assertEquals(IDS, GameTestSelector.select(IDS, "coworld-gametest:*"));
	}

	@Test
	void aPrefixSelectsEveryTestOfTheClassesItNames() {
		assertEquals(3, GameTestSelector.select(IDS, "coworld-gametest:chunk_*").size());
		assertEquals(2, GameTestSelector.select(IDS, "coworld-gametest:chunk_snapshot_capture_game_test_*").size());
	}

	@Test
	void aSelectorWithoutTheNamespaceSelectsNothingHere() {
		assertTrue(GameTestSelector.select(IDS, "*").isEmpty());
		assertTrue(GameTestSelector.select(IDS, "chunk_*").isEmpty());
	}

	@Test
	void aTruncatedSelectorSelectsWhatItsPrefixMatches() {
		assertTrue(GameTestSelector.select(IDS, "coworld-gametest:Chunk*").isEmpty());
		assertEquals(3, GameTestSelector.select(IDS, "coworld-gametest:chunk_*,coworld-gametest:tick_*").size());
	}
}
