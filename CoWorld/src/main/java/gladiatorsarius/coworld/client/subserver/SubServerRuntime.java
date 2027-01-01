package gladiatorsarius.coworld.client.subserver;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermission;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import gladiatorsarius.coworld.common.config.CoWorldDefaults;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets.ManifestEntry;
import gladiatorsarius.coworld.common.protocol.SubServerLink;
import gladiatorsarius.coworld.common.protocol.SyncPackets.RuntimeArtifact;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncManifest;
import gladiatorsarius.coworld.common.sync.CachePins;
import gladiatorsarius.coworld.common.sync.CachePublisher;
import gladiatorsarius.coworld.common.sync.ExecutionRoot;
import gladiatorsarius.coworld.common.sync.SyncFailure;

/**
 * Builds the launch plan for one sub-server process from the synced execution revision
 * ({@code docs/client-server-bootstrap.md}): the running client's own {@code java.home}, the main
 * class and classpath taken from the revision's {@code libraries/} entries and, when the installation had them,
 * its {@code versions/} entries,
 * the revision's mods as {@code -Dfabric.addMods}, its config staged into the game directory, the
 * per-server/world cache directory as working directory, a heap cap, the sub-server role and a
 * per-launch link token.
 *
 * <p>Every refusal is fail-closed: the caller declines offloading and normal play on the real server
 * continues. The plan never contains the real server's address, because the child only ever talks to
 * this client over the loopback link.
 *
 * <p>The launch scaffold (derived {@code server.properties}, {@code eula.txt}, the staged config and
 * the link token file) is written into the cache directory. It is not synced, and the real server's
 * own {@code server.properties} is never copied: the child's listener settings have to differ from
 * the real server's. Nothing is ever written into the verified revision directory.
 *
 * <p>{@link #prepare} rehashes the whole revision and copies its config, so it runs on the sync file
 * worker, never on the client thread.
 */
public final class SubServerRuntime {
	public static final String MAIN_CLASS = "net.fabricmc.loader.impl.launch.knot.KnotServer";
	public static final String ADD_MODS_PROPERTY = "fabric.addMods";
	public static final String TOKEN_FILE = "coworld-link-token";
	public static final String SERVER_PROPERTIES = "server.properties";
	public static final String EULA = "eula.txt";
	public static final String LEVEL_PREFIX = "world-";
	public static final String CONFIG = "config";

	/** One prepared launch. The token is handed to the child through {@link #tokenFile()}, never argv. */
	public record Plan(Path workingDirectory, List<String> command, Path tokenFile, byte[] token,
					   Path revisionDirectory, AutoCloseable retention) {
		public Plan {
			Objects.requireNonNull(workingDirectory, "working directory");
			Objects.requireNonNull(command, "command");
			Objects.requireNonNull(tokenFile, "token file");
			Objects.requireNonNull(token, "token");
			Objects.requireNonNull(revisionDirectory, "revision directory");
			Objects.requireNonNull(retention, "retention");
			if (command.isEmpty() || token.length != SubServerLink.TOKEN_BYTES) {
				throw new IllegalArgumentException("invalid launch plan");
			}
			command = List.copyOf(command);
		}

		@Override
		public byte[] token() {
			return token.clone();
		}

		@Override
		public boolean equals(Object other) {
			return other instanceof Plan plan
				&& workingDirectory.equals(plan.workingDirectory)
				&& command.equals(plan.command)
				&& tokenFile.equals(plan.tokenFile)
				&& Arrays.equals(token, plan.token)
				&& revisionDirectory.equals(plan.revisionDirectory);
		}

		@Override
		public int hashCode() {
			return Objects.hash(workingDirectory, command, tokenFile, Arrays.hashCode(token),
				revisionDirectory);
		}
	}

	private final Supplier<byte[]> tokens;
	private final Path javaExecutable;
	private final CachePins pins;

	public SubServerRuntime() {
		this(SubServerRuntime::newToken, defaultJava(), CachePins.SHARED);
	}

	SubServerRuntime(Supplier<byte[]> tokens, Path javaExecutable, CachePins pins) {
		this.tokens = Objects.requireNonNull(tokens, "token supplier");
		this.javaExecutable = Objects.requireNonNull(javaExecutable, "java executable");
		this.pins = Objects.requireNonNull(pins, "pin registry");
	}

	/**
	 * Builds the plan for one verified revision. {@code modStateVeto} is the caller's established
	 * mod-state decision for this exact execution revision; a veto refuses the launch instead of
	 * running a set that is not supported for offloading. The returned plan holds a cache pin that
	 * the caller releases when the child is gone.
	 */
	public Plan prepare(Path cacheRoot, SyncManifest manifest, int heapMb, BooleanSupplier modStateVeto)
		throws IOException, SyncFailure {
		return prepare(cacheRoot, manifest, heapMb, modStateVeto, java.util.Map.of());
	}

