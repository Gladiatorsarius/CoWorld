package gladiatorsarius.coworld.common.protocol;

import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static gladiatorsarius.coworld.common.protocol.InputPackets.BlockUpdate;
import static gladiatorsarius.coworld.common.protocol.InputPackets.Delivery;
import static gladiatorsarius.coworld.common.protocol.InputPackets.Scope;
import static gladiatorsarius.coworld.common.protocol.InputPackets.Watermark;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InputRelayTest {
	private static final UUID OWNER = new UUID(0L, 61L);
	private static final UUID CAUSE = new UUID(0L, 62L);
	private static final Scope SCOPE = new Scope(Identifier.fromNamespaceAndPath("minecraft", "overworld"), 5, -9,
		OWNER, 4L);
	private static final Delivery DELIVERY = new Delivery(SCOPE, 7L, CAUSE, new byte[]{1, 2, 3});
	private static final Watermark WATERMARK = new Watermark(SCOPE, 7L);

	@Test
	void aDeliveryRoundTripsThroughItsFrame() {
		byte[] frame = InputRelay.deliveryFrame(DELIVERY);

		assertTrue(InputRelay.isDeliveryFrame(frame));
		assertFalse(InputRelay.isWatermarkFrame(frame));
		Delivery decoded = InputRelay.delivery(frame);
		assertEquals(DELIVERY.scope(), decoded.scope());
		assertEquals(7L, decoded.sequence());
		assertEquals(CAUSE, decoded.cause());
		assertArrayEquals(new byte[]{1, 2, 3}, decoded.action());
	}

	@Test
	void aWatermarkRoundTripsThroughItsFrame() {
		byte[] frame = InputRelay.watermarkFrame(WATERMARK);

		assertTrue(InputRelay.isWatermarkFrame(frame));
		assertFalse(InputRelay.isDeliveryFrame(frame));
		assertEquals(WATERMARK, InputRelay.watermark(frame));
	}

	@Test
	void theTwoKindsDoNotReadEachOther() {
		byte[] delivery = InputRelay.deliveryFrame(DELIVERY);
		byte[] watermark = InputRelay.watermarkFrame(WATERMARK);

		Check.rejects(() -> InputRelay.delivery(watermark));
		Check.rejects(() -> InputRelay.watermark(delivery));
	}

	@Test
	void aFrameOfAnotherKindOrATruncatedOneIsNotOurs() {
		byte[] otherKind = InputRelay.deliveryFrame(DELIVERY);
		otherKind[0] = 0x40;

		assertFalse(InputRelay.isDeliveryFrame(null));
		assertFalse(InputRelay.isDeliveryFrame(new byte[0]));
		assertFalse(InputRelay.isDeliveryFrame(new byte[]{InputRelay.DELIVERY}));
		assertFalse(InputRelay.isWatermarkFrame(new byte[]{InputRelay.WATERMARK}));
		assertFalse(InputRelay.isDeliveryFrame(otherKind));
		assertFalse(InputRelay.isWatermarkFrame(otherKind));
		Check.rejects(() -> InputRelay.delivery(null));
		Check.rejects(() -> InputRelay.delivery(new byte[]{InputRelay.DELIVERY}));
		Check.rejects(() -> InputRelay.watermark(new byte[]{InputRelay.WATERMARK}));
		Check.rejects(() -> InputRelay.watermark(new byte[0]));
	}

	@Test
	void aFrameWithTrailingBytesIsRefused() {
		byte[] delivery = withTrailing(InputRelay.deliveryFrame(DELIVERY));
		byte[] watermark = withTrailing(InputRelay.watermarkFrame(WATERMARK));

		Check.rejects(() -> InputRelay.delivery(delivery));
		Check.rejects(() -> InputRelay.watermark(watermark));
	}

	@Test
	void aTagWithOnePayloadByteIsAlreadyOurs() {
		assertTrue(InputRelay.isDeliveryFrame(new byte[]{InputRelay.DELIVERY, 0}));
		assertTrue(InputRelay.isWatermarkFrame(new byte[]{InputRelay.WATERMARK, 0}));
	}

	@Test
	void aFrameAtTheLinkBoundIsOursAndOneByteOverIsNot() {
		byte[] atBound = new byte[SubServerLink.MAX_FRAME_BYTES];
		atBound[0] = InputRelay.DELIVERY;
		byte[] overBound = new byte[SubServerLink.MAX_FRAME_BYTES + 1];
		overBound[0] = InputRelay.WATERMARK;

		assertTrue(InputRelay.isDeliveryFrame(atBound));
		assertFalse(InputRelay.isDeliveryFrame(overBound));
		assertFalse(InputRelay.isWatermarkFrame(overBound));
		Check.rejects(() -> InputRelay.watermark(overBound));
	}

	@Test
	void aFrameThatDoesNotFitTheLinkIsRefused() {
		byte[] oversized = new byte[SubServerLink.MAX_FRAME_BYTES + 1];
		oversized[0] = InputRelay.DELIVERY;

		Check.rejects(() -> InputRelay.delivery(oversized));
		oversized[0] = InputRelay.WATERMARK;
		Check.rejects(() -> InputRelay.watermark(oversized));
	}

	@Test
	void nothingToFrameIsRefused() {
		Check.rejects(() -> InputRelay.deliveryFrame(null));
		Check.rejects(() -> InputRelay.watermarkFrame(null));
	}

	@Test
	void aBlockUpdatePayloadSurvivesTheDeliveryFrame() {
		byte[] frame = InputRelay.deliveryFrame(new Delivery(SCOPE, 1L, CAUSE,
			action(new BlockUpdate(1, 70, 3, "minecraft:stone"))));

		var decoded = InputRelay.delivery(frame);

		assertEquals(new BlockUpdate(1, 70, 3, "minecraft:stone"), BlockUpdate.CODEC.decode(
			new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.wrappedBuffer(decoded.action()))));
	}

	private static byte[] action(BlockUpdate update) {
		net.minecraft.network.FriendlyByteBuf buf =
			new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
		BlockUpdate.CODEC.encode(buf, update);
		byte[] bytes = new byte[buf.readableBytes()];
		buf.readBytes(bytes);
		buf.release();
		return bytes;
	}

	private static byte[] withTrailing(byte[] frame) {
		byte[] extended = new byte[frame.length + 1];
		System.arraycopy(frame, 0, extended, 0, frame.length);
		return extended;
	}
}
