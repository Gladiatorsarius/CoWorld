package gladiatorsarius.coworld.common.protocol;

import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SnapshotPartsTest {
	private static final Identifier DIMENSION = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final UUID SESSION = new UUID(0L, 91L);
	private static final UUID OTHER_SESSION = new UUID(0L, 92L);
	private static final long SNAPSHOT_ID = 7L;

	private static SnapshotPackets.Snapshot snapshot(int size) {
		byte[] canonical = new byte[size];
		for (int i = 0; i < size; i++) canonical[i] = (byte) (i * 31 + 7);
		return new SnapshotPackets.Snapshot(SESSION, DIMENSION, 4, -3, 1200L, 5L, 2L, canonical);
	}

	private static SnapshotParts.Assembler assembler(long[] clock) {
		return new SnapshotParts.Assembler(1_000_000_000L, () -> clock[0]);
	}

	@Test
	void aSmallSnapshotIsOnePart() {
		var parts = SnapshotParts.split(snapshot(100), SNAPSHOT_ID, 32 * 1024);

		assertEquals(1, parts.size());
		assertEquals(0, parts.get(0).index());
		assertEquals(1, parts.get(0).total());
		assertEquals(SESSION, parts.get(0).sessionId());
		assertEquals(1200L, parts.get(0).completedTick());
	}

	@Test
	void aLargeSnapshotSplitsAndReassemblesToTheSameBytes() {
		var original = snapshot(70_000);
		var parts = SnapshotParts.split(original, SNAPSHOT_ID, 32 * 1024);
		assertEquals(3, parts.size());
		var assembler = assembler(new long[]{0L});

		SnapshotParts.Result last = null;
		for (var part : parts) last = assembler.accept(part);

		assertEquals(SnapshotParts.Outcome.COMPLETE, last.outcome());
		assertArrayEquals(original.canonical(), last.snapshot().canonical());
		assertEquals(original.completedTick(), last.snapshot().completedTick());
		assertEquals(original.version(), last.snapshot().version());
		assertEquals(original.generation(), last.snapshot().generation());
		assertEquals(0, assembler.assemblyCount());
	}

	@Test
	void partsMayArriveOutOfOrder() {
		var original = snapshot(70_000);
		var parts = SnapshotParts.split(original, SNAPSHOT_ID, 32 * 1024);
		var assembler = assembler(new long[]{0L});

		assertEquals(SnapshotParts.Outcome.PART, assembler.accept(parts.get(2)).outcome());
		assertEquals(SnapshotParts.Outcome.PART, assembler.accept(parts.get(0)).outcome());
		var done = assembler.accept(parts.get(1));

		assertEquals(SnapshotParts.Outcome.COMPLETE, done.outcome());
		assertArrayEquals(original.canonical(), done.snapshot().canonical());
	}

	@Test
	void aDuplicatePartIsRefused() {
		var parts = SnapshotParts.split(snapshot(70_000), SNAPSHOT_ID, 32 * 1024);
		var assembler = assembler(new long[]{0L});
		assembler.accept(parts.get(0));

		var refused = assembler.accept(parts.get(0));

		assertEquals(SnapshotParts.Outcome.REFUSED, refused.outcome());
		assertEquals("duplicate part index", refused.reason());
	}

	@Test
	void aNewerSnapshotReplacesTheAssemblyItSuperseded() {
		var assembler = assembler(new long[]{0L});
		assembler.accept(SnapshotParts.split(snapshot(70_000), SNAPSHOT_ID, 32 * 1024).get(0));
		// The sender keeps one snapshot per session and a newer one replaces the one it has not finished, so the
		// receiver has to start again rather than refuse every part of the replacement.
		// A different state, so the bytes that come back prove which snapshot was assembled.
		var replacement = SnapshotParts.split(snapshot(70_001), SNAPSHOT_ID + 1, 32 * 1024);

		assertEquals(SnapshotParts.Outcome.PART, assembler.accept(replacement.get(0)).outcome());
		assertEquals(SnapshotParts.Outcome.PART, assembler.accept(replacement.get(1)).outcome());
		var done = assembler.accept(replacement.get(2));

		assertEquals(SnapshotParts.Outcome.COMPLETE, done.outcome());
		assertArrayEquals(snapshot(70_001).canonical(), done.snapshot().canonical());
	}

	@Test
	void aStalePartOfASupersededSnapshotIsRefused() {
		var assembler = assembler(new long[]{0L});
		assembler.accept(SnapshotParts.split(snapshot(70_000), SNAPSHOT_ID + 1, 32 * 1024).get(0));

		var refused = assembler.accept(SnapshotParts.split(snapshot(70_000), SNAPSHOT_ID, 32 * 1024).get(1));

		assertEquals(SnapshotParts.Outcome.REFUSED, refused.outcome());
		assertEquals("another snapshot's part", refused.reason());
	}

	@Test
	void aDisagreeingBoundaryIsRefused() {
		var parts = SnapshotParts.split(snapshot(70_000), SNAPSHOT_ID, 32 * 1024);
		var assembler = assembler(new long[]{0L});
		assembler.accept(parts.get(0));
		var moved = new SnapshotPackets.SnapshotPart(SESSION, SNAPSHOT_ID, 1, parts.get(1).total(), DIMENSION, 4, -3,
			1201L, 5L, 2L, parts.get(1).part());

		var refused = assembler.accept(moved);

		assertEquals(SnapshotParts.Outcome.REFUSED, refused.outcome());
		assertEquals("part boundary disagrees with the assembly", refused.reason());
	}

	@Test
	void aDisagreeingCountIsRefused() {
		var parts = SnapshotParts.split(snapshot(70_000), SNAPSHOT_ID, 32 * 1024);
		var assembler = assembler(new long[]{0L});
		assembler.accept(parts.get(0));
		var other = new SnapshotPackets.SnapshotPart(SESSION, SNAPSHOT_ID, 1, 9, DIMENSION, 4, -3, 1200L, 5L, 2L,
			parts.get(1).part());

		assertEquals("part count disagrees with the assembly", assembler.accept(other).reason());
	}

	@Test
	void anIdleAssemblyIsDroppedAndTheNextPartStartsOver() {
		long[] clock = {0L};
		var parts = SnapshotParts.split(snapshot(70_000), SNAPSHOT_ID, 32 * 1024);
		var assembler = assembler(clock);
		assembler.accept(parts.get(0));

		clock[0] = 2_000_000_000L;

		assertEquals(SnapshotParts.Outcome.PART, assembler.accept(parts.get(1)).outcome());
		assertEquals(SnapshotParts.Outcome.PART, assembler.accept(parts.get(2)).outcome());
	}

	/** One incomplete assembly per session, so a session's slot stays taken. */
	private static SnapshotPackets.SnapshotPart firstPartOf(UUID session) {
		var snapshot = new SnapshotPackets.Snapshot(session, DIMENSION, 4, -3, 1200L, 5L, 2L, new byte[70_000]);
		return SnapshotParts.split(snapshot, SNAPSHOT_ID, 32 * 1024).get(0);
	}

	@Test
	void aPartFromOneMoreSessionThanTheCapIsRefused() {
		var assembler = assembler(new long[]{0L});
		for (int index = 0; index < SnapshotParts.Assembler.MAX_ASSEMBLIES; index++) {
			assertEquals(SnapshotParts.Outcome.PART, assembler.accept(firstPartOf(new UUID(0L, 100L + index))).outcome());
		}

		var refused = assembler.accept(firstPartOf(new UUID(0L, 200L)));

		assertEquals(SnapshotParts.Outcome.REFUSED, refused.outcome());
		assertEquals(SnapshotParts.Assembler.MAX_ASSEMBLIES, assembler.assemblyCount());
	}

	@Test
	void anAbandonedAssemblyFreesItsSlot() {
		long[] clock = {0L};
		var assembler = assembler(clock);
		for (int index = 0; index < SnapshotParts.Assembler.MAX_ASSEMBLIES; index++) {
			assembler.accept(firstPartOf(new UUID(0L, 100L + index)));
		}

		clock[0] = 2_000_000_000L;

		assertEquals(SnapshotParts.Outcome.PART, assembler.accept(firstPartOf(new UUID(0L, 200L))).outcome());
		assertEquals(1, assembler.assemblyCount());
	}

	@Test
	void droppingASessionDropsItsAssembly() {
		var parts = SnapshotParts.split(snapshot(70_000), SNAPSHOT_ID, 32 * 1024);
		var assembler = assembler(new long[]{0L});
		assembler.accept(parts.get(0));

		assertTrue(assembler.drop(SESSION));
		assertFalse(assembler.drop(SESSION));
		assertEquals(0, assembler.assemblyCount());
	}

	@Test
	void aPartSizeFollowsTheSessionsCapacity() {
		assertEquals(32 * 1024, SnapshotParts.partBytes(0L));
		assertEquals(32 * 1024, SnapshotParts.partBytes(1_000_000L));
		assertEquals(4096 - SnapshotParts.headerBytes(), SnapshotParts.partBytes(4096L));
		// A limit that cannot pay one header and one byte is a configuration refusal, not a part of one byte.
		assertEquals(0, SnapshotParts.partBytes(1L));
		assertEquals(0, SnapshotParts.partBytes(SnapshotParts.headerBytes()));
		assertEquals(1, SnapshotParts.partBytes(SnapshotParts.headerBytes() + 1L));
		assertThrows(IllegalArgumentException.class, () -> SnapshotParts.partBytes(-1L));
	}

	@Test
	void onlyTheReceiversOwnSessionBelongsToIt() {
		var part = SnapshotParts.split(snapshot(100), SNAPSHOT_ID, 32 * 1024).get(0);

		assertTrue(SnapshotParts.belongsToSession(SESSION, part));
		assertFalse(SnapshotParts.belongsToSession(OTHER_SESSION, part));
		assertFalse(SnapshotParts.belongsToSession(null, part));
		assertFalse(SnapshotParts.belongsToSession(SESSION, null));
	}

	@Test
	void theHeaderIsTheOverheadTheBucketPaysForAPart() {
		// The boundary and framing a part costs beyond its content. Pinned, because it is a wire size: a change here
		// changes what every part costs the bucket.
		assertEquals(8 + 2 + 2 + 2 + SnapshotPackets.MAX_DIMENSION_CHARS + 4 + 4 + 3 * 8 + 4,
			SnapshotParts.headerBytes());
	}

	@Test
	void aPartCountFollowsItsBoundaries() {
		assertEquals(1, SnapshotParts.partCount(1, 1024));
		assertEquals(100, SnapshotParts.partCount(100, 1));
		assertEquals(1, SnapshotParts.partCount(SnapshotPackets.MAX_PART_BYTES, SnapshotPackets.MAX_PART_BYTES));
		assertEquals(2, SnapshotParts.partCount(SnapshotPackets.MAX_PART_BYTES + 1, SnapshotPackets.MAX_PART_BYTES));
		assertEquals(SnapshotPackets.SNAPSHOT_LIMIT / SnapshotPackets.MAX_PART_BYTES,
			SnapshotParts.partCount(SnapshotPackets.SNAPSHOT_LIMIT, SnapshotPackets.MAX_PART_BYTES));
		assertThrows(IllegalArgumentException.class,
			() -> SnapshotParts.partCount(SnapshotPackets.SNAPSHOT_LIMIT + 1, 1024));
		assertThrows(IllegalArgumentException.class,
			() -> SnapshotParts.partCount(100, SnapshotPackets.MAX_PART_BYTES + 1));
	}

	@Test
	void aPartIndexAndCountFollowTheirBoundaries() {
		var part = new byte[]{1};
		assertDoesNotThrow(() -> new SnapshotPackets.SnapshotPart(SESSION, 1L, 0, 1, DIMENSION, 0, 0, 0L, 0L, 0L,
			part));
		assertDoesNotThrow(() -> new SnapshotPackets.SnapshotPart(SESSION, 1L, SnapshotPackets.MAX_PARTS - 1,
			SnapshotPackets.MAX_PARTS, DIMENSION, 0, 0, 0L, 0L, 0L, part));
		assertDoesNotThrow(() -> new SnapshotPackets.SnapshotPart(SESSION, 1L, 0, SnapshotPackets.MAX_PARTS, DIMENSION,
			0, 0, 0L, 0L, 0L, part));
		assertThrows(IllegalArgumentException.class, () -> new SnapshotPackets.SnapshotPart(SESSION, 1L, 0,
			SnapshotPackets.MAX_PARTS + 1, DIMENSION, 0, 0, 0L, 0L, 0L, part));
		assertThrows(IllegalArgumentException.class,
			() -> new SnapshotPackets.SnapshotPart(SESSION, 1L, -1, 2, DIMENSION, 0, 0, 0L, 0L, 0L, part));
		assertThrows(IllegalArgumentException.class,
			() -> new SnapshotPackets.SnapshotPart(SESSION, 1L, 2, 2, DIMENSION, 0, 0, 0L, 0L, 0L, part));
	}

	@Test
	void aPartSizeFollowsItsBoundaries() {
		assertDoesNotThrow(() -> new SnapshotPackets.SnapshotPart(SESSION, 1L, 0, 1, DIMENSION, 0, 0, 0L, 0L, 0L,
			new byte[1]));
		assertDoesNotThrow(() -> new SnapshotPackets.SnapshotPart(SESSION, 1L, 0, 1, DIMENSION, 0, 0, 0L, 0L, 0L,
			new byte[SnapshotPackets.MAX_PART_BYTES]));
		assertThrows(IllegalArgumentException.class,
			() -> new SnapshotPackets.SnapshotPart(SESSION, 1L, 0, 1, DIMENSION, 0, 0, 0L, 0L, 0L,
				new byte[SnapshotPackets.MAX_PART_BYTES + 1]));
		assertThrows(IllegalArgumentException.class,
			() -> new SnapshotPackets.SnapshotPart(SESSION, 1L, 0, 1, DIMENSION, 0, 0, 0L, 0L, 0L, new byte[0]));
	}

	@Test
	void anIdleTimeoutOfOneNanosecondIsAllowed() {
		assertDoesNotThrow(() -> new SnapshotParts.Assembler(1L, () -> 0L));
		assertThrows(IllegalArgumentException.class, () -> new SnapshotParts.Assembler(0L, () -> 0L));
	}

	@Test
	void anAssemblyIsKeptUntilTheTimeoutHasPassed() {
		long[] clock = {1_000_000_000L};
		var parts = SnapshotParts.split(snapshot(70_000), SNAPSHOT_ID, 32 * 1024);
		var assembler = assembler(clock);
		assembler.accept(parts.get(0));

		// Exactly the timeout later the assembly is still the one being assembled, so its first part is a duplicate.
		clock[0] = 2_000_000_000L;

		assertEquals(SnapshotParts.Outcome.PART, assembler.accept(parts.get(1)).outcome());
		assertEquals(SnapshotParts.Outcome.REFUSED, assembler.accept(parts.get(0)).outcome());
	}

	@Test
	void aPartFromAnAssemblyStartedAtTheSameInstantIsKept() {
		long[] clock = {1_000_000_000L};
		var assembler = assembler(clock);
		for (int index = 0; index < SnapshotParts.Assembler.MAX_ASSEMBLIES; index++) {
			assembler.accept(firstPartOf(new UUID(0L, 100L + index)));
		}

		assertEquals(SnapshotParts.Outcome.REFUSED, assembler.accept(firstPartOf(new UUID(0L, 200L))).outcome());
		assertEquals(SnapshotParts.Assembler.MAX_ASSEMBLIES, assembler.assemblyCount());
	}

	@Test
	void anAssemblyIsNotSweptBeforeItsTimeout() {
		long[] clock = {0L};
		var assembler = assembler(clock);
		for (int index = 0; index < SnapshotParts.Assembler.MAX_ASSEMBLIES; index++) {
			assembler.accept(firstPartOf(new UUID(0L, 100L + index)));
		}

		// Exactly the timeout: still held, so the cap still refuses a fifth.
		clock[0] = 1_000_000_000L;

		assertEquals(SnapshotParts.Outcome.REFUSED, assembler.accept(firstPartOf(new UUID(0L, 200L))).outcome());
		assertEquals(SnapshotParts.Assembler.MAX_ASSEMBLIES, assembler.assemblyCount());
	}

	@Test
	void aSnapshotOfExactlyTheBoundAssembles() {
		var original = snapshot(SnapshotPackets.SNAPSHOT_LIMIT);
		var parts = SnapshotParts.split(original, SNAPSHOT_ID, SnapshotPackets.MAX_PART_BYTES);
		var assembler = assembler(new long[]{0L});

		SnapshotParts.Result last = null;
		for (var part : parts) last = assembler.accept(part);

		assertEquals(SnapshotPackets.SNAPSHOT_LIMIT / SnapshotPackets.MAX_PART_BYTES, parts.size());
		assertEquals(SnapshotParts.Outcome.COMPLETE, last.outcome());
		assertEquals(SnapshotPackets.SNAPSHOT_LIMIT, last.snapshot().canonical().length);
	}

	@Test
	void aPartThatWouldTakeTheAssemblyPastTheBoundIsRefused() {
		// A count of MAX_PARTS is allowed, and the parts add up past the snapshot bound, so the last is refused.
		int total = SnapshotPackets.MAX_PARTS;
		var assembler = assembler(new long[]{0L});
		SnapshotParts.Result last = null;
		for (int index = 0; index < total; index++) {
			last = assembler.accept(new SnapshotPackets.SnapshotPart(SESSION, SNAPSHOT_ID, index, total, DIMENSION,
				4, -3, 1200L, 5L, 2L, new byte[SnapshotPackets.MAX_PART_BYTES]));
		}

		assertEquals(SnapshotParts.Outcome.REFUSED, last.outcome());
		assertEquals(1, assembler.assemblyCount());
	}

	@Test
	void clearDropsEveryAssemblyAtOnce() {
		var assembler = assembler(new long[]{0L});
		assembler.accept(firstPartOf(new UUID(0L, 7L)));
		assembler.accept(firstPartOf(new UUID(0L, 8L)));
		assertEquals(2, assembler.assemblyCount());

		assembler.clear();

		assertEquals(0, assembler.assemblyCount());
	}

	@Test
	void aPartReportsItsLengthWithoutCopyingIt() {
		var part = SnapshotParts.split(snapshot(100), SNAPSHOT_ID, 32 * 1024).get(0);

		assertEquals(part.part().length, part.partLength());
	}

	@Test
	void aPartReportsItsOwnPayloadType() {
		var part = SnapshotParts.split(snapshot(100), SNAPSHOT_ID, 32 * 1024).get(0);

		assertEquals(SnapshotPackets.SnapshotPart.TYPE, part.type());
	}

	@Test
	void partCountAcceptsEverySizeItsBoundsAllow() {
		assertEquals(1, SnapshotParts.partCount(1, 1));
		assertEquals(1, SnapshotParts.partCount(32, 32));
		assertEquals(2, SnapshotParts.partCount(33, 32));
		assertEquals(512, SnapshotParts.partCount(SnapshotPackets.SNAPSHOT_LIMIT, 32 * 1024));
		assertEquals(1, SnapshotParts.partCount(SnapshotPackets.MAX_PART_BYTES, SnapshotPackets.MAX_PART_BYTES));
	}

	@Test
	void partCountRefusesOneStepOutsideItsBounds() {
		assertThrows(IllegalArgumentException.class, () -> SnapshotParts.partCount(0, 1024));
		assertThrows(IllegalArgumentException.class,
			() -> SnapshotParts.partCount(SnapshotPackets.SNAPSHOT_LIMIT + 1, 1024));
		assertThrows(IllegalArgumentException.class, () -> SnapshotParts.partCount(100, 0));
		assertThrows(IllegalArgumentException.class,
			() -> SnapshotParts.partCount(100, SnapshotPackets.MAX_PART_BYTES + 1));
	}

	@Test
	void refusesWhatItCannotSplit() {
		assertThrows(IllegalArgumentException.class, () -> SnapshotParts.partCount(0, 1024));
		assertThrows(IllegalArgumentException.class, () -> SnapshotParts.partCount(100, 0));
		assertThrows(IllegalArgumentException.class, () -> SnapshotParts.partCount(100, 64 * 1024));
		assertThrows(NullPointerException.class, () -> SnapshotParts.split(null, 1L, 1024));
		assertThrows(IllegalArgumentException.class, () -> new SnapshotPackets.SnapshotPart(SESSION, 1L, 1, 1, DIMENSION,
			0, 0, 0L, 0L, 0L, new byte[]{1}));
	}
}