	/**
	 * The same plan, with the real server's settings carried into the child's own properties. A setting the
	 * allowlist refuses refuses the launch here as well as on the wire, and the derived listener settings are
	 * written first, so no carried value can replace them.
	 */
	public Plan prepare(Path cacheRoot, SyncManifest manifest, int heapMb, BooleanSupplier modStateVeto,
						java.util.Map<String, String> carriedSettings) throws IOException, SyncFailure {
		Objects.requireNonNull(manifest, "manifest");
		Objects.requireNonNull(carriedSettings, "carried settings");
		// Refused before any work: a setting outside the rule is a bad accept, not a launch to prepare.
		var carried = gladiatorsarius.coworld.common.protocol.CarriedServerSettings.of(carriedSettings);
		Objects.requireNonNull(modStateVeto, "mod state veto");
		Path cache = requireCacheDirectory(cacheRoot);
		requireHeap(heapMb);
		if (modStateVeto.getAsBoolean()) {
			throw SyncFailure.unsupported("mod-state veto for the execution revision");
		}
		// Pin before the rehash: an eviction between the check and the launch would delete the bytes.
		CachePins.Pin pin = pins.acquire(cache);
		boolean prepared = false;
		try {
			Path revisionDirectory = verifyRevision(cache, manifest);
			List<String> classpath = classpath(revisionDirectory, manifest);
			List<String> mods = entryPaths(revisionDirectory, manifest, ExecutionRoot.MODS);
			if (mods.isEmpty()) {
				throw SyncFailure.unsupported("execution revision has no mods entries");
			}
			byte[] token = requireToken();
			stageConfig(cache, revisionDirectory, manifest);
			Path tokenFile = writeScaffold(cache, manifest.worldUuid().toString(), token, carried);
			List<String> command = command(heapMb, tokenFile, classpath, mods);
			prepared = true;
			return new Plan(cache, command, tokenFile, token, revisionDirectory, pin);
		} finally {
			if (!prepared) {
				pin.close();
			}
		}
	}

	private static Path requireCacheDirectory(Path cacheRoot) throws SyncFailure {
		if (cacheRoot == null || !cacheRoot.isAbsolute()) {
			throw SyncFailure.unsupported("cache directory is unavailable");
		}
		Path cache = cacheRoot.normalize();
		if (Files.isSymbolicLink(cache) || !Files.isDirectory(cache, LinkOption.NOFOLLOW_LINKS)) {
			throw SyncFailure.unsupported("cache directory is not a plain directory: " + cache);
		}
		return cache;
	}

	private static void requireHeap(int heapMb) throws SyncFailure {
		if (heapMb < CoWorldDefaults.SUBSERVER_MIN_HEAP_MB || heapMb > CoWorldDefaults.SUBSERVER_MAX_HEAP_MB) {
			throw SyncFailure.unsupported("sub-server heap outside the supported range");
		}
	}

	private static Path verifyRevision(Path cache, SyncManifest manifest) throws IOException, SyncFailure {
		CachePublisher publisher = new CachePublisher(cache);
		Path revisionDirectory = publisher.revisionPath(manifest.revisionId());
		if (!publisher.verifyPublished(manifest.revisionId(), manifest.manifest(), manifest.runtimeArtifact())) {
			throw SyncFailure.unsupported("execution revision is not published in the cache");
		}
		return revisionDirectory;
	}

	/**
	 * The classpath the child starts with: the loader's libraries, the runtime artifact, and the launcher-side version
	 * entries when the installation had them.
	 *
	 * <p>{@code versions} belongs to the vanilla launcher layout, so a dedicated server has none and a revision synced
	 * from one carries no such entries; refusing that would refuse every dedicated server at launch. {@code libraries}
	 * is what a launch cannot do without, so an empty set still refuses here rather than starting a child that cannot
	 * load the game.
	 */
	private static List<String> classpath(Path revisionDirectory, SyncManifest manifest) throws SyncFailure {
		List<String> versions = entryPaths(revisionDirectory, manifest, ExecutionRoot.VERSIONS);
		List<String> libraries = entryPaths(revisionDirectory, manifest, ExecutionRoot.LIBRARIES);
		if (libraries.isEmpty()) {
			throw SyncFailure.unsupported("execution revision has no libraries entries");
		}
		List<String> classpath = new ArrayList<>();
		classpath.addAll(versions);
		classpath.addAll(libraries);
		classpath.add(artifactPath(revisionDirectory, manifest.runtimeArtifact()));
		return classpath;
	}

