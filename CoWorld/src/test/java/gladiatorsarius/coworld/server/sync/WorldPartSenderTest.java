package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.common.protocol.SyncPackets;
import gladiatorsarius.coworld.common.sync.SyncFailure;
import gladiatorsarius.coworld.common.sync.WorldHave;
import gladiatorsarius.coworld.common.sync.WorldManifest;
import gladiatorsarius.coworld.common.sync.WorldManifestEntry;
import gladiatorsarius.coworld.common.sync.WorldRoot;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldPartSenderTest {
	private static final UUID SESSION = new UUID(0L, 11L);
	private static final byte[] REVISION = revision();

	private static byte[] revision() {
		byte[] bytes = new byte[SyncPackets.HASH_BYTES];
		Arrays.fill(bytes, (byte) 4);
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

	/** A have-list naming these entries in full, which is what a client that holds them answers with. */
	private static WorldHave held(WorldManifest manifest, int... indexes) {
		long[] bytes = new long[indexes.length];
		for (int position = 0; position < indexes.length; position++) {
			bytes[position] = manifest.entries().get(indexes[position]).storedLength();
		}
		return new WorldHave(indexes, bytes);
	}

	private static WorldHave noEntries() {
		return WorldHave.none();
	}

	private static WorldManifest manifest(List<WorldManifestEntry> entries) {
		long total = 0;
		for (WorldManifestEntry entry : entries) {
			total += entry.storedLength();
		}
		return new WorldManifest(List.copyOf(entries), List.of(), total);
	}

	@Test
	void sendsEveryPartOfAnEntryTheClientDoesNotHold() throws Exception {
		byte[] data = content(70);
		WorldManifestEntry entry = entry(WorldRoot.WORLD, "level.dat", data);
		List<SyncPackets.SyncWorldPart> sent = new ArrayList<>();

		var result = WorldPartSender.send(manifest(List.of(entry)), REVISION, SESSION, noEntries(),
			WorldPartSender.ofBytes(Map.of(entry, data)), sent::add, 32, Long.MAX_VALUE);

		assertEquals(3, result.parts());
		assertEquals(70L, result.bytes());
		assertEquals(List.of(0L, 32L, 64L), sent.stream().map(SyncPackets.SyncWorldPart::offset).toList());
		assertArrayEquals(data, rebuild(sent, 70));
	}

	@Test
	void everySentPartNamesTheWorldRevisionAndTheSession() throws Exception {
		byte[] data = content(10);
		WorldManifestEntry entry = entry(WorldRoot.WORLD, "level.dat", data);
		List<SyncPackets.SyncWorldPart> sent = new ArrayList<>();

		WorldPartSender.send(manifest(List.of(entry)), REVISION, SESSION, noEntries(),
			WorldPartSender.ofBytes(Map.of(entry, data)), sent::add, 32, Long.MAX_VALUE);

		assertEquals(SESSION, sent.get(0).sessionId());
		assertArrayEquals(REVISION, sent.get(0).revisionId());
		assertEquals(10L, sent.get(0).totalLength());
	}

	@Test
	void anEntryTheClientHoldsIsNotSentAtAll() throws Exception {
		byte[] first = content(8);
		byte[] second = content(12);
		WorldManifestEntry held = entry(WorldRoot.WORLD, "level.dat", first);
		WorldManifestEntry missing = entry(WorldRoot.DATAPACKS, "pack.zip", second);
		List<SyncPackets.SyncWorldPart> sent = new ArrayList<>();

		WorldManifest manifest = manifest(List.of(held, missing));
		var result = WorldPartSender.send(manifest, REVISION, SESSION, held(manifest, 0),
			WorldPartSender.ofBytes(Map.of(held, first, missing, second)), sent::add, 32, Long.MAX_VALUE);

		assertEquals(1, result.parts());
		assertEquals(1, sent.get(0).entryIndex());
		assertArrayEquals(second, sent.get(0).data());
	}

	@Test
	void aHeldManifestSendsNothing() throws Exception {
		byte[] data = content(8);
		WorldManifestEntry entry = entry(WorldRoot.WORLD, "level.dat", data);
		List<SyncPackets.SyncWorldPart> sent = new ArrayList<>();

		WorldManifest manifest = manifest(List.of(entry));
		var result = WorldPartSender.send(manifest, REVISION, SESSION, held(manifest, 0),
			WorldPartSender.ofBytes(Map.of(entry, data)), sent::add, 32, Long.MAX_VALUE);

		assertEquals(0, result.parts());
		assertEquals(0L, result.bytes());
		assertTrue(sent.isEmpty());
	}

	@Test
	void aSourceThatFailsPartWayStopsTheSendWhereItIs() throws Exception {
		byte[] first = content(40);
		byte[] second = content(40);
		WorldManifestEntry good = entry(WorldRoot.WORLD, "level.dat", first);
		WorldManifestEntry bad = entry(WorldRoot.DATAPACKS, "pack.zip", second);
		List<SyncPackets.SyncWorldPart> sent = new ArrayList<>();

		WorldPartSender.Source source = entry -> {
			if (entry.equals(bad)) throw new IOException("unreadable");
			return new java.io.ByteArrayInputStream(first);
		};

		IOException failure = assertThrows(IOException.class,
			() -> WorldPartSender.send(manifest(List.of(good, bad)), REVISION, SESSION, noEntries(), source,
				sent::add, 32, Long.MAX_VALUE));

		assertEquals("unreadable", failure.getMessage());
		assertEquals(2, sent.size(), "only the parts of the entry that could be read were sent");
		assertEquals(0, sent.get(0).entryIndex());
		assertEquals(0, sent.get(1).entryIndex());
		assertTrue(sent.stream().noneMatch(part -> part.entryIndex() == 1),
			"no part of the unreadable entry was sent");
	}

	@Test
	void oneStreamIsOpenedPerEntry() throws Exception {
		byte[] data = content(96);
		WorldManifestEntry entry = entry(WorldRoot.WORLD, "level.dat", data);
		List<Integer> opens = new ArrayList<>();
		Map<WorldManifestEntry, byte[]> files = new HashMap<>();
		files.put(entry, data);

		WorldPartSender.send(manifest(List.of(entry)), REVISION, SESSION, noEntries(), e -> {
			opens.add(1);
			return new java.io.ByteArrayInputStream(files.get(e));
		}, part -> { }, 32, Long.MAX_VALUE);

		assertEquals(1, opens.size(), "a three-part entry is opened once, not once per part");
	}

	@Test
	void everyEntryStreamIsClosedWhenTheSendMovesOn() throws Exception {
		byte[] first = content(40);
		byte[] second = content(40);
		WorldManifestEntry one = entry(WorldRoot.WORLD, "level.dat", first);
		WorldManifestEntry two = entry(WorldRoot.DATAPACKS, "pack.zip", second);
		List<TrackingStream> opened = new ArrayList<>();

		WorldPartSender.send(manifest(List.of(one, two)), REVISION, SESSION, noEntries(), e -> {
			var stream = new TrackingStream(e.equals(one) ? first : second);
			opened.add(stream);
			return stream;
		}, part -> { }, 32, Long.MAX_VALUE);

		assertEquals(List.of(1, 1), opened.stream().map(TrackingStream::closes).toList(),
			"each entry's stream is closed once, including the one the send moved on from");
	}

	@Test
	void theOpenStreamIsClosedWhenAReadFails() throws Exception {
		byte[] data = content(40);
		WorldManifestEntry entry = entry(WorldRoot.WORLD, "level.dat", data);
		var stream = new TrackingStream(data) {
			@Override
			public synchronized int read(byte[] target, int offset, int length) {
				throw new java.io.UncheckedIOException(new IOException("unreadable"));
			}
		};

		assertThrows(RuntimeException.class, () -> WorldPartSender.send(manifest(List.of(entry)), REVISION,
			SESSION, noEntries(), e -> stream, part -> { }, 32, Long.MAX_VALUE));

		assertEquals(1, stream.closes(), "a send that fails still closes the stream it had open");
	}

	private static class TrackingStream extends java.io.ByteArrayInputStream {
		private int closes;

		TrackingStream(byte[] data) {
			super(data);
		}

		@Override
		public void close() {
			closes++;
		}

		int closes() {
			return closes;
		}
	}

	@Test
	void anEntryThatIsEmptyIsSkipped() throws Exception {
		byte[] empty = new byte[0];
		WorldManifestEntry entry = entry(WorldRoot.WORLD, "empty.dat", empty);
		List<SyncPackets.SyncWorldPart> sent = new ArrayList<>();

		var result = WorldPartSender.send(manifest(List.of(entry)), REVISION, SESSION, noEntries(),
			WorldPartSender.ofBytes(Map.of(entry, empty)), sent::add, 32, Long.MAX_VALUE);

		assertEquals(0, result.parts());
		assertTrue(sent.isEmpty());
	}

	@Test
	void aHeldListThatCouldNotHaveBeenSentIsRefusedBeforeAnyBytesMove() throws Exception {
		byte[] data = content(8);
		WorldManifestEntry entry = entry(WorldRoot.WORLD, "level.dat", data);
		List<SyncPackets.SyncWorldPart> sent = new ArrayList<>();

		// The have-list comes from the client, so an index this manifest does not have is a refusal and not a crash on
		// the server thread: the answer names entry 3 of a one-entry manifest.
		SyncFailure refused = assertThrows(SyncFailure.class,
			() -> WorldPartSender.send(manifest(List.of(entry)), REVISION, SESSION,
				new WorldHave(new int[] {3}, new long[] {0L}),
				WorldPartSender.ofBytes(Map.of(entry, data)), sent::add, 32, Long.MAX_VALUE));
		assertEquals(SyncPackets.REJECT_PROTOCOL_VIOLATION, refused.reason());
		assertTrue(sent.isEmpty());
	}

	@Test
	void aHaveListThatNamesMoreBytesThanTheEntryStoresIsRefusedBeforeAnyBytesMove() throws Exception {
		// The same rule one step in: a byte count past the entry's stored length would start the next answer past the
		// end of the file, so it is a protocol violation rather than a stream that reads short.
		byte[] data = content(8);
		WorldManifestEntry entry = entry(WorldRoot.WORLD, "level.dat", data);
		List<SyncPackets.SyncWorldPart> sent = new ArrayList<>();

		SyncFailure refused = assertThrows(SyncFailure.class,
			() -> WorldPartSender.send(manifest(List.of(entry)), REVISION, SESSION,
				new WorldHave(new int[] {0}, new long[] {9L}),
				WorldPartSender.ofBytes(Map.of(entry, data)), sent::add, 32, Long.MAX_VALUE));

		assertEquals(SyncPackets.REJECT_PROTOCOL_VIOLATION, refused.reason());
		assertTrue(sent.isEmpty());
	}

	@Test
	void anAnswerThatNamesPartOfAnEntryStartsTheEntryThere() throws Exception {
		// The resume after a cut inside an entry: the client says how much of it arrived, and the answer carries the
		// rest from that byte instead of the first one the receiver would refuse.
		byte[] data = content(70);
		WorldManifestEntry entry = entry(WorldRoot.WORLD, "level.dat", data);
		List<SyncPackets.SyncWorldPart> sent = new ArrayList<>();

		var result = WorldPartSender.send(manifest(List.of(entry)), REVISION, SESSION,
			new WorldHave(new int[] {0}, new long[] {32L}),
			WorldPartSender.ofBytes(Map.of(entry, data)), sent::add, 32, Long.MAX_VALUE);

		assertEquals(2, result.parts());
		assertEquals(List.of(32L, 64L), sent.stream().map(SyncPackets.SyncWorldPart::offset).toList());
		byte[] tail = new byte[38];
		for (SyncPackets.SyncWorldPart part : sent) {
			System.arraycopy(part.data(), 0, tail, (int) part.offset() - 32, part.length());
		}
		assertArrayEquals(Arrays.copyOfRange(data, 32, 70), tail);
	}

	@Test
	void anAnswerStopsAtAnEntryBoundaryRatherThanLeaveAnEntryHalfSent() throws Exception {
		// A world of many small files is the common case: an entry that would fit a fresh answer is not started in an
		// answer that cannot finish it, so no file is left part way for nothing.
		byte[] first = content(40);
		byte[] second = content(40);
		WorldManifestEntry one = entry(WorldRoot.WORLD, "level.dat", first);
		WorldManifestEntry two = entry(WorldRoot.DATAPACKS, "pack.zip", second);
		List<SyncPackets.SyncWorldPart> sent = new ArrayList<>();

		var result = WorldPartSender.send(manifest(List.of(one, two)), REVISION, SESSION, noEntries(),
			WorldPartSender.ofBytes(Map.of(one, first, two, second)), sent::add, 32, 64);

		assertEquals(2, result.parts(), "both parts of the first entry, and none of the second");
		assertTrue(sent.stream().allMatch(part -> part.entryIndex() == 0));
		assertEquals(2, result.remaining(), "the second entry is left for the next answer, whole");
	}

	@Test
	void oneAnswerCarriesAtMostItsByteBudgetAndNamesWhatIsLeft() throws Exception {
		byte[] data = content(70);
		WorldManifestEntry entry = entry(WorldRoot.WORLD, "level.dat", data);
		List<SyncPackets.SyncWorldPart> sent = new ArrayList<>();

		var result = WorldPartSender.send(manifest(List.of(entry)), REVISION, SESSION, noEntries(),
			WorldPartSender.ofBytes(Map.of(entry, data)), sent::add, 32, 40);

		assertEquals(1, result.parts(), "a second part would carry the answer past its budget");
		assertEquals(32L, result.bytes());
		assertEquals(2, result.remaining(), "the rest of the entry is left for the next answer");
	}

	private static byte[] rebuild(List<SyncPackets.SyncWorldPart> parts, int length) {
		byte[] rebuilt = new byte[length];
		for (SyncPackets.SyncWorldPart part : parts) {
			System.arraycopy(part.data(), 0, rebuilt, (int) part.offset(), part.length());
		}
		return rebuilt;
	}

	@Test
	void theRebuiltEntryEqualsTheSourceBytes() throws Exception {
		byte[] data = content(200);
		WorldManifestEntry entry = entry(WorldRoot.WORLD, "level.dat", data);
		List<SyncPackets.SyncWorldPart> sent = new ArrayList<>();

		WorldPartSender.send(manifest(List.of(entry)), REVISION, SESSION, noEntries(),
			WorldPartSender.ofBytes(Map.of(entry, data)), sent::add, 48, Long.MAX_VALUE);

		assertArrayEquals(data, rebuild(sent, 200));
	}

	@Test
	void aMissingSourceIsAFailureNotASilentGap() throws Exception {
		WorldManifestEntry entry = entry(WorldRoot.WORLD, "level.dat", "level".getBytes(StandardCharsets.UTF_8));

		assertThrows(IOException.class,
			() -> WorldPartSender.send(manifest(List.of(entry)), REVISION, SESSION, noEntries(),
				WorldPartSender.ofBytes(Map.of()), part -> { }, 32, Long.MAX_VALUE));
	}

	@Test
	void aBudgetBelowOneIsRefused() throws Exception {
		byte[] data = content(10);
		WorldManifestEntry entry = entry(WorldRoot.WORLD, "level.dat", data);

		assertThrows(IllegalArgumentException.class, () -> WorldPartSender.send(manifest(List.of(entry)), REVISION,
			SESSION, noEntries(), WorldPartSender.ofBytes(Map.of(entry, data)), part -> { }, 32, 0L));
	}

	@Test
	void aBudgetSmallerThanOnePartStillSendsThatPart() throws Exception {
		byte[] data = content(70);
		WorldManifestEntry entry = entry(WorldRoot.WORLD, "level.dat", data);
		List<SyncPackets.SyncWorldPart> sent = new ArrayList<>();

		var result = WorldPartSender.send(manifest(List.of(entry)), REVISION, SESSION, noEntries(),
			WorldPartSender.ofBytes(Map.of(entry, data)), sent::add, 32, 10L);

		assertEquals(1, result.parts(), "a budget smaller than a part must still move the transfer on");
	}

	@Test
	void aHaveListNamingTheEntryJustPastTheEndIsRefused() throws Exception {
		byte[] data = content(10);
		WorldManifestEntry entry = entry(WorldRoot.WORLD, "level.dat", data);

		assertThrows(SyncFailure.class, () -> WorldPartSender.send(manifest(List.of(entry)), REVISION, SESSION,
			new WorldHave(new int[] {1}, new long[] {0}), WorldPartSender.ofBytes(Map.of(entry, data)),
			part -> { }, 32, Long.MAX_VALUE));
	}

	@Test
	void aSecondEntryThatExactlyFitsTheRoomIsSent() throws Exception {
		byte[] first = content(32);
		byte[] second = content(38);
		WorldManifestEntry one = entry(WorldRoot.WORLD, "level.dat", first);
		WorldManifestEntry two = entry(WorldRoot.DATAPACKS, "pack.zip", second);
		List<SyncPackets.SyncWorldPart> sent = new ArrayList<>();

		var result = WorldPartSender.send(manifest(List.of(one, two)), REVISION, SESSION, noEntries(),
			WorldPartSender.ofBytes(Map.of(one, first, two, second)), sent::add, 32, 70L);

		assertEquals(List.of(0, 1, 1), sent.stream().map(SyncPackets.SyncWorldPart::entryIndex).toList(),
			"parts sent: " + sent.size() + " result: " + result);
		assertEquals(3, result.parts(), "an entry whose stored length is exactly the room left was not sent");
	}

	@Test
	void aResumedEntryIsMeasuredFromWhereItResumes() throws Exception {
		byte[] first = content(32);
		byte[] second = content(40);
		WorldManifestEntry one = entry(WorldRoot.WORLD, "level.dat", first);
		WorldManifestEntry two = entry(WorldRoot.DATAPACKS, "pack.zip", second);
		var have = new WorldHave(new int[] {1}, new long[] {10L});
		List<SyncPackets.SyncWorldPart> sent = new ArrayList<>();

		WorldPartSender.send(manifest(List.of(one, two)), REVISION, SESSION, have,
			WorldPartSender.ofBytes(Map.of(one, first, two, second)), sent::add, 32, 70L);

		assertTrue(sent.stream().anyMatch(part -> part.entryIndex() == 1 && part.offset() == 10L),
			"an entry resumed at ten bytes was not measured from there: " + sent.size() + " parts");
	}


	@Test
	void anEntryAsLongAsTheWholeAnswerIsLeftForTheNextOne() throws Exception {
		byte[] first = content(32);
		byte[] second = content(100);
		WorldManifestEntry one = entry(WorldRoot.WORLD, "level.dat", first);
		WorldManifestEntry two = entry(WorldRoot.DATAPACKS, "pack.zip", second);
		// The second entry resumes at ten bytes, so it has ninety left: more than the fifty-eight this answer has room
		// for, and exactly the answer's whole budget, which is the boundary the sender has to treat as "not now".
		var have = new WorldHave(new int[] {1}, new long[] {10L});
		List<SyncPackets.SyncWorldPart> sent = new ArrayList<>();

		var result = WorldPartSender.send(manifest(List.of(one, two)), REVISION, SESSION, have,
			WorldPartSender.ofBytes(Map.of(one, first, two, second)), sent::add, 32, 90L);

		assertEquals(List.of(0), sent.stream().map(SyncPackets.SyncWorldPart::entryIndex).toList(),
			"an entry with ninety bytes left was started in an answer that could never carry it: " + result);
	}

}
