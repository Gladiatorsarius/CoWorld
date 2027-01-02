package gladiatorsarius.coworld.common.cyclesync;

import gladiatorsarius.coworld.common.protocol.CyclePackets.Cycle;
import gladiatorsarius.coworld.common.protocol.SubServerLink;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;

/**
 * The loopback-link frame that carries one completed cycle from the child to the client, which relays it to the
 * real server unchanged.
 *
 * <p>Same shape as the handover frames: one tag byte and the payload's own encoding. The tag is outside the
 * handover range on purpose, so the two relays cannot read each other's frames and a mis-routed frame is refused
 * instead of decoded as something else. The tag stays outside the compressed body, so a reader still routes a cycle
 * without decoding anything.
 *
 * <p>docs/delta-sync.md makes one completed cycle one compressed batch per tick, so the body travels deflated through
 * {@link BatchCompression}. The link's frame bound applies to the frame as it is sent, which is the compressed one; a
 * cycle that does not fit is refused here rather than truncated, and the producer has to keep a cycle inside the bound.
 * A refused cycle is a missed heartbeat the real server will eventually age out.
 */
public final class CycleRelay {
	/** Frame tag for a completed cycle. Distinct from every handover tag. */
	public static final byte CYCLE = 0x40;
	/**
	 * The largest batch one frame may expand to. A record body is a few dozen bytes, so a cycle that fits the frame
	 * bound expands to a few multiples of it; the ceiling keeps a small frame from becoming an unbounded buffer.
	 */
	public static final int MAX_BATCH_BYTES = 4 * SubServerLink.MAX_FRAME_BYTES;

	private CycleRelay() {
	}

	/**
	 * The frame that carries this cycle: its tag, then the deflated body. The body is deflated before the frame bound is
	 * checked, because the bound is about what crosses the link.
	 */
	public static byte[] frame(Cycle cycle) {
		if (cycle == null) throw new IllegalArgumentException("no cycle to frame");
		FriendlyByteBuf body = new FriendlyByteBuf(Unpooled.buffer());
		byte[] compressed;
		try {
			Cycle.CODEC.encode(body, cycle);
			byte[] encoded = new byte[body.readableBytes()];
			body.getBytes(body.readerIndex(), encoded);
			compressed = BatchCompression.compress(encoded);
		} finally {
			body.release();
		}
		// The frame is this body plus its tag byte, so a body at the bound or past it cannot fit one.
		if (compressed.length >= SubServerLink.MAX_FRAME_BYTES) {
			throw new IllegalArgumentException("cycle does not fit a link frame");
		}
		byte[] frame = new byte[compressed.length + 1];
		frame[0] = CYCLE;
		System.arraycopy(compressed, 0, frame, 1, compressed.length);
		return frame;
	}

	/** Whether this frame is a completed cycle, so a reader can route it without trying to decode it. */
	public static boolean isCycleFrame(byte[] frame) {
		return frame != null && frame.length >= 2 && frame[0] == CYCLE;
	}

	/** The cycle one frame carries. A frame of another kind, a truncated one or one with trailing bytes is refused. */
	public static Cycle payload(byte[] frame) {
		if (!isCycleFrame(frame) || frame.length > SubServerLink.MAX_FRAME_BYTES) {
			throw new IllegalArgumentException("not a completed-cycle frame");
		}
		byte[] decoded = BatchCompression.decompress(
			java.util.Arrays.copyOfRange(frame, 1, frame.length), MAX_BATCH_BYTES);
		FriendlyByteBuf body = new FriendlyByteBuf(Unpooled.wrappedBuffer(decoded));
		try {
			Cycle cycle = Cycle.CODEC.decode(body);
			if (body.isReadable()) throw new IllegalArgumentException("trailing bytes after a cycle");
			return cycle;
		} finally {
			body.release();
		}
	}
}
