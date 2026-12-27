package gladiatorsarius.coworld.client.subserver;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The production launcher, checked against a real child process instead of a fake one: a trivial JVM
 * that announces a link port, proves its working directory and halts on stdin EOF.
 */
class SubServerLauncherTest {
	private static final long START_TIMEOUT_MILLIS = 60_000;
	private static final long STOP_GRACE_MILLIS = 60_000;
	private static final SubServerProcess.Waiter SPIN = (condition, timeoutMillis) -> {
		long deadline = System.nanoTime() + timeoutMillis * 1_000_000L;
		while (System.nanoTime() < deadline) {
			if (condition.getAsBoolean()) {
				return true;
			}
			Thread.onSpinWait();
		}
		return condition.getAsBoolean();
	};

	@TempDir
	Path temp;

	private final List<String> log = new CopyOnWriteArrayList<>();

	@Test
	void launchesThePlanInTheCacheDirectoryAndPumpsTheChildsOutput() throws Exception {
		SubServerProcess process = process();
		try {
			process.start();

			assertEquals(ChildMain.PORT, process.linkPort().orElseThrow());
			awaitLog("[subserver] child ready");
			assertTrue(Files.exists(temp.resolve(ChildMain.WORKING_DIRECTORY_MARKER)));
		} finally {
			process.stop();
		}
	}

	@Test
	void stoppingEndsTheRealChild() throws Exception {
		SubServerProcess process = process();
		try {
			process.start();
		} finally {
			process.stop();
		}

		assertFalse(process.isAlive());
		assertTrue(log.contains("[subserver] child exited"));
	}

	@Test
	void refusesACommandItCannotRun() {
		SubServerLauncher launcher = SubServerLauncher.INSTANCE;

		assertThrows(IOException.class, () -> launcher.launch(List.of(), temp));
		assertThrows(IOException.class, () -> launcher.launch(null, temp));
	}

	@Test
	void refusesAWorkingDirectoryThatIsNotADirectory() {
		assertThrows(IOException.class,
			() -> SubServerLauncher.INSTANCE.launch(command(), temp.resolve("missing")));
	}

	private SubServerProcess process() throws Exception {
		return new SubServerProcess(plan(command()), SubServerLauncher.INSTANCE, log::add,
			new SubServerProcess.Limits(START_TIMEOUT_MILLIS, STOP_GRACE_MILLIS), SPIN);
	}

	private List<String> command() throws Exception {
		Path testClasses = Paths.get(SubServerLauncherTest.ChildMain.class.getProtectionDomain()
			.getCodeSource().getLocation().toURI());
		return List.of(javaExecutable().toString(), "-cp", testClasses.toString(), ChildMain.class.getName());
	}

	private static Path javaExecutable() {
		Path bin = Path.of(System.getProperty("java.home"), "bin");
		Path windows = bin.resolve("java.exe");
		return Files.isRegularFile(windows) ? windows : bin.resolve("java");
	}

	private SubServerRuntime.Plan plan(List<String> command) {
		return new SubServerRuntime.Plan(temp, command, temp.resolve("token"), new byte[32], temp, () -> { });
	}

	private void awaitLog(String expected) {
		BooleanSupplier seen = () -> log.contains(expected);
		assertTrue(SPIN.await(seen, START_TIMEOUT_MILLIS), () -> "missing log line " + expected + " in " + log);
	}

	/** The child: announce a port, prove its working directory, then halt on stdin EOF. */
	public static final class ChildMain {
		static final int PORT = 45999;
		static final String WORKING_DIRECTORY_MARKER = "coworld-child-cwd.txt";

		private ChildMain() {
		}

		public static void main(String[] args) throws IOException {
			Files.writeString(Path.of(WORKING_DIRECTORY_MARKER), "child");
			System.out.println("coworld-link port=" + PORT);
			System.out.println("child ready");
			System.out.flush();
			while (System.in.read() >= 0) {
				// Closing this stdin pipe is how the parent stops the child.
			}
		}
	}
}
