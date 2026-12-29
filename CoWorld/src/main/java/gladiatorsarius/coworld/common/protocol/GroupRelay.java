package gladiatorsarius.coworld.common.protocol;

import gladiatorsarius.coworld.common.protocol.GroupPackets.EntityGroupState;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import java.util.Objects;

/**
 * The loopback-link frame that carries one entity group from the client to its child.
 *
 * <p>Same shape as the other link frames: one tag byte and the payload's own encoding, with a tag outside the
 * handover, snapshot and input ranges so a reader routes it without decoding it as something else. The link's frame
 * bound is smaller than the payload's own, so a group that does not fit is refused here rather than truncated: a
 * group installed short would be neither the old authority nor the new one.
 */
public final class GroupRelay {
	/** Frame tag for one entity group. Distinct from every handover, snapshot and input tag. */
	public static final byte GROUP = 0x45;

	/** Frame tag for one group's install answer, on its way back from the child. */
	public static final byte GROUP_INSTALLED = 0x46;


	private GroupRelay() {
	}

	/** The frame that carries one install answer. */
	public static byte[] installedFrame(GroupPackets.GroupInstalled answer) {
		if (answer == null) throw new IllegalArgumentException("no answer to frame");
		FriendlyByteBuf body = new FriendlyByteBuf(Unpooled.buffer());
		try {
			GroupPackets.GroupInstalled.CODEC.encode(body, answer);
			int length = body.readableBytes();
			byte[] payload = new byte[length];
			body.getBytes(body.readerIndex(), payload, 0, length);
			return framed(GROUP_INSTALLED, payload);
		} finally {
			body.release();
		}
	}

	/**
	 * One link frame: the tag, then the body. The body has to leave room for the tag, and a body at the link's
	 * frame limit is refused rather than written, so a reader never sees a frame it cannot hold.
	 */
	static byte[] framed(byte tag, byte[] body) {
		Objects.requireNonNull(body, "body");
		if (body.length >= SubServerLink.MAX_FRAME_BYTES) {
			throw new IllegalArgumentException("frame body does not fit one link frame");
		}
		byte[] frame = new byte[body.length + 1];
		frame[0] = tag;
		System.arraycopy(body, 0, frame, 1, body.length);
		return frame;
	}

	/** Whether this frame is an install answer. */
	public static boolean isInstalledFrame(byte[] frame) {
		return frame != null && frame.length >= 2 && frame[0] == GROUP_INSTALLED;
	}

	/** The install answer one frame carries. Another kind of frame, a truncated one or trailing bytes is refused. */
	public static GroupPackets.GroupInstalled installedPayload(byte[] frame) {
		if (!isInstalledFrame(frame)) {
			throw new IllegalArgumentException("not an install answer frame");
		}
		FriendlyByteBuf body = new FriendlyByteBuf(Unpooled.wrappedBuffer(frame, 1, frame.length - 1));
		try {
			GroupPackets.GroupInstalled answer = GroupPackets.GroupInstalled.CODEC.decode(body);
			if (body.isReadable()) throw new IllegalArgumentException("trailing bytes after an install answer");
			return answer;
		} finally {
			body.release();
		}
	}

	/** The frame that carries this group. */
	public static byte[] frame(EntityGroupState group) {
		if (group == null) throw new IllegalArgumentException("no group to frame");
		FriendlyByteBuf body = new FriendlyByteBuf(Unpooled.buffer());
		try {
			EntityGroupState.CODEC.encode(body, group);
			int length = body.readableBytes();
			byte[] payload = new byte[length];
			body.getBytes(body.readerIndex(), payload, 0, length);
			return framed(GROUP, payload);
		} finally {
			body.release();
		}
	}

	/** Whether this frame is an entity group, so a reader can route it without trying to decode it. */
	public static boolean isGroupFrame(byte[] frame) {
		return frame != null && frame.length >= 2 && frame[0] == GROUP;
	}

	/** The group one frame carries. Another kind of frame, a truncated one or one with trailing bytes is refused. */
	public static EntityGroupState payload(byte[] frame) {
		if (!isGroupFrame(frame)) {
			throw new IllegalArgumentException("not an entity group frame");
		}
		FriendlyByteBuf body = new FriendlyByteBuf(Unpooled.wrappedBuffer(frame, 1, frame.length - 1));
		try {
			EntityGroupState group = EntityGroupState.CODEC.decode(body);
			if (body.isReadable()) throw new IllegalArgumentException("trailing bytes after an entity group");
			return group;
		} finally {
			body.release();
		}
	}
}
