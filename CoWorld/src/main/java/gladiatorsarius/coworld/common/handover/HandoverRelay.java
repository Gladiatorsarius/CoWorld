package gladiatorsarius.coworld.common.handover;

import gladiatorsarius.coworld.common.protocol.GroupPackets;
import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.protocol.SubServerLink;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * The frame format that carries one handover message over the loopback link between a client and its child.
 *
 * <p>The real server and the child are two Minecraft endpoints that only reach each other through the client,
 * so a handover message has to survive one hop as bytes. This is that hop: a one-byte tag names the message and
 * the rest is the message's own codec output, so the two endpoints cannot disagree about a field order.
 *
 * <p>A frame is bounded by the link's own frame limit and refused rather than truncated. An unknown tag, a
 * frame too short to hold a tag, an oversized frame and trailing bytes after a decoded message all refuse: a
 * handover message that arrives damaged must not be repaired into a plausible one, because the next step would
 * act on a transfer nobody agreed to.
 *
 * <p>The handover messages cross here, and so do the two rejoin hash messages a client and its child exchange when the
 * child has to say which cached chunks it still holds, and the two entity group messages a transfer needs: the group's
 * state to the child that installs it and the child's confirmation back. Nothing else rides this link, so a payload
 * of any other type is refused instead of being sent to a child that could not decode it.
 */
public final class HandoverRelay {
	/** The real server's messages to the child. */
	public static final byte OFFER = 1;
	public static final byte STOP = 2;
	public static final byte COMMIT = 3;
	public static final byte ABORT = 4;
	/** The rejoin hash exchange between a client and its child, which rides the same link. */
	public static final byte HASH_REQUEST = 9;
	public static final byte HASH_REPLY = 10;
	/** One entity group's state, on its way to the child that installs it. */
	public static final byte GROUP_STATE = 11;
	/** The child's confirmation that a group it was sent is installed. */
	public static final byte GROUP_INSTALLED = 12;
	/** The child's messages to the real server. */
	public static final byte READY = 5;
	public static final byte FINAL_MARKER = 6;
	public static final byte INSTALLED = 7;
	public static final byte ABORT_APPLIED = 8;
	/** One frame, bounded like every other frame on this link. */
	public static final int MAX_FRAME_BYTES = SubServerLink.MAX_FRAME_BYTES;

	private HandoverRelay() {
	}

	/** The frame for one handover message, tagged with its own kind. */
	public static byte[] frame(CustomPacketPayload payload) {
		if (payload == null) {
			throw new IllegalArgumentException("no handover message to frame");
		}
		byte tag = tag(payload);
		FriendlyByteBuf body = new FriendlyByteBuf(Unpooled.buffer());
		try {
			encode(body, payload);
			int length = body.readableBytes();
			if (length + 1 > MAX_FRAME_BYTES) {
				throw new IllegalArgumentException("handover frame exceeds the link limit");
			}
			byte[] frame = new byte[length + 1];
			frame[0] = tag;
			body.readBytes(frame, 1, length);
			return frame;
		} finally {
			body.release();
		}
	}

	/** The handover message one frame carries. */
	public static CustomPacketPayload payload(byte[] frame) {
		if (frame == null || frame.length < 2 || frame.length > MAX_FRAME_BYTES) {
			throw new IllegalArgumentException("handover frame is outside its bound");
		}
		FriendlyByteBuf body = new FriendlyByteBuf(Unpooled.wrappedBuffer(frame, 1, frame.length - 1));
		try {
			CustomPacketPayload payload = decode(frame[0], body);
			if (body.isReadable()) {
				throw new IllegalArgumentException("trailing bytes after a handover message");
			}
			return payload;
		} finally {
			body.release();
		}
	}

	private static byte tag(CustomPacketPayload payload) {
		return switch (payload) {
			case HandoverPackets.Offer ignored -> OFFER;
			case HandoverPackets.Stop ignored -> STOP;
			case HandoverPackets.Commit ignored -> COMMIT;
			case HandoverPackets.Abort ignored -> ABORT;
			case HandoverPackets.Ready ignored -> READY;
			case HandoverPackets.FinalMarker ignored -> FINAL_MARKER;
			case HandoverPackets.Installed ignored -> INSTALLED;
			case HandoverPackets.AbortApplied ignored -> ABORT_APPLIED;
			case HashRelay.Request ignored -> HASH_REQUEST;
			case HashRelay.Reply ignored -> HASH_REPLY;
			case GroupPackets.EntityGroupState ignored -> GROUP_STATE;
			case GroupPackets.EntityGroupInstalled ignored -> GROUP_INSTALLED;
			default -> throw new IllegalArgumentException("payload does not cross the handover link");
		};
	}

	private static void encode(FriendlyByteBuf body, CustomPacketPayload payload) {
		switch (payload) {
			case HandoverPackets.Offer value -> HandoverPackets.Offer.CODEC.encode(body, value);
			case HandoverPackets.Stop value -> HandoverPackets.Stop.CODEC.encode(body, value);
			case HandoverPackets.Commit value -> HandoverPackets.Commit.CODEC.encode(body, value);
			case HandoverPackets.Abort value -> HandoverPackets.Abort.CODEC.encode(body, value);
			case HandoverPackets.Ready value -> HandoverPackets.Ready.CODEC.encode(body, value);
			case HandoverPackets.FinalMarker value -> HandoverPackets.FinalMarker.CODEC.encode(body, value);
			case HandoverPackets.Installed value -> HandoverPackets.Installed.CODEC.encode(body, value);
			case HandoverPackets.AbortApplied value -> HandoverPackets.AbortApplied.CODEC.encode(body, value);
			case HashRelay.Request value -> HashRelay.Request.CODEC.encode(body, value);
			case HashRelay.Reply value -> HashRelay.Reply.CODEC.encode(body, value);
			case GroupPackets.EntityGroupState value -> GroupPackets.EntityGroupState.CODEC.encode(body, value);
			case GroupPackets.EntityGroupInstalled value -> GroupPackets.EntityGroupInstalled.CODEC.encode(body, value);
			default -> throw new IllegalArgumentException("payload does not cross the handover link");
		}
	}

	private static CustomPacketPayload decode(byte tag, FriendlyByteBuf body) {
		return switch (tag) {
			case OFFER -> HandoverPackets.Offer.CODEC.decode(body);
			case STOP -> HandoverPackets.Stop.CODEC.decode(body);
			case COMMIT -> HandoverPackets.Commit.CODEC.decode(body);
			case ABORT -> HandoverPackets.Abort.CODEC.decode(body);
			case READY -> HandoverPackets.Ready.CODEC.decode(body);
			case FINAL_MARKER -> HandoverPackets.FinalMarker.CODEC.decode(body);
			case INSTALLED -> HandoverPackets.Installed.CODEC.decode(body);
			case ABORT_APPLIED -> HandoverPackets.AbortApplied.CODEC.decode(body);
			case HASH_REQUEST -> HashRelay.Request.CODEC.decode(body);
			case HASH_REPLY -> HashRelay.Reply.CODEC.decode(body);
			case GROUP_STATE -> GroupPackets.EntityGroupState.CODEC.decode(body);
			case GROUP_INSTALLED -> GroupPackets.EntityGroupInstalled.CODEC.decode(body);
			default -> throw new IllegalArgumentException("unknown handover frame tag");
		};
	}
}
