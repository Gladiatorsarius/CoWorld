package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets.ManifestEntry;
import gladiatorsarius.coworld.common.protocol.SyncPackets;
import gladiatorsarius.coworld.common.sync.ExecutionRoot;
import gladiatorsarius.coworld.common.sync.ManifestBuilder;
import gladiatorsarius.coworld.common.sync.ManifestHashCache;
import gladiatorsarius.coworld.server.sync.WorldManifestSource;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * The manifest and identity exchange of {@code docs/syncing-order.md} step 1: the hashes a session is admitted on, the
 * identity every session sees, and the digests an unchanged installation reuses instead of hashing again.
 *
 * <p>The identity half runs against the live server, because only it holds the save whose manifest is exchanged. The
 * reuse half runs the production builder and hash cache over a root on the game's filesystem, where the modification
 * time the cache is keyed by is the real one.
 */
public final class SyncExchangeGameTest {
	@GameTest(maxTicks = 100)
	public void theWorldManifestNamesTheSameServerAndWorldOnEverySession(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		try {
			SyncPackets.WorldManifest first = WorldManifestSource.build(server, UUID.randomUUID());
			SyncPackets.WorldManifest second = WorldManifestSource.build(server, UUID.randomUUID());

			helper.assertTrue(first.serverUuid().equals(second.serverUuid()),
				"two sessions were offered different server identities: " + first.serverUuid() + " and "
					+ second.serverUuid());
			helper.assertTrue(first.worldUuid().equals(second.worldUuid()),
				"two sessions were offered different world identities: " + first.worldUuid() + " and "
					+ second.worldUuid());
			helper.assertTrue(!first.sessionId().equals(second.sessionId()),
				"two sessions were offered the same session id: " + first.sessionId());
			helper.assertTrue(first.revisionId().length == SyncPackets.HASH_BYTES,
				"the manifest carries no revision hash");
			helper.assertTrue(first.generation() > 0, "the manifest names no save state");
			helper.assertTrue(!first.manifest().isEmpty(), "the manifest carries no entry");
			helper.assertTrue(first.manifest().stream()
					.allMatch(entry -> entry.sha256().length == SyncPackets.HASH_BYTES),
				"an exchanged entry carries no SHA-256: " + first.manifest());
			helper.succeed();
		} catch (Exception failure) {
			helper.fail("the world manifest was refused or named another identity: " + failure);
		}
	}

	@GameTest(maxTicks = 100)
	public void anUnchangedStampReusesTheRecordedDigest(GameTestHelper helper) {
		try {
			Path root = Files.createTempDirectory("coworld-exchange-reuse");
			Path file = root.resolve("coworld.jar");
			write(file, "first-content");
			FileTime stamp = Files.getLastModifiedTime(file);
			ManifestHashCache cache = new ManifestHashCache();

			byte[] recorded = new ManifestBuilder(cache)
				.entries(new ExecutionRoot(ExecutionRoot.MODS, root)).getFirst().sha256();

			write(file, "other-content");
			Files.setLastModifiedTime(file, stamp);
			byte[] reused = new ManifestBuilder(cache)
				.entries(new ExecutionRoot(ExecutionRoot.MODS, root)).getFirst().sha256();

			helper.assertTrue(Arrays.equals(recorded, reused),
				"a file with the stamp the digest was taken at was hashed again instead of reused");
			helper.succeed();
		} catch (Exception failure) {
			helper.fail("the reuse fixture could not be built or read: " + failure);
		}
	}

	@GameTest(maxTicks = 100)
	public void aChangedStampHashesTheFileAgain(GameTestHelper helper) {
		try {
			Path root = Files.createTempDirectory("coworld-exchange-changed");
			Path file = root.resolve("coworld.jar");
			write(file, "first-content");
			ManifestHashCache cache = new ManifestHashCache();

			byte[] recorded = new ManifestBuilder(cache)
				.entries(new ExecutionRoot(ExecutionRoot.MODS, root)).getFirst().sha256();

			write(file, "content-that-is-longer");
			byte[] changed = new ManifestBuilder(cache)
				.entries(new ExecutionRoot(ExecutionRoot.MODS, root)).getFirst().sha256();

			helper.assertTrue(!Arrays.equals(recorded, changed),
				"a changed file kept the digest recorded before the change");
			helper.succeed();
		} catch (Exception failure) {
			helper.fail("the changed-file fixture could not be built or read: " + failure);
		}
	}

	@GameTest(maxTicks = 100)
	public void bothRootsAreCarriedWholeAndNeverMerged(GameTestHelper helper) {
		try {
			Path install = Files.createTempDirectory("coworld-exchange-roots");
			Path mods = Files.createDirectory(install.resolve("mods"));
			Path config = Files.createDirectory(install.resolve("config"));
			write(mods.resolve("coworld.jar"), "mods-jar");
			write(mods.resolve("nested/extra.jar"), "nested-jar");
			write(mods.resolve(".hidden"), "hidden");
			write(config.resolve("coworld.json"), "config-json");
			write(config.resolve("coworld.jar"), "config-named-jar");

			List<ManifestEntry> modEntries = new ManifestBuilder().entries(new ExecutionRoot(ExecutionRoot.MODS, mods));
			List<ManifestEntry> configEntries =
				new ManifestBuilder().entries(new ExecutionRoot(ExecutionRoot.CONFIG, config));

			helper.assertTrue(paths(modEntries).equals(List.of(".hidden", "coworld.jar", "nested/extra.jar")),
				"the mods root is not carried whole: " + paths(modEntries));
			helper.assertTrue(paths(configEntries).equals(List.of("coworld.jar", "coworld.json")),
				"the config root is not carried whole: " + paths(configEntries));
			helper.assertTrue(modEntries.stream().allMatch(entry -> entry.rootKind() == ExecutionRoot.MODS)
					&& configEntries.stream().allMatch(entry -> entry.rootKind() == ExecutionRoot.CONFIG),
				"an entry names the wrong root kind");
			helper.assertTrue(configEntries.stream().anyMatch(entry -> entry.path().equals("coworld.jar")),
				"the same relative name in the config root was dropped because the mods root carries it");
			helper.succeed();
		} catch (Exception failure) {
			helper.fail("a whole root was not carried as stated: " + failure);
		}
	}

	private static List<String> paths(List<ManifestEntry> entries) {
		return entries.stream().map(ManifestEntry::path).toList();
	}

	private static void write(Path file, String content) throws java.io.IOException {
		Files.createDirectories(file.getParent());
		Files.writeString(file, content, StandardCharsets.UTF_8);
	}
}
