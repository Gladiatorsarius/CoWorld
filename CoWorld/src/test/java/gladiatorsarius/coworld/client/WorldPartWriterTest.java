package gladiatorsarius.coworld.client;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import gladiatorsarius.coworld.client.log.CoWorldLog;
import gladiatorsarius.coworld.common.protocol.SyncPackets;
import gladiatorsarius.coworld.logcapture.CapturedLog;
import gladiatorsarius.coworld.common.sync.WorldManifest;
import gladiatorsarius.coworld.common.sync.WorldManifestEntry;
import gladiatorsarius.coworld.common.sync.WorldManifestWire;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The order the received world parts are written in.
 *
 * <p>A part is written at its offset, so a part applied before an earlier one does not start where the entry ends and
 * the receiver refuses it - which refuses the transfer and the launch that waits on the world. These cases drive the
 * writer with a worker the test runs itself, so "written on the worker" and "not written yet" are both observable.
 */
final class WorldPartWriterTest {
	private static final UUID SESSION = new UUID(0L, 41L);
	private static final UUID SERVER = new UUID(0L, 42L);
	private static final UUID WORLD = new UUID(0L, 43L);

	@TempDir
	Path temp;

	/** The worker's queue: the writer submits, and the test decides when a part is written. */
	private final ArrayDeque<Runnable> worker = new ArrayDeque<>();
	private final AtomicInteger progress = new AtomicInteger();
	private final WorldPartWriter writer = new WorldPartWriter(worker::add, progress::incrementAndGet);

	private static byte[] content(String text) {
		return text.getBytes(StandardCharsets.UTF_8);
	}

	private static SyncPackets.WorldManifest manifest(long generation, String... pathsAndTexts) throws Exception {
		var entries = new ArrayList<WorldManifestEntry>();
		long total = 0;
		for (int i = 0; i < pathsAndTexts.length; i += 2) {
			byte[] data = content(pathsAndTexts[i + 1]);
			int rootKind = pathsAndTexts[i].contains("pack") ? 6 : 5;
			entries.add(new WorldManifestEntry(rootKind, pathsAndTexts[i], data.length,
				MessageDigest.getInstance("SHA-256").digest(data)));
			total += data.length;
		}
		var captured = new WorldManifest(entries, List.of(), total);
		return WorldManifestWire.forSession(captured, SESSION, SERVER, WORLD, generation);
	}

	private ClientWorldTransfer transfer() {
		return new ClientWorldTransfer(temp.resolve("transfers"));
	}

	/** The staging directory one revision's parts are written into. */
	private Path staged(byte[] revision) {
		StringBuilder name = new StringBuilder(revision.length * 2);
		for (byte value : revision) {
			name.append(String.format("%02x", value));
		}
		return temp.resolve("transfers").resolve(name.toString());
	}

	private static SyncPackets.SyncWorldPart part(byte[] revision, int entry, long offset, long entryLength,
												 String text) {
		return new SyncPackets.SyncWorldPart(SESSION, revision, entry, offset, entryLength, content(text));
	}

	@Test
	void aPartIsWrittenOnTheWorkerAndNotWhereItArrived() throws Exception {
		var transfer = transfer();
		transfer.onManifest(manifest(1L, "level.dat", "abcdef"));
		byte[] revision = transfer.manifest().revisionId();

		writer.submit(transfer, part(revision, 0, 0L, 6L, "abc"));

		assertEquals(0, progress.get(), "the part is not written on the thread that received it");
		assertFalse(Files.exists(staged(revision)), "the staging directory holds nothing until the worker writes it");

		worker.forEach(Runnable::run);

		assertEquals(1, progress.get(), "a written part is progress for the launch deadline");
		assertEquals("abc", Files.readString(staged(revision).resolve("level.dat")));
	}

	@Test
	void aPartThatArrivesWhileAnEarlierOneIsQueuedIsWrittenAfterIt() throws Exception {
		var transfer = transfer();
		transfer.onManifest(manifest(1L, "level.dat", "abcdef"));
		byte[] revision = transfer.manifest().revisionId();

		// The second part arrives while the first is still queued, which is the case a part written on the receiving
		// thread loses: it starts at offset 3 of an entry that has no bytes yet, and the transfer is refused.
		writer.submit(transfer, part(revision, 0, 0L, 6L, "abc"));
		writer.submit(transfer, part(revision, 0, 3L, 6L, "def"));

		assertEquals(ClientWorldTransfer.Status.RECEIVING, transfer.status(),
			"a part still waiting for the worker is not a refused transfer");

		worker.forEach(Runnable::run);

		assertEquals(ClientWorldTransfer.Status.RECEIVING, transfer.status());
		assertTrue(transfer.complete());
		assertEquals(2, progress.get());
		assertEquals("abcdef", Files.readString(staged(revision).resolve("level.dat")),
			"the parts are written in the order they arrived");
	}

	@Test
	void aPartOfAnotherRevisionIsIgnored() throws Exception {
		var transfer = transfer();
		transfer.onManifest(manifest(1L, "level.dat", "abc"));
		byte[] other = manifest(2L, "level.dat", "abc").revisionId();

		writer.submit(transfer, part(other, 0, 0L, 3L, "abc"));
		worker.forEach(Runnable::run);

		assertEquals(ClientWorldTransfer.Status.RECEIVING, transfer.status());
		assertEquals(0, progress.get(), "a part this transfer does not take is not progress");
		assertFalse(transfer.complete());
	}

