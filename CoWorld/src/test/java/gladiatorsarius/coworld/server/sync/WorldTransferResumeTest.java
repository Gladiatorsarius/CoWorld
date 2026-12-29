package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.common.protocol.SyncPackets;
import gladiatorsarius.coworld.common.sync.WorldHave;
import gladiatorsarius.coworld.common.sync.WorldManifest;
import gladiatorsarius.coworld.common.sync.WorldManifestEntry;
import gladiatorsarius.coworld.common.sync.WorldRoot;
import gladiatorsarius.coworld.common.sync.WorldTransferClient;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * One answer to a have-list carries a bounded number of bytes, and an entry larger than that bound is cut inside the
 * entry. This drives that cut through the client's own retry: the server answers, the client takes the parts and asks
 * again with what it holds now, and the transfer finishes on the byte the cut left it at.
 *
 * <p>Without the byte count the client's answer could only name entries it holds in full, so the next answer would
 * start the cut entry at its first byte, the receiver would refuse an offset it has already passed, and every rejoin
 * would repeat the same refusal. That is what these tests exist to catch.
 */
class WorldTransferResumeTest {
	private static final UUID SESSION = new UUID(0L, 31L);
	private static final byte[] REVISION = revision();

	@TempDir
	Path temp;

	private static byte[] revision() {
		byte[] bytes = new byte[SyncPackets.HASH_BYTES];
		Arrays.fill(bytes, (byte) 6);
		return bytes;
	}

	private static byte[] content(int length, int seed) {
		byte[] data = new byte[length];
		for (int i = 0; i < length; i++) {
			data[i] = (byte) ((seed + i) % 251);
		}
		return data;
	}

	private static WorldManifestEntry entry(int rootKind, String path, byte[] data) throws Exception {
		return new WorldManifestEntry(rootKind, path, data.length,
			MessageDigest.getInstance("SHA-256").digest(data));
	}

	private static WorldManifest manifest(List<WorldManifestEntry> entries) {
		long total = 0;
		for (WorldManifestEntry entry : entries) {
			total += entry.storedLength();
		}
		return new WorldManifest(List.copyOf(entries), List.of(), total);
	}

	@Test
	void anEntryCutByTheAnswerBudgetResumesAtTheByteTheClientHolds() throws Exception {
		// A world of one entry larger than a whole answer: every answer cuts inside it, and the client's repeated
		// have-list is what carries the resume.
		byte[] data = content(200, 3);
		WorldManifestEntry big = entry(WorldRoot.WORLD, "region/r.0.0.mca", data);
		WorldManifest manifest = manifest(List.of(big));
		Map<WorldManifestEntry, byte[]> files = new HashMap<>();
		files.put(big, data);
		WorldTransferClient client = new WorldTransferClient(manifest, REVISION, temp.resolve("staging"));
		Path level = temp.resolve("child").resolve("world");
		WorldHave have = client.haveList(temp.resolve("missing"));
		List<Long> answerStarts = new ArrayList<>();

		int answers = 0;
		while (!client.complete()) {
			assertTrue(answers < 20, "the transfer has to finish, not ask forever");
			List<SyncPackets.SyncWorldPart> parts = new ArrayList<>();
			WorldPartSender.send(manifest, REVISION, SESSION, have, WorldPartSender.ofBytes(files), parts::add, 32, 64);
			assertFalse(parts.isEmpty(), "an answer that carries nothing would never finish the transfer");
			answerStarts.add(parts.get(0).offset());
			for (SyncPackets.SyncWorldPart part : parts) {
				client.accept(part.entryIndex(), part.offset(), part.data());
			}
			have = client.haveNow();
			answers++;
		}

		assertEquals(List.of(0L, 64L, 128L, 192L), answerStarts,
			"each answer resumes at the byte the one before it stopped at");
		assertTrue(client.install(level));
		assertArrayEquals(data, Files.readAllBytes(level.resolve("region/r.0.0.mca")));
	}

	@Test
	void aWorldOfSmallFilesNeverLeavesOneHalfSent() throws Exception {
		// The common case: entries that fit an answer are cut at their boundaries, so a resumed answer starts at the
		// first byte of an entry rather than inside one, and no entry is ever part way on disk for nothing.
		byte[] first = content(40, 1);
		byte[] second = content(40, 2);
		byte[] third = content(40, 3);
		WorldManifestEntry one = entry(WorldRoot.WORLD, "level.dat", first);
		WorldManifestEntry two = entry(WorldRoot.DATAPACKS, "pack.zip", second);
		WorldManifestEntry three = entry(WorldRoot.PLAYERS, "player.dat", third);
		WorldManifest manifest = manifest(List.of(one, two, three));
		Map<WorldManifestEntry, byte[]> files = Map.of(one, first, two, second, three, third);
		WorldTransferClient client = new WorldTransferClient(manifest, REVISION, temp.resolve("staging"));
		Path level = temp.resolve("child").resolve("world");
		WorldHave have = client.haveList(temp.resolve("missing"));

		while (!client.complete()) {
			List<SyncPackets.SyncWorldPart> parts = new ArrayList<>();
			WorldPartSender.send(manifest, REVISION, SESSION, have, WorldPartSender.ofBytes(files), parts::add, 32, 64);
			assertEquals(0L, parts.get(0).offset(), "a resumed answer starts an entry at its first byte");
			assertEquals(0L, parts.get(parts.size() - 1).offset() % 32, "every part of a whole entry is aligned");
			for (SyncPackets.SyncWorldPart part : parts) {
				client.accept(part.entryIndex(), part.offset(), part.data());
			}
			have = client.haveNow();
		}

		assertTrue(client.install(level));
		assertArrayEquals(first, Files.readAllBytes(level.resolve("level.dat")));
		assertArrayEquals(second, Files.readAllBytes(level.resolve("datapacks/pack.zip")));
		assertArrayEquals(third, Files.readAllBytes(level.resolve("playerdata/player.dat")));
	}

	@Test
	void theSecondAnswerNamesTheBytesThatArrivedRatherThanTheEntriesThatFinished() throws Exception {
		// The answer after a cut names the cut entry with the bytes it holds, not with nothing: an answer that named
		// only finished entries would restart the entry and be refused.
		byte[] data = content(70, 5);
		WorldManifestEntry big = entry(WorldRoot.WORLD, "level.dat", data);
		WorldManifest manifest = manifest(List.of(big));
		WorldTransferClient client = new WorldTransferClient(manifest, REVISION, temp.resolve("staging"));
		WorldHave have = client.haveList(temp.resolve("missing"));

		List<SyncPackets.SyncWorldPart> first = new ArrayList<>();
		WorldPartSender.send(manifest, REVISION, SESSION, have, WorldPartSender.ofBytes(Map.of(big, data)), first::add,
			32, 32);
		for (SyncPackets.SyncWorldPart part : first) {
			client.accept(part.entryIndex(), part.offset(), part.data());
		}

		WorldHave second = client.haveNow();

		assertEquals(1, second.count());
		assertEquals(0, second.entryIndexes()[0]);
		assertEquals(32L, second.heldBytes()[0]);
		assertArrayEquals(new int[] {0}, client.missing());
	}
}
