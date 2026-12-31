package gladiatorsarius.coworld.common.protocol;

import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static gladiatorsarius.coworld.common.protocol.SnapshotPackets.Snapshot;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every bound in {@link SnapshotRelay} at its own edge: the frame bound on both sides, the part count, the part size,
 * the snapshot bound, the idle timeout at exactly the timeout and one nanosecond past it, and the decoders' own limits.
 */
class SnapshotRelayBoundsTest {
	private static final Identifier WORLD = Identifier.withDefaultNamespace("overworld");
	private static final UUID SESSION = new UUID(0L, 0xAA);
	private static final long IDLE = 60_000_000_000L;
	/** A start time that is not zero, so an idle-timeout comparison that adds instead of subtracts cannot pass. */
	private static final long START = 1_000L;
	/** A part of a megabyte writes a three-byte length prefix where the one-byte probe writes one. */
	private static final int LENGTH_PREFIX_GROWTH = 2;

	// ---- the whole-frame bound ----

	@Test
	void aSnapshotWhoseBodyExactlyFillsTheLinkIsOneFrame() {
		var snapshot = snapshot(new byte[contentFor(SubServerLink.MAX_FRAME_BYTES - 1)]);

		var frames = SnapshotRelay.frames(snapshot, 1L);

		assertEquals(1, frames.size(), "a body of bound - 1 fits the frame beside its tag");
		assertTrue(SnapshotRelay.isSnapshotFrame(frames.get(0)));
		assertEquals(SubServerLink.MAX_FRAME_BYTES, frames.get(0).length);
	}

	@Test
	void aSnapshotOneBodyByteOverTheLinkIsSplitIntoParts() {
		var snapshot = snapshot(new byte[contentFor(SubServerLink.MAX_FRAME_BYTES)]);

		var frames = SnapshotRelay.frames(snapshot, 1L);

		assertTrue(frames.size() > 1, "a body of the bound plus the tag does not fit one frame");
		for (byte[] frame : frames) {
			assertTrue(SnapshotRelay.isPartFrame(frame));
			assertTrue(frame.length <= SubServerLink.MAX_FRAME_BYTES);
		}
	}

	/**
	 * The header is not a constant: the ids, the tick and the version are varints, so a part whose values are large
	 * carries a longer header than a probe built from zeros measures. The probe used to size parts from zeros, and a
	 * real snapshot with a large id then produced a part frame one byte over the link bound - the send failed every
	 * two seconds for six minutes with "snapshot part does not fit a link frame".
	 */
	@Test
	void aPartFitsTheLinkWhenItsHeaderIsAsLargeAsItsValuesAllow() {
		var snapshot = new Snapshot(SESSION, WORLD, Integer.MIN_VALUE, Integer.MAX_VALUE, Long.MAX_VALUE - 1,
			Integer.MAX_VALUE, Long.MAX_VALUE - 2, new byte[contentFor(3 * SubServerLink.MAX_FRAME_BYTES)]);

		var frames = SnapshotRelay.frames(snapshot, Long.MAX_VALUE);

		assertTrue(frames.size() > 1, "a body of three frames is split");
		for (byte[] frame : frames) {
			assertTrue(frame.length <= SubServerLink.MAX_FRAME_BYTES,
				"a part whose header carries large values still fits the link bound");
		}
	}

