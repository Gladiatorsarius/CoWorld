package gladiatorsarius.coworld.build;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The rules of {@code docs/testing.md} that a machine can check, so the document is not the only thing holding them.
 *
 * <p>Four of them were prose only: that the unit tests are JUnit 5 and that {@code ./gradlew test} runs them, that CI
 * runs the suite on every pull request that is ready for review, that the mutation check measures the shared protocol
 * at 100%, and that a test does not sleep or wait on wall-clock time. The first three are read out of
 * {@code build.gradle} and the build workflow as text, because this test cannot import either: a YAML or Groovy parser
 * would only agree with the file by construction, while a plain text check fails when the line that carries the rule
 * goes away, which is what these rules need.
 *
 * <p>The fourth is a scan of the test sources. Sleeping is refused outright. A spin on the clock is allowed only in the
 * fixtures named here, which wait on a real child process or a thread; there is no game tick to wait on there, and the
 * list is the exception, so a new test that idles on the clock anywhere else fails.
 */
class TestingRulesTest {
	private static final Path BUILD_GRADLE = Path.of("build.gradle");
	private static final Path WORKFLOW = Path.of("..", ".github", "workflows", "build.yml");
	private static final Path UNIT_TESTS = Path.of("src", "test", "java");
	private static final Path GAME_TESTS = Path.of("src", "gametest", "java");
	private static final String JUNIT_FIVE = "org.junit.jupiter.api";
	/** This test names the patterns it refuses, so it is the one source the scans skip. */
	private static final String THIS_TEST = "TestingRulesTest.java";

	/** The fixtures that wait on a child process or a thread, where the clock is the only thing to wait on. */
	private static final Set<String> CLOCK_WAITING_FIXTURES = Set.of(
		"ClientSubServerHostTest.java", "ClientSubServerLaneTest.java", "SubServerLauncherTest.java",
		"SubServerLifecycleTest.java", "SubServerProcessTest.java");

	@Test
	void theUnitTestsAreJUnitFiveAndTheTestTaskRunsThem() throws IOException {
		String build = Files.readString(BUILD_GRADLE, StandardCharsets.UTF_8);

		assertTrue(build.contains("useJUnitPlatform()"),
			"build.gradle does not configure the test task with useJUnitPlatform(), so ./gradlew test would not run the "
				+ "JUnit 5 tests in src/test");

		List<Path> tests = testClasses();
		assertTrue(!tests.isEmpty(), "src/test holds no test class, so ./gradlew test runs nothing");
		List<String> notJUnitFive = new ArrayList<>();
		for (Path file : tests) {
			if (!Files.readString(file, StandardCharsets.UTF_8).contains(JUNIT_FIVE)) {
				notJUnitFive.add(file.toString());
			}
		}
		assertTrue(notJUnitFive.isEmpty(),
			"a test class in src/test does not use " + JUNIT_FIVE + ", so the test task never runs it:\n"
				+ String.join("\n", notJUnitFive));
	}

	@Test
	void theBuildWorkflowRunsTheSuiteOnEveryReadyPullRequest() throws IOException {
		String workflow = Files.readString(WORKFLOW, StandardCharsets.UTF_8);

		assertTrue(workflow.contains("pull_request:"), WORKFLOW + " does not trigger on a pull request at all");
		assertTrue(workflow.contains("ready_for_review"),
			WORKFLOW + " does not run when a pull request is marked ready for review, so a ready pull request's first "
				+ "commit is never tested");
		assertTrue(workflow.contains("github.event.pull_request.draft == false"),
			WORKFLOW + " has no draft guard, so a draft pull request burns runners and can post a green a merge could read");

		// The rule is that the unit tests run, so the checks are scoped to the job that runs them: a line elsewhere in
		// the file cannot stand in for the build job, and the build job cannot skip the tests with -x.
		String build = job(workflow, "build");
		assertTrue(build.contains("./gradlew build"),
			WORKFLOW + "'s build job never runs ./gradlew build, which is what runs the unit tests");
		assertFalse(build.contains("-x test"),
			WORKFLOW + "'s build job excludes the test task with -x test, so a pull request could be green without it");
	}

	/** One job's block of the workflow: its lines up to the next job at the same indentation. */
	private static String job(String workflow, String name) {
		String[] lines = workflow.split("\n", -1);
		StringBuilder block = new StringBuilder();
		boolean inside = false;
		for (String line : lines) {
			if (line.equals("  " + name + ":")) {
				inside = true;
				continue;
			}
			if (inside && line.length() > 2 && line.charAt(0) == ' ' && line.charAt(1) == ' '
					&& line.charAt(2) != ' ' && line.endsWith(":") && !line.startsWith("    ")) {
				break;
			}
			if (inside) {
				block.append(line).append('\n');
			}
		}
		assertTrue(!block.isEmpty(), WORKFLOW + " has no job named " + name);
		return block.toString();
	}

	@Test
	void theMutationCheckMeasuresTheSharedProtocolAtOneHundredPercent() throws IOException {
		String build = Files.readString(BUILD_GRADLE, StandardCharsets.UTF_8);

		assertTrue(build.contains("gladiatorsarius.coworld.common.protocol."),
			"build.gradle does not put the shared protocol in pitest's target classes, so its mutants are unmeasured");
		assertTrue(build.contains("mutationThreshold = 100"),
			"build.gradle does not hold pitest at a mutation score of 100");
	}

	@Test
	void noTestSleeps() throws IOException {
		List<String> sleeps = new ArrayList<>();
		for (Path file : testSources()) {
			if (file.getFileName().toString().equals(THIS_TEST)) {
				continue;
			}
			String source = Files.readString(file, StandardCharsets.UTF_8);
			// A fixed sleep, whichever way it is spelled, including the timed parks. An untimed LockSupport.park() is
			// not one of these: it waits for a signal from another thread, not for the clock, and the child-process
			// fixtures use it that way.
			for (String sleeper : new String[] {"Thread.sleep(", ".sleep(", "LockSupport.parkNanos(",
					"LockSupport.parkUntil("}) {
				if (source.contains(sleeper)) {
					sleeps.add(file + " uses " + sleeper);
				}
			}
		}
		assertTrue(sleeps.isEmpty(), "a test sleeps instead of waiting for the state it asserts:\n"
			+ String.join("\n", sleeps));
	}

	@Test
	void onlyTheChildProcessFixturesSpinOnTheClock() throws IOException {
		Set<String> waiting = new TreeSet<>();
		for (Path file : testSources()) {
			if (file.getFileName().toString().equals(THIS_TEST)) {
				continue;
			}
			String source = Files.readString(file, StandardCharsets.UTF_8);
			if (source.contains("while (System.nanoTime()") || source.contains("while (System.currentTimeMillis()")) {
				waiting.add(file.getFileName().toString());
			}
		}
		assertEquals(new TreeSet<>(CLOCK_WAITING_FIXTURES), waiting,
			"a test waits on wall-clock time outside the fixtures that wait on a child process or a thread");
	}

	private static List<Path> testClasses() throws IOException {
		List<Path> classes = new ArrayList<>();
		try (Stream<Path> walk = Files.walk(UNIT_TESTS)) {
			walk.filter(path -> path.toString().endsWith("Test.java")).forEach(classes::add);
		}
		return classes;
	}

	private static List<Path> testSources() throws IOException {
		List<Path> sources = new ArrayList<>();
		for (Path root : List.of(UNIT_TESTS, GAME_TESTS)) {
			try (Stream<Path> walk = Files.walk(root)) {
				walk.filter(path -> path.toString().endsWith(".java")).forEach(sources::add);
			}
		}
		return sources;
	}
}
