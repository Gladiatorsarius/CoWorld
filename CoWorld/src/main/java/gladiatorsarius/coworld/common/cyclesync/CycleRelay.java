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
 * instead of decoded as something else.
 *
 * <p>One cycle has to fit the link's frame bound. A cycle that does not is refused here rather than truncated: the
 * producer has to keep a cycle inside the bound, and a refused cycle is a missed heartbeat the real server will
 * eventually age out. Compression of the record bodies is the producer's decision, not this frame's.
 */
public final class CycleRelay {
	/** Frame tag for a completed cycle. Distinct from every handover tag. */
	public static final byte CYCLE = 0x40;

	private CycleRelay() {
	}

	/** The frame that carries this cycle. */
	public static byte[] frame(Cycle cycle) {
		if (cycle == null) throw new IllegalArgumentException("no cycle to frame");
		FriendlyByteBuf body = new FriendlyByteBuf(Unpooled.buffer());
		try {
			Cycle.CODEC.encode(body, cycle);
			int length = body.readableBytes();
			if (length + 1 > SubServerLink.MAX_FRAME_BYTES) {
				throw new IllegalArgumentException("cycle does not fit a link frame");
			}
			byte[] frame = new byte[length + 1];
			frame[0] = CYCLE;
			body.getBytes(body.readerIndex(), frame, 1, length);
			return frame;
		} finally {
			body.release();
		}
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
		FriendlyByteBuf body = new FriendlyByteBuf(Unpooled.wrappedBuffer(frame, 1, frame.length - 1));
		try {
			Cycle cycle = Cycle.CODEC.decode(body);
			if (body.isReadable()) throw new IllegalArgumentException("trailing bytes after a cycle");
			return cycle;
		} finally {
			body.release();
		}
	}
}
