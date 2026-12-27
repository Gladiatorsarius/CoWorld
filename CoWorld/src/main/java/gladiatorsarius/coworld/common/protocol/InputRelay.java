package gladiatorsarius.coworld.common.protocol;

import gladiatorsarius.coworld.common.protocol.InputPackets.Delivery;
import gladiatorsarius.coworld.common.protocol.InputPackets.Watermark;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;

/**
 * The loopback-link frames that carry an outside action to the child and the owner's acknowledgement back.
 *
 * <p>Same shape as the other link frames: one tag byte and the payload's own encoding, with tags outside the handover,
 * cycle and snapshot values so a reader routes a frame without decoding it as something else. Both payloads are
 * size-bounded by their own encodings, so a frame this class builds always fits the link's frame bound; a frame that
 * does not fit, or that is not one of ours, is refused on the way in rather than truncated.
 */
public final class InputRelay {
	/** Frame tag for one sequenced action on its way to the owner. */
	public static final byte DELIVERY = 0x42;
	/** Frame tag for one owner's applied watermark on its way back. */
	public static final byte WATERMARK = 0x43;

	private InputRelay() {
	}

	/** The frame that carries this delivery. */
	public static byte[] deliveryFrame(Delivery delivery) {
		if (delivery == null) throw new IllegalArgumentException("no delivery to frame");
		return frame(DELIVERY, Delivery.CODEC, delivery);
	}

	/** The frame that carries this watermark. */
	public static byte[] watermarkFrame(Watermark watermark) {
		if (watermark == null) throw new IllegalArgumentException("no watermark to frame");
		return frame(WATERMARK, Watermark.CODEC, watermark);
	}

	/** Whether this frame is a delivery, so a reader can route it without trying to decode it. */
	public static boolean isDeliveryFrame(byte[] frame) {
		return isOurs(frame, DELIVERY);
	}

	/** Whether this frame is a watermark. */
	public static boolean isWatermarkFrame(byte[] frame) {
		return isOurs(frame, WATERMARK);
	}

	/** The delivery one frame carries. Another kind of frame, a truncated one or one with trailing bytes is refused. */
	public static Delivery delivery(byte[] frame) {
		return payload(frame, DELIVERY, Delivery.CODEC, "not an input delivery frame");
	}

	/** The watermark one frame carries, on the same terms. */
	public static Watermark watermark(byte[] frame) {
		return payload(frame, WATERMARK, Watermark.CODEC, "not an input watermark frame");
	}

	/**
	 * Whether this frame is one of ours: this tag, at least the tag and one payload byte, and no longer than the link
	 * carries. The payload's own decoding is what decides the rest.
	 */
	private static boolean isOurs(byte[] frame, byte tag) {
		return frame != null && frame.length >= 2 && frame.length <= SubServerLink.MAX_FRAME_BYTES
			&& frame[0] == tag;
	}

	private static <T> byte[] frame(byte tag, net.minecraft.network.codec.StreamCodec<FriendlyByteBuf, T> codec,
			T value) {
		FriendlyByteBuf body = new FriendlyByteBuf(Unpooled.buffer());
		try {
			codec.encode(body, value);
			int length = body.readableBytes();
			byte[] frame = new byte[length + 1];
			frame[0] = tag;
			body.getBytes(body.readerIndex(), frame, 1, length);
			return frame;
		} finally {
			body.release();
		}
	}

	private static <T> T payload(byte[] frame, byte tag, net.minecraft.network.codec.StreamCodec<FriendlyByteBuf, T> codec,
			String refusal) {
		if (!isOurs(frame, tag)) throw new IllegalArgumentException(refusal);
		FriendlyByteBuf body = new FriendlyByteBuf(Unpooled.wrappedBuffer(frame, 1, frame.length - 1));
		try {
			T value = codec.decode(body);
			if (body.isReadable()) throw new IllegalArgumentException("trailing bytes after an input message");
			return value;
		} finally {
			body.release();
		}
	}
}
