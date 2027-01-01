package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.common.protocol.SnapshotPackets;
import gladiatorsarius.coworld.common.protocol.SnapshotParts;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import gladiatorsarius.coworld.common.sync.TokenBucket;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SessionSnapshotPartsTest {
	private static final Identifier DIMENSION = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final UUID SESSION = new UUID(0L, 51L);
	private static final long UNLIMITED = 0L;

	private static SnapshotPackets.Snapshot snapshot(int size) {
		return new SnapshotPackets.Snapshot(SESSION, DIMENSION, 1, 2, 100L, 0L, 0L, new byte[size]);
	}

	@Test
	void aSmallSnapshotQueuesAsOnePart() {
		var parts = new SessionSnapshotParts();

		assertTrue(parts.enqueue(SESSION, snapshot(64), UNLIMITED));

		assertEquals(1, parts.queued(SESSION));
		assertEquals(1, parts.next(SESSION).total());
	}

	@Test
	void aLargeSnapshotQueuesAsSeveralParts() {
		var parts = new SessionSnapshotParts();

		assertTrue(parts.enqueue(SESSION, snapshot(70_000), UNLIMITED));

		assertEquals(3, parts.queued(SESSION));
		assertEquals(0, parts.next(SESSION).index());
	}

	@Test
	void thePartSizeFollowsTheSessionLimit() {
		var parts = new SessionSnapshotParts();
		long limit = SnapshotParts.headerBytes() + 1024L;

		assertTrue(parts.enqueue(SESSION, snapshot(4096), limit));

		assertEquals(4, parts.queued(SESSION));
		assertEquals(1024, parts.next(SESSION).part().length);
	}

	@Test
	void aLimitThatCannotPayForOnePartRefusesTheSnapshot() {
		var parts = new SessionSnapshotParts();

		assertFalse(parts.enqueue(SESSION, snapshot(64), SnapshotParts.headerBytes()));

		assertFalse(parts.pending(SESSION));
		assertEquals(0, parts.sessionCount());
	}

	@Test
	void sendingAPartMovesToTheNextOne() {
		var parts = new SessionSnapshotParts();
		parts.enqueue(SESSION, snapshot(70_000), UNLIMITED);

		var first = parts.next(SESSION);
		parts.sent(SESSION);

		assertEquals(1, parts.next(SESSION).index());
		assertEquals(first.snapshotId(), parts.next(SESSION).snapshotId());
	}

	@Test
	void theLastPartClearsTheQueue() {
		var parts = new SessionSnapshotParts();
		parts.enqueue(SESSION, snapshot(64), UNLIMITED);

		parts.sent(SESSION);

		assertNull(parts.next(SESSION));
		assertFalse(parts.pending(SESSION));
		assertEquals(0, parts.sessionCount());
	}

	@Test
	void aNewerSnapshotReplacesOneThatHasNotFinished() {
		var parts = new SessionSnapshotParts();
		parts.enqueue(SESSION, snapshot(70_000), UNLIMITED);
		var older = parts.next(SESSION).snapshotId();

		parts.enqueue(SESSION, snapshot(64), UNLIMITED);

		assertEquals(1, parts.queued(SESSION));
		assertTrue(parts.next(SESSION).snapshotId() != older);
	}

	@Test
	void droppingASessionClearsItsQueue() {
		var parts = new SessionSnapshotParts();
		parts.enqueue(SESSION, snapshot(70_000), UNLIMITED);

		assertTrue(parts.drop(SESSION));
		assertFalse(parts.drop(SESSION));
		assertEquals(0, parts.sessionCount());
	}

	@Test
	void refusesToWorkWithoutItsInputs() {
		var parts = new SessionSnapshotParts();
		assertThrows(NullPointerException.class, () -> parts.enqueue(null, snapshot(64), UNLIMITED));
		assertThrows(NullPointerException.class, () -> parts.enqueue(SESSION, null, UNLIMITED));
		assertThrows(NullPointerException.class, () -> parts.next(null));
		assertThrows(NullPointerException.class, () -> parts.sent(null));
		assertThrows(NullPointerException.class, () -> parts.drop(null));
		assertNotNull(parts);
	}

	@Test
	void aLimitThatPaysForExactlyOneByteIsAccepted() {
		var parts = new SessionSnapshotParts();

		assertTrue(parts.enqueue(SESSION, snapshot(8), SnapshotParts.headerBytes() + 1L));

		assertEquals(8, parts.queued(SESSION));
		assertEquals(1, parts.next(SESSION).part().length);
	}

	@Test
	void snapshotIdsIncreaseSoAnOlderPartCannotPassForANewerOne() {
		var parts = new SessionSnapshotParts();
		parts.enqueue(SESSION, snapshot(64), UNLIMITED);
		long first = parts.next(SESSION).snapshotId();

		parts.enqueue(SESSION, snapshot(64), UNLIMITED);
		long second = parts.next(SESSION).snapshotId();

		assertTrue(second > first);
		assertTrue(first > 0L);
	}

	@Test
	void aQueuedSnapshotCountsItsSession() {
		var parts = new SessionSnapshotParts();

		parts.enqueue(SESSION, snapshot(64), UNLIMITED);

		assertEquals(1, parts.sessionCount());
	}

	@Test
	void drainsEveryPartTheBucketsCreditPaysFor() {
		var parts = new SessionSnapshotParts();
		parts.enqueue(SESSION, snapshot(200_000), 100_000L);
		var sent = new ArrayList<SnapshotPackets.SnapshotPart>();

		int drained = parts.drain(SESSION, new TokenBucket(100_000L, () -> 0L), sent::add);

		assertEquals(3, drained);
		assertEquals(3, sent.size());
		assertEquals(4, parts.queued(SESSION));
	}

	@Test
	void drainsNothingWhenTheBucketCannotPayForOneMorePart() {
		var parts = new SessionSnapshotParts();
		parts.enqueue(SESSION, snapshot(200_000), 100_000L);
		var bucket = new TokenBucket(100_000L, () -> 0L);
		parts.drain(SESSION, bucket, part -> { });

		int drained = parts.drain(SESSION, bucket, part -> { });

		assertEquals(0, drained);
		assertEquals(4, parts.queued(SESSION));
	}

	@Test
	void drainsTheWholeSnapshotInOneCallWhenTheSessionHasNoLimit() {
		var parts = new SessionSnapshotParts();
		parts.enqueue(SESSION, snapshot(200_000), UNLIMITED);
		List<SnapshotPackets.SnapshotPart> sent = new ArrayList<>();

		int drained = parts.drain(SESSION, new TokenBucket(UNLIMITED, () -> 0L), sent::add);

		assertEquals(7, drained);
		assertEquals(List.of(0, 1, 2, 3, 4, 5, 6), sent.stream().map(SnapshotPackets.SnapshotPart::index).toList());
		assertEquals(0, parts.queued(SESSION));
	}

	@Test
	void aDrainHandsOverAtMostOneTicksWorth() {
		var parts = new SessionSnapshotParts();
		parts.enqueue(SESSION, snapshot(400_000), UNLIMITED);
		List<SnapshotPackets.SnapshotPart> sent = new ArrayList<>();

		int drained = parts.drain(SESSION, new TokenBucket(UNLIMITED, () -> 0L), sent::add);

		assertEquals(7, drained, "the drain stops at the per-tick bound, not at the bucket");
		assertEquals(6, parts.queued(SESSION), "the rest waits for the next tick");
	}

	@Test
	void drainingASessionWithNothingQueuedSendsNothing() {
		var parts = new SessionSnapshotParts();

		assertEquals(0, parts.drain(SESSION, new TokenBucket(UNLIMITED, () -> 0L), part -> { }));
	}

	@Test
	void aPartThatExactlyExhaustsTheDrainBudgetIsStillSent() {
		// Seven full parts and a last one sized so the eight costs are exactly BYTES_PER_DRAIN: the last part's cost is
		// then equal to what is left of the budget, which is the boundary the drain has to allow.
		int header = SnapshotParts.headerBytes();
		int size = 8 * SnapshotPackets.MAX_PART_BYTES - 8 * header;
		var parts = new SessionSnapshotParts();
		assertTrue(parts.enqueue(SESSION, snapshot(size), UNLIMITED));
		var sent = new ArrayList<SnapshotPackets.SnapshotPart>();

		assertEquals(8, parts.drain(SESSION, new TokenBucket(UNLIMITED, () -> 0L), sent::add),
			"the part that spent the last of the budget was held back");
	}

}
