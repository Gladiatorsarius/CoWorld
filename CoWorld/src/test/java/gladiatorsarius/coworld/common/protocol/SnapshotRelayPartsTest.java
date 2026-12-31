package gladiatorsarius.coworld.common.protocol;

import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static gladiatorsarius.coworld.common.protocol.SnapshotPackets.Snapshot;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The link's part frames and the child's reassembly: a snapshot the wire may send (up to
 * {@link SnapshotPackets#SNAPSHOT_LIMIT}) is larger than one link frame, so it crosses the link in parts and the
 * child puts it back together before its intake sees one snapshot.
 */
class SnapshotRelayPartsTest {
	private static final Identifier WORLD = Identifier.withDefaultNamespace("overworld");
	private static final long SET = 7L;
	private static final long IDLE_NANOS = 60_000_000_000L;
	/** Comfortably over the link bound and under the snapshot bound, so a real set has several parts. */
	private static final int OVER_THE_BOUND = 2 * SubServerLink.MAX_FRAME_BYTES;

	@Test
	void aSnapshotOverTheLinkBoundGoesOutAsPartsThatEachFitTheLink() {
		byte[] canonical = content(OVER_THE_BOUND);

		var frames = SnapshotRelay.frames(snapshot(canonical), SET);

		assertTrue(frames.size() > 1, "a snapshot larger than the link bound cannot travel as one frame");
		int total = 0;
		for (int index = 0; index < frames.size(); index++) {
			byte[] frame = frames.get(index);
			assertTrue(frame.length <= SubServerLink.MAX_FRAME_BYTES, "every frame stays within the link bound");
			assertFalse(SnapshotRelay.isSnapshotFrame(frame), "a part frame is not a whole-snapshot frame");
			assertTrue(SnapshotRelay.isPartFrame(frame));
			var part = SnapshotRelay.partPayload(frame);
			assertEquals(index, part.index());
			assertEquals(frames.size(), part.total());
			assertEquals(SET, part.snapshotId());
			total += part.length();
		}
		assertEquals(canonical.length, total, "the parts add up to the snapshot and nothing is truncated");
	}

	@Test
	void aSnapshotThatFitsTheLinkStaysOneWholeFrame() {
		byte[] canonical = content(4_096);

		var frames = SnapshotRelay.frames(snapshot(canonical), SET);

		assertEquals(1, frames.size());
		assertTrue(SnapshotRelay.isSnapshotFrame(frames.get(0)));
		assertArrayEquals(canonical, SnapshotRelay.payload(frames.get(0)).canonical());
	}

	@Test
	void partsThatArriveOutOfOrderStillCompleteTheSet() {
		byte[] canonical = content(OVER_THE_BOUND);
		var parts = parts(canonical, SET);
		var assembler = assembler(new long[]{0L});

		PartAssemblies.Result last = null;
		for (int index = parts.size() - 1; index >= 0; index--) {
			last = assembler.accept(parts.get(index));
		}

		assertEquals(PartAssemblies.Outcome.COMPLETE, last.outcome());
		assertArrayEquals(canonical, last.snapshot().canonical());
		assertEquals(0, assembler.assemblyCount(), "a complete set leaves nothing behind");
	}

	@Test
	void twoSetsDoNotMix() {
		byte[] first = content(OVER_THE_BOUND);
		byte[] second = content(OVER_THE_BOUND);
		second[second.length - 1] = (byte) (second[second.length - 1] + 1);
		var firstParts = parts(first, SET);
		var secondParts = parts(second, SET + 1);
		var assembler = assembler(new long[]{0L});

		PartAssemblies.Result firstResult = null;
		PartAssemblies.Result secondResult = null;
		for (int index = 0; index < Math.max(firstParts.size(), secondParts.size()); index++) {
			if (index < firstParts.size()) firstResult = assembler.accept(firstParts.get(index));
			if (index < secondParts.size()) secondResult = assembler.accept(secondParts.get(index));
		}

		assertEquals(PartAssemblies.Outcome.COMPLETE, firstResult.outcome());
		assertEquals(PartAssemblies.Outcome.COMPLETE, secondResult.outcome());
		assertArrayEquals(first, firstResult.snapshot().canonical(), "each set keeps its own bytes");
		assertArrayEquals(second, secondResult.snapshot().canonical());
	}

	@Test
	void aPartWithAWrongIdStartsItsOwnSetInsteadOfJoiningAnother() {
		var parts = parts(content(OVER_THE_BOUND), SET);
		var assembler = assembler(new long[]{0L});
		assembler.accept(parts.get(0));
		var stray = new SnapshotRelay.Part(parts.get(1).sessionId(), SET + 9, parts.get(1).index(),
			parts.get(1).total(), parts.get(1).dimension(), parts.get(1).x(), parts.get(1).z(),
			parts.get(1).completedTick(), parts.get(1).version(), parts.get(1).generation(), parts.get(1).bytes());

		var result = assembler.accept(stray);

		assertEquals(PartAssemblies.Outcome.PART, result.outcome(), "another set's part is not this set's completion");
		assertEquals(2, assembler.assemblyCount(), "the stray part opened its own set and the first is untouched");
	}

	@Test
	void aMissingLastPartNeverCompletesTheSet() {
		var parts = parts(content(OVER_THE_BOUND), SET);
		var clock = new long[]{0L};
		var assembler = assembler(clock);
		PartAssemblies.Result result = null;
		for (int index = 0; index < parts.size() - 1; index++) {
			result = assembler.accept(parts.get(index));
		}

		assertEquals(PartAssemblies.Outcome.PART, result.outcome(), "one part short is not a snapshot");

		clock[0] = IDLE_NANOS + 1;
		var late = assembler.accept(parts.get(parts.size() - 1));

		assertEquals(PartAssemblies.Outcome.PART, late.outcome(),
			"the idle set was dropped, so the late part starts a new one and still completes nothing");
	}

	@Test
	void aDuplicatePartIsRefused() {
		var parts = parts(content(OVER_THE_BOUND), SET);
		var assembler = assembler(new long[]{0L});
		assembler.accept(parts.get(0));

		var refused = assembler.accept(parts.get(0));

		assertEquals(PartAssemblies.Outcome.REFUSED, refused.outcome());
		assertEquals("duplicate part index", refused.reason());
	}

	@Test
	void aPartWhoseBoundaryDisagreesIsRefused() {
		var parts = parts(content(OVER_THE_BOUND), SET);
		var assembler = assembler(new long[]{0L});
		assembler.accept(parts.get(0));
		var other = parts.get(1);

		var refused = assembler.accept(new SnapshotRelay.Part(other.sessionId(), other.snapshotId(), other.index(),
			other.total(), other.dimension(), other.x(), other.z(), other.completedTick(), other.version() + 1,
			other.generation(), other.bytes()));

		assertEquals(PartAssemblies.Outcome.REFUSED, refused.outcome());
		assertEquals("part boundary disagrees with the assembly", refused.reason());
	}

	@Test
	void tooManySetsInFlightAreRefused() {
		var assembler = assembler(new long[]{0L});
		for (int set = 0; set < SnapshotRelay.Assembler.MAX_ASSEMBLIES; set++) {
			assertEquals(PartAssemblies.Outcome.PART,
				assembler.accept(firstPartOf(SET + set)).outcome());
		}

		var refused = assembler.accept(firstPartOf(SET + 100));

		assertEquals(PartAssemblies.Outcome.REFUSED, refused.outcome());
		assertEquals("too many assemblies in flight", refused.reason());
	}

	@Test
	void anotherKindOfFrameIsNotAPartAndTrailingBytesAreRefused() {
		assertFalse(SnapshotRelay.isPartFrame(new byte[] {SnapshotRelay.SNAPSHOT, 0}));
		assertFalse(SnapshotRelay.isPartFrame(null));
		assertThrows(IllegalArgumentException.class, () -> SnapshotRelay.partPayload(new byte[] {0x40, 0}));
		byte[] frame = SnapshotRelay.partFrame(firstPartOf(SET));
		byte[] padded = java.util.Arrays.copyOf(frame, frame.length + 1);

		assertTrue(SnapshotRelay.isPartFrame(padded));
		assertThrows(IllegalArgumentException.class, () -> SnapshotRelay.partPayload(padded));
	}

	private static SnapshotRelay.Assembler assembler(long[] clock) {
		return new SnapshotRelay.Assembler(IDLE_NANOS, () -> clock[0]);
	}

	private static SnapshotRelay.Part firstPartOf(long id) {
		return new SnapshotRelay.Part(new UUID(0L, 0xAA), id, 0, 2, WORLD, 1, 2, 40, 3, 1, new byte[]{1});
	}

	/** The parts of one snapshot, decoded back from the frames the client would send. */
	private static List<SnapshotRelay.Part> parts(byte[] canonical, long id) {
		var frames = SnapshotRelay.frames(snapshot(canonical), id);
		var parts = new ArrayList<SnapshotRelay.Part>(frames.size());
		for (byte[] frame : frames) {
			assertTrue(frame.length <= SubServerLink.MAX_FRAME_BYTES);
			parts.add(SnapshotRelay.partPayload(frame));
		}
		return parts;
	}

	private static byte[] content(int bytes) {
		byte[] content = new byte[bytes];
		for (int index = 0; index < bytes; index++) {
			content[index] = (byte) (index * 31 + 7);
		}
		return content;
	}

	private static Snapshot snapshot(byte[] bytes) {
		return new Snapshot(new UUID(0L, 0xAA), WORLD, 1, 2, 40, 3, 1, bytes);
	}
}
