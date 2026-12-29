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
import gladiatorsarius.coworld.common.sync.WorldManifest;
import gladiatorsarius.coworld.common.sync.WorldManifestEntry;
import gladiatorsarius.coworld.common.sync.WorldPartStream;

/**
 * Answers a client's have-list with the world parts it still needs.
 *
 * <p>The parts come from {@link WorldPartStream}, so a held entry and an empty entry cost nothing and everything else
 * travels in part order. One source stream is opened per entry, not per part, so a large file is read once through
 * rather than reopened for every part, and a failure part way through an entry stops the send: the client keeps what
 * it received, its next have-list names only what is still missing, and the transfer resumes at an entry boundary
 * instead of the server pretending the entry arrived.
 *
 * <p>One answer carries at most {@code maxBytes}: a whole world read and written into packets in one call would hold
 * the server thread for as long as the world is large, and the client asks again for the rest. The have-list is a
 * client's own claim about its disk, so an index this manifest does not have is refused here rather than allowed to
 * reach the plan as a crash.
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
	 * Send every part of {@code manifest} that {@code held} does not cover.
	 *
	 * @param revisionId the world manifest revision the parts belong to, which the client checks before writing
	 * @param held ascending entry indexes the client already holds, as its have-list carries them
	 * @param out receives each part in order
	 * @param maxPartBytes the largest part to send
	 * @param maxBytes the most this answer may carry; the rest of the plan is left for the next answer
	 * @throws IOException when a source cannot be read, in which case the send stops where it is
	 * @throws SyncFailure when the have-list names an entry this manifest does not have
	 */
	public static Sent send(WorldManifest manifest, byte[] revisionId, UUID sessionId, int[] held, Source source,
							Consumer<SyncPackets.SyncWorldPart> out, int maxPartBytes, long maxBytes)
		throws IOException, SyncFailure {
		Objects.requireNonNull(manifest, "manifest");
		Objects.requireNonNull(revisionId, "revision");
		Objects.requireNonNull(sessionId, "session");
		Objects.requireNonNull(source, "source");
		Objects.requireNonNull(out, "out");
		if (maxBytes <= 0) throw new IllegalArgumentException("invalid byte budget");

		requireHeldEntriesOf(manifest, held);
		List<WorldPartStream.Part> parts = WorldPartStream.plan(manifest, held, maxPartBytes);
		int sent = 0;
		long bytes = 0;
		int openEntry = -1;
		long streamPosition = 0;
		InputStream stream = null;
		try {
			for (WorldPartStream.Part part : parts) {
				// Always one part, so a budget smaller than a part still moves the transfer on.
				if (sent > 0 && bytes + part.length() > maxBytes) break;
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
	 * The have-list arrives from the client, so an index this manifest does not have is a refusal and not a crash:
	 * it would otherwise reach the plan as an {@link IllegalArgumentException} on the server thread.
	 */
	private static void requireHeldEntriesOf(WorldManifest manifest, int[] held) throws SyncFailure {
		Objects.requireNonNull(held, "held entries");
		int previous = -1;
		for (int index : held) {
			if (index < 0 || index >= manifest.entryCount() || index <= previous) {
				throw SyncFailure.protocolViolation("world have-list names entry " + index + " of "
					+ manifest.entryCount());
			}
			previous = index;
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
