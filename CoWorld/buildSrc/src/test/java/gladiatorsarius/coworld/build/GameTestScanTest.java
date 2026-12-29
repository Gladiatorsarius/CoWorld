package gladiatorsarius.coworld.build;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GameTestScanTest {
	private static final String MOD = "coworld-gametest";

	@TempDir
	Path root;

	@Test
	void aClassThatDeclaresATestIsRegisteredWithTheServerAndItsIdsComeFromTheSimpleName() throws IOException {
		source("demo/PlainGameTest.java", """
			package demo;

			public final class PlainGameTest {
				@GameTest
				public void aChestInsertMarksItsChunk(GameTestHelper helper) {
				}
			}
			""");
		GameTestScan.Result found = scan();
		assertEquals(List.of("demo.PlainGameTest"), found.server());
		assertEquals(List.of("coworld-gametest:plain_game_test_a_chest_insert_marks_its_chunk"), found.ids());
		assertTrue(found.client().isEmpty());
	}

	@Test
	void theSignatureMayShareTheAnnotationsLine() throws IOException {
		source("demo/OneLineGameTest.java", """
			package demo;

			public final class OneLineGameTest {
				@GameTest public void aRealTest(GameTestHelper helper) {
					helper.succeed();
				}
			}
			""");
		assertEquals(List.of("coworld-gametest:one_line_game_test_a_real_test"), scan().ids());
	}

	@Test
	void aCommentIsNotCode() throws IOException {
		source("demo/CommentTrapGameTest.java", """
			package demo;

			/**
			 * This class is not abstract, and it does not implement FabricClientGameTest. A commented-out
			 * @GameTest is not a test either.
			 */
			public final class CommentTrapGameTest {
				@GameTest
				public void aCommentTrapRuns(GameTestHelper helper) {
				}
			}
			""");
		GameTestScan.Result found = scan();
		assertEquals(List.of("demo.CommentTrapGameTest"), found.server());
		assertTrue(found.client().isEmpty());
		assertEquals(1, found.ids().size());
	}

	@Test
	void aSupportClassIsAHelperAndNeverAnEntrypoint() throws IOException {
		source("demo/support/TickProbe.java", """
			package demo.support;

			public final class TickProbe {
				@GameTest
				public void aHelperTest(GameTestHelper helper) {
				}
			}
			""");
		GameTestScan.Result found = scan();
		assertTrue(found.server().isEmpty());
		assertTrue(found.ids().isEmpty());
	}

	@Test
	void anAbstractClassWithNoTestIsIgnored() throws IOException {
		source("demo/AbstractBase.java", """
			package demo;

			public abstract class AbstractBase {
				protected void shared() {
				}
			}
			""");
		source("demo/ChildGameTest.java", """
			package demo;

			public final class ChildGameTest extends AbstractBase {
				@GameTest
				public void aChildTest(GameTestHelper helper) {
				}
			}
			""");
		GameTestScan.Result found = scan();
		assertEquals(List.of("demo.ChildGameTest"), found.server());
		assertEquals(List.of("coworld-gametest:child_game_test_a_child_test"), found.ids());
	}

	@Test
	void anAbstractClassThatDeclaresATestFailsTheBuild() throws IOException {
		source("demo/AbstractGameTest.java", """
			package demo;

			public abstract class AbstractGameTest {
				@GameTest
				public void anAbstractTest(GameTestHelper helper) {
				}
			}
			""");
		IllegalStateException error = assertThrows(IllegalStateException.class, this::scan);
		assertTrue(error.getMessage().contains("is abstract and declares a game test"), error.getMessage());
		assertTrue(error.getMessage().contains("on line 4"), error.getMessage());
	}

	@Test
	void aClassThatExtendsOneDeclaringTestsFailsTheBuild() throws IOException {
		source("demo/BaseGameTest.java", """
			package demo;

			public class BaseGameTest {
				@GameTest
				public void aBaseTest(GameTestHelper helper) {
				}
			}
			""");
		source("demo/ChildGameTest.java", """
			package demo;

			public final class ChildGameTest extends BaseGameTest {
			}
			""");
		IllegalStateException error = assertThrows(IllegalStateException.class, this::scan);
		assertTrue(error.getMessage().contains("declares game tests"), error.getMessage());
		assertTrue(error.getMessage().contains("on line 3"), error.getMessage());
	}

	@Test
	void aClientGameTestIsRegisteredByItsInterfaceAcrossALineBreak() throws IOException {
		source("demo/WrappedClientGameTest.java", """
			package demo;

			public final class WrappedClientGameTest
				implements FabricClientGameTest {
				public void runTest() {
				}
			}
			""");
		assertEquals(List.of("demo.WrappedClientGameTest"), scan().client());
	}

	@Test
	void anAnnotationTheScanDoesNotKnowFailsInsteadOfBeingReadTheWrongWay() throws IOException {
		source("demo/ManualGameTest.java", """
			package demo;

			public final class ManualGameTest {
				@GameTest(manualOnly = true)
				public void onlyManually(GameTestHelper helper) {
				}
			}
			""");
		IllegalStateException error = assertThrows(IllegalStateException.class, this::scan);
		assertTrue(error.getMessage().contains("manualOnly = true is not supported"), error.getMessage());
		assertTrue(error.getMessage().contains("on line 4"), error.getMessage());
	}

	@Test
	void manualOnlyFalseIsAnOrdinaryTest() throws IOException {
		source("demo/NotManualGameTest.java", """
			package demo;

			public final class NotManualGameTest {
				@GameTest(manualOnly = false)
				public void runsWithTheRest(GameTestHelper helper) {
				}
			}
			""");
		assertEquals(List.of("coworld-gametest:not_manual_game_test_runs_with_the_rest"), scan().ids());
	}

	@Test
	void anAnnotationBetweenTheTestAndItsMethodFails() throws IOException {
		source("demo/TwoAnnotationsGameTest.java", """
			package demo;

			public final class TwoAnnotationsGameTest {
				@GameTest
				@SuppressWarnings("unused")
				public void aTest(GameTestHelper helper) {
				}
			}
			""");
		IllegalStateException error = assertThrows(IllegalStateException.class, this::scan);
		assertTrue(error.getMessage().contains("on line 5"), error.getMessage());
	}

	@Test
	void anAnnotationOnTheTestsOwnLineFails() throws IOException {
		source("demo/SameLineGameTest.java", """
			package demo;

			public final class SameLineGameTest {
				@GameTest @SuppressWarnings("unused")
				public void aTest(GameTestHelper helper) {
				}
			}
			""");
		IllegalStateException error = assertThrows(IllegalStateException.class, this::scan);
		assertTrue(error.getMessage().contains("an annotation between @GameTest and its method"), error.getMessage());
		assertTrue(error.getMessage().contains("on line 4"), error.getMessage());
	}

	@Test
	void argumentsThatWrapToTheNextLineFail() throws IOException {
		source("demo/WrappedArgumentsGameTest.java", """
			package demo;

			public final class WrappedArgumentsGameTest {
				@GameTest(batch = "some_batch",
					timeoutTicks = 100)
				public void aWrappedTest(GameTestHelper helper) {
				}
			}
			""");
		IllegalStateException error = assertThrows(IllegalStateException.class, this::scan);
		assertTrue(error.getMessage().contains("must close on the same line"), error.getMessage());
		assertTrue(error.getMessage().contains("on line 4"), error.getMessage());
	}

	@Test
	void twoClassesWithTheSameSimpleNameCollideOnOneId() throws IOException {
		source("demo/one/SharedGameTest.java", """
			package demo.one;

			public final class SharedGameTest {
				@GameTest
				public void aTest(GameTestHelper helper) {
				}
			}
			""");
		source("demo/two/SharedGameTest.java", """
			package demo.two;

			public final class SharedGameTest {
				@GameTest
				public void aTest(GameTestHelper helper) {
				}
			}
			""");
		IllegalStateException error = assertThrows(IllegalStateException.class, this::scan);
		assertTrue(error.getMessage().contains("both produce the id"), error.getMessage());
	}

	@Test
	void aSignatureThatNeverArrivesFailsWithItsFile() throws IOException {
		source("demo/BrokenGameTest.java", """
			package demo;

			public final class BrokenGameTest {
				@GameTest
			}
			""");
		IllegalStateException error = assertThrows(IllegalStateException.class, this::scan);
		assertTrue(error.getMessage().contains("demo.BrokenGameTest"), error.getMessage());
		assertTrue(error.getMessage().contains("on line 4"), error.getMessage());
	}

	private GameTestScan.Result scan() {
		List<File> sources = new ArrayList<>();
		try (var files = Files.walk(root)) {
			files.filter(Files::isRegularFile).filter(file -> file.toString().endsWith(".java")).forEach(file -> sources.add(file.toFile()));
		} catch (IOException error) {
			throw new IllegalStateException(error);
		}
		return GameTestScan.scan(root, sources, MOD);
	}

	private void source(String name, String text) throws IOException {
		Path file = root.resolve(name);
		Files.createDirectories(file.getParent());
		Files.writeString(file, text, StandardCharsets.UTF_8);
	}
}
