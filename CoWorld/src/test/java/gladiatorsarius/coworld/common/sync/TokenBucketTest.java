package gladiatorsarius.coworld.common.sync;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncFilePart;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncManifest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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

	@Test
	void reportsTheLimitItWasGiven() {
		assertEquals(100, new TokenBucket(100, () -> clock[0]).limit());
	}

	/** Asking for nothing is a request the bucket can always answer, not an invalid one. */
	@Test
	void acceptsARequestForNothing() {
		assertEquals(0, new TokenBucket(100, () -> clock[0]).take(0));
	}

	/** A request that exactly fills the credit is granted: the limit is what the bucket may spend, not less. */
	@Test
	void takesTheWholeCreditInOneRequest() {
		var bucket = new TokenBucket(100, () -> clock[0]);

		assertEquals(100, bucket.take(100));
		assertFalse(bucket.tryTake(1));
	}

	@Test
	void grantsAWholeRequestOnlyWhenTheCreditCoversIt() {
		var bucket = new TokenBucket(100, () -> clock[0]);
		assertTrue(bucket.tryTake(100));
		assertFalse(bucket.tryTake(1));

		var smaller = new TokenBucket(100, () -> clock[0]);
		assertTrue(smaller.tryTake(60));
		assertTrue(smaller.tryTake(40));
	}

	/** A refund of nothing is a refund: the bucket takes it without touching the balance or the clock. */
	@Test
	void refundingNothingLeavesTheBalanceAlone() {
		var bucket = new TokenBucket(100, () -> clock[0]);
		bucket.take(50);
		clock[0] += 1_000_000_000L;

		bucket.refund(0);

		assertEquals(50d, bucket.credit());
	}

	@Test
	void refundsWhatWasTakenButNotSpent() {
		var bucket = new TokenBucket(100, () -> clock[0]);
		bucket.take(50);

		bucket.refund(30);

		assertEquals(80d, bucket.credit());
	}

	/** One second of allowance is all the bucket holds, so a refund cannot push it over the limit. */
	@Test
	void refusesToRefillPastTheLimit() {
		var bucket = new TokenBucket(100, () -> clock[0]);
		bucket.take(50);

		bucket.refund(500);

		assertEquals(100d, bucket.credit());
	}

	/** A refund refills first: the balance it gives bytes back to is the one the clock has already grown. */
	@Test
	void refundsOntoTheCreditTheClockHasGrown() {
		var bucket = new TokenBucket(1000, () -> clock[0]);
		bucket.take(1000);
		clock[0] += 1_000_000_000L;

		bucket.refund(10);

		assertEquals(1000d, bucket.credit());
	}

	@Test
	void aZeroRequestIsGrantedWithoutRefusal() {
		TokenBucket bucket = new TokenBucket(10, () -> clock[0]);

		assertEquals(0, bucket.take(0), "a zero request was refused instead of granted as nothing");
		assertTrue(bucket.tryTake(0), "a zero request was refused instead of granted as nothing");
	}

	@Test
	void reportsItsLimit() {
		assertEquals(42, new TokenBucket(42, () -> clock[0]).limit());
	}

	@Test
	void refundRefusesANegativeAmountAndIgnoresAnEmptyOne() {
		TokenBucket bucket = new TokenBucket(10, () -> clock[0]);
		assertThrows(IllegalArgumentException.class, () -> bucket.refund(-1));
		assertEquals(10, bucket.take(10));
		bucket.refund(0);
		assertEquals(0, bucket.take(1), "an empty refund handed out credit it did not hold");
	}

	@Test
	void refundOnAnUnlimitedBucketChangesNothing() {
		TokenBucket bucket = new TokenBucket(0, () -> clock[0]);

		bucket.refund(100);

		assertEquals(0, bucket.limit());
		assertEquals(1, bucket.take(1));
	}
}
