package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.protocol.SyncPackets;
import gladiatorsarius.coworld.common.sync.IdentityStore;
import gladiatorsarius.coworld.common.sync.SyncFailure;
import gladiatorsarius.coworld.common.sync.SyncIdentity;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/**
 * The stable server and world identity of {@code docs/sync.md} on a real installation directory: created once, reused
 * on every later start, and declined instead of re-drawn when the record is unusable.
 *
 * <p>A second start is a second {@link IdentityStore} over the same two directories, which is what a server restart
 * does. The directories are fixtures in the JVM's temporary directory, so a test never touches the running server's
 * own records.
 */
public final class SyncIdentityGameTest {
	@GameTest(maxTicks = 100)
	public void theIdentityIsCreatedOnceAndRecordedForTheNextStart(GameTestHelper helper) {
		try {
			Path install = Files.createTempDirectory("coworld-identity-install");
			Path world = Files.createTempDirectory("coworld-identity-world");

			SyncIdentity created = new IdentityStore(install, world).loadOrCreate();
			SyncIdentity restarted = new IdentityStore(install, world).loadOrCreate();

			helper.assertTrue(created.equals(restarted),
				"a second start drew a new identity: " + created + " then " + restarted);
			helper.assertTrue(created.serverId().version() == 4 && created.worldId().version() == 4,
				"the identity is not two version 4 UUIDs: " + created);
			helper.assertTrue(Files.readString(install.resolve(IdentityStore.INSTALL_FILE)).trim()
					.equals(created.serverId().toString()),
				"the installation record does not hold the identity the store returned");
			helper.assertTrue(Files.readString(world.resolve(IdentityStore.WORLD_FILE)).trim()
					.equals(created.worldId().toString()),
				"the world record does not hold the identity the store returned");
			helper.succeed();
		} catch (Exception failure) {
			helper.fail("the identity could not be created or reused: " + failure);
		}
	}

	@GameTest(maxTicks = 100)
	public void theIdentityRecordLeavesNoTemporaryFileBehind(GameTestHelper helper) {
		try {
			Path install = Files.createTempDirectory("coworld-identity-temporary-install");
			Path world = Files.createTempDirectory("coworld-identity-temporary-world");

			new IdentityStore(install, world).loadOrCreate();

			helper.assertTrue(tempFiles(install).isEmpty() && tempFiles(world).isEmpty(),
				"a temporary identity file survived the record it was moved into");
			helper.succeed();
		} catch (Exception failure) {
			helper.fail("the identity could not be created: " + failure);
		}
	}

	@GameTest(maxTicks = 100)
	public void aCorruptIdentityRecordDeclinesInsteadOfReidentifying(GameTestHelper helper) {
		try {
			Path install = Files.createTempDirectory("coworld-identity-corrupt-install");
			Path world = Files.createTempDirectory("coworld-identity-corrupt-world");
			Files.createDirectories(install);
			Files.writeString(install.resolve(IdentityStore.INSTALL_FILE), "not-a-uuid", StandardCharsets.UTF_8);

			try {
				new IdentityStore(install, world).loadOrCreate();
				helper.fail("a corrupt identity record was replaced by a new identity");
			} catch (SyncFailure refused) {
				helper.assertTrue(refused.reason() == SyncPackets.REJECT_UNSUPPORTED,
					"a corrupt identity is refused with reason " + refused.reason() + " instead of unsupported");
			}
			helper.assertTrue(Files.readString(install.resolve(IdentityStore.INSTALL_FILE)).equals("not-a-uuid"),
				"the corrupt record was rewritten instead of left for the operator");
			helper.succeed();
		} catch (Exception failure) {
			helper.fail("the corrupt identity fixture could not be built or read: " + failure);
		}
	}

	private static List<String> tempFiles(Path directory) throws java.io.IOException {
		try (Stream<Path> entries = Files.list(directory)) {
			return entries.map(path -> path.getFileName().toString())
				.filter(name -> name.endsWith(".tmp"))
				.toList();
		}
	}
}
