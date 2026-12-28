package gladiatorsarius.coworld.common.protocol;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.UUID;

import static gladiatorsarius.coworld.common.protocol.InputPackets.ACTION_LIMIT;
import static gladiatorsarius.coworld.common.protocol.InputPackets.BlockUpdate;
import static gladiatorsarius.coworld.common.protocol.InputPackets.Delivery;
import static gladiatorsarius.coworld.common.protocol.InputPackets.Scope;
import static gladiatorsarius.coworld.common.protocol.InputPackets.Watermark;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class InputPacketsTest {
	@BeforeAll
	static void bootstrapRegistry() {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
	}

	private static final UUID OWNER = new UUID(0L, 3L);
	private static final UUID CAUSE = new UUID(0L, 4L);
	private static final Identifier DIMENSION = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final Scope SCOPE = new Scope(DIMENSION, 12, -34, OWNER, 7L);
	private static final byte[] ACTION = {1, 2, 3};

	@Test
	void accountedBytesCountsTheEncodedDelivery() {
		var delivery = new Delivery(SCOPE, 3, CAUSE, new byte[] {1, 2, 3, 4, 5, 6, 7});
		var buf = new FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());

		Delivery.CODEC.encode(buf, delivery);

		assertEquals(buf.readableBytes(), InputPackets.accountedBytes(delivery),
			"the budget is charged for the bytes the message actually carries");
	}

	@Test
	void accountedBytesCountsMultiByteFields() {
		byte[] action = new byte[300];
		Arrays.fill(action, (byte) 7);
		var delivery = new Delivery(new Scope(DIMENSION, 12, -34, OWNER, 300L), 20_000L, CAUSE, action);
		var buf = new FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());

		Delivery.CODEC.encode(buf, delivery);

		assertEquals(buf.readableBytes(), InputPackets.accountedBytes(delivery),
			"a sequence, generation and action long enough to need more than one varint byte are counted too");
	}

	@Test
	void accountedBytesCountsEveryWidthOfAField() {
		// Every width of the sequence and the generation, and the widest values an int field can take: the count is what
		// the encoder wrote, so a count that stops early or never stops cannot pass this.
		long[] values = {1L, 127L, 128L, 16_383L, 16_384L, 2_097_151L, 2_097_152L, Integer.MAX_VALUE,
			Integer.MAX_VALUE + 1L, Long.MAX_VALUE};
		for (long value : values) {
			var delivery = new Delivery(new Scope(DIMENSION, Integer.MAX_VALUE, Integer.MIN_VALUE, OWNER, value),
				value, CAUSE, ACTION);
			var buf = new FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());

			Delivery.CODEC.encode(buf, delivery);

			assertEquals(buf.readableBytes(), InputPackets.accountedBytes(delivery),
				"the count at width " + value);
		}
	}

	@Test
	void scopeRejectsIncompleteIdentity() {
		Check.rejects(() -> new Scope(null, 0, 0, OWNER, 1));
		Check.rejects(() -> new Scope(DIMENSION, 0, 0, null, 1));
		Check.rejects(() -> new Scope(DIMENSION, 0, 0, OWNER, -1));
	}

	@Test
	void scopeAcceptsZeroGeneration() {
		Check.accepts(() -> new Scope(DIMENSION, 0, 0, OWNER, 0));
	}

	@Test
	void deliveryRejectsIncompleteIdentity() {
		Check.rejects(() -> new Delivery(null, 1, CAUSE, ACTION));
		Check.rejects(() -> new Delivery(SCOPE, 1, null, ACTION));
	}

	@Test
	void deliveryRejectsSequenceBelowOne() {
		Check.rejects(() -> new Delivery(SCOPE, 0, CAUSE, ACTION));
		Check.rejects(() -> new Delivery(SCOPE, -1, CAUSE, ACTION));
	}

	@Test
	void deliveryRejectsEmptyAndOversizedActions() {
		Check.rejects(() -> new Delivery(SCOPE, 1, CAUSE, null));
		Check.rejects(() -> new Delivery(SCOPE, 1, CAUSE, new byte[0]));
		Check.rejects(() -> new Delivery(SCOPE, 1, CAUSE, new byte[ACTION_LIMIT + 1]));
	}

	@Test
	void deliveryAcceptsOneByteAndTheLargestAction() {
		Check.accepts(() -> new Delivery(SCOPE, 1, CAUSE, new byte[1]));
		Check.accepts(() -> new Delivery(SCOPE, Long.MAX_VALUE, CAUSE, new byte[ACTION_LIMIT]));
	}

	@Test
	void deliveryCopiesTheActionInAndOut() {
		byte[] given = {9, 9, 9};
		Delivery delivery = new Delivery(SCOPE, 1, CAUSE, given);
		given[0] = 0;
		assertArrayEquals(new byte[]{9, 9, 9}, delivery.action());
		delivery.action()[1] = 0;
		assertArrayEquals(new byte[]{9, 9, 9}, delivery.action());
	}

	@Test
	void deliveryTypeIsItsOwnMessage() {
		assertEquals(Delivery.TYPE, new Delivery(SCOPE, 1, CAUSE, ACTION).type());
		assertFalse(Delivery.TYPE.equals(Watermark.TYPE));
	}

	@Test
	void deliveryRoundTripsEveryField() {
		FriendlyByteBuf buf = Wire.buffer();
		Delivery.CODEC.encode(buf, new Delivery(SCOPE, 42L, CAUSE, ACTION));

		Delivery decoded = Delivery.CODEC.decode(buf);

		assertEquals(DIMENSION, decoded.scope().dimension());
		assertEquals(12, decoded.scope().x());
		assertEquals(-34, decoded.scope().z());
		assertEquals(OWNER, decoded.scope().ownerSession());
		assertEquals(7L, decoded.scope().generation());
		assertEquals(42L, decoded.sequence());
		assertEquals(CAUSE, decoded.cause());
		assertArrayEquals(ACTION, decoded.action());
	}

	@Test
	void deliveryRoundTripsTheLargestAction() {
		byte[] action = new byte[ACTION_LIMIT];
		Arrays.fill(action, (byte) 5);
		FriendlyByteBuf buf = Wire.buffer();
		Delivery.CODEC.encode(buf, new Delivery(SCOPE, 1, CAUSE, action));

		assertArrayEquals(action, Delivery.CODEC.decode(buf).action());
	}

	@Test
	void deliveryCodecRejectsTrailingBytes() {
		FriendlyByteBuf buf = Wire.buffer();
		Delivery.CODEC.encode(buf, new Delivery(SCOPE, 1, CAUSE, ACTION));
		buf.writeByte(0);

		Check.rejects(() -> Delivery.CODEC.decode(buf));
	}

	@Test
	void deliveryDecodeRejectsAnEmptyOrOversizedAction() {
		FriendlyByteBuf empty = Wire.buffer();
		writeScope(empty);
		empty.writeVarLong(1L);
		empty.writeUUID(CAUSE);
		empty.writeVarInt(0);
		Check.rejects(() -> Delivery.CODEC.decode(empty));

		FriendlyByteBuf oversized = Wire.buffer();
		writeScope(oversized);
		oversized.writeVarLong(1L);
		oversized.writeUUID(CAUSE);
		oversized.writeVarInt(ACTION_LIMIT + 1);
		Check.rejects(() -> Delivery.CODEC.decode(oversized));
	}

	@Test
	void watermarkRejectsIncompleteScopeAndNegativeFloor() {
		Check.rejects(() -> new Watermark(null, 0));
		Check.rejects(() -> new Watermark(SCOPE, -1));
	}

	@Test
	void watermarkAcceptsNothingApplied() {
		Check.accepts(() -> new Watermark(SCOPE, 0));
	}

	@Test
	void watermarkTypeIsItsOwnMessage() {
		assertEquals(Watermark.TYPE, new Watermark(SCOPE, 0).type());
		assertFalse(Watermark.TYPE.equals(Delivery.TYPE));
	}

	@Test
	void watermarkRoundTripsEveryField() {
		FriendlyByteBuf buf = Wire.buffer();
		Watermark.CODEC.encode(buf, new Watermark(SCOPE, 9L));

		Watermark decoded = Watermark.CODEC.decode(buf);

		assertEquals(SCOPE, decoded.scope());
		assertEquals(9L, decoded.lastAppliedSequence());
	}

	@Test
	void watermarkCodecRejectsTrailingBytes() {
		FriendlyByteBuf buf = Wire.buffer();
		Watermark.CODEC.encode(buf, new Watermark(SCOPE, 9L));
		buf.writeByte(0);

		Check.rejects(() -> Watermark.CODEC.decode(buf));
	}

	@Test
	void blockUpdateRejectsMissingOrOversizedState() {
		Check.rejects(() -> new BlockUpdate(0, 0, 0, null));
		Check.rejects(() -> new BlockUpdate(0, 0, 0, ""));
		Check.rejects(() -> new BlockUpdate(0, 0, 0, "s".repeat(BlockUpdate.MAX_STATE_CHARS + 1)));
	}

	@Test
	void blockUpdateAcceptsTheShortestAndLongestState() {
		Check.accepts(() -> new BlockUpdate(0, 0, 0, "s"));
		Check.accepts(() -> new BlockUpdate(0, 0, 0, "s".repeat(BlockUpdate.MAX_STATE_CHARS)));
	}

	@Test
	void blockUpdateRoundTripsEveryField() {
		FriendlyByteBuf buf = Wire.buffer();
		BlockUpdate.CODEC.encode(buf, new BlockUpdate(-5, 70, 900, "minecraft:stone"));

		BlockUpdate decoded = BlockUpdate.CODEC.decode(buf);

		assertEquals(-5, decoded.x());
		assertEquals(70, decoded.y());
		assertEquals(900, decoded.z());
		assertEquals("minecraft:stone", decoded.state());
	}

	@Test
	void blockUpdateCodecRejectsTrailingBytes() {
		FriendlyByteBuf buf = Wire.buffer();
		BlockUpdate.CODEC.encode(buf, new BlockUpdate(0, 0, 0, "minecraft:stone"));
		buf.writeByte(0);

		Check.rejects(() -> BlockUpdate.CODEC.decode(buf));
	}

	@Test
	void blockUpdateParsesAKnownState() {
		assertEquals(Blocks.STONE.defaultBlockState(),
			new BlockUpdate(0, 0, 0, "minecraft:stone").parseState(BuiltInRegistries.BLOCK));
		assertEquals(Blocks.OAK_STAIRS.defaultBlockState().setValue(net.minecraft.world.level.block.StairBlock.FACING,
				net.minecraft.core.Direction.EAST),
			new BlockUpdate(0, 0, 0, "minecraft:oak_stairs[facing=east]")
				.parseState(BuiltInRegistries.BLOCK));
	}

	@Test
	void blockUpdateRefusesAStateItCannotParse() {
		Check.rejects(() -> new BlockUpdate(0, 0, 0, "minecraft:not_a_block")
			.parseState(BuiltInRegistries.BLOCK));
		Check.rejects(() -> new BlockUpdate(0, 0, 0, "minecraft:stone[not_a_property=true]")
			.parseState(BuiltInRegistries.BLOCK));
	}

	@Test
	void aDeliveryCarriesTheBlockUpdateKind() {
		BlockUpdate update = new BlockUpdate(3, 64, 5, "minecraft:redstone_block");
		FriendlyByteBuf action = Wire.buffer();
		BlockUpdate.CODEC.encode(action, update);
		byte[] bytes = new byte[action.readableBytes()];
		action.readBytes(bytes);

		FriendlyByteBuf buf = Wire.buffer();
		Delivery.CODEC.encode(buf, new Delivery(SCOPE, 1, CAUSE, bytes));
		Delivery decoded = Delivery.CODEC.decode(buf);

		FriendlyByteBuf back = new FriendlyByteBuf(io.netty.buffer.Unpooled.wrappedBuffer(decoded.action()));
		assertEquals(update, BlockUpdate.CODEC.decode(back));
	}

	private static void writeScope(FriendlyByteBuf buf) {
		buf.writeUtf(DIMENSION.toString());
		buf.writeInt(12);
		buf.writeInt(-34);
		buf.writeUUID(OWNER);
		buf.writeVarLong(7L);
	}
}