	/**
	 * The part size at its edge: a part of exactly the size the splitter computes fits the link, the two bytes the
	 * length prefix can grow into are the only slack, and one byte past them is refused. Without this the arithmetic
	 * is only ever exercised well inside the bound, where a probe that measures the header a few bytes short still
	 * passes.
	 */
	@Test
	void thePartSizeIsTheLargestPayloadThatFitsWithThePrefixGrowthReserved() {
		var snapshot = new Snapshot(SESSION, WORLD, Integer.MIN_VALUE, Integer.MAX_VALUE, Long.MAX_VALUE - 1,
			Integer.MAX_VALUE, Long.MAX_VALUE - 2, new byte[1]);
		long id = Long.MAX_VALUE;
		int partBytes = SnapshotRelay.maxPartBytes(snapshot, id);

		assertTrue(partBytes > 0, "a snapshot with a large header still leaves payload room");
		assertTrue(SnapshotRelay.partFrame(part(snapshot, id, partBytes)).length <= SubServerLink.MAX_FRAME_BYTES,
			"a part of exactly the computed size fits the link");
		assertTrue(SnapshotRelay.partFrame(part(snapshot, id, partBytes + 1)).length
			<= SubServerLink.MAX_FRAME_BYTES, "the size leaves room for the prefix growing by its two bytes");
		assertThrows(IllegalArgumentException.class,
			() -> SnapshotRelay.partFrame(part(snapshot, id, partBytes + 2)),
			"one byte past that room is refused");
	}

	private static SnapshotRelay.Part part(Snapshot snapshot, long id, int payloadBytes) {
		return new SnapshotRelay.Part(snapshot.sessionId(), id, 0, 2, snapshot.dimension(), snapshot.x(),
			snapshot.z(), snapshot.completedTick(), snapshot.version(), snapshot.generation(),
			new byte[payloadBytes]);
	}

	// ---- the part count ----

	@Test
	void anExactMultipleOfThePartSizeNeedsExactlyThatManyParts() {
		int partBytes = partBytes();

		var frames = SnapshotRelay.frames(snapshot(new byte[2 * partBytes]), 1L);

		assertEquals(2, frames.size());
		assertEquals(2, SnapshotRelay.partPayload(frames.get(0)).total());
	}

	@Test
	void oneByteOverAnExactMultipleNeedsOneMorePart() {
		int partBytes = partBytes();

		var frames = SnapshotRelay.frames(snapshot(new byte[2 * partBytes + 1]), 1L);

		assertEquals(3, frames.size());
		assertEquals(3, SnapshotRelay.partPayload(frames.get(2)).total());
		assertEquals(1, SnapshotRelay.partPayload(frames.get(2)).length());
	}

	// ---- one part frame's own bound ----

	@Test
	void aPartFrameThatExactlyFillsTheLinkIsAccepted() {
		int payload = SubServerLink.MAX_FRAME_BYTES - partFrameOverhead() - LENGTH_PREFIX_GROWTH;
		var part = part(1L, 0, 2, new byte[payload]);

		byte[] frame = SnapshotRelay.partFrame(part);

		assertEquals(SubServerLink.MAX_FRAME_BYTES, frame.length);
		assertEquals(payload, SnapshotRelay.partPayload(frame).length());
	}

	@Test
	void aPartFrameOneByteOverTheLinkIsRefused() {
		int payload = SubServerLink.MAX_FRAME_BYTES - partFrameOverhead() - LENGTH_PREFIX_GROWTH + 1;

		assertThrows(IllegalArgumentException.class,
			() -> SnapshotRelay.partFrame(part(1L, 0, 2, new byte[payload])));
	}

	@Test
	void aOneByteFrameCarryingThePartTagIsNotAPart() {
		assertFalse(SnapshotRelay.isPartFrame(new byte[]{SnapshotRelay.SNAPSHOT_PART}));
		assertThrows(IllegalArgumentException.class,
			() -> SnapshotRelay.partPayload(new byte[]{SnapshotRelay.SNAPSHOT_PART}));
	}

	@Test
	void aTwoByteFrameCarryingThePartTagIsAPart() {
		assertTrue(SnapshotRelay.isPartFrame(new byte[]{SnapshotRelay.SNAPSHOT_PART, 0}),
			"a tag and one byte is the shortest frame that can be a part");
	}

	// ---- the part record's own bounds ----

	@Test
	void aPartCountOfZeroIsRefused() {
		assertThrows(IllegalArgumentException.class, () -> new SnapshotRelay.Part(SESSION, 1L, 0, 0, WORLD, 0, 0,
			1L, 0L, 0L, new byte[]{1}));
	}

