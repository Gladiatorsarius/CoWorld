package gladiatorsarius.coworld.client.subserver;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * The production launcher: one forked child JVM started from a launch plan
 * ({@code docs/client-server-bootstrap.md}).
 *
 * <p>It runs the plan's command with the cache directory as the child's working directory, and adds
 * nothing of its own: every argument, property and path the child needs is already in the command,
 * and the environment is inherited. The plan refuses an unusable revision, so the launcher only has
 * to refuse a plan it cannot run at all.
 *
 * <p>All three streams stay pipes. The child's stdout and stderr are read by the bounded pump in
 * {@link SubServerProcess}, so its output never reaches the player's console, and closing its stdin
 * is the parent-death signal the child halts on. The streams are never redirected to a file or to the
 * parent's console, and stderr is never merged into stdout, because the pump keeps the two apart.
 *
 * <p>Tests keep their own {@link SubServerProcess.Launcher} fakes; {@link #INSTANCE} holds no state.
 */
public final class SubServerLauncher implements SubServerProcess.Launcher {
	/** The launcher production uses. */
	public static final SubServerLauncher INSTANCE = new SubServerLauncher();

	private SubServerLauncher() {
	}

	@Override
	public Process launch(List<String> command, Path workingDirectory) throws IOException {
		if (command == null || command.isEmpty()) {
			throw new IOException("sub-server launch needs a command");
		}
		if (workingDirectory == null || !Files.isDirectory(workingDirectory)) {
			throw new IOException("sub-server working directory is not a directory: " + workingDirectory);
		}
		ProcessBuilder builder = new ProcessBuilder(command);
		builder.directory(workingDirectory.toFile());
		builder.redirectInput(ProcessBuilder.Redirect.PIPE);
		builder.redirectOutput(ProcessBuilder.Redirect.PIPE);
		builder.redirectError(ProcessBuilder.Redirect.PIPE);
		builder.redirectErrorStream(false);
		return builder.start();
	}
}
