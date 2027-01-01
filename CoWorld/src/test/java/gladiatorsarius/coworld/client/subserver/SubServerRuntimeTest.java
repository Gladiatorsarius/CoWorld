package gladiatorsarius.coworld.client.subserver;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import gladiatorsarius.coworld.common.protocol.CarriedServerSettings;
import java.util.List;
import java.util.Properties;
import java.util.UUID;

import gladiatorsarius.coworld.common.config.CoWorldDefaults;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets.ManifestEntry;
import gladiatorsarius.coworld.common.protocol.SubServerLink;
import gladiatorsarius.coworld.common.protocol.SyncPackets.RuntimeArtifact;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncManifest;
import gladiatorsarius.coworld.common.sync.CachePins;
import gladiatorsarius.coworld.common.sync.CachePublisher;
import gladiatorsarius.coworld.common.sync.ExecutionRoot;
import gladiatorsarius.coworld.common.sync.SyncFailure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SubServerRuntimeTest {
	private static final UUID SESSION = new UUID(0L, 3L);
	private static final byte[] TOKEN = token();

	@TempDir
	Path temp;

	private final CachePins pins = new CachePins();
	private final SubServerRuntime runtime = new SubServerRuntime(() -> TOKEN,
		Path.of("/opt/java/bin/java"), pins);

	@Test
	void buildsTheLaunchPlanFromTheVerifiedRevision() throws Exception {
		SyncManifest manifest = publishRevision();

		SubServerRuntime.Plan plan = runtime.prepare(temp.resolve("cache"), manifest, 1024, () -> false);

		assertEquals(Path.of("/opt/java/bin/java"), Path.of(plan.command().getFirst()));
		assertTrue(plan.command().contains("-Xmx1024m"));
		assertTrue(plan.command().contains("-Dcoworld.role=subserver"));
		assertTrue(plan.command().contains("-Dcoworld.link.tokenFile=" + plan.tokenFile()));
		assertEquals("net.fabricmc.loader.impl.launch.knot.KnotServer", plan.command().get(plan.command().size() - 2));
		assertEquals("nogui", plan.command().getLast());
		assertEquals(temp.resolve("cache"), plan.workingDirectory());
		plan.retention().close();
	}

	@Test
	void loadsTheRevisionsModsIntoTheChild() throws Exception {
		SyncManifest manifest = publishRevision();

		SubServerRuntime.Plan plan = runtime.prepare(temp.resolve("cache"), manifest, 1024, () -> false);

		String addMods = argumentValue(plan, "-Dfabric.addMods=");
		assertTrue(addMods.endsWith(plan.revisionDirectory().resolve("mods/coworld.jar").toString()));
		assertFalse(addMods.contains("/config/"));
		plan.retention().close();
	}

	@Test
	void stagesTheRevisionsConfigIntoTheGameDirectory() throws Exception {
		SyncManifest manifest = publishRevision();

		SubServerRuntime.Plan plan = runtime.prepare(temp.resolve("cache"), manifest, 1024, () -> false);

		assertEquals("log_level=normal", Files.readString(temp.resolve("cache/config/coworld-server.properties")));
		assertEquals("log_level=normal", Files.readString(
			plan.revisionDirectory().resolve("config/coworld-server.properties")));
		plan.retention().close();
	}

	@Test
	void removesConfigFilesTheRevisionNoLongerHas() throws Exception {
		SyncManifest manifest = publishRevision();
		Files.createDirectories(temp.resolve("cache/config"));
		Files.writeString(temp.resolve("cache/config/stale.properties"), "old");

		SubServerRuntime.Plan plan = runtime.prepare(temp.resolve("cache"), manifest, 1024, () -> false);

		assertFalse(Files.exists(temp.resolve("cache/config/stale.properties")));
		plan.retention().close();
	}

	@Test
	void takesOnlyVersionsAndLibrariesOntoTheClasspath() throws Exception {
		SyncManifest manifest = publishRevision();

		SubServerRuntime.Plan plan = runtime.prepare(temp.resolve("cache"), manifest, 1024, () -> false);

		List<String> classpath = classpathOf(plan);
		Path revision = plan.revisionDirectory();
		assertTrue(classpath.contains(revision.resolve("versions/26.3.json").toString()));
		assertTrue(classpath.contains(revision.resolve("libraries/loader.jar").toString()));
		assertTrue(classpath.contains(revision.resolve("runtime/server.jar").toString()));
		assertFalse(classpath.stream().anyMatch(entry -> entry.contains("/mods/")));
		assertFalse(classpath.stream().anyMatch(entry -> entry.contains("/config/")));
		plan.retention().close();
	}

	@Test
	void namesOnlyTheLoopbackEndpoint() throws Exception {
		SyncManifest manifest = publishRevision();

		SubServerRuntime.Plan plan = runtime.prepare(temp.resolve("cache"), manifest, 1024, () -> false);

		assertEquals("# CoWorld sub-server launch scaffold, derived per launch; never copied from the real server.\n"
			+ "server-ip=127.0.0.1\n"
			+ "server-port=0\n"
			+ "online-mode=false\n"
			+ "level-name=world-" + manifest.worldUuid() + "\n"
			+ "pause-when-empty-seconds=0\n",
			Files.readString(temp.resolve("cache/server.properties")));
		for (String argument : plan.command()) {
			assertFalse(argument.contains("mc.example.com"), argument);
			assertFalse(argument.contains("25565"), argument);
		}
		plan.retention().close();
	}

	@Test
	void neverLetsTheChildPauseWithNoPlayers() throws Exception {
		SyncManifest manifest = publishRevision();

		SubServerRuntime.Plan plan = runtime.prepare(temp.resolve("cache"), manifest, 1024, () -> false);

		Properties scaffold = new Properties();
		try (var in = Files.newInputStream(temp.resolve("cache/server.properties"))) {
			scaffold.load(in);
		}
		assertEquals("0", scaffold.getProperty("pause-when-empty-seconds"),
			"a child accepts no player, and vanilla stops ticking every level once the server has been empty that long");
		plan.retention().close();
	}

	@Test
	void carriesTheRealServersGameplaySettingsIntoTheChild() throws Exception {
		SyncManifest manifest = publishRevision();

		SubServerRuntime.Plan plan = runtime.prepare(temp.resolve("cache"), manifest, 1024, () -> false,
			java.util.Map.of(CarriedServerSettings.DIFFICULTY, "hard", CarriedServerSettings.HARDCORE, "true",
				CarriedServerSettings.MAX_CHAINED_NEIGHBOR_UPDATES, "500", CarriedServerSettings.MAX_TICK_TIME, "-1"));

		assertEquals("# CoWorld sub-server launch scaffold, derived per launch; never copied from the real server.\n"
			+ "server-ip=127.0.0.1\n"
			+ "server-port=0\n"
			+ "online-mode=false\n"
			+ "level-name=world-" + manifest.worldUuid() + "\n"
			+ "pause-when-empty-seconds=0\n"
			+ "difficulty=hard\n"
			+ "hardcore=true\n"
			+ "max-chained-neighbor-updates=500\n"
			+ "max-tick-time=-1\n",
			Files.readString(temp.resolve("cache/server.properties")));
		plan.retention().close();
	}

	@Test
	void refusesACarriedSettingOutsideTheAllowlist() throws Exception {
		SyncManifest manifest = publishRevision();

		assertThrows(IllegalArgumentException.class,
			() -> runtime.prepare(temp.resolve("cache"), manifest, 1024, () -> false,
				java.util.Map.of("server-port", "25565")),
			"a carried setting can never replace the derived listener settings");
		assertThrows(IllegalArgumentException.class,
			() -> runtime.prepare(temp.resolve("cache"), manifest, 1024, () -> false,
				java.util.Map.of("rcon.password", "hunter2")));
	}

	@Test
	void writesTheLaunchScaffoldAndTokenIntoTheCache() throws Exception {
		SyncManifest manifest = publishRevision();

		SubServerRuntime.Plan plan = runtime.prepare(temp.resolve("cache"), manifest, 1024, () -> false);

		assertEquals("eula=true\n", Files.readString(temp.resolve("cache/eula.txt")));
		assertEquals(SubServerLink.tokenToText(TOKEN) + "\n", Files.readString(plan.tokenFile()));
		assertEquals(temp.resolve("cache"), plan.tokenFile().getParent());
		plan.retention().close();
	}

	@Test
	void holdsTheRevisionPinUntilItIsReleased() throws Exception {
		SyncManifest manifest = publishRevision();

		SubServerRuntime.Plan plan = runtime.prepare(temp.resolve("cache"), manifest, 1024, () -> false);
		boolean pinned = pins.isPinned(temp.resolve("cache"));
		plan.retention().close();

		assertTrue(pinned);
		assertFalse(pins.isPinned(temp.resolve("cache")));
	}

	@Test
	void refusesAnUnpublishedRevision() throws Exception {
		SyncManifest manifest = manifestFor(List.of(entry(ExecutionRoot.VERSIONS, "26.3.json", "version")),
			artifact("server.jar", "server"));
		Files.createDirectories(temp.resolve("cache"));

		SyncFailure failure = assertThrows(SyncFailure.class,
			() -> runtime.prepare(temp.resolve("cache"), manifest, 1024, () -> false));

		assertTrue(failure.getMessage().contains("not published"));
	}

	@Test
	void refusesAHashMismatchInThePublishedRevision() throws Exception {
		SyncManifest manifest = publishRevision();
		Files.writeString(temp.resolve("cache").resolve("revisions")
			.resolve(hex(manifest.revisionId())).resolve("mods/coworld.jar"), "tampered");

		assertThrows(SyncFailure.class, () -> runtime.prepare(temp.resolve("cache"), manifest, 1024, () -> false));
	}

	@Test
	void aRefusedPrepareReleasesTheRevisionItPinned() throws Exception {
		SyncManifest manifest = publishRevision();
		Path cache = temp.resolve("cache");
		Files.writeString(cache.resolve("revisions")
			.resolve(hex(manifest.revisionId())).resolve("mods/coworld.jar"), "tampered");

		assertThrows(SyncFailure.class, () -> runtime.prepare(cache, manifest, 1024, () -> false));

		assertFalse(pins.isPinned(cache), "a prepare that never returned a plan must not leave the revision pinned");
	}

	@Test
	void refusesAMissingArtifact() throws Exception {
		SyncManifest manifest = publishRevision();
		Files.delete(temp.resolve("cache").resolve("revisions").resolve(hex(manifest.revisionId()))
			.resolve("runtime/server.jar"));

		assertThrows(SyncFailure.class, () -> runtime.prepare(temp.resolve("cache"), manifest, 1024, () -> false));
	}

	@Test
	void refusesAModStateVeto() throws Exception {
		SyncManifest manifest = publishRevision();

		SyncFailure failure = assertThrows(SyncFailure.class,
			() -> runtime.prepare(temp.resolve("cache"), manifest, 1024, () -> true));

		assertTrue(failure.getMessage().contains("mod-state veto"));
	}

	@Test
	void refusesAHeapOutsideTheSupportedRange() throws Exception {
		SyncManifest manifest = publishRevision();

		assertThrows(SyncFailure.class, () -> runtime.prepare(temp.resolve("cache"), manifest,
			CoWorldDefaults.SUBSERVER_MIN_HEAP_MB - 1, () -> false));
		assertThrows(SyncFailure.class, () -> runtime.prepare(temp.resolve("cache"), manifest,
			CoWorldDefaults.SUBSERVER_MAX_HEAP_MB + 1, () -> false));
	}

	@Test
	void aLevelDirectoryIsNamedForItsWorldUnderTheWorkingDirectory() {
		var worldUuid = UUID.randomUUID();

		var level = SubServerRuntime.levelDirectory(temp, worldUuid);

		assertEquals(temp, level.getParent());
		assertTrue(level.getFileName().toString().contains(worldUuid.toString()));
	}

	@Test
	void theDefaultRuntimeCarriesItsOwnJavaPathAndTokenSupplier() {
		assertNotNull(new SubServerRuntime());
	}

	@Test
	void theDefaultRuntimePreparesATokenOfTheLinkLength() throws Exception {
		SyncManifest manifest = publishRevision();

		var plan = new SubServerRuntime().prepare(temp.resolve("cache"), manifest,
			CoWorldDefaults.SUBSERVER_MIN_HEAP_MB, () -> false);

		assertEquals(SubServerLink.TOKEN_BYTES, plan.token().length);
		plan.retention().close();
	}

	@Test
	void acceptsAHeapExactlyAtTheSupportedBounds() throws Exception {
		SyncManifest manifest = publishRevision();

		assertNotNull(runtime.prepare(temp.resolve("cache"), manifest,
			CoWorldDefaults.SUBSERVER_MIN_HEAP_MB, () -> false));
		assertNotNull(runtime.prepare(temp.resolve("cache"), manifest,
			CoWorldDefaults.SUBSERVER_MAX_HEAP_MB, () -> false));
	}

	@Test
	void aNulByteAtTheStartOfAManifestPathIsRefused() {
		assertThrows(SyncFailure.class, () -> SubServerRuntime.resolveInside(temp, "\u0000mods"));
	}

	@Test
	void aPlanIsEqualToItselfAnEqualPlanAndNothingElse() {
		var plan = new SubServerRuntime.Plan(temp, List.of("java", "Main"), temp.resolve("token"),
			new byte[SubServerLink.TOKEN_BYTES], temp, () -> { });
		var same = new SubServerRuntime.Plan(temp, List.of("java", "Main"), temp.resolve("token"),
			new byte[SubServerLink.TOKEN_BYTES], temp, () -> { });
		var other = new SubServerRuntime.Plan(temp, List.of("java", "Other"), temp.resolve("token"),
			new byte[SubServerLink.TOKEN_BYTES], temp, () -> { });

		assertTrue(plan.equals(plan));
		assertEquals(plan, same);
		assertEquals(plan.hashCode(), same.hashCode());
		assertFalse(plan.equals("a plan"));
		assertNotEquals(plan.hashCode(), other.hashCode(), "a plan whose command differs hashes differently");
	}

	@Test
	void refusesACacheDirectoryThatIsNotAPlainDirectory() throws Exception {
		SyncManifest manifest = publishRevision();

		assertThrows(SyncFailure.class,
			() -> runtime.prepare(Path.of("relative"), manifest, 1024, () -> false));
		assertThrows(SyncFailure.class,
			() -> runtime.prepare(temp.resolve("missing"), manifest, 1024, () -> false));
	}

	@Test
	void plansARevisionWithoutVersionEntriesBecauseADedicatedServerHasNone() throws Exception {
		SyncManifest noVersions = publish(List.of(
			entry(ExecutionRoot.MODS, "coworld.jar", "mod"),
			entry(ExecutionRoot.LIBRARIES, "loader.jar", "loader")), artifact("server.jar", "server"));

		SubServerRuntime.Plan plan = runtime.prepare(temp.resolve("cache"), noVersions, 1024, () -> false);

		List<String> classpath = classpathOf(plan);
		Path revision = plan.revisionDirectory();
		assertTrue(classpath.contains(revision.resolve("libraries/loader.jar").toString()));
		assertTrue(classpath.contains(revision.resolve("runtime/server.jar").toString()));
		assertFalse(classpath.stream().anyMatch(entry -> entry.contains("/versions/")));
		plan.retention().close();
	}

	@Test
	void refusesARevisionWithoutLibrariesEntries() throws Exception {
		SyncManifest noLibraries = publish(List.of(
			entry(ExecutionRoot.MODS, "coworld.jar", "mod"),
			entry(ExecutionRoot.VERSIONS, "26.3.json", "version")), artifact("server.jar", "server"));

		SyncFailure failure = assertThrows(SyncFailure.class,
			() -> runtime.prepare(temp.resolve("cache"), noLibraries, 1024, () -> false));

		assertTrue(failure.getMessage().contains("no libraries entries"), failure.getMessage());
	}

	@Test
	void refusesARevisionWithoutMods() throws Exception {
		SyncManifest manifest = publish(List.of(
			entry(ExecutionRoot.VERSIONS, "26.3.json", "version"),
			entry(ExecutionRoot.LIBRARIES, "loader.jar", "loader")), artifact("server.jar", "server"));

		SyncFailure failure = assertThrows(SyncFailure.class,
			() -> runtime.prepare(temp.resolve("cache"), manifest, 1024, () -> false));

		assertTrue(failure.getMessage().contains("no mods entries"));
	}

	@Test
	void refusesASymlinkedConfigDirectory() throws Exception {
		SyncManifest manifest = publishRevision();
		Path elsewhere = Files.createDirectories(temp.resolve("elsewhere"));
		Files.createSymbolicLink(temp.resolve("cache/config"), elsewhere);

		SyncFailure failure = assertThrows(SyncFailure.class,
			() -> runtime.prepare(temp.resolve("cache"), manifest, 1024, () -> false));

		assertTrue(failure.getMessage().contains("symbolic link"));
	}

	@Test
	void refusesAPathThatEscapesItsRoot() {
		Path base = temp.resolve("base");

		assertThrows(SyncFailure.class, () -> SubServerRuntime.resolveInside(base, "../evil"));
		assertThrows(SyncFailure.class, () -> SubServerRuntime.resolveInside(base, "deep/../../evil"));
		assertThrows(SyncFailure.class, () -> SubServerRuntime.resolveInside(base, "/absolute"));
		assertThrows(SyncFailure.class, () -> SubServerRuntime.resolveInside(base, "deep/" + (char) 0 + "evil"));
	}

	@Test
	void resolvesAPathInsideItsRoot() throws Exception {
		Path base = temp.resolve("base");

		assertEquals(base.resolve("deep/file.properties").normalize(),
			SubServerRuntime.resolveInside(base, "deep/file.properties"));
	}

	@Test
	void refusesWhenNoTokenIsAvailable() throws Exception {
		SyncManifest manifest = publishRevision();
		SubServerRuntime broken = new SubServerRuntime(() -> new byte[2], Path.of("/opt/java/bin/java"), pins);

		assertThrows(IllegalStateException.class,
			() -> broken.prepare(temp.resolve("cache"), manifest, 1024, () -> false));
	}

	@Test
	void keepsTheLaunchTokenOutOfTheCommandLine() throws Exception {
		SyncManifest manifest = publishRevision();

		SubServerRuntime.Plan plan = runtime.prepare(temp.resolve("cache"), manifest, 1024, () -> false);

		String command = String.join(" ", plan.command());
		assertFalse(command.contains(SubServerLink.tokenToText(TOKEN)));
		plan.retention().close();
	}

	@Test
	void planEqualityComparesTheTokenByValue() throws Exception {
		SyncManifest manifest = publishRevision();

		SubServerRuntime other = new SubServerRuntime(() -> TOKEN.clone(), Path.of("/opt/java/bin/java"), pins);
		SubServerRuntime.Plan first = runtime.prepare(temp.resolve("cache"), manifest, 1024, () -> false);
		SubServerRuntime.Plan second = other.prepare(temp.resolve("cache"), manifest, 1024, () -> false);

		assertEquals(first, second);
		assertEquals(first.hashCode(), second.hashCode());
		first.retention().close();
		second.retention().close();
	}

	private static String argumentValue(SubServerRuntime.Plan plan, String prefix) {
		for (String argument : plan.command()) {
			if (argument.startsWith(prefix)) {
				return argument.substring(prefix.length());
			}
		}
		throw new AssertionError("missing argument " + prefix);
	}

	private List<String> classpathOf(SubServerRuntime.Plan plan) {
		int separator = plan.command().indexOf("-cp");
		return List.of(plan.command().get(separator + 1).split(java.io.File.pathSeparator));
	}

	private SyncManifest publishRevision() throws Exception {
		return publish(List.of(
			entry(ExecutionRoot.MODS, "coworld.jar", "mod"),
			entry(ExecutionRoot.CONFIG, "coworld-server.properties", "log_level=normal"),
			entry(ExecutionRoot.VERSIONS, "26.3.json", "version"),
			entry(ExecutionRoot.LIBRARIES, "loader.jar", "loader")),
			artifact("server.jar", "server"));
	}

	private SyncManifest publish(List<ManifestEntry> entries, RuntimeArtifact artifact) throws Exception {
		Path cache = temp.resolve("cache");
		SyncManifest manifest = manifestFor(entries, artifact);
		CachePublisher publisher = new CachePublisher(cache);
		publisher.beginRevision(manifest.revisionId());
		for (ManifestEntry entry : entries) {
			Path path = publisher.entryPath(manifest.revisionId(), entry);
			Files.createDirectories(path.getParent());
			Files.writeString(path, contentOf(entry.rootKind(), entry.path()));
		}
		Path artifactPath = publisher.artifactPath(manifest.revisionId(), artifact);
		Files.createDirectories(artifactPath.getParent());
		Files.writeString(artifactPath, "server");
		publisher.publish(manifest.revisionId(), entries, artifact);
		return manifest;
	}

	private static SyncManifest manifestFor(List<ManifestEntry> entries, RuntimeArtifact artifact) {
		return new SyncManifest(SESSION, new UUID(0L, 1L), new UUID(0L, 2L), "0.95.0", "26.3", 1, 1,
			"coworld-v1", 1, artifact, entries);
	}

	private static String contentOf(int rootKind, String path) {
		if (rootKind == ExecutionRoot.VERSIONS) {
			return "version";
		}
		if (rootKind == ExecutionRoot.LIBRARIES) {
			return "loader";
		}
		if (rootKind == ExecutionRoot.MODS) {
			return "mod";
		}
		return path.equals("coworld-server.properties") ? "log_level=normal" : "log_level=debug";
	}

	private static ManifestEntry entry(int rootKind, String path, String content) {
		byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
		return new ManifestEntry(rootKind, path, bytes.length, sha256(bytes));
	}

	private static RuntimeArtifact artifact(String name, String content) {
		byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
		return new RuntimeArtifact(name, bytes.length, sha256(bytes));
	}

	private static byte[] sha256(byte[] bytes) {
		try {
			return MessageDigest.getInstance("SHA-256").digest(bytes);
		} catch (Exception exception) {
			throw new IllegalStateException(exception);
		}
	}

	private static String hex(byte[] bytes) {
		return java.util.HexFormat.of().formatHex(bytes);
	}

	private static byte[] token() {
		byte[] token = new byte[SubServerLink.TOKEN_BYTES];
		for (int index = 0; index < token.length; index++) {
			token[index] = (byte) (index * 3 + 1);
		}
		return token;
	}
}