	@Test
	void thePartCountBoundIsInclusive() {
		new SnapshotRelay.Part(SESSION, 1L, 0, SnapshotRelay.MAX_PARTS, WORLD, 0, 0, 1L, 0L, 0L, new byte[]{1});

		assertThrows(IllegalArgumentException.class, () -> new SnapshotRelay.Part(SESSION, 1L, 0,
			SnapshotRelay.MAX_PARTS + 1, WORLD, 0, 0, 1L, 0L, 0L, new byte[]{1}));
	}

	@Test
	void anIndexOutsideTheCountIsRefused() {
		assertThrows(IllegalArgumentException.class, () -> new SnapshotRelay.Part(SESSION, 1L, -1, 2, WORLD, 0, 0,
			1L, 0L, 0L, new byte[]{1}));
		assertThrows(IllegalArgumentException.class, () -> new SnapshotRelay.Part(SESSION, 1L, 2, 2, WORLD, 0, 0,
			1L, 0L, 0L, new byte[]{1}));
	}

	@Test
	void anEmptyOrOversizedPartIsRefused() {
		assertThrows(IllegalArgumentException.class, () -> new SnapshotRelay.Part(SESSION, 1L, 0, 1, WORLD, 0, 0,
			1L, 0L, 0L, new byte[0]));
		new SnapshotRelay.Part(SESSION, 1L, 0, 1, WORLD, 0, 0, 1L, 0L, 0L,
			new byte[SubServerLink.MAX_FRAME_BYTES]);
		assertThrows(IllegalArgumentException.class, () -> new SnapshotRelay.Part(SESSION, 1L, 0, 1, WORLD, 0, 0,
			1L, 0L, 0L, new byte[SubServerLink.MAX_FRAME_BYTES + 1]));
	}

	@Test
	void aBoundaryOfZeroIsALegalBoundary() {
		// The first completed tick is 0, and a chunk nothing has anchored starts at version 0 and generation 0.
		new SnapshotRelay.Part(SESSION, 1L, 0, 1, WORLD, 0, 0, 0L, 0L, 0L, new byte[]{1});
	}

	@Test
	void aNegativeBoundaryIsRefused() {
		assertThrows(IllegalArgumentException.class, () -> new SnapshotRelay.Part(SESSION, 1L, 0, 1, WORLD, 0, 0,
			-1L, 0L, 0L, new byte[]{1}));
		assertThrows(IllegalArgumentException.class, () -> new SnapshotRelay.Part(SESSION, 1L, 0, 1, WORLD, 0, 0,
			1L, -1L, 0L, new byte[]{1}));
		assertThrows(IllegalArgumentException.class, () -> new SnapshotRelay.Part(SESSION, 1L, 0, 1, WORLD, 0, 0,
			1L, 0L, -1L, new byte[]{1}));
	}

	// ---- the idle timeout ----

	@Test
	void aZeroIdleTimeoutIsRefused() {
		assertThrows(IllegalArgumentException.class, () -> new SnapshotRelay.Assembler(0L, () -> 0L));
	}

	@Test
	void theShortestIdleTimeoutIsAccepted() {
		var clock = new long[]{START};
		var assembler = new SnapshotRelay.Assembler(1L, () -> clock[0]);
		assembler.accept(part(1L, 0, 2, new byte[]{1}));

		clock[0] = START + 1;
		assertEquals(PartAssemblies.Outcome.COMPLETE, assembler.accept(part(1L, 1, 2, new byte[]{2})).outcome(),
			"one nanosecond is a timeout: a part exactly at it still belongs to the set");

		clock[0] = START + 2;
		assembler.accept(part(2L, 0, 2, new byte[]{1}));
		clock[0] = START + 4;
		assertEquals(PartAssemblies.Outcome.PART, assembler.accept(part(2L, 1, 2, new byte[]{2})).outcome(),
			"past the shortest timeout the set is gone");
	}

