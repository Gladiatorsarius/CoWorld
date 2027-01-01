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

	@Test
	void aTwoByteFrameIsAlreadyACycleFrame() {
		assertTrue(CycleRelay.isCycleFrame(new byte[] {CycleRelay.CYCLE, 0}));
	}

	@Test
	void aFrameOfExactlyTheLinkBoundIsReadAndRefusedForItsBodyNotItsKind() {
		var compressed = BatchCompression.compress(new byte[] {1, 2, 3});
		var frame = new byte[SubServerLink.MAX_FRAME_BYTES];
		frame[0] = CycleRelay.CYCLE;
		System.arraycopy(compressed, 0, frame, 1, compressed.length);

		assertTrue(CycleRelay.isCycleFrame(frame), "a frame at the bound is still a cycle frame");
		var refused = assertThrows(IllegalArgumentException.class, () -> CycleRelay.payload(frame));
		assertEquals("trailing bytes after a compressed batch", refused.getMessage(),
			"a frame at the bound must be read, and refused for what it carries");
	}

	@Test
	void aBodyOneByteUnderTheBoundFillsAFrameAndOneAtTheBoundIsRefused() {
		var frame = CycleRelay.frame(tunedToCompressedSize(SubServerLink.MAX_FRAME_BYTES - 1));
		assertEquals(SubServerLink.MAX_FRAME_BYTES, frame.length, "a body one byte under the bound must fill a frame");

		var atTheBound = tunedToCompressedSize(SubServerLink.MAX_FRAME_BYTES);
		assertThrows(IllegalArgumentException.class, () -> CycleRelay.frame(atTheBound));
	}

	/** A cycle whose encoded body deflates to exactly {@code target} bytes, tuned through its one record's payload. */
	private static Cycle tunedToCompressedSize(int target) {
		int payloadBytes = target;
		for (int attempt = 0; attempt < 8; attempt++) {
			var cycle = cycleWithPayload(payloadBytes);
			int actual = BatchCompression.compress(encodedBody(cycle)).length;
			if (actual == target) return cycle;
			payloadBytes += target - actual;
		}
		throw new AssertionError("could not tune a cycle body to exactly " + target + " bytes");
	}

	private static byte[] encodedBody(Cycle cycle) {
		var buffer = io.netty.buffer.Unpooled.buffer();
		var body = new net.minecraft.network.FriendlyByteBuf(buffer);
		try {
			Cycle.CODEC.encode(body, cycle);
			byte[] encoded = new byte[body.readableBytes()];
			body.getBytes(body.readerIndex(), encoded);
			return encoded;
		} finally {
			body.release();
		}
	}

	private static Cycle cycleWithPayload(int payloadBytes) {
		var payload = new byte[payloadBytes];
		new java.util.Random(11L).nextBytes(payload);
		var change = new Change(CHUNK, 0, 1, 0, payload);
		return new Cycle(1, Map.of(new History(OVERWORLD, new UUID(0L, 7L)),
			new Frontier(0, 1, Map.of(CHUNK, new Boundary(1, 0)), Set.of())), Map.of(CHUNK, change));
	}

}
