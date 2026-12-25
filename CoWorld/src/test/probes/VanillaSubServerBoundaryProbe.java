import java.io.PrintStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.zip.ZipFile;
import javax.tools.ToolProvider;

/** Manual, disposable JVM probe. Never run it inside the player's game JVM. */
public final class VanillaSubServerBoundaryProbe {
	private static final String CLIENT_SHA = "4508d006323f24fa02876310c192d739af56516eb259000ac50f0909a68c9a2d";
	private static final String SERVER_SHA = "d052f14d7a173734fba553711e5b570162e2f2a313267ee31a21b975a679be64";
	private static final String CLIENT_MAIN = "net.minecraft.client.main.Main";
	private static final String SERVER_MAIN = "net.minecraft.server.Main";
	private static final String SHARED = "net.minecraft.SharedConstants";

	public static void main(String[] args) throws Exception {
		if (args.length != 3) {
			throw new IllegalArgumentException("Supply Loom's original 26.3 client and server JARs and the checked-in VanillaWorldPreparation.java");
		}
		Path client = trustedInput(Path.of(args[0]), CLIENT_SHA);
		Path wrapper = trustedInput(Path.of(args[1]), SERVER_SHA);
		Path scratch = Files.createTempDirectory("coworld-vanilla-boundary-");
		try (var bundle = new ZipFile(wrapper.toFile())) {
			Path server = extract(bundle, "versions", scratch).getFirst();
			List<Path> libraries = extract(bundle, "libraries", scratch);
			verifyNamespaceAndObserveBootstrap(client, server, libraries, scratch, Path.of(args[2]));
		} finally {
			List<Path> paths;
			try (var descendants = Files.walk(scratch)) {
				paths = descendants.sorted(Comparator.reverseOrder()).toList();
			}
			for (Path path : paths) Files.delete(path);
		}
	}

	private static void verifyNamespaceAndObserveBootstrap(
		Path client, Path server, List<Path> libraries, Path scratch, Path preparationSource
	) throws Exception {
		List<Path> classpath = new ArrayList<>();
		classpath.add(server);
		classpath.addAll(libraries);
		Path classes = Files.createDirectory(scratch.resolve("probe-classes"));
		String classpathOption = String.join(java.io.File.pathSeparator, classpath.stream().map(Path::toString).toList());
		if (ToolProvider.getSystemJavaCompiler().run(null, null, null, "-proc:none", "-classpath", classpathOption,
			"-d", classes.toString(), preparationSource.toString()) != 0) {
			throw new IllegalStateException("Could not compile the world preparation fixture");
		}
		List<URL> serverUrls = new ArrayList<>();
		serverUrls.add(server.toUri().toURL());
		for (Path library : libraries) serverUrls.add(library.toUri().toURL());
		serverUrls.add(classes.toUri().toURL());
		ClassLoader platform = ClassLoader.getPlatformClassLoader();
		try (var clientLoader = new URLClassLoader(new URL[]{client.toUri().toURL()}, platform);
			 var serverLoader = new URLClassLoader(serverUrls.toArray(URL[]::new), platform)) {
			assertOrigin(CLIENT_MAIN, clientLoader, client);
			assertOrigin(SERVER_MAIN, serverLoader, server);
			if (Class.forName(SHARED, false, clientLoader) == Class.forName(SHARED, false, serverLoader)
				|| serverLoader.getResource("net/minecraft/client/main/Main.class") != null) {
				throw new IllegalStateException("Dedicated and client namespaces are not separate");
			}
			try {
				Class.forName(CLIENT_MAIN, false, serverLoader);
				throw new IllegalStateException("Dedicated loader reached the client entry point");
			} catch (ClassNotFoundException expected) {
				System.out.println("PASS: distinct class identities and source JARs; no client entry class or resource in the dedicated namespace.");
			}
			observeGlobalStreams(serverLoader, scratch);
		}
	}

	private static void observeGlobalStreams(ClassLoader server, Path scratch) throws Exception {
		Thread thread = Thread.currentThread();
		ClassLoader oldContext = thread.getContextClassLoader();
		PrintStream oldOut = System.out;
		PrintStream oldErr = System.err;
		try {
			thread.setContextClassLoader(server);
			Class.forName(SHARED, true, server).getMethod("tryDetectVersion").invoke(null);
			verifyScopedStorage(server, scratch.resolve("fixture-saves"));
			verifyScopedConfiguration(server, scratch.resolve("fixture-config"));
			if (System.out != oldOut || System.err != oldErr) {
				throw new IllegalStateException("Preparing explicit storage or settings changed host output streams");
			}
			oldOut.println("PASS: explicit config was read and saved; fixture storage lock closed and reopened.");
			Class.forName("net.minecraft.server.Bootstrap", true, server).getMethod("bootStrap").invoke(null);
			if (System.out == oldOut || System.err == oldErr) {
				throw new IllegalStateException("Pinned vanilla bootstrap behavior changed; recheck the host boundary");
			}
			oldOut.println("UNSUPPORTED: vanilla registry bootstrap replaced both JVM-global output streams.");
			Class.forName("VanillaWorldPreparation", true, server).getMethod("verify", Path.class)
				.invoke(null, scratch.resolve("fixture-config/server.properties"));
			oldOut.println("PASS: built and closed a vanilla world stem with the expected three dimensions.");
			oldOut.println("No server entry point, world instance, listener, simulation, or transferred file was used.");
		} finally {
			System.setOut(oldOut);
			System.setErr(oldErr);
			thread.setContextClassLoader(oldContext);
		}
	}