	@Test
	void aSetExactlyAtTheIdleTimeoutIsKept() {
		var clock = new long[]{START};
		var assembler = new SnapshotRelay.Assembler(IDLE, () -> clock[0]);
		assembler.accept(part(1L, 0, 2, new byte[]{1}));

		clock[0] = START + IDLE;
		var result = assembler.accept(part(1L, 1, 2, new byte[]{2}));

		assertEquals(PartAssemblies.Outcome.COMPLETE, result.outcome(),
			"a part exactly at the timeout still belongs to the set it started");
	}

	@Test
	void aSetOneNanoPastTheIdleTimeoutIsDropped() {
		var clock = new long[]{START};
		var assembler = new SnapshotRelay.Assembler(IDLE, () -> clock[0]);
		assembler.accept(part(1L, 0, 2, new byte[]{1}));

		clock[0] = START + IDLE + 1;
		var result = assembler.accept(part(1L, 1, 2, new byte[]{2}));

		assertEquals(PartAssemblies.Outcome.PART, result.outcome(),
			"the abandoned set is gone, so this part starts a new one and completes nothing");
	}

	@Test
	void theSweepKeepsASetExactlyAtTheIdleTimeout() {
		var clock = new long[]{START};
		var assembler = new SnapshotRelay.Assembler(IDLE, () -> clock[0]);
		assembler.accept(part(1L, 0, 2, new byte[]{1}));

		clock[0] = START + IDLE;
		assembler.accept(part(2L, 0, 2, new byte[]{1}));

		assertEquals(2, assembler.assemblyCount(), "a set exactly at the timeout survives another set's arrival");
	}

	@Test
	void theSweepDropsASetOneNanoPastTheIdleTimeout() {
		var clock = new long[]{START};
		var assembler = new SnapshotRelay.Assembler(IDLE, () -> clock[0]);
		assembler.accept(part(1L, 0, 2, new byte[]{1}));

		clock[0] = START + IDLE + 1;
		assembler.accept(part(2L, 0, 2, new byte[]{1}));

		assertEquals(1, assembler.assemblyCount(), "the abandoned set is swept when another set starts");
	}

	// ---- the set's own checks ----

	@Test
	void aPartCountDisagreementIsRefusedWithItsReason() {
		var assembler = new SnapshotRelay.Assembler(IDLE, () -> START);
		assembler.accept(part(1L, 0, 3, new byte[]{1}));

		var refused = assembler.accept(part(1L, 1, 4, new byte[]{2}));

		assertEquals(PartAssemblies.Outcome.REFUSED, refused.outcome());
		assertNotNull(refused.reason(), "a refusal names its reason");
		assertEquals("part count disagrees with the assembly", refused.reason());
	}

	@Test
	void aSetExactlyAtTheSnapshotBoundCompletes() {
		var assembler = new SnapshotRelay.Assembler(IDLE, () -> START);
		var chunk = new byte[SubServerLink.MAX_FRAME_BYTES];
		int parts = SnapshotPackets.SNAPSHOT_LIMIT / chunk.length;

		PartAssemblies.Result last = null;
		for (int index = 0; index < parts; index++) {
			last = assembler.accept(part(1L, index, parts, chunk));
		}

		assertEquals(PartAssemblies.Outcome.COMPLETE, last.outcome());
		assertEquals(SnapshotPackets.SNAPSHOT_LIMIT, last.snapshot().canonical().length);
	}

	@Test
	void aSetOneByteOverTheSnapshotBoundIsRefused() {
		var assembler = new SnapshotRelay.Assembler(IDLE, () -> START);
		var chunk = new byte[SubServerLink.MAX_FRAME_BYTES];
		int parts = SnapshotPackets.SNAPSHOT_LIMIT / chunk.length;
		for (int index = 0; index < parts; index++) {
			assembler.accept(part(1L, index, parts + 1, chunk));
		}

		var refused = assembler.accept(part(1L, parts, parts + 1, new byte[]{1}));

		assertEquals(PartAssemblies.Outcome.REFUSED, refused.outcome());
		assertNotNull(refused.reason());
		assertEquals("snapshot exceeds its bound", refused.reason());
	}

