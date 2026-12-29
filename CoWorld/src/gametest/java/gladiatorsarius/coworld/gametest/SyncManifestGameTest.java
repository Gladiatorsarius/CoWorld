package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets.ManifestEntry;
import gladiatorsarius.coworld.common.protocol.SyncPackets;
import gladiatorsarius.coworld.common.sync.ExecutionRoot;
import gladiatorsarius.coworld.common.sync.ManifestBuilder;
import gladiatorsarius.coworld.common.sync.SyncFailure;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.List;

/**
 * The execution manifest of {@code docs/sync.md}: what one selected root carries on the filesystem this server runs on,
 * and the entries the builder refuses instead of putting them on the wire.
 *
 * <p>The builder is the production one; only the root is a fixture, because a game test server's own directory holds no
 * mods root to manifest. What a fixture cannot fake here is the filesystem: a symbolic link and a platform collision
 * are decided by the real provider of the JVM's temporary directory, not by a described one.
 */
public final class SyncManifestGameTest {
	@GameTest(maxTicks = 100)
	public void theManifestOfARootCarriesEveryFileWithItsLengthHashAndOrder(GameTestHelper helper) {
		try {
			Path root = Files.createTempDirectory("coworld-manifest-root");
			write(root.resolve("A.txt"), "alpha");
			write(root.resolve("b.txt"), "beta");
			write(root.resolve("dir/c.jar"), "gamma");

			List<ManifestEntry> entries = new ManifestBuilder().entries(new ExecutionRoot(ExecutionRoot.MODS, root));

			helper.assertTrue(entries.size() == 3,
				"the manifest of three files carries " + entries.size() + " entries: " + paths(entries));
			helper.assertTrue(entries.stream().allMatch(entry -> entry.rootKind() == ExecutionRoot.MODS),
				"an entry names another root kind than the selected one");
			for (ManifestEntry entry : entries) {
				Path file = root.resolve(entry.path());
				helper.assertTrue(Files.isRegularFile(file), "the entry does not name a file of the root: " + entry.path());
				helper.assertTrue(entry.storedLength() == Files.size(file),
					"the entry stores " + entry.storedLength() + " bytes for " + entry.path()
						+ ", the file has " + Files.size(file));
				helper.assertTrue(Arrays.equals(entry.sha256(), digest(file)),
					"the entry's SHA-256 is not the file's: " + entry.path());
			}
			helper.assertTrue(entries.stream().anyMatch(entry -> entry.path().equals("dir/c.jar")),
				"a file in a subdirectory is not carried: " + paths(entries));
			for (int index = 1; index < entries.size(); index++) {
				byte[] previous = entries.get(index - 1).path().getBytes(StandardCharsets.UTF_8);
				byte[] current = entries.get(index).path().getBytes(StandardCharsets.UTF_8);
				helper.assertTrue(Arrays.compareUnsigned(previous, current) < 0,
					"the manifest is not in canonical path order at " + entries.get(index - 1).path()
						+ " then " + entries.get(index).path());
			}
			helper.succeed();
		} catch (Exception failure) {
			helper.fail("the manifest of a plain root was refused or wrong: " + failure);
		}
	}

	@GameTest(maxTicks = 100)
	public void aSymbolicLinkInTheRootIsRefused(GameTestHelper helper) {
		try {
			Path root = Files.createTempDirectory("coworld-manifest-symlink");
			Path target = Files.createDirectory(root.resolve("real"));
			write(target.resolve("a.jar"), "alpha");
			Files.createSymbolicLink(root.resolve("link.jar"), target.resolve("a.jar"));

			try {
				new ManifestBuilder().entries(new ExecutionRoot(ExecutionRoot.MODS, root));
				helper.fail("the manifest followed a symbolic link instead of refusing the root");
			} catch (SyncFailure refused) {
				helper.assertTrue(refused.reason() == SyncPackets.REJECT_UNSUPPORTED,
					"a symbolic link is refused with reason " + refused.reason() + " instead of unsupported");
			}
			helper.succeed();
		} catch (Exception failure) {
			helper.fail("the symbolic link fixture could not be built or read: " + failure);
		}
	}

	@GameTest(maxTicks = 100)
	public void twoNamesThatCollideOnAnotherPlatformAreRefused(GameTestHelper helper) {
		try {
			Path root = Files.createTempDirectory("coworld-manifest-collision");
			write(root.resolve("A.txt"), "alpha");
			write(root.resolve("a.txt"), "beta");

			try {
				new ManifestBuilder().entries(new ExecutionRoot(ExecutionRoot.MODS, root));
				helper.fail("the manifest carried two names that collide on another platform");
			} catch (SyncFailure refused) {
				helper.assertTrue(refused.reason() == SyncPackets.REJECT_UNSUPPORTED,
					"a platform collision is refused with reason " + refused.reason() + " instead of unsupported");
			}
			helper.succeed();
		} catch (Exception failure) {
			helper.fail("the collision fixture could not be built or read: " + failure);
		}
	}

	private static List<String> paths(List<ManifestEntry> entries) {
		return entries.stream().map(ManifestEntry::path).toList();
	}

	private static byte[] digest(Path file) throws IOException {
		try {
			return MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file));
		} catch (java.security.NoSuchAlgorithmException missing) {
			throw new IllegalStateException("SHA-256 is unavailable", missing);
		}
	}

	private static void write(Path file, String content) throws IOException {
		Files.createDirectories(file.getParent());
		Files.writeString(file, content, StandardCharsets.UTF_8);
	}
}
