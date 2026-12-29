package gladiatorsarius.coworld.common.protocol;

import gladiatorsarius.coworld.common.protocol.SyncPackets.WorldManifestEntry;
import gladiatorsarius.coworld.common.protocol.SyncPackets.WorldManifest;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class WorldManifestTest {
	private static final UUID SESSION = new UUID(0L, 1L);
	private static final UUID SERVER = new UUID(0L, 2L);
	private static final UUID WORLD = new UUID(0L, 3L);

	private static WorldManifestEntry entry(int rootKind, String path, long length, byte fill) {
		byte[] hash = new byte[SyncPackets.HASH_BYTES];
		java.util.Arrays.fill(hash, fill);
		return new WorldManifestEntry(rootKind, path, length, hash);
	}

	private static WorldManifest manifest() {
		return new WorldManifest(SESSION, SERVER, WORLD, 7L, List.of(
			entry(WorldManifest.WORLD_ROOT_WORLD, "level.dat", 128L, (byte) 1),
			entry(6, "pack.mcmeta", 64L, (byte) 2),
			entry(7, "playerdata/00000000-0000-0000-0000-000000000001.dat", 512L, (byte) 3)));
	}

	@Test
	void theWorldManifestNamesItsOwnType() {
		// A payload whose type() is not the type it is registered under can never be decoded, and a mutant that
		// returns null there would otherwise pass unnoticed.
		assertSame(WorldManifest.TYPE, manifest().type());
	}

	@Test
	void aWorldManifestSurvivesTheWire() {
		var buf = Wire.buffer();

		WorldManifest.CODEC.encode(buf, manifest());
		var received = WorldManifest.CODEC.decode(buf);

		assertEquals(SESSION, received.sessionId());
		assertEquals(SERVER, received.serverUuid());
		assertEquals(WORLD, received.worldUuid());
		assertEquals(7L, received.generation());
		assertEquals(3, received.manifest().size());
		assertArrayEquals(manifest().revisionId(), received.revisionId());
		assertEquals(0, buf.readableBytes());
	}

	@Test
	void theRevisionCoversTheGenerationAndTheEntries() {
		WorldManifest same = manifest();
		WorldManifest movedGeneration = new WorldManifest(SESSION, SERVER, WORLD, 8L, manifest().manifest());
		WorldManifest movedFile = new WorldManifest(SESSION, SERVER, WORLD, 7L, List.of(
			entry(WorldManifest.WORLD_ROOT_WORLD, "level.dat", 129L, (byte) 1),
			entry(6, "pack.mcmeta", 64L, (byte) 2),
			entry(7, "playerdata/00000000-0000-0000-0000-000000000001.dat", 512L, (byte) 3)));

		assertArrayEquals(manifest().revisionId(), same.revisionId());
		assertNotEquals(new String(manifest().revisionId(), java.nio.charset.StandardCharsets.UTF_8),
			new String(movedGeneration.revisionId(), java.nio.charset.StandardCharsets.UTF_8),
			"a moved save generation is a different manifest");
		assertNotEquals(new String(manifest().revisionId(), java.nio.charset.StandardCharsets.UTF_8),
			new String(movedFile.revisionId(), java.nio.charset.StandardCharsets.UTF_8),
			"a changed file is a different manifest");
	}

	@Test
	void carriesWorldRootsOnly() {
		Check.rejects(() -> entry(1, "coworld.jar", 1024L, (byte) 1));
		Check.rejects(() -> entry(4, "lwjgl.jar", 1024L, (byte) 1));
	}

	@Test
	void refusesARevisionThatDoesNotMatchItsEntries() {
		byte[] wrong = new byte[SyncPackets.HASH_BYTES];

		Check.rejects(() -> new WorldManifest(SESSION, SERVER, WORLD, 7L, wrong, manifest().manifest()));
	}

	@Test
	void refusesAnUnsortedOrDuplicatedManifest() {
		Check.rejects(() -> new WorldManifest(SESSION, SERVER, WORLD, 1L, List.of(
			entry(7, "playerdata/a.dat", 1L, (byte) 1),
			entry(5, "level.dat", 1L, (byte) 2))));
		Check.rejects(() -> new WorldManifest(SESSION, SERVER, WORLD, 1L, List.of(
			entry(5, "level.dat", 1L, (byte) 1),
			entry(5, "level.dat", 2L, (byte) 2))));
	}

	@Test
	void refusesAManifestBeyondTheEntryBound() {
		var entries = new java.util.ArrayList<WorldManifestEntry>();
		for (int index = 0; index <= CoWorldPackets.MAX_MANIFEST_ENTRIES; index++) {
			entries.add(entry(5, "file-" + index + ".dat", 1L, (byte) index));
		}
		Check.rejects(() -> new WorldManifest(SESSION, SERVER, WORLD, 1L, entries));
	}

	@Test
	void refusesAnEmptyManifestFromTheWire() {
		var buf = Wire.buffer();
		buf.writeUUID(SESSION).writeUUID(SERVER).writeUUID(WORLD).writeLong(1L);
		buf.writeBytes(new byte[SyncPackets.HASH_BYTES]);
		buf.writeInt(0);

		Check.rejects(() -> WorldManifest.CODEC.decode(buf));
	}
}
