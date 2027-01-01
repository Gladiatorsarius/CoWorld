package gladiatorsarius.coworld.common.cyclesync;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

class BatchCompressionTest {
	@Test
	void roundTripsABatch() {
		var batch = new byte[4096];
		new Random(11L).nextBytes(batch);

		assertArrayEquals(batch, BatchCompression.decompress(BatchCompression.compress(batch), 8192));
	}

	@Test
	void roundTripsAnEmptyBatch() {
		assertArrayEquals(new byte[0], BatchCompression.decompress(BatchCompression.compress(new byte[0]), 16));
	}

	@Test
	void aStructuredBatchComesOutSmaller() {
		// A record body is a slot, two state names and a hex digest, repeated: the shape a cycle actually carries.
		var batch = new StringBuilder();
		for (int index = 0; index < 64; index++) {
			batch.append("minecraft:overworld/").append(index).append("/0/minecraft:stone/minecraft:andesite/")
				.append("a".repeat(64));
		}

		var compressed = BatchCompression.compress(batch.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));

		assertTrue(compressed.length * 2 < batch.length(),
			"a record batch has to shrink by more than half: " + compressed.length + " of " + batch.length());
	}

	@Test
	void aBatchThatExpandsPastItsBoundIsRefused() {
		var batch = new byte[8192];
		new Random(3L).nextBytes(batch);

		assertThrows(IllegalArgumentException.class,
			() -> BatchCompression.decompress(BatchCompression.compress(batch), 4096));
	}

	@Test
	void trailingBytesAreRefused() {
		var compressed = BatchCompression.compress(new byte[] {1, 2, 3});
		var padded = Arrays.copyOf(compressed, compressed.length + 1);

		assertThrows(IllegalArgumentException.class, () -> BatchCompression.decompress(padded, 16));
	}

	@Test
	void aStreamThatIsNotABatchIsRefused() {
		assertThrows(IllegalArgumentException.class,
			() -> BatchCompression.decompress(new byte[] {(byte) 0xFF, (byte) 0xFF, (byte) 0xFF}, 16));
	}

	@Test
	void aTruncatedStreamIsRefused() {
		var compressed = BatchCompression.compress(new byte[1024]);
		var cut = Arrays.copyOf(compressed, compressed.length / 2);

		assertThrows(IllegalArgumentException.class, () -> BatchCompression.decompress(cut, 4096));
	}

	@Test
	void theLevelIsTheFastOne() {
		assertEquals(java.util.zip.Deflater.BEST_SPEED, BatchCompression.LEVEL);
	}

	@Test
	void aBoundOfOneAllowsAOneByteBatch() {
		var compressed = BatchCompression.compress(new byte[] {7});

		assertArrayEquals(new byte[] {7}, BatchCompression.decompress(compressed, 1));
		assertThrows(IllegalArgumentException.class, () -> BatchCompression.decompress(compressed, 0));
	}

	@Test
	void aBatchThatDeflatesToExactlyOneChunkComesBackWhole() {
		// A stream that ends exactly on the chunk boundary leaves the next call with nothing to write, which used to
		// be read as a broken deflater. One size in this range lands on the boundary; the search finds it rather than
		// hard-coding a size that a different zlib could move.
		for (int length = 8_000; length < 8_200; length++) {
			var batch = new byte[length];
			new Random(13L).nextBytes(batch);
			var compressed = BatchCompression.compress(batch);
			if (compressed.length != 8 * 1024) continue;

			assertArrayEquals(batch, BatchCompression.decompress(compressed, 8 * 1024));
			return;
		}
		fail("no batch in the searched range deflated to exactly one chunk");
	}
}
