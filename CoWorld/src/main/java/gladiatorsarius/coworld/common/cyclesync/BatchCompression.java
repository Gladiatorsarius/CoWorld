package gladiatorsarius.coworld.common.cyclesync;

import java.io.ByteArrayOutputStream;
import java.util.Objects;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/**
 * The compression one completed cycle's batch travels with on the loopback link.
 *
 * <p>docs/delta-sync.md makes a cycle one compressed batch per tick. The batch is deflated at the fastest level rather
 * than the smallest, because a cycle leaves the child on every completed tick: what the producer pays per tick is the
 * cost that matters, and a record body is a few dozen bytes of structured state that even the fast level shrinks.
 *
 * <p>The stream is raw deflate with no header or trailer, because the frame already carries its own tag and the link
 * already frames it. Decompression is bounded: the output never grows past {@code maxBytes}, so a small frame cannot
 * become an unbounded buffer, and a batch that would exceed it is refused rather than truncated. A stream that ends
 * early, carries trailing bytes or is not a deflate stream at all is refused whole rather than partly decoded.
 *
 * <p>Nothing here authenticates, orders or validates the batch; the caller decodes it afterwards.
 */
public final class BatchCompression {
	/** The fastest deflate level: this runs once per completed tick on the producer's thread. */
	public static final int LEVEL = Deflater.BEST_SPEED;
	private static final int CHUNK = 8 * 1024;
	// One deflater and one inflater per thread: both hold native state, and resetting one is cheaper than a new one.
	private static final ThreadLocal<Deflater> DEFLATER = ThreadLocal.withInitial(() -> new Deflater(LEVEL, true));
	private static final ThreadLocal<Inflater> INFLATER = ThreadLocal.withInitial(() -> new Inflater(true));

	private BatchCompression() {
	}

	/** The deflated form of one batch. */
	public static byte[] compress(byte[] batch) {
		Objects.requireNonNull(batch);
		Deflater deflater = DEFLATER.get();
		deflater.reset();
		deflater.setInput(batch);
		deflater.finish();
		var out = new ByteArrayOutputStream();
		byte[] chunk = new byte[CHUNK];
		while (!deflater.finished()) {
			int written = deflater.deflate(chunk);
			if (written == 0) {
				// A deflated stream can end exactly on a chunk boundary: the call that writes the last bytes fills the
				// chunk and finishes, so the next call has nothing to add and reports it here.
				if (deflater.finished()) break;
				throw new IllegalStateException("the deflater produced nothing for a finished batch");
			}
			out.write(chunk, 0, written);
		}
		return out.toByteArray();
	}

	/**
	 * The batch these bytes carry.
	 *
	 * @param maxBytes the largest batch this caller will accept; the output never grows past it
	 */
	public static byte[] decompress(byte[] compressed, int maxBytes) {
		Objects.requireNonNull(compressed);
		if (maxBytes < 1) throw new IllegalArgumentException("invalid compressed batch bound");
		Inflater inflater = INFLATER.get();
		inflater.reset();
		inflater.setInput(compressed);
		var out = new ByteArrayOutputStream();
		byte[] chunk = new byte[CHUNK];
		int total = 0;
		try {
			while (!inflater.finished()) {
				int written = inflater.inflate(chunk);
				if (written > 0) {
					total += written;
					if (total > maxBytes) throw new IllegalArgumentException("compressed batch exceeds its bound");
					out.write(chunk, 0, written);
				} else if (!inflater.finished()) {
					throw new IllegalArgumentException("truncated compressed batch");
				}
			}
			if (inflater.getRemaining() != 0) throw new IllegalArgumentException("trailing bytes after a compressed batch");
		} catch (DataFormatException malformed) {
			throw new IllegalArgumentException("not a compressed batch", malformed);
		}
		return out.toByteArray();
	}
}
