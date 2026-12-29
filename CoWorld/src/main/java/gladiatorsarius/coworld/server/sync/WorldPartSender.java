package gladiatorsarius.coworld.server.sync;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;

import gladiatorsarius.coworld.common.protocol.SyncPackets;
import gladiatorsarius.coworld.common.sync.SyncFailure;
import gladiatorsarius.coworld.common.sync.WorldHave;
import gladiatorsarius.coworld.common.sync.WorldManifest;
import gladiatorsarius.coworld.common.sync.WorldManifestEntry;
import gladiatorsarius.coworld.common.sync.WorldPartStream;

/**
 * Answers a client's have-list with the world parts it still needs.
 *
 * <p>The parts come from {@link WorldPartStream}, so a held entry and an empty entry cost nothing and everything else
 * travels in part order. One source stream is opened per entry, not per part, so a large file is read once through
 * rather than reopened for every part, and a failure part way through an entry stops the send: the client keeps what
 * it received, its next have-list names the bytes that are still missing, and the transfer resumes where it stopped
 * instead of the server pretending the entry arrived.
 *
 * <p>One answer carries at most {@code maxBytes}: a whole world read and written into packets in one call would hold
 * the server thread for as long as the world is large, and the client asks again for the rest. The answer stops at an
 * entry boundary when it can, so the common case of a world of many small files never leaves one half sent; an entry
 * too large for a whole answer cannot be finished anywhere, so it is cut at a part boundary and the next answer starts
 * at the byte count the client's have-list names for it. The have-list is a client's own claim about its disk, so an
 * index this manifest does not have, or a byte count past the entry's stored length, is refused here rather than
 * allowed to reach the plan as a crash or as a stream read past its end.
 *
 * <p>This is the send side only. It does not decide whether a session may be sent world bytes, it does not check the
 * client's have-list against what the client is actually allowed to hold, and it runs off the tick path.
 */
public final class WorldPartSender {
	/** Where an entry's bytes come from: the save itself, or a verified staging directory. */
	@FunctionalInterface
	public interface Source {
		InputStream open(WorldManifestEntry entry) throws IOException;
	}

	/** What one answer carried, and how many parts are still owed for the rest of the plan. */
	public record Sent(int parts, long bytes, int remaining) {
		public Sent {
			if (parts < 0 || bytes < 0 || remaining < 0) throw new IllegalArgumentException("negative send count");
		}
	}

	private WorldPartSender() {
	}

	/**
	 * Send every part of {@code manifest} that {@code have} does not cover.
	 *
	 * @param revisionId the world manifest revision the parts belong to, which the client checks before writing
	 * @param have what the client holds: ascending entry indexes, each with the bytes it has of that entry
	 * @param out receives each part in order
	 * @param maxPartBytes the largest part to send
	 * @param maxBytes the most this answer may carry; the rest of the plan is left for the next answer
	 * @throws IOException when a source cannot be read, in which case the send stops where it is
	 * @throws SyncFailure when the have-list names an entry this manifest does not have, or more bytes of it than it
	 * 	stores
	 */
	public static Sent send(WorldManifest manifest, byte[] revisionId, UUID sessionId, WorldHave have, Source source,
							Consumer<SyncPackets.SyncWorldPart> out, int maxPartBytes, long maxBytes)
		throws IOException, SyncFailure {
		Objects.requireNonNull(manifest, "manifest");
		Objects.requireNonNull(revisionId, "revision");
		Objects.requireNonNull(sessionId, "session");
		Objects.requireNonNull(have, "held entries");
		Objects.requireNonNull(source, "source");
		Objects.requireNonNull(out, "out");
		if (maxBytes <= 0) throw new IllegalArgumentException("invalid byte budget");

		requireHeldEntriesOf(manifest, have);
		List<WorldPartStream.Part> parts = WorldPartStream.plan(manifest, have, maxPartBytes);
		int sent = 0;
		long bytes = 0;
		int openEntry = -1;
		long streamPosition = 0;
		InputStream stream = null;
		try {
			for (WorldPartStream.Part part : parts) {
				// Always one part, so a budget smaller than a part still moves the transfer on.
				if (sent > 0 && !fitsInThisAnswer(manifest, part, openEntry, bytes, maxBytes)) break;
				if (part.entryIndex() != openEntry) {
					if (stream != null) stream.close();
					WorldManifestEntry entry = manifest.entries().get(part.entryIndex());
					stream = source.open(entry);
					openEntry = part.entryIndex();
					streamPosition = 0;
				}
				byte[] data = WorldPartStream.readFrom(stream, streamPosition, part);
				streamPosition = part.offset() + part.length();
				out.accept(new SyncPackets.SyncWorldPart(sessionId, revisionId, part.entryIndex(), part.offset(),
					manifest.entries().get(part.entryIndex()).storedLength(), data));
				sent++;
				bytes += data.length;
			}
		} finally {
			if (stream != null) stream.close();
		}
		return new Sent(sent, bytes, parts.size() - sent);
	}

	/**
	 * Whether this part still fits in what is left of the answer.
	 *
	 * <p>A part that fits always goes. A part that does not is where the answer stops, and the only question is what
	 * the next answer owes. For a part inside an entry the answer is already sending, the next answer resumes at the
	 * byte the client reports, so stopping here loses nothing but the room left. For the first part of an entry, the
	 * answer stops before the entry unless that entry could never fit a whole answer anyway: an entry that fits is sent
	 * whole by the next answer, which is why a world of many small files never leaves a file half sent, while an entry
	 * larger than the budget is cut at a part boundary and resumed by the byte count the client's next answer names.
	 */
	private static boolean fitsInThisAnswer(WorldManifest manifest, WorldPartStream.Part part, int openEntry,
											long bytes, long maxBytes) {
		long room = maxBytes - bytes;
		if (part.length() > room) return false;
		if (part.entryIndex() == openEntry) return true;
		long remaining = manifest.entries().get(part.entryIndex()).storedLength() - part.offset();
		return remaining <= room || remaining > maxBytes;
	}

	/**
	 * The have-list arrives from the client, so an index this manifest does not have, or a byte count past the entry's
	 * stored length, is a refusal and not a crash: it would otherwise reach the plan as an
	 * {@link IllegalArgumentException} on the server thread, or as a stream read past the end of the file.
	 */
	private static void requireHeldEntriesOf(WorldManifest manifest, WorldHave have) throws SyncFailure {
		Objects.requireNonNull(have, "held entries");
		for (int index : have.entryIndexes()) {
			if (index < 0 || index >= manifest.entryCount()) {
				throw SyncFailure.protocolViolation("world have-list names entry " + index + " of "
					+ manifest.entryCount());
			}
			long stored = manifest.entries().get(index).storedLength();
			if (have.bytesOf(index) > stored) {
				throw SyncFailure.protocolViolation("world have-list names " + have.bytesOf(index) + " bytes of entry "
					+ index + ", which stores " + stored);
			}
		}
	}

	/** A source over bytes already in memory, which is what a test or a staged copy holds. */
	public static Source ofBytes(java.util.Map<WorldManifestEntry, byte[]> files) {
		Objects.requireNonNull(files, "files");
		return entry -> {
			byte[] data = files.get(entry);
			if (data == null) throw new IOException("no bytes for " + entry.path());
			return new ByteArrayInputStream(data);
		};
	}
}
