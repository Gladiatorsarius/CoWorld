package gladiatorsarius.coworld.common.handover;

import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.protocol.HandoverShadowPackets;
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
 * <p>The handover messages cross here, and so do the two rejoin hash messages a client and its child exchange
 * when the child has to say which cached chunks it still holds, and the two shadow hash messages of an optional
 * verification, which the destination child answers. Nothing else rides this link, so a payload of any other type is
 * refused instead of being sent to a child that could not decode it.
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
	/** The player's own state on its way to the side that has to become authoritative for them. */
	public static final byte PLAYER_STATE = 11;
	/** Where a frozen player is, from the child simulating them to the real server and on to their client. */
	public static final byte PLAYER_POSITION = 12;
	/** The child no longer simulates this player: the real server has their state back. */
	public static final byte PLAYER_RELEASE = 13;
	/**
	 * The preparation half of a cross-owner consolidation, which rides the same link because the two endpoints reach
	 * each other only through the client: the real server asks for the observation, the source answers with it.
	 */
	public static final byte PREPARE_REQUEST = 21;
	public static final byte PREPARED = 22;
	/** The source's answer that it holds the exact consolidation attempt an offer named, or has let it go. */
	public static final byte ATTEMPT = 23;
	/** The shadow hash exchange of a committed handover: the real server asks, the destination answers. */
	public static final byte SHADOW_REQUEST = 14;
	public static final byte SHADOW_REPORT = 15;
	/** How much room the child's snapshot intake has left, which the client's relay waits on. */
	public static final byte INTAKE_ROOM = 16;
	/** Destination to coordinator: this child dropped one snapshot, with the reason it gave. Advisory. */
	public static final byte SNAPSHOT_REFUSED = 17;
	/**
	 * The destination's answer that one attempt's unit will not install at this child, which the real server ends the
	 * attempt on rather than waiting for its offer timeout.
	 */
	public static final byte INSTALL_REFUSED = 24;
	/** The child's messages to the real server. */
	public static final byte READY = 5;
	public static final byte FINAL_MARKER = 6;
	public static final byte INSTALLED = 7;
	public static final byte ABORT_APPLIED = 8;
	/** One frame, bounded like every other frame on this link. */
	public static final int MAX_FRAME_BYTES = SubServerLink.MAX_FRAME_BYTES;

	private HandoverRelay() {
	}

	/**
	 * The frame for one handover message, tagged with its own kind. Every message on this link is capped
	 * below one frame, and the link refuses a frame over its limit, so the bound is checked where a frame
	 * arrives and not a second time here.
	 */
	public static byte[] frame(CustomPacketPayload payload) {
		if (payload == null) {
			throw new IllegalArgumentException("no handover message to frame");
		}
		byte tag = tag(payload);
		FriendlyByteBuf body = new FriendlyByteBuf(Unpooled.buffer());
		try {
			encode(body, payload);
			int length = body.readableBytes();
			byte[] frame = new byte[length + 1];
			frame[0] = tag;
			body.readBytes(frame, 1, length);
			return frame;
		} finally {
			body.release();
		}
	}

	/**
	 * Whether this frame is one of the messages this relay carries, so a reader can route it without trying to decode
	 * another kind. The link carries input and cycle frames too, and they are not handover messages.
	 */
	public static boolean isHandoverFrame(byte[] frame) {
		if (frame == null || frame.length < 2) return false;
		return switch (frame[0]) {
			case OFFER, STOP, COMMIT, ABORT, READY, FINAL_MARKER, INSTALLED, ABORT_APPLIED, HASH_REQUEST, HASH_REPLY,
				PLAYER_STATE, PLAYER_POSITION, PLAYER_RELEASE, SHADOW_REQUEST, SHADOW_REPORT, INTAKE_ROOM,
				PREPARE_REQUEST, PREPARED, ATTEMPT, INSTALL_REFUSED, SNAPSHOT_REFUSED -> true;
			default -> false;
		};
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
			case HandoverPackets.InstallRefused ignored -> INSTALL_REFUSED;
			case HandoverPackets.AbortApplied ignored -> ABORT_APPLIED;
			case HashRelay.Request ignored -> HASH_REQUEST;
			case HashRelay.Reply ignored -> HASH_REPLY;
			case gladiatorsarius.coworld.common.protocol.PlayerStatePackets.Transfer ignored -> PLAYER_STATE;
			case gladiatorsarius.coworld.common.protocol.PlayerPosition ignored -> PLAYER_POSITION;
			case gladiatorsarius.coworld.common.protocol.PlayerRelease ignored -> PLAYER_RELEASE;
			case gladiatorsarius.coworld.common.protocol.ConsolidationPackets.PrepareRequest ignored -> PREPARE_REQUEST;
			case gladiatorsarius.coworld.common.protocol.ConsolidationPackets.Prepared ignored -> PREPARED;
			case gladiatorsarius.coworld.common.protocol.ConsolidationPackets.Attempt ignored -> ATTEMPT;
			case HandoverShadowPackets.ShadowHashRequest ignored -> SHADOW_REQUEST;
			case HandoverShadowPackets.ShadowHashReport ignored -> SHADOW_REPORT;
			case HandoverPackets.IntakeRoom ignored -> INTAKE_ROOM;
			case HandoverPackets.SnapshotRefused ignored -> SNAPSHOT_REFUSED;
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
			case HandoverPackets.InstallRefused value -> HandoverPackets.InstallRefused.CODEC.encode(body, value);
			case HandoverPackets.AbortApplied value -> HandoverPackets.AbortApplied.CODEC.encode(body, value);
			case HashRelay.Request value -> HashRelay.Request.CODEC.encode(body, value);
			case HashRelay.Reply value -> HashRelay.Reply.CODEC.encode(body, value);
			case gladiatorsarius.coworld.common.protocol.PlayerStatePackets.Transfer value ->
				gladiatorsarius.coworld.common.protocol.PlayerStatePackets.Transfer.CODEC.encode(body, value);
			case gladiatorsarius.coworld.common.protocol.PlayerPosition value ->
				gladiatorsarius.coworld.common.protocol.PlayerPosition.CODEC.encode(body, value);
			case gladiatorsarius.coworld.common.protocol.PlayerRelease value ->
				gladiatorsarius.coworld.common.protocol.PlayerRelease.CODEC.encode(body, value);
			case gladiatorsarius.coworld.common.protocol.ConsolidationPackets.PrepareRequest value ->
				gladiatorsarius.coworld.common.protocol.ConsolidationPackets.PrepareRequest.CODEC.encode(body, value);
			case gladiatorsarius.coworld.common.protocol.ConsolidationPackets.Prepared value ->
				gladiatorsarius.coworld.common.protocol.ConsolidationPackets.Prepared.CODEC.encode(body, value);
			case gladiatorsarius.coworld.common.protocol.ConsolidationPackets.Attempt value ->
				gladiatorsarius.coworld.common.protocol.ConsolidationPackets.Attempt.CODEC.encode(body, value);
			case HandoverShadowPackets.ShadowHashRequest value ->
				HandoverShadowPackets.ShadowHashRequest.CODEC.encode(body, value);
			case HandoverShadowPackets.ShadowHashReport value ->
				HandoverShadowPackets.ShadowHashReport.CODEC.encode(body, value);
			case HandoverPackets.IntakeRoom value -> HandoverPackets.IntakeRoom.CODEC.encode(body, value);
			case HandoverPackets.SnapshotRefused value -> HandoverPackets.SnapshotRefused.CODEC.encode(body, value);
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
			case INSTALL_REFUSED -> HandoverPackets.InstallRefused.CODEC.decode(body);
			case ABORT_APPLIED -> HandoverPackets.AbortApplied.CODEC.decode(body);
			case HASH_REQUEST -> HashRelay.Request.CODEC.decode(body);
			case HASH_REPLY -> HashRelay.Reply.CODEC.decode(body);
			case PLAYER_STATE -> gladiatorsarius.coworld.common.protocol.PlayerStatePackets.Transfer.CODEC.decode(body);
			case PLAYER_POSITION -> gladiatorsarius.coworld.common.protocol.PlayerPosition.CODEC.decode(body);
			case PLAYER_RELEASE -> gladiatorsarius.coworld.common.protocol.PlayerRelease.CODEC.decode(body);
			case PREPARE_REQUEST ->
				gladiatorsarius.coworld.common.protocol.ConsolidationPackets.PrepareRequest.CODEC.decode(body);
			case PREPARED -> gladiatorsarius.coworld.common.protocol.ConsolidationPackets.Prepared.CODEC.decode(body);
			case ATTEMPT -> gladiatorsarius.coworld.common.protocol.ConsolidationPackets.Attempt.CODEC.decode(body);
			case SHADOW_REQUEST -> HandoverShadowPackets.ShadowHashRequest.CODEC.decode(body);
			case SHADOW_REPORT -> HandoverShadowPackets.ShadowHashReport.CODEC.decode(body);
			case INTAKE_ROOM -> HandoverPackets.IntakeRoom.CODEC.decode(body);
			case SNAPSHOT_REFUSED -> HandoverPackets.SnapshotRefused.CODEC.decode(body);
			default -> throw new IllegalArgumentException("unknown handover frame tag");
		};
	}
}
