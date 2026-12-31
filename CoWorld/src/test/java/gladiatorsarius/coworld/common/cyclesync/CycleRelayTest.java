package gladiatorsarius.coworld.common.cyclesync;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Boundary;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Change;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Frontier;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.common.protocol.CyclePackets.Cycle;
import gladiatorsarius.coworld.common.protocol.SubServerLink;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CycleRelayTest {
	private static final String OVERWORLD = "minecraft:overworld";
	private static final Chunk CHUNK = new Chunk(OVERWORLD, 0, 0);

	@Test
	void roundTripsACycleThroughOneFrame() {
		var cycle = heartbeat();

		var decoded = CycleRelay.payload(CycleRelay.frame(cycle));

		assertEquals(cycle.sequence(), decoded.sequence());
		assertEquals(cycle.frontiers(), decoded.frontiers());
		assertTrue(decoded.records().isEmpty());
	}

	@Test
	void aHandoverFrameIsNotACycleFrame() {
		byte[] handover = {0x01, 0x00};

		assertFalse(CycleRelay.isCycleFrame(handover));
		assertThrows(IllegalArgumentException.class, () -> CycleRelay.payload(handover));
	}

	@Test
	void aTruncatedFrameIsRefused() {
		assertFalse(CycleRelay.isCycleFrame(new byte[] {CycleRelay.CYCLE}));
		assertFalse(CycleRelay.isCycleFrame(null));
		assertThrows(IllegalArgumentException.class, () -> CycleRelay.payload(new byte[] {CycleRelay.CYCLE}));
	}

	@Test
	void trailingBytesAreRefused() {
		var frame = CycleRelay.frame(heartbeat());
		var padded = java.util.Arrays.copyOf(frame, frame.length + 1);

		assertTrue(CycleRelay.isCycleFrame(padded));
		assertThrows(IllegalArgumentException.class, () -> CycleRelay.payload(padded));
	}

	@Test
	void aCycleTooBigForTheLinkIsRefusedRatherThanTruncated() {
		// The frame carries the batch deflated, so the bound is about the compressed size: a body that compresses away
		// would fit, and this case needs one that does not.
		var incompressible = new byte[SubServerLink.MAX_FRAME_BYTES];
		new java.util.Random(7L).nextBytes(incompressible);
		var big = new Change(CHUNK, 0, 1, 0, incompressible);
		var cycle = new Cycle(1, Map.of(new History(OVERWORLD, new UUID(0L, 7L)),
			new Frontier(0, 1, Map.of(CHUNK, new Boundary(1, 0)), Set.of())), Map.of(CHUNK, big));

		assertThrows(IllegalArgumentException.class, () -> CycleRelay.frame(cycle));
	}

	@Test
	void noCycleIsNoFrame() {
		assertThrows(IllegalArgumentException.class, () -> CycleRelay.frame(null));
	}

	private static Cycle heartbeat() {
		return new Cycle(3, Map.of(new History(OVERWORLD, new UUID(0L, 7L)),
			new Frontier(2, 40, Map.of(CHUNK, new Boundary(5, 1)), Set.of())), Map.of());
	}

	/** The shortest frame that can be a cycle is the tag and one byte of body. */
	@Test
	void theShortestFrameIsStillACycleFrame() {
		assertTrue(CycleRelay.isCycleFrame(new byte[]{CycleRelay.CYCLE, 0}));
	}

	@Test
	void aFrameOfOneByteIsNotACycleFrame() {
		assertFalse(CycleRelay.isCycleFrame(new byte[]{CycleRelay.CYCLE}));
	}
}