	private static void verifyScopedConfiguration(ClassLoader server, Path config) throws Exception {
		Path propertiesFile = Files.createDirectory(config).resolve("server.properties");
		Files.writeString(propertiesFile, "level-name=boundary-fixture\nserver-ip=127.0.0.1\nserver-port=0\n");
		Class<?> settings = Class.forName("net.minecraft.server.dedicated.DedicatedServerSettings", true, server);
		Object instance = settings.getConstructor(Path.class).newInstance(propertiesFile);
		Object properties = settings.getMethod("getProperties").invoke(instance);
		if (!"127.0.0.1".equals(properties.getClass().getField("serverIp").get(properties))) {
			throw new IllegalStateException("Dedicated settings did not read the isolated path");
		}
		settings.getMethod("forceSave").invoke(instance);
		var saved = new java.util.Properties();
		try (var in = Files.newInputStream(propertiesFile)) {
			saved.load(in);
		}
		if (!"boundary-fixture".equals(saved.getProperty("level-name")) || saved.size() <= 3) {
			throw new IllegalStateException("Dedicated settings did not save back to the isolated path");
		}
	}

	private static void verifyScopedStorage(ClassLoader server, Path saves) throws Exception {
		Class<?> sourceType = Class.forName("net.minecraft.world.level.storage.LevelStorageSource", true, server);
		Class<?> resource = Class.forName("net.minecraft.world.level.storage.LevelResource", true, server);
		Object source = sourceType.getMethod("createDefault", Path.class).invoke(null, saves);
		var createAccess = sourceType.getMethod("createAccess", String.class);
		String fixtureId = "boundary-fixture";
		Path expected = saves.resolve(fixtureId);
		try (var access = (AutoCloseable) createAccess.invoke(source, fixtureId)) {
			Path selected = (Path) access.getClass().getMethod("getLevelPath", resource)
				.invoke(access, resource.getField("ROOT").get(null));
			if (!selected.normalize().equals(expected) || !Files.isRegularFile(expected.resolve("session.lock"))
				|| Files.exists(expected.resolve("level.dat"))) {
				throw new IllegalStateException("Storage preparation escaped its disposable boundary");
			}
		}
		try (var reopened = (AutoCloseable) createAccess.invoke(source, fixtureId)) {
			if (!fixtureId.equals(reopened.getClass().getMethod("getLevelId").invoke(reopened))) {
				throw new IllegalStateException("Storage could not be reopened at the expected fixture");
			}
		}
	}

	private static void assertOrigin(String name, ClassLoader loader, Path expected) throws Exception {
		Class<?> type = Class.forName(name, false, loader);
		Path origin = Path.of(type.getProtectionDomain().getCodeSource().getLocation().toURI()).toRealPath();
		if (type.getClassLoader() != loader || !origin.equals(expected)) {
			throw new IllegalStateException("Wrong origin for " + name);
		}
	}

	private static Path trustedInput(Path path, String pinnedHash) throws Exception {
		Path source = path.toRealPath();
		try (var in = Files.newInputStream(source)) {
			var digest = MessageDigest.getInstance("SHA-256");
			byte[] buffer = new byte[64 * 1024];
			for (int read; (read = in.read(buffer)) != -1;) digest.update(buffer, 0, read);
			if (!HexFormat.of().formatHex(digest.digest()).equals(pinnedHash)) {
				throw new IllegalArgumentException("Not the pinned official vanilla 26.3 JAR: " + source);
			}
		}
		return source;
	}

	private static List<Path> extract(ZipFile bundle, String kind, Path scratch) throws Exception {
		String manifest;
		try (var in = bundle.getInputStream(bundle.getEntry("META-INF/" + kind + ".list"))) {
			manifest = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
		}
		List<Path> paths = new ArrayList<>();
		for (String line : manifest.lines().toList()) {
			String[] entry = line.split("\t", -1);
			Path dest = Files.createTempFile(scratch, kind + "-", ".jar");
			try (var in = bundle.getInputStream(bundle.getEntry("META-INF/" + kind + "/" + entry[2]));
				 var out = Files.newOutputStream(dest)) {
				in.transferTo(out);
			}
			paths.add(trustedInput(dest, entry[0]));
		}
		return paths;
	}
}
