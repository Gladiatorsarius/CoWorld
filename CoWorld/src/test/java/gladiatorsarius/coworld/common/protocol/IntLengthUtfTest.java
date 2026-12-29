package gladiatorsarius.coworld.common.protocol;

import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The length-prefixed UTF reader on its own, because a Hello or a cache manifest only ever reaches it through the
 * lenient decoder, which turns every refusal into the same invalid Hello. Read directly, the reader's guards are
 * distinguishable: an empty string, a length past the caller's bound, and a length past the bytes that are there are
 * three different refusals, and a string that fills its frame exactly is not one.
 */
class IntLengthUtfTest {
	@Test
	void readsAStringThatExactlyFillsTheBuffer() throws Exception {
		// A frame that ends where its string ends is inside the guard; one that declares a byte more is not.
		FriendlyByteBuf buf = Wire.buffer();
		Wire.utf(buf, "abc");

		assertEquals("abc", CoWorldPackets.readIntLengthUtf(buf, 4096));
	}

	@Test
	void refusesAStringLongerThanTheMaximum() {
		FriendlyByteBuf buf = Wire.buffer();
		Wire.utf(buf, "abcd");

		Check.rejects(() -> CoWorldPackets.readIntLengthUtf(buf, 3));
	}

	@Test
	void refusesAZeroLengthString() {
		FriendlyByteBuf buf = Wire.buffer();
		buf.writeInt(0);

		Check.rejects(() -> CoWorldPackets.readIntLengthUtf(buf, 3));
	}

	@Test
	void refusesANegativeLength() {
		FriendlyByteBuf buf = Wire.buffer();
		buf.writeInt(-1);

		Check.rejects(() -> CoWorldPackets.readIntLengthUtf(buf, 3));
	}

	@Test
	void refusesAStringWithFewerBytesThanItsLength() {
		FriendlyByteBuf buf = Wire.buffer();
		buf.writeInt(5);
		buf.writeBytes(new byte[3]);

		Check.rejects(() -> CoWorldPackets.readIntLengthUtf(buf, 4096));
	}
}
