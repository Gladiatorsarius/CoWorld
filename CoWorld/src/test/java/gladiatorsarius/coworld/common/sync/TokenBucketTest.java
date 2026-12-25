package gladiatorsarius.coworld.common.sync;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncFilePart;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncManifest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TokenBucketTest {
	@TempDir
	Path temp;

	private final long[] clock = {0L};

	@Test
	void startsWithOneSecondOfCredit() {
		TokenBucket bucket = new TokenBucket(1000, () -> clock[0]);

		assertEquals(1000, bucket.take(5000));
	}

	@Test
	void refusesWhenExhausted() {
		TokenBucket bucket = new TokenBucket(1000, () -> clock[0]);
		bucket.take(1000);

		assertEquals(0, bucket.take(1));
	}

	@Test
	void refillsProportionallyToElapsedTime() {
		TokenBucket bucket = new TokenBucket(1000, () -> clock[0]);
		bucket.take(1000);

		clock[0] += 500_000_000L;

		assertEquals(500, bucket.take(1000));
	}

	@Test
	void capsCreditAtTheLimit() {
		TokenBucket bucket = new TokenBucket(1000, () -> clock[0]);
		bucket.take(1000);

		clock[0] += 60_000_000_000L;

		assertEquals(1000, bucket.take(5000));
	}

	@Test
	void keepsFractionalCredit() {
		TokenBucket bucket = new TokenBucket(1000, () -> clock[0]);
		bucket.take(1000);

		clock[0] += 1_000_000L;
		assertEquals(1, bucket.take(10));
		assertEquals(0, bucket.take(10));
		clock[0] += 1_000_000L;
		assertEquals(1, bucket.take(10));
	}

	@Test
	void everyProducedPartFitsOneBucketCapacity() throws Exception {
		long limit = 64;
		TokenBucket bucket = new TokenBucket(limit, () -> clock[0]);
		SelectedRoots roots = Fixtures.roots(temp.resolve("server"));
		Fixtures.write(roots.root(1).base(), "a.jar", "a".repeat(200));
		SyncManifest manifest = Fixtures.manifest(new ManifestBuilder().build(roots),
			UUID.randomUUID());
		SyncAdmission admission = new SyncAdmission(manifest.sessionId(),
			new ExecutionSource(roots), (int) limit);
		admission.begin(manifest);

		clock[0] = TimeUnit.SECONDS.toNanos(1);
		SyncFilePart part;
		while ((part = admission.nextPart()) != null) {
			assertTrue(bucket.tryTake(part.length()), "part larger than one bucket capacity");
			clock[0] += TimeUnit.SECONDS.toNanos(1);
		}
	}

	@Test
	void tryTakeGrantsTheWholeRequestOrNothing() {
		TokenBucket bucket = new TokenBucket(100, () -> clock[0]);

		assertEquals(true, bucket.tryTake(100));
		assertEquals(false, bucket.tryTake(1));
		clock[0] += 500_000_000L;
		assertEquals(false, bucket.tryTake(60));
		assertEquals(true, bucket.tryTake(50));
	}

	@Test
	void tryTakeIsUnlimitedWhenTheLimitIsZero() {
		TokenBucket bucket = new TokenBucket(0, () -> clock[0]);

		assertEquals(true, bucket.tryTake(32768));
		assertThrows(IllegalArgumentException.class, () -> bucket.tryTake(-1));
	}

	@Test
	void zeroLimitMeansNoThrottle() {
		TokenBucket bucket = new TokenBucket(0, () -> clock[0]);

		assertEquals(32768, bucket.take(32768));
		assertEquals(32768, bucket.take(32768));
	}

	@Test
	void grantsAtMostTheRequest() {
		TokenBucket bucket = new TokenBucket(1000, () -> clock[0]);

		assertEquals(10, bucket.take(10));
		assertEquals(990, bucket.credit());
	}

	@Test
	void rejectsNegativeArguments() {
		assertThrows(IllegalArgumentException.class, () -> new TokenBucket(-1, () -> clock[0]));
		TokenBucket bucket = new TokenBucket(10, () -> clock[0]);
		assertThrows(IllegalArgumentException.class, () -> bucket.take(-1));
	}

	@Test
	void ignoresNonAdvancingClock() {
		TokenBucket bucket = new TokenBucket(100, () -> clock[0]);
		bucket.take(100);

		clock[0] -= 5;

		assertEquals(0, bucket.take(1));
	}
}
