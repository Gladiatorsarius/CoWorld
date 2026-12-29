package gladiatorsarius.coworld.build;

import org.gradle.api.DefaultTask;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.CacheableTask;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.InputFiles;
import org.gradle.api.tasks.Internal;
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
import java.util.ArrayList;
import java.util.List;

/**
 * Writes the game test entrypoint lists and the test ids from the sources. A typed task, so the configuration cache
 * has typed inputs and outputs to work with instead of a closure held in the build script.
 */
@CacheableTask
public abstract class GameTestFilesTask extends DefaultTask {
	/**
	 * Only shapes the class names. The sources below are the same directory's subtree, which is what the task reads and
	 * what it is up to date against; the build sets both from one path, so they cannot disagree without the sources
	 * changing too, and a disagreement would show as different class names, which the lists carry.
	 */
	@Internal
	public abstract DirectoryProperty getSourceRoot();

	@InputFiles
	@PathSensitive(PathSensitivity.RELATIVE)
	public abstract ConfigurableFileCollection getSources();

	@Input
	public abstract Property<String> getModId();

	@OutputDirectory
	public abstract DirectoryProperty getOutputDirectory();

	@TaskAction
	public void writeFiles() {
		Path root = getSourceRoot().get().getAsFile().toPath();
		List<File> sources = new ArrayList<>(getSources().getFiles());
		GameTestScan.Result found = GameTestScan.scan(root, sources, getModId().get());
		Path directory = getOutputDirectory().get().getAsFile().toPath();
		try {
			Files.createDirectories(directory);
			write(directory.resolve(GameTestFiles.SERVER), found.server());
			write(directory.resolve(GameTestFiles.CLIENT), found.client());
			write(directory.resolve(GameTestFiles.IDS), found.ids());
		} catch (IOException error) {
			throw new UncheckedIOException("cannot write the game test lists to " + directory, error);
		}
	}

	private static void write(Path file, List<String> lines) throws IOException {
		Files.writeString(file, String.join("\n", lines) + "\n", StandardCharsets.UTF_8);
	}
}
