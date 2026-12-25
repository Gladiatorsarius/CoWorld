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

/** Manual, disposable JVM probe. Never run it inside the player's game JVM. */
public final class VanillaSubServerBoundaryProbe {
	private static final String CLIENT_SHA = "4508d006323f24fa02876310c192d739af56516eb259000ac50f0909a68c9a2d";
	private static final String SERVER_SHA = "d052f14d7a173734fba553711e5b570162e2f2a313267ee31a21b975a679be64";
	private static final String CLIENT_MAIN = "net.minecraft.client.main.Main";
	private static final String SERVER_MAIN = "net.minecraft.server.Main";
	private static final String SHARED = "net.minecraft.SharedConstants";

	public static void main(String[] args) throws Exception {
		if (args.length != 2) {
			throw new IllegalArgumentException("Supply Loom's official 26.3 minecraft-client.jar and minecraft-server.jar");
		}
		Path client = trustedInput(Path.of(args[0]), CLIENT_SHA);
		Path wrapper = trustedInput(Path.of(args[1]), SERVER_SHA);
		Path scratch = Files.createTempDirectory("coworld-vanilla-boundary-");
		try (var bundle = new ZipFile(wrapper.toFile())) {
			Path server = extract(bundle, "versions", scratch).getFirst();
			List<Path> libraries = extract(bundle, "libraries", scratch);
			verifyNamespaceAndObserveBootstrap(client, server, libraries);
		} finally {
			List<Path> paths;
			try (var descendants = Files.walk(scratch)) {
				paths = descendants.sorted(Comparator.reverseOrder()).toList();
			}
			for (Path path : paths) Files.delete(path);
		}
	}

	private static void verifyNamespaceAndObserveBootstrap(Path client, Path server, List<Path> libraries)
		throws Exception {
		List<URL> serverUrls = new ArrayList<>();
		serverUrls.add(server.toUri().toURL());
		for (Path library : libraries) serverUrls.add(library.toUri().toURL());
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
			observeGlobalStreams(serverLoader);
		}
	}

	private static void observeGlobalStreams(ClassLoader server) throws Exception {
		Thread thread = Thread.currentThread();
		ClassLoader oldContext = thread.getContextClassLoader();
		PrintStream oldOut = System.out;
		PrintStream oldErr = System.err;
		try {
			thread.setContextClassLoader(server);
			Class.forName(SHARED, true, server).getMethod("tryDetectVersion").invoke(null);
			Class.forName("net.minecraft.server.Bootstrap", true, server).getMethod("bootStrap").invoke(null);
			if (System.out == oldOut || System.err == oldErr) {
				throw new IllegalStateException("Pinned vanilla bootstrap behavior changed; recheck the host boundary");
			}
			oldOut.println("UNSUPPORTED: vanilla registry bootstrap replaced both JVM-global output streams.");
			oldOut.println("No server entry point, world, listener, simulation, or transferred file was used.");
		} finally {
			System.setOut(oldOut);
			System.setErr(oldErr);
			thread.setContextClassLoader(oldContext);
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
