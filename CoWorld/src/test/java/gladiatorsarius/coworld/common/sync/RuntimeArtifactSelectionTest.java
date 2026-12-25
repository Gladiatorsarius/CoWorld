package gladiatorsarius.coworld.common.sync;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;

import gladiatorsarius.coworld.common.protocol.SyncPackets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RuntimeArtifactSelectionTest {
	@TempDir
	Path temp;

	@Test
	void selectsTheServerJarWhoseVersionJsonMatchesTheRuntime() throws Exception {
		Path matching = jar("server.jar", "1.21.4");
		Path other = jar("other.jar", "0.9");

		assertEquals(matching, RuntimeArtifactSelection.select(List.of(other, matching), "1.21.4"));
	}

	@Test
	void refusesWhenNoJarDeclaresTheRuntimeVersion() throws Exception {
		Path other = jar("other.jar", "0.9");

		SyncFailure failure = assertThrows(SyncFailure.class,
			() -> RuntimeArtifactSelection.select(List.of(other), "1.21.4"));
		assertEquals(SyncPackets.REJECT_UNSUPPORTED, failure.reason());
	}

	@Test
	void refusesWhenSeveralJarsDeclareTheRuntimeVersion() throws Exception {
		Path first = jar("server.jar", "1.21.4");
		Path second = jar("server-copy.jar", "1.21.4");

		SyncFailure failure = assertThrows(SyncFailure.class,
			() -> RuntimeArtifactSelection.select(List.of(first, second), "1.21.4"));
		assertEquals(SyncPackets.REJECT_UNSUPPORTED, failure.reason());
	}

	@Test
	void ignoresFilesThatAreNotJars() throws Exception {
		Path plain = temp.resolve("notes.txt");
		Files.writeString(plain, "not a jar");

		SyncFailure failure = assertThrows(SyncFailure.class,
			() -> RuntimeArtifactSelection.select(List.of(plain), "1.21.4"));
		assertEquals(SyncPackets.REJECT_UNSUPPORTED, failure.reason());
	}

	@Test
	void refusesWhenTheMetadataIsUnavailable() {
		SyncFailure failure = assertThrows(SyncFailure.class,
			() -> RuntimeArtifactSelection.select(List.of(), " "));
		assertEquals(SyncPackets.REJECT_UNSUPPORTED, failure.reason());
	}

	private Path jar(String name, String version) throws Exception {
		Manifest manifest = new Manifest();
		manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
		Path path = temp.resolve(name);
		try (OutputStream out = Files.newOutputStream(path);
			 JarOutputStream jar = new JarOutputStream(out, manifest)) {
			jar.putNextEntry(new JarEntry("version.json"));
			jar.write(("{\"id\":\"" + version + "\"}").getBytes(java.nio.charset.StandardCharsets.UTF_8));
			jar.closeEntry();
			jar.putNextEntry(new JarEntry("net/minecraft/server/Main.class"));
			jar.closeEntry();
		}
		return path;
	}
}