	// ---- the decoder's own limits ----

	@Test
	void aOneBytePartPayloadDecodes() {
		byte[] frame = SnapshotRelay.partFrame(part(1L, 0, 1, new byte[]{9}));

		assertEquals(1, SnapshotRelay.partPayload(frame).length());
	}

	@Test
	void aPartWhoseDeclaredLengthIsBeyondItsFrameIsRefused() {
		byte[] frame = craftedPartFrame(5, 1);

		assertThrows(IllegalArgumentException.class, () -> SnapshotRelay.partPayload(frame));
	}

	@Test
	void aPartWhoseDeclaredLengthIsExactlyWhatItCarriesDecodes() {
		byte[] frame = craftedPartFrame(3, 3);

		assertEquals(3, SnapshotRelay.partPayload(frame).length());
	}

	// ---- the reset path ----

	@Test
	void clearDropsEverySet() {
		var assembler = new SnapshotRelay.Assembler(IDLE, () -> START);
		assembler.accept(part(1L, 0, 2, new byte[]{1}));
		assembler.accept(part(2L, 0, 2, new byte[]{1}));

		assembler.clear();

		assertEquals(0, assembler.assemblyCount());
		assertEquals(PartAssemblies.Outcome.PART, assembler.accept(part(1L, 1, 2, new byte[]{2})).outcome(),
			"a part after the reset starts a new set rather than completing the old one");
	}

	// ---- helpers ----

	private static SnapshotRelay.Part part(long id, int index, int total, byte[] bytes) {
		return new SnapshotRelay.Part(SESSION, id, index, total, WORLD, 0, 0, 1L, 0L, 0L, bytes);
	}

	/** The bytes one part carries when the frames use this snapshot's dimension: measured, not assumed. */
	private static int partBytes() {
		var frames = SnapshotRelay.frames(snapshot(new byte[3 * SubServerLink.MAX_FRAME_BYTES]), 1L);
		assertTrue(frames.size() > 2, "the probe snapshot needs several parts");
		return SnapshotRelay.partPayload(frames.get(0)).length();
	}

	/** The frame bytes a part spends beyond its payload: the tag, the header and the length prefix. */
	private static int partFrameOverhead() {
		return SnapshotRelay.partFrame(part(1L, 0, 2, new byte[]{1})).length - 1;
	}

	/** The content length whose encoded snapshot body is exactly {@code encoded} bytes. */
	private static int contentFor(int encoded) {
		int probe = 1_000_000;
		return encoded - (bodyLength(probe) - probe);
	}

	private static int bodyLength(int content) {
		var buf = Wire.buffer();
		try {
			Snapshot.CODEC.encode(buf, snapshot(new byte[content]));
			return buf.readableBytes();
		} finally {
			buf.release();
		}
	}

	/** A part frame whose declared payload length disagrees with the bytes it actually carries. */
	private static byte[] craftedPartFrame(int declared, int carried) {
		var buf = Wire.buffer();
		try {
			buf.writeUUID(SESSION);
			buf.writeVarLong(1L);
			buf.writeVarInt(0);
			buf.writeVarInt(1);
			buf.writeUtf(WORLD.toString(), SnapshotPackets.MAX_DIMENSION_CHARS);
			buf.writeInt(0);
			buf.writeInt(0);
			buf.writeVarLong(1L);
			buf.writeVarLong(0L);
			buf.writeVarLong(0L);
			buf.writeVarInt(declared);
			for (int index = 0; index < carried; index++) {
				buf.writeByte(1);
			}
			byte[] frame = new byte[buf.readableBytes() + 1];
			frame[0] = SnapshotRelay.SNAPSHOT_PART;
			buf.getBytes(buf.readerIndex(), frame, 1, buf.readableBytes());
			return frame;
		} finally {
			buf.release();
		}
	}

	private static Snapshot snapshot(byte[] bytes) {
		return new Snapshot(SESSION, WORLD, 1, 2, 40, 3, 1, bytes);
	}
}