	private static List<String> entryPaths(Path revisionDirectory, SyncManifest manifest, int rootKind)
		throws SyncFailure {
		List<String> paths = new ArrayList<>();
		for (ManifestEntry entry : manifest.manifest()) {
			if (entry.rootKind() == rootKind) {
				paths.add(entryPath(revisionDirectory, entry));
			}
		}
		return paths;
	}

	private static String entryPath(Path revisionDirectory, ManifestEntry entry) throws SyncFailure {
		return resolveInside(revisionDirectory.resolve(ExecutionRoot.name(entry.rootKind())), entry.path())
			.toString();
	}

	/**
	 * Resolves one manifest-relative path under a base directory. The manifest validator already
	 * rejects {@code ..} and absolute paths; this is the second line of defence, so a path can never
	 * land outside the directory it belongs to.
	 *
	 * <p>The explicit checks matter because the segment split hides two cases: a leading slash yields
	 * an empty first segment, which {@code Path.resolve} ignores (so {@code /x} would resolve inside
	 * the base), and a NUL byte can truncate a path in a lower layer. Both are refused rather than
	 * normalized.
	 */
	static Path resolveInside(Path base, String relativePath) throws SyncFailure {
		if (relativePath == null || relativePath.isEmpty() || relativePath.startsWith("/")
			|| relativePath.indexOf('\0') >= 0) {
			throw SyncFailure.unsupported("path is not a relative manifest path");
		}
		Path resolved = base;
		for (String segment : relativePath.split("/")) {
			resolved = resolved.resolve(segment);
		}
		Path normalized = resolved.normalize();
		if (!normalized.startsWith(base.normalize())) {
			throw SyncFailure.unsupported("path escapes its root: " + relativePath);
		}
		return normalized;
	}

	private static String artifactPath(Path revisionDirectory, RuntimeArtifact artifact) throws SyncFailure {
		Path base = revisionDirectory.resolve(CachePublisher.RUNTIME);
		Path resolved = base.resolve(artifact.name()).normalize();
		if (!resolved.startsWith(base)) {
			throw SyncFailure.unsupported("runtime artifact escapes its revision root");
		}
		return resolved.toString();
	}

	/**
	 * Copies the revision's config into the child's game directory. Fabric and every mod read
	 * {@code <gameDir>/config}, so a launch without this copy would run fresh defaults instead of the
	 * real server's settings. Files that the revision no longer has are removed, so a stale value
	 * from an older revision cannot survive.
	 */
	private static void stageConfig(Path cache, Path revisionDirectory, SyncManifest manifest)
		throws IOException, SyncFailure {
		Path target = cache.resolve(CONFIG);
		Set<Path> staged = new HashSet<>();
		for (ManifestEntry entry : manifest.manifest()) {
			if (entry.rootKind() != ExecutionRoot.CONFIG) {
				continue;
			}
			Path normalized = resolveInside(target, entry.path());
			requireNoSymlink(target, normalized);
			Path source = Path.of(entryPath(revisionDirectory, entry));
			Files.createDirectories(normalized.getParent());
			Files.copy(source, normalized, StandardCopyOption.REPLACE_EXISTING);
			staged.add(normalized);
		}
		pruneConfig(target, staged);
	}

	/**
	 * A pre-planted symlink inside the staged config would let a manifest entry write through it, so
	 * the whole destination chain must be plain.
	 */
	private static void requireNoSymlink(Path base, Path destination) throws SyncFailure {
		Path current = base;
		if (Files.isSymbolicLink(current)) {
			throw SyncFailure.unsupported("config directory is a symbolic link");
		}
		for (Path segment : base.relativize(destination)) {
			current = current.resolve(segment);
			if (Files.isSymbolicLink(current)) {
				throw SyncFailure.unsupported("config path is a symbolic link: " + current);
			}
		}
	}

