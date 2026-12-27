package gladiatorsarius.coworld.common.redstone;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets.ManifestEntry;
import gladiatorsarius.coworld.common.protocol.SyncPackets.RuntimeArtifact;
import gladiatorsarius.coworld.common.sync.ExecutionRoot;
import gladiatorsarius.coworld.common.sync.ExecutionSnapshot;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ModSetIdentityTest {
	private static final String COWORLD = "coworld-0.106.0-alpha.jar";

	@Test
	void theIdentityIsAHexDigest() {
		assertEquals(ModSetIdentity.HEX_CHARS, ModSetIdentity.of(List.of(mod(COWORLD, 1_024, 1))).length());
	}

	@Test
	void theSameModsGiveTheSameIdentity() {
		assertEquals(ModSetIdentity.of(List.of(mod(COWORLD, 1_024, 1))),
			ModSetIdentity.of(List.of(mod(COWORLD, 1_024, 1))));
	}

	@Test
	void differentModBytesChangeTheIdentity() {
		assertNotEquals(ModSetIdentity.of(List.of(mod(COWORLD, 1_024, 1))),
			ModSetIdentity.of(List.of(mod(COWORLD, 1_024, 2))));
	}

	@Test
	void aDifferentStoredLengthChangesTheIdentity() {
		assertNotEquals(ModSetIdentity.of(List.of(mod(COWORLD, 1_024, 1))),
			ModSetIdentity.of(List.of(mod(COWORLD, 2_048, 1))));
	}

	@Test
	void aDifferentPathChangesTheIdentity() {
		assertNotEquals(ModSetIdentity.of(List.of(mod(COWORLD, 1_024, 1))),
			ModSetIdentity.of(List.of(mod("sodium.jar", 1_024, 1))));
	}

	@Test
	void anotherModChangesTheIdentity() {
		assertNotEquals(ModSetIdentity.of(List.of(mod(COWORLD, 1_024, 1))),
			ModSetIdentity.of(List.of(mod(COWORLD, 1_024, 1), mod("sodium.jar", 512, 3))));
	}

	@Test
	void configVersionsAndLibrariesDoNotChangeTheIdentity() {
		var modsOnly = List.of(mod(COWORLD, 1_024, 1));
		var wholeManifest = List.of(mod(COWORLD, 1_024, 1),
			entry(ExecutionRoot.CONFIG, "coworld-server.properties", 64, 4),
			entry(ExecutionRoot.VERSIONS, "26.3.json", 32, 5),
			entry(ExecutionRoot.LIBRARIES, "asm.jar", 128, 6));
		assertEquals(ModSetIdentity.of(modsOnly), ModSetIdentity.of(wholeManifest));
	}

	@Test
	void anOutOfOrderModListIsRefused() {
		assertThrows(IllegalArgumentException.class,
			() -> ModSetIdentity.of(List.of(mod("sodium.jar", 512, 3), mod(COWORLD, 1_024, 1))));
	}

	@Test
	void aDuplicatedModPathIsRefused() {
		assertThrows(IllegalArgumentException.class,
			() -> ModSetIdentity.of(List.of(mod(COWORLD, 1_024, 1), mod(COWORLD, 1_024, 2))));
	}

	@Test
	void anEmptyModSetHasItsOwnIdentity() {
		assertNotEquals(ModSetIdentity.of(List.of()), ModSetIdentity.of(List.of(mod(COWORLD, 1_024, 1))));
	}

	@Test
	void theSnapshotAccessorUsesTheManifest() {
		var manifest = List.of(mod(COWORLD, 1_024, 1));
		var artifact = new RuntimeArtifact("minecraft-server.jar", 2_048, hash(9));
		assertEquals(ModSetIdentity.of(manifest), ModSetIdentity.of(new ExecutionSnapshot(manifest, artifact, 3_072)));
	}

	@Test
	void theEncodingIsPinned() {
		assertEquals("d10722487837fc05b1f5445adffe9a42e866cb1f462d8b25068bdc3d7aedb60b",
			ModSetIdentity.of(List.of(mod(COWORLD, 1_024, 1))));
	}

	private static ManifestEntry mod(String path, long length, int seed) {
		return entry(ExecutionRoot.MODS, path, length, seed);
	}

	private static ManifestEntry entry(int rootKind, String path, long length, int seed) {
		return new ManifestEntry(rootKind, path, length, hash(seed));
	}

	private static byte[] hash(int seed) {
		byte[] bytes = new byte[ModSetIdentity.DIGEST_BYTES];
		Arrays.fill(bytes, (byte) seed);
		return bytes;
	}
}
