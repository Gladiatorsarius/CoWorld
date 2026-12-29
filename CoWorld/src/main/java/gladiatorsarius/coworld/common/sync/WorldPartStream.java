package gladiatorsarius.coworld.common.sync;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import gladiatorsarius.coworld.common.protocol.SyncPackets;

/**
 * Splits the world entries a client does not hold into the parts that carry them.
 *
 * <p>A plan is made from the manifest and the client's have-list only: entries the client already holds contribute
 * nothing, and neither do empty entries, because a client can create a zero-length file from the manifest itself and
 * a part never carries zero bytes. Everything else is cut into parts of at most the caller's size, in manifest order
 * and then in offset order, so a client that loses the connection resumes at a part boundary instead of restarting the
 * entry.
 *
 * <p>An entry the have-list names a byte count for starts there rather than at its first byte: the count is what the
 * client holds, and it is the only way an entry larger than one answer's budget can be finished over several answers.
 *
 * <p>Reading a part takes the bytes at its offset from a source stream and refuses a stream that ends early rather
 * than sending a short part as if it were whole. Nothing here decides who may be sent what, and nothing here touches
 * the tick path: the caller schedules the reads.
 */
public final class WorldPartStream {
	/** One part of one entry: where it starts in the entry and how many bytes it carries. */
	public record Part(int entryIndex, long offset, int length) {
		public Part {
			if (entryIndex < 0) throw new IllegalArgumentException("negative part entry index");
			if (offset < 0) throw new IllegalArgumentException("negative part offset");
			if (length <= 0 || length > SyncPackets.MAX_PART_BYTES) {
				throw new IllegalArgumentException("invalid part length");
			}
		}
	}

	private WorldPartStream() {
	}

	/**
	 * The parts that carry every entry of {@code manifest} the client does not already hold in full.
	 *
	 * @param have what the client holds, as {@link WorldHaveList} computes it and as its answer carries it
	 * @param maxPartBytes the largest part to plan, at most {@link SyncPackets#MAX_PART_BYTES}
	 */
	public static List<Part> plan(WorldManifest manifest, WorldHave have, int maxPartBytes) {
		Objects.requireNonNull(manifest, "manifest");
		Objects.requireNonNull(have, "held entries");
		if (maxPartBytes <= 0 || maxPartBytes > SyncPackets.MAX_PART_BYTES) {
			throw new IllegalArgumentException("invalid part size");
		}
		int previous = -1;
		for (int index : have.entryIndexes()) {
			if (index < 0 || index >= manifest.entryCount() || index <= previous) {
				throw new IllegalArgumentException("invalid held entry index");
			}
			previous = index;
		}
		List<Part> parts = new ArrayList<>();
		for (int index = 0; index < manifest.entryCount(); index++) {
			long length = manifest.entries().get(index).storedLength();
			long start = have.bytesOf(index);
			for (long offset = start; offset < length; offset += maxPartBytes) {
				parts.add(new Part(index, offset, (int) Math.min(maxPartBytes, length - offset)));
			}
		}
		return List.copyOf(parts);
	}

	/** How many bytes a plan carries, which is what it costs to send it. */
	public static long bytes(List<Part> parts) {
		Objects.requireNonNull(parts, "parts");
		long total = 0;
		for (Part part : parts) {
			total += part.length();
		}
		return total;
	}

	/**
	 * Read one part's bytes from a stream that is positioned at the part's entry.
	 *
	 * @throws IOException when the stream ends before the part does
	 */
	public static byte[] read(InputStream source, Part part) throws IOException {
		return readFrom(source, 0L, part);
	}

	/**
	 * Read one part's bytes from a stream that is positioned {@code streamPosition} bytes into the entry.
	 *
	 * <p>This is what lets one stream serve every part of an entry: the caller says where the stream already is, and
	 * only the bytes between that position and the part's offset are skipped.
	 *
	 * @throws IllegalArgumentException when the stream is already past the part's offset
	 * @throws IOException when the stream ends before the part does
	 */
	public static byte[] readFrom(InputStream source, long streamPosition, Part part) throws IOException {
		Objects.requireNonNull(source, "source");
		Objects.requireNonNull(part, "part");
		if (streamPosition < 0 || streamPosition > part.offset()) {
			throw new IllegalArgumentException("stream is not positioned before the part");
		}
		long remaining = part.offset() - streamPosition;
		while (remaining > 0) {
			long skipped = source.skip(remaining);
			if (skipped <= 0) {
				// skip may return 0 on some streams even when bytes remain, so fall back to reading one byte.
				if (source.read() < 0) {
					throw new IOException("world entry ended before part offset " + part.offset());
				}
				skipped = 1;
			}
			remaining -= skipped;
		}
		byte[] data = source.readNBytes(part.length());
		if (data.length != part.length()) {
			throw new IOException("world entry ended inside a part: wanted " + part.length() + " bytes, read "
				+ data.length);
		}
		return data;
	}
}