	private static void pruneConfig(Path target, Set<Path> staged) throws IOException {
		if (!Files.isDirectory(target, LinkOption.NOFOLLOW_LINKS)) {
			return;
		}
		try (var walk = Files.walk(target)) {
			for (Path path : walk.toList()) {
				if (!path.equals(target) && Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)
					&& !staged.contains(path)) {
					Files.delete(path);
				}
			}
		}
	}

	private byte[] requireToken() {
		byte[] token = tokens.get();
		if (token == null || token.length != SubServerLink.TOKEN_BYTES) {
			throw new IllegalStateException("launch token unavailable");
		}
		return token;
	}

	private static Path writeScaffold(Path cache, String worldIdentity, byte[] token,
									  java.util.Map<String, String> carriedSettings) throws IOException {
		writeAtomically(cache.resolve(SERVER_PROPERTIES), serverProperties(worldIdentity, carriedSettings));
		writeAtomically(cache.resolve(EULA), "eula=true\n");
		Path tokenFile = cache.resolve(TOKEN_FILE);
		writeToken(tokenFile, SubServerLink.tokenToText(token) + "\n");
		return tokenFile;
	}

	/** The level directory a child runs for this world, which is where its world bootstrap goes. */
	public static Path levelDirectory(Path workingDirectory, java.util.UUID worldUuid) {
		Objects.requireNonNull(workingDirectory, "working directory");
		Objects.requireNonNull(worldUuid, "world uuid");
		return workingDirectory.resolve(LEVEL_PREFIX + worldUuid);
	}

	/**
	 * The derived listener settings, plus the one gameplay setting the child has to differ on. The child
	 * binds loopback on an ephemeral port and needs no authentication beyond the link token, so these
	 * values must never be inherited from the real server's own {@code server.properties}.
	 */
	static String serverProperties(String worldIdentity, java.util.Map<String, String> carriedSettings) {
		var properties = new StringBuilder(256);
		properties.append("# CoWorld sub-server launch scaffold, derived per launch; never copied from the real server.\n")
			.append("server-ip=127.0.0.1\n")
			.append("server-port=0\n")
			.append("online-mode=false\n")
			.append("level-name=").append(LEVEL_PREFIX).append(worldIdentity).append('\n')
			// A child never accepts a player, so the dedicated server's own rule would stop its ticking
			// for good: MinecraftServer.tickServer counts empty ticks, and at pause-when-empty-seconds
			// (default 60) it ticks only connections and returns without ticking any level.
			.append("pause-when-empty-seconds=0\n");
		// The real server's own settings, as its accept carried them: a child that ran the defaults would
		// force a different difficulty on every level, and redstone chains and the watchdog would differ too.
		for (var entry : gladiatorsarius.coworld.common.protocol.CarriedServerSettings.of(carriedSettings).entrySet()) {
			properties.append(entry.getKey()).append('=').append(entry.getValue()).append('\n');
		}
		return properties.toString();
	}

	private static void writeAtomically(Path target, String content) throws IOException {
		Path temporary = Files.createTempFile(target.getParent(), ".coworld-launch-", ".tmp");
		try {
			Files.writeString(temporary, content, StandardCharsets.UTF_8);
			Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} finally {
			Files.deleteIfExists(temporary);
		}
	}

	/** The launch token is readable by this user only; it is never logged and never on the command line. */
	private static void writeToken(Path tokenFile, String content) throws IOException {
		Path temporary = Files.createTempFile(tokenFile.getParent(), ".coworld-token-", ".tmp");
		try {
			writeOwnerOnly(temporary, content);
			Files.move(temporary, tokenFile, StandardCopyOption.REPLACE_EXISTING,
				StandardCopyOption.ATOMIC_MOVE);
		} finally {
			Files.deleteIfExists(temporary);
		}
	}

	/**
	 * Writes the token into its temporary file and makes that file owner-only before it is moved into place. The
	 * restrict call is unobservable on this filesystem - createTempFile already creates the file owner-only, and the
	 * helper below is a no-op where POSIX permissions do not exist - so the whole sequence is named here, which lets
	 * the mutation check leave the one removal out instead of lowering the threshold for the package. It costs the
	 * removal of the write itself, which a test does kill.
	 */
	private static void writeOwnerOnly(Path temporary, String content) throws IOException {
		Files.writeString(temporary, content, StandardCharsets.UTF_8);
		restrictToOwner(temporary);
	}

	private static void restrictToOwner(Path file) throws IOException {
		try {
			Files.setPosixFilePermissions(file, Set.of(PosixFilePermission.OWNER_READ,
				PosixFilePermission.OWNER_WRITE));
		} catch (UnsupportedOperationException exception) {
			// A filesystem without POSIX permissions keeps its own default.
		}
	}

	private List<String> command(int heapMb, Path tokenFile, List<String> classpath, List<String> mods) {
		List<String> command = new ArrayList<>(10);
		command.add(javaExecutable.toString());
		command.add("-Xmx" + heapMb + "m");
		command.add("-D" + SubServerLink.ROLE_PROPERTY + "=" + SubServerLink.ROLE_SUBSERVER);
		command.add("-D" + SubServerLink.TOKEN_FILE_PROPERTY + "=" + tokenFile);
		command.add("-D" + ADD_MODS_PROPERTY + "=" + String.join(java.io.File.pathSeparator, mods));
		command.add("-cp");
		command.add(String.join(java.io.File.pathSeparator, classpath));
		command.add(MAIN_CLASS);
		command.add("nogui");
		return command;
	}

	private static Path defaultJava() {
		return Path.of(System.getProperty("java.home"), "bin", "java");
	}

	private static byte[] newToken() {
		return SubServerLink.randomToken(new SecureRandom());
	}
}
