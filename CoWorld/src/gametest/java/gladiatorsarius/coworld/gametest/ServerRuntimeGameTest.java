package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.hash.SnapshotAdapter;
import gladiatorsarius.coworld.server.redstone.VanillaRuleRegistry;
import gladiatorsarius.coworld.server.sync.ServerSyncCoordinator;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * The pieces of the running server that only exist in a real game.
 *
 * <p>Three questions a unit test cannot answer: whether the snapshot adapter resolved this runtime's native accessors,
 * whether the redstone rule set knows the version this server actually runs, and whether the admission gate reads the
 * install directory the server was started from. Each is asked of the live server, not of a fixture.
 */
public final class ServerRuntimeGameTest {
	/** The four roots the ownership manifest is built from, in the gate's own order. */
	private static final List<String> ADMISSION_ROOTS = List.of("mods", "config", "versions", "libraries");

	@GameTest
	public void theSnapshotAdapterResolvesInThisRuntime(GameTestHelper helper) {
		var adapter = SnapshotAdapter.load();
		helper.assertTrue(adapter.isPresent(), "the snapshot adapter did not resolve, so no chunk can be captured");
		helper.assertTrue(adapter.get().manifest() != null, "the resolved adapter carries no manifest");
		helper.assertTrue(!adapter.get().schemaId().isEmpty(), "the resolved adapter names no schema");
		helper.assertTrue(adapter.get().schemaVersion() > 0,
			"the resolved adapter names schema version " + adapter.get().schemaVersion());
		helper.succeed();
	}

	@GameTest
	public void theServersOwnGameVersionResolvesInTheVanillaRules(GameTestHelper helper) {
		String version;
		try {
			version = ServerSyncCoordinator.minecraftVersion();
		} catch (Exception unresolved) {
			throw helper.assertionException("the server cannot name its own game version: " + unresolved);
		}
		var registry = VanillaRuleRegistry.vanilla().registry(version, "gametest");
		helper.assertTrue(registry != null, "the vanilla rule set has no registry for the running version " + version);
		helper.assertTrue(version.equals(registry.identity().gameVersion()),
			"the rule registry names version " + registry.identity().gameVersion() + " for a server running " + version);
		helper.succeed();
	}

	@GameTest
	public void theAdmissionRootsAreReadFromTheLiveInstall(GameTestHelper helper) {
		Path install = helper.getLevel().getServer().getServerDirectory();
		var reported = ServerSyncCoordinator.missingRoots(install);
		List<String> absent = new ArrayList<>();
		for (String root : ADMISSION_ROOTS) {
			if (!Files.isDirectory(install.toAbsolutePath().normalize().resolve(root))) absent.add(root);
		}
		helper.assertTrue(reported.equals(List.copyOf(absent)),
			"the admission gate reported " + reported + " missing in " + install + ", but the directory lacks " + absent);
		helper.succeed();
	}
}
