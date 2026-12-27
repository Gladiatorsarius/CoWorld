package gladiatorsarius.coworld.common.protocol;

import gladiatorsarius.coworld.common.protocol.SnapshotPackets.Snapshot;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;

/**
 * The loopback-link frame that carries one chunk snapshot from the client to its child.
 *
 * <p>Same shape as the other link frames: one tag byte and the payload's own encoding, with a tag outside the
 * handover and cycle ranges so a reader routes it without decoding it as something else. One snapshot has to fit
 * the link's frame bound; a snapshot that does not is refused rather than truncated.
 */
public final class SnapshotRelay {
	/** Frame tag for one chunk snapshot. Distinct from every handover tag and from the cycle tag. */
	public static final byte SNAPSHOT = 0x41;

	private SnapshotRelay() {
	}

	/** The frame that carries this snapshot. */
	public static byte[] frame(Snapshot snapshot) {
		if (snapshot == null) throw new IllegalArgumentException("no snapshot to frame");
		FriendlyByteBuf body = new FriendlyByteBuf(Unpooled.buffer());
		try {
			Snapshot.CODEC.encode(body, snapshot);
			int length = body.readableBytes();
			// The frame is the tag plus the body, so the body has to leave room for that one byte.
			if (length >= SubServerLink.MAX_FRAME_BYTES) {
				throw new IllegalArgumentException("snapshot does not fit a link frame");
			}
			byte[] frame = new byte[length + 1];
			frame[0] = SNAPSHOT;
			body.getBytes(body.readerIndex(), frame, 1, length);
			return frame;
		} finally {
			body.release();
		}
	}

	/** Whether this frame is a snapshot, so a reader can route it without trying to decode it. */
	public static boolean isSnapshotFrame(byte[] frame) {
		return frame != null && frame.length >= 2 && frame[0] == SNAPSHOT;
	}

	/** The snapshot one frame carries. Another kind of frame, a truncated one or one with trailing bytes is refused. */
	public static Snapshot payload(byte[] frame) {
		if (!isSnapshotFrame(frame) || frame.length > SubServerLink.MAX_FRAME_BYTES) {
			throw new IllegalArgumentException("not a snapshot frame");
		}
		FriendlyByteBuf body = new FriendlyByteBuf(Unpooled.wrappedBuffer(frame, 1, frame.length - 1));
		try {
			Snapshot snapshot = Snapshot.CODEC.decode(body);
			if (body.isReadable()) throw new IllegalArgumentException("trailing bytes after a snapshot");
			return snapshot;
		} finally {
			body.release();
		}
	}
}