	@Test
	void aPartThatCannotBeWrittenRefusesTheTransfer() throws Exception {
		var transfer = transfer();
		transfer.onManifest(manifest(1L, "level.dat", "abcdef"));
		byte[] revision = transfer.manifest().revisionId();

		// Three bytes at offset two of a six-byte entry: a well formed part that would leave a hole in staging, so the
		// refusal has to come from the transfer, and it has to reach the launch.
		writer.submit(transfer, part(revision, 0, 2L, 6L, "cde"));
		worker.forEach(Runnable::run);

		assertEquals(ClientWorldTransfer.Status.REFUSED, transfer.status());
		assertNotNull(transfer.reason());
		assertEquals(0, progress.get(), "a part that was not written is not progress");

		// A part still queued behind the refused one finds a transfer that is no longer receiving.
		writer.submit(transfer, part(revision, 0, 0L, 6L, "abc"));
		worker.forEach(Runnable::run);

		assertEquals(ClientWorldTransfer.Status.REFUSED, transfer.status());
		assertEquals(0, progress.get());
	}

	@Test
	void aWriterHoldingExactlyTheBoundStopsTheTransferAsking() throws Exception {
		var transfer = transfer();
		transfer.onManifest(manifest(1L, "level.dat", "level"));
		byte[] revision = transfer.manifest().revisionId();
		byte[] full = new byte[SyncPackets.MAX_PART_BYTES];
		int parts = (int) (WorldPartWriter.MAX_PENDING_BYTES / SyncPackets.MAX_PART_BYTES);

		for (int queued = 0; queued < parts; queued++) {
			writer.submit(transfer, new SyncPackets.SyncWorldPart(SESSION, revision, 0, 0L, full.length, full));
		}

		assertTrue(writer.saturated(), "data held at exactly the bound already stops the transfer asking");
	}

	@Test
	void aPartTheTransferDoesNotTakeSaysWhyItWasIgnored() throws Exception {
		var transfer = transfer();
		transfer.onManifest(manifest(1L, "level.dat", "abc"));
		byte[] other = manifest(2L, "level.dat", "abc").revisionId();
		var wasDebug = CoWorldLog.isDebugEnabled();
		CoWorldLog.configure("debug");
		try (var capture = CapturedLog.attach("CoWorldClient")) {
			writer.submit(transfer, part(other, 0, 0L, 3L, "abc"));
			worker.forEach(Runnable::run);

			var lines = capture.lines().stream().map(Object::toString)
				.filter(line -> line.contains("[sync] world part ignored")).toList();
			assertEquals(1, lines.size(), "an ignored part is reported once: " + capture.lines());
			assertTrue(lines.getFirst().contains("entry=0") && lines.getFirst().contains("status=RECEIVING"),
				"the line does not say which part was ignored and why: " + lines.getFirst());
		} finally {
			if (!wasDebug) CoWorldLog.configure("info");
		}
	}

	@Test
	void thePartThatCompletesTheWorldSaysSo() throws Exception {
		var transfer = transfer();
		transfer.onManifest(manifest(1L, "level.dat", "abc"));
		byte[] revision = transfer.manifest().revisionId();
		var wasDebug = CoWorldLog.isDebugEnabled();
		CoWorldLog.configure("debug");
		try (var capture = CapturedLog.attach("CoWorldClient")) {
			writer.submit(transfer, part(revision, 0, 0L, 3L, "abc"));
			worker.forEach(Runnable::run);

			var lines = capture.lines().stream().map(Object::toString)
				.filter(line -> line.contains("[sync] world transfer complete")).toList();
			assertEquals(1, lines.size(), "the completing part is reported once: " + capture.lines());
			assertTrue(transfer.complete(), "the fixture did not complete the transfer");
		} finally {
			if (!wasDebug) CoWorldLog.configure("info");
		}
	}

	@Test
	void aPartThatCannotBeWrittenSaysWhyTheTransferWasRefused() throws Exception {
		var transfer = transfer();
		transfer.onManifest(manifest(1L, "level.dat", "abcdef"));
		byte[] revision = transfer.manifest().revisionId();
		try (var capture = CapturedLog.attach("CoWorldClient")) {
			writer.submit(transfer, part(revision, 0, 2L, 6L, "cde"));
			worker.forEach(Runnable::run);

			var lines = capture.lines().stream().map(Object::toString)
				.filter(line -> line.contains("[sync] world transfer refused")).toList();
			assertEquals(1, lines.size(), "a refused transfer is reported once: " + capture.lines());
		}
	}

	@Test
	void theWriterStopsTheTransferQueueingMoreThanItHolds() throws Exception {
		var transfer = transfer();
		transfer.onManifest(manifest(1L, "level.dat", "level"));
		byte[] revision = transfer.manifest().revisionId();
		byte[] full = new byte[SyncPackets.MAX_PART_BYTES];

		assertFalse(writer.saturated(), "an idle writer holds nothing");

		for (int queued = 0; queued < 4096 && !writer.saturated(); queued++) {
			writer.submit(transfer, new SyncPackets.SyncWorldPart(SESSION, revision, 0, 0L, full.length, full));
		}
		assertTrue(writer.saturated(), "the writer says when the transfer should ask the server for no more");

		worker.forEach(Runnable::run);

		assertFalse(writer.saturated(), "what the worker has written is no longer held");
	}
}
