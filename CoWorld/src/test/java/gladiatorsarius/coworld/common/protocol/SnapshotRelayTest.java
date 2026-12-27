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
	void noSnapshotIsNoFrame() {
		assertThrows(IllegalArgumentException.class, () -> SnapshotRelay.frame(null));
	}

	private static Snapshot snapshot(byte[] bytes) {
		return new Snapshot(new UUID(0L, 0xAA), WORLD, 1, 2, 40, 3, 1, bytes);
	}
}
