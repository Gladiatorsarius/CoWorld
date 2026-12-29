package gladiatorsarius.coworld.build;

import org.gradle.api.DefaultTask;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.InputDirectory;
import org.gradle.api.tasks.OutputDirectory;
import org.gradle.api.tasks.PathSensitive;
import org.gradle.api.tasks.PathSensitivity;
import org.gradle.api.tasks.TaskAction;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/**
 * Writes the game test entrypoint lists and the test ids from the sources. A typed task, so the configuration cache
 * has typed inputs and outputs to work with instead of a closure held in the build script.
 */
public abstract class GameTestFilesTask extends DefaultTask {
	@InputDirectory
	@PathSensitive(PathSensitivity.RELATIVE)
	public abstract DirectoryProperty getSourceRoot();

	@Input
	public abstract Property<String> getModId();

	@OutputDirectory
	public abstract DirectoryProperty getOutputDirectory();

	@TaskAction
	public void writeFiles() {
		Path root = getSourceRoot().get().getAsFile().toPath();
		GameTestScan.Result found = GameTestScan.scan(root, sources(root), getModId().get());
		Path directory = getOutputDirectory().get().getAsFile().toPath();
		try {
			Files.createDirectories(directory);
			write(directory.resolve("server.txt"), found.server());
			write(directory.resolve("client.txt"), found.client());
			write(directory.resolve("ids.txt"), found.ids());
		} catch (IOException error) {
			throw new UncheckedIOException("cannot write the game test lists to " + directory, error);
		}
	}

	private static List<File> sources(Path root) {
		try (Stream<Path> files = Files.walk(root)) {
			return files.filter(Files::isRegularFile).filter(file -> file.toString().endsWith(".java"))
				.map(Path::toFile).toList();
		} catch (IOException error) {
			throw new UncheckedIOException("cannot walk " + root, error);
		}
	}

	private static void write(Path file, List<String> lines) throws IOException {
		Files.writeString(file, String.join("\n", lines) + "\n", StandardCharsets.UTF_8);
	}
}
