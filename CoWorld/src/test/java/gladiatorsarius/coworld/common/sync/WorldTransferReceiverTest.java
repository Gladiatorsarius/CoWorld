package gladiatorsarius.coworld.common.sync;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldTransferReceiverTest {
	@TempDir
	Path temp;

	private static byte[] revision() {
		byte[] bytes = new byte[32];
		Arrays.fill(bytes, (byte) 6);
		return bytes;
	}

	private static byte[] content(int length) {
		byte[] data = new byte[length];
		for (int i = 0; i < length; i++) {
			data[i] = (byte) ('a' + (i % 26));
		}
		return data;
	}

	private static WorldManifestEntry entry(int rootKind, String path, byte[] data) throws Exception {
		return new WorldManifestEntry(rootKind, path, data.length,
			MessageDigest.getInstance("SHA-256").digest(data));
	}

	private static WorldManifest manifest(WorldManifestEntry... entries) {
		long total = 0;
		for (WorldManifestEntry entry : entries) {
			total += entry.storedLength();
		}
		return new WorldManifest(List.of(entries), List.of(), total);
	}

	@Test
	void partsInOrderCompleteTheEntryAndVerify() throws Exception {
		byte[] data = content(70);
		WorldManifestEntry entry = entry(WorldRoot.WORLD, "level.dat", data);
		try (WorldTransferReceiver receiver = new WorldTransferReceiver(manifest(entry), revision(),
			temp.resolve("staging"))) {
			assertFalse(receiver.complete());

			receiver.accept(0, 0L, Arrays.copyOfRange(data, 0, 32));
			receiver.accept(0, 32L, Arrays.copyOfRange(data, 32, 64));
			receiver.accept(0, 64L, Arrays.copyOfRange(data, 64, 70));

			assertTrue(receiver.complete());
			assertArrayEquals(new int[0], receiver.missing());
			receiver.verify();
			assertArrayEquals(data, Files.readAllBytes(receiver.directory().resolve("level.dat")));
		}
	}

	@Test
	void aMissingEntryIsNamedUntilItArrives() throws Exception {
		byte[] first = content(4);
		byte[] second = content(6);
		WorldManifestEntry one = entry(WorldRoot.WORLD, "level.dat", first);
		WorldManifestEntry two = entry(WorldRoot.DATAPACKS, "pack.zip", second);
		try (WorldTransferReceiver receiver = new WorldTransferReceiver(manifest(one, two), revision(),
			temp.resolve("staging"))) {
			receiver.accept(1, 0L, second);

			assertArrayEquals(new int[] {0}, receiver.missing());
			assertFalse(receiver.complete());

			receiver.accept(0, 0L, first);

			assertTrue(receiver.complete());
			receiver.verify();
			assertArrayEquals(second, Files.readAllBytes(receiver.directory().resolve("datapacks/pack.zip")));
		}
	}

	@Test
	void aPartThatDoesNotStartWhereTheEntryEndsIsRefused() throws Exception {
		byte[] data = content(40);
		WorldManifestEntry entry = entry(WorldRoot.WORLD, "level.dat", data);
		try (WorldTransferReceiver receiver = new WorldTransferReceiver(manifest(entry), revision(),
			temp.resolve("staging"))) {
			receiver.accept(0, 0L, Arrays.copyOfRange(data, 0, 8));

			SyncFailure failure = assertThrows(SyncFailure.class,
				() -> receiver.accept(0, 16L, Arrays.copyOfRange(data, 16, 24)));
			assertTrue(failure.getMessage().contains("starts at 16"), failure.getMessage());
			assertArrayEquals(new int[] {0}, receiver.missing());
		}
	}

	@Test
	void aPartForAnEntryTheManifestDoesNotHaveIsRefused() throws Exception {
		WorldManifestEntry entry = entry(WorldRoot.WORLD, "level.dat", content(4));
		try (WorldTransferReceiver receiver = new WorldTransferReceiver(manifest(entry), revision(),
			temp.resolve("staging"))) {
			assertThrows(SyncFailure.class, () -> receiver.accept(1, 0L, content(4)));
		}
	}

	@Test
	void aPartThatOverrunsTheRecordedLengthIsRefused() throws Exception {
		byte[] data = content(8);
		WorldManifestEntry entry = entry(WorldRoot.WORLD, "level.dat", data);
		try (WorldTransferReceiver receiver = new WorldTransferReceiver(manifest(entry), revision(),
			temp.resolve("staging"))) {
			SyncFailure failure = assertThrows(SyncFailure.class,
				() -> receiver.accept(0, 0L, content(9)));
			assertTrue(failure.getMessage().contains("overruns"), failure.getMessage());
		}
	}

	@Test
	void aPartThatCarriesNoBytesIsRefused() throws Exception {
		WorldManifestEntry entry = entry(WorldRoot.WORLD, "level.dat", content(8));
		try (WorldTransferReceiver receiver = new WorldTransferReceiver(manifest(entry), revision(),
			temp.resolve("staging"))) {
			assertThrows(SyncFailure.class, () -> receiver.accept(0, 0L, new byte[0]));
		}
	}

	@Test
	void verifyRefusesAnEntryWhoseBytesDoNotMatchItsHash() throws Exception {
		byte[] data = content(8);
		WorldManifestEntry entry = entry(WorldRoot.WORLD, "level.dat", data);
		try (WorldTransferReceiver receiver = new WorldTransferReceiver(manifest(entry), revision(),
			temp.resolve("staging"))) {
			byte[] substituted = content(8);
			substituted[0] = 'z';
			receiver.accept(0, 0L, substituted);

			assertTrue(receiver.complete(), "the bytes are all here, which is why verify is the step that decides");
			SyncFailure failure = assertThrows(SyncFailure.class, receiver::verify);
			assertTrue(failure.getMessage().contains("does not match its hash"), failure.getMessage());
		}
	}

	@Test
	void verifyRefusesAStagingThatIsNotComplete() throws Exception {
		byte[] data = content(8);
		WorldManifestEntry entry = entry(WorldRoot.WORLD, "level.dat", data);
		try (WorldTransferReceiver receiver = new WorldTransferReceiver(manifest(entry), revision(),
			temp.resolve("staging"))) {
			receiver.accept(0, 0L, Arrays.copyOfRange(data, 0, 4));

			SyncFailure failure = assertThrows(SyncFailure.class, receiver::verify);
			assertTrue(failure.getMessage().contains("missing 1 entries"), failure.getMessage());
		}
	}

	@Test
	void anEmptyEntryIsCompleteWithoutAPart() throws Exception {
		WorldManifestEntry entry = entry(WorldRoot.WORLD, "empty.dat", new byte[0]);
		try (WorldTransferReceiver receiver = new WorldTransferReceiver(manifest(entry), revision(),
			temp.resolve("staging"))) {
			assertTrue(receiver.complete());
			receiver.verify();
			assertEquals(0L, Files.size(receiver.directory().resolve("empty.dat")));
		}
	}

	@Test
	void aStagingDirectoryWithSomethingInItIsRefused() throws Exception {
		Path staging = Files.createDirectories(temp.resolve("staging"));
		Files.writeString(staging.resolve("leftover.dat"), "leftover", StandardCharsets.UTF_8);

		assertThrows(IOException.class, () -> new WorldTransferReceiver(
			manifest(entry(WorldRoot.WORLD, "level.dat", content(4))), revision(), staging));
	}

	@Test
	void aClosedReceiverTakesNoMoreParts() throws Exception {
		WorldManifestEntry entry = entry(WorldRoot.WORLD, "level.dat", content(4));
		WorldTransferReceiver receiver = new WorldTransferReceiver(manifest(entry), revision(),
			temp.resolve("staging"));
		receiver.close();

		assertThrows(SyncFailure.class, () -> receiver.accept(0, 0L, content(4)));
	}

	@Test
	void theRevisionIsKeptAndHandedBackByValue() throws Exception {
		WorldManifestEntry entry = entry(WorldRoot.WORLD, "level.dat", content(4));
		try (WorldTransferReceiver receiver = new WorldTransferReceiver(manifest(entry), revision(),
			temp.resolve("staging"))) {
			byte[] given = revision();
			given[0] = 0;
			assertArrayEquals(revision(), receiver.revisionId(), "a caller's later change must not move the revision");
		}
	}

	@Test
	void theManifestIsHandedBackAsItWasGiven() throws Exception {
		WorldManifestEntry entry = entry(WorldRoot.WORLD, "level.dat", content(4));
		WorldManifest manifest = manifest(entry);
		try (WorldTransferReceiver receiver = new WorldTransferReceiver(manifest, revision(),
			temp.resolve("staging"))) {
			assertSame(manifest, receiver.manifest(), "the receiver has to answer with the manifest it was given");
		}
	}

	@Test
	void anEntryIsHeldOnlyWhenEveryRecordedByteIsHere() throws Exception {
		byte[] data = content(10);
		WorldManifestEntry entry = entry(WorldRoot.WORLD, "level.dat", data);
		try (WorldTransferReceiver receiver = new WorldTransferReceiver(manifest(entry), revision(),
			temp.resolve("staging"))) {
			assertFalse(receiver.holds(0));

			receiver.accept(0, 0L, data);

			assertTrue(receiver.holds(0), "the last byte is what makes the entry held");
			assertFalse(receiver.holds(-1));
			assertFalse(receiver.holds(1));
			assertEquals(0L, receiver.received(1), "an entry this manifest does not have holds no bytes");
		}
	}

	@Test
	void aHeldListThatRepeatsAnIndexOrOverrunsTheManifestIsRefused() throws Exception {
		byte[] data = content(4);
		WorldManifestEntry entry = entry(WorldRoot.WORLD, "level.dat", data);
		try (WorldTransferReceiver receiver = new WorldTransferReceiver(manifest(entry), revision(),
			temp.resolve("staging"))) {
			assertThrows(SyncFailure.class, () -> receiver.verify(new int[] {0, 0}));
			assertThrows(SyncFailure.class, () -> receiver.verify(new int[] {1}));
			assertThrows(SyncFailure.class, () -> receiver.verify(new int[] {-1}));
		}
	}

	@Test
	void aClosedReceiverRefusesToVerify() throws Exception {
		byte[] data = content(4);
		WorldManifestEntry entry = entry(WorldRoot.WORLD, "level.dat", data);
		WorldTransferReceiver receiver = new WorldTransferReceiver(manifest(entry), revision(),
			temp.resolve("staging"));
		receiver.accept(0, 0L, data);
		receiver.close();

		SyncFailure failure = assertThrows(SyncFailure.class, () -> receiver.verify(new int[0]));
		assertTrue(failure.getMessage().contains("closed"), failure.getMessage());
	}

	@Test
	void theRefusalNamesTheFirstMissingEntryNotTheLast() throws Exception {
		WorldManifestEntry first = entry(WorldRoot.WORLD, "level.dat", content(4));
		WorldManifestEntry second = entry(WorldRoot.PLAYERS, "player.dat", content(6));
		try (WorldTransferReceiver receiver = new WorldTransferReceiver(manifest(first, second), revision(),
			temp.resolve("staging"))) {
			SyncFailure failure = assertThrows(SyncFailure.class, () -> receiver.verify(new int[0]));

			assertTrue(failure.getMessage().contains("level.dat"), failure.getMessage());
			assertFalse(failure.getMessage().contains("player.dat"), failure.getMessage());
		}
	}
}
