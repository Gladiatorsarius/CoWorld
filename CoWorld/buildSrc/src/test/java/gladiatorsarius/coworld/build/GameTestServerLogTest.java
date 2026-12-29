package gladiatorsarius.coworld.build;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GameTestServerLogTest {
	@Test
	void theServerLineCarriesTheSelectorAndTheCount() {
		GameTestServerLog.Report report = GameTestServerLog.reported(List.of(
			"[02:10:00] [main/INFO] (FabricGameTest) Will run tests matching coworld-gametest:chunk_* (6 tests)"),
			"coworld-gametest:chunk_*");
		assertEquals("coworld-gametest:chunk_*", report.selector());
		assertEquals(6, report.count());
		assertEquals("[02:10:00] [main/INFO] (FabricGameTest) Will run tests matching coworld-gametest:chunk_* (6 tests)",
			report.line());
	}

	@Test
	void aSingleTestIsReadTheSameWay() {
		GameTestServerLog.Report report = GameTestServerLog.reported(List.of(
			"[02:10:00] [main/INFO] (FabricGameTest) Will run tests matching coworld-gametest:tick_tail_game_test_* (1 test)"),
			"coworld-gametest:tick_tail_game_test_*");
		assertEquals(1, report.count());
	}

	@Test
	void aLogWithoutTheLineIsUnverified() {
		IllegalStateException error = assertThrows(IllegalStateException.class,
			() -> GameTestServerLog.reported(List.of("[02:10:00] [main/INFO] starting"), "coworld-gametest:tick_tail_*"));
		assertTrue(error.getMessage().contains("never reported which tests"), error.getMessage());
		assertTrue(error.getMessage().contains("-PgameTestFilter=coworld-gametest:tick_tail_*"), error.getMessage());
	}
}
