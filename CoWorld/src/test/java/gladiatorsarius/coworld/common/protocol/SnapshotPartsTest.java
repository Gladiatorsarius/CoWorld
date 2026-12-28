package gladiatorsarius.coworld.common.protocol;

import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SnapshotPartsTest {
	private static final Identifier DIMENSION = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final UUID SESSION = new UUID(0L, 91L);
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
	void aPartFromAnotherSnapshotIsRefused() {
		var assembler = assembler(new long[]{0L});
		assembler.accept(SnapshotParts.split(snapshot(70_000), SNAPSHOT_ID, 32 * 1024).get(0));

		var refused = assembler.accept(SnapshotParts.split(snapshot(70_000), SNAPSHOT_ID + 1, 32 * 1024).get(1));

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
		assertTrue(SnapshotParts.partBytes(1L) >= 1);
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
