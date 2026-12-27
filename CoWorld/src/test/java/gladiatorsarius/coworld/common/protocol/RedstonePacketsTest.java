package gladiatorsarius.coworld.common.protocol;

import gladiatorsarius.coworld.common.redstone.BandSummary;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The band summary payload on the wire: what it carries, and every way a frame is refused.
 *
 * <p>The payload is remote input, so a frame that does not describe a whole summary inside the bound has to be
 * refused rather than read as a short band.
 */
class RedstonePacketsTest {
	private static final int MIN_Y = -64;
	private static final int MAX_Y = -32;

	private static BandSummary summary() {
		int[] indices = new int[BandSummary.cells(MIN_Y, MAX_Y)];
		indices[0] = 1;
		return new BandSummary("test:world", -2, -2, -1, -2, -2, -2, 3, 7,
			"26.3", "4f9c", 1, MIN_Y, MAX_Y, true,
			List.of("minecraft:air", "minecraft:stone"), indices,
			List.of(), List.of(), List.of());
	}

	private static FriendlyByteBuf frame(int declaredLength, int payloadBytes) {
		FriendlyByteBuf buf = Wire.buffer();
		buf.writeVarInt(declaredLength);
		buf.writeBytes(new byte[payloadBytes]);
		return buf;
	}

	@Test
	void namesTheSummaryType() {
		assertEquals("coworld", RedstonePackets.Band.TYPE.id().getNamespace());
		assertEquals("band_summary", RedstonePackets.Band.TYPE.id().getPath());
		assertEquals(RedstonePackets.Band.TYPE, new RedstonePackets.Band(summary()).type());
	}

	@Test
	void rejectsAMissingSummary() {
		Check.rejects(() -> new RedstonePackets.Band(null));
		Check.accepts(() -> new RedstonePackets.Band(summary()));
	}

	@Test
	void roundTripsTheSummaryThroughItsFrame() {
		BandSummary sent = summary();
		FriendlyByteBuf buf = Wire.buffer();

		RedstonePackets.Band.CODEC.encode(buf, new RedstonePackets.Band(sent));
		RedstonePackets.Band decoded = RedstonePackets.Band.CODEC.decode(buf);

		assertEquals(sent.dimension(), decoded.summary().dimension());
		assertEquals(sent.palette(), decoded.summary().palette());
		assertArrayEquals(sent.indices(), decoded.summary().indices());
		assertEquals(sent.toBytes().length, decoded.summary().toBytes().length);
	}

	@Test
	void refusesAZeroLengthFrame() {
		assertThrows(IllegalArgumentException.class,
			() -> RedstonePackets.Band.CODEC.decode(frame(0, 4)));
	}

	@Test
	void refusesAFrameOverTheSummaryLimit() {
		FriendlyByteBuf buf = Wire.buffer();
		buf.writeVarInt(RedstonePackets.BAND_SUMMARY_LIMIT + 1);

		assertThrows(IllegalArgumentException.class, () -> RedstonePackets.Band.CODEC.decode(buf));
	}

	@Test
	void refusesAFrameShorterThanItsDeclaredLength() {
		assertThrows(IllegalArgumentException.class,
			() -> RedstonePackets.Band.CODEC.decode(frame(16, 4)));
	}

	@Test
	void refusesAnUnreadableSummary() {
		FriendlyByteBuf buf = Wire.buffer();
		buf.writeVarInt(8);
		buf.writeBytes(new byte[8]);

		assertThrows(RuntimeException.class, () -> RedstonePackets.Band.CODEC.decode(buf));
	}

	@Test
	void theLimitIsTheSummarysOwnBound() {
		assertEquals(BandSummary.MAX_SUMMARY_BYTES, RedstonePackets.BAND_SUMMARY_LIMIT);
		assertTrue(RedstonePackets.BAND_SUMMARY_LIMIT > 0);
	}
}
