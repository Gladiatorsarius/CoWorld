package gladiatorsarius.coworld.common.protocol;

import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static gladiatorsarius.coworld.common.protocol.SnapshotPackets.Snapshot;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SnapshotRelayTest {
	private static final Identifier WORLD = Identifier.withDefaultNamespace("overworld");

	@Test
	void roundTripsASnapshotThroughOneFrame() {
		var snapshot = snapshot(new byte[] {4, 5, 6});

		var decoded = SnapshotRelay.payload(SnapshotRelay.frame(snapshot));

		assertEquals(snapshot.sessionId(), decoded.sessionId());
		assertEquals(snapshot.version(), decoded.version());
		assertArrayEquals(snapshot.canonical(), decoded.canonical());
	}

	@Test
	void anotherKindOfFrameIsNotASnapshot() {
		assertFalse(SnapshotRelay.isSnapshotFrame(new byte[] {0x40, 0}));
		assertFalse(SnapshotRelay.isSnapshotFrame(new byte[] {SnapshotRelay.SNAPSHOT}));
		assertFalse(SnapshotRelay.isSnapshotFrame(null));
		assertThrows(IllegalArgumentException.class, () -> SnapshotRelay.payload(new byte[] {0x40, 0}));
	}

	@Test
	void trailingBytesAreRefused() {
		var frame = SnapshotRelay.frame(snapshot(new byte[] {1}));
		var padded = java.util.Arrays.copyOf(frame, frame.length + 1);

		assertTrue(SnapshotRelay.isSnapshotFrame(padded));
		assertThrows(IllegalArgumentException.class, () -> SnapshotRelay.payload(padded));
	}

	@Test
	void aSnapshotTooBigForTheLinkIsRefusedRatherThanTruncated() {
		var big = snapshot(new byte[SubServerLink.MAX_FRAME_BYTES]);

		assertThrows(IllegalArgumentException.class, () -> SnapshotRelay.frame(big));
	}

	@Test
	void aTwoByteSnapshotFrameIsAFrame() {
		assertTrue(SnapshotRelay.isSnapshotFrame(new byte[] {SnapshotRelay.SNAPSHOT, 0}));
	}

	@Test
	void aSnapshotThatExactlyFitsTheLinkIsAccepted() {
		var snapshot = snapshot(new byte[contentFor(SubServerLink.MAX_FRAME_BYTES - 1)]);

		var frame = SnapshotRelay.frame(snapshot);

		assertEquals(SubServerLink.MAX_FRAME_BYTES, frame.length);
		assertArrayEquals(snapshot.canonical(), SnapshotRelay.payload(frame).canonical());
	}

	@Test
	void aSnapshotWhoseBodyIsExactlyTheBoundIsRefused() {
		var snapshot = snapshot(new byte[contentFor(SubServerLink.MAX_FRAME_BYTES)]);

		assertThrows(IllegalArgumentException.class, () -> SnapshotRelay.frame(snapshot));
	}

	@Test
	void aFrameOverTheLinkBoundIsRefusedEvenWhenItsBodyDecodes() {
		// Exactly one byte over: the body alone is a valid snapshot, so only the frame bound can refuse it.
		var snapshot = snapshot(new byte[contentFor(SubServerLink.MAX_FRAME_BYTES)]);
		byte[] body = encode(snapshot);
		byte[] frame = new byte[body.length + 1];
		frame[0] = SnapshotRelay.SNAPSHOT;
		System.arraycopy(body, 0, frame, 1, body.length);

		assertEquals(SubServerLink.MAX_FRAME_BYTES + 1, frame.length);
		assertTrue(SnapshotRelay.isSnapshotFrame(frame));
		assertThrows(IllegalArgumentException.class, () -> SnapshotRelay.payload(frame));
	}

	/** The content length whose encoding is exactly {@code encoded} bytes, measured rather than assumed. */
	private static int contentFor(int encoded) {
		int probe = 1_000_000;
		int overhead = encode(snapshot(new byte[probe])).length - probe;
		return encoded - overhead;
	}

	private static byte[] encode(Snapshot snapshot) {
		var buf = Wire.buffer();
		Snapshot.CODEC.encode(buf, snapshot);
		byte[] body = new byte[buf.readableBytes()];
		buf.getBytes(buf.readerIndex(), body);
		buf.release();
		return body;
	}

	@Test
	void noSnapshotIsNoFrame() {
		assertThrows(IllegalArgumentException.class, () -> SnapshotRelay.frame(null));
	}

	private static Snapshot snapshot(byte[] bytes) {
		return new Snapshot(new UUID(0L, 0xAA), WORLD, 1, 2, 40, 3, 1, bytes);
	}
}
