package gladiatorsarius.coworld.common.sync;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TokenBucketTest {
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
