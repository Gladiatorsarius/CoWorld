package gladiatorsarius.coworld.common.handover;

import gladiatorsarius.coworld.common.protocol.RejoinPackets;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

class HashRelayTest {
	private static final Identifier OVERWORLD = Identifier.withDefaultNamespace("overworld");

	@Test
	void aRequestCrossesTheLoopbackAndComesBackWhole() {
		var request = new HashRelay.Request(OVERWORLD,
			List.of(new HashRelay.Ask(0, 0), new HashRelay.Ask(-4, 12), new HashRelay.Ask(300, -300)));

		CustomPacketPayload decoded = HandoverRelay.payload(HandoverRelay.frame(request));

		var round = assertInstanceOf(HashRelay.Request.class, decoded);
		assertEquals(OVERWORLD, round.dimension());
		assertEquals(request.chunks(), round.chunks());
	}

	@Test
	void aReplyCrossesTheLoopbackAndComesBackWhole() {
		var reply = new HashRelay.Reply(OVERWORLD,
			List.of(new HashRelay.Held(1, 2, digest(1)), new HashRelay.Held(-3, -4, digest(2))));

		CustomPacketPayload decoded = HandoverRelay.payload(HandoverRelay.frame(reply));

		var round = assertInstanceOf(HashRelay.Reply.class, decoded);
		assertEquals(OVERWORLD, round.dimension());
		assertEquals(2, round.chunks().size());
		assertEquals(1, round.chunks().getFirst().x());
		assertArrayEquals(digest(1), round.chunks().getFirst().digest());
	}

	@Test
	void anEmptyReplyIsAValidAnswerForChunksTheChildDoesNotHold() {
		CustomPacketPayload decoded = HandoverRelay.payload(HandoverRelay.frame(
			new HashRelay.Reply(OVERWORLD, List.of())));

		assertEquals(0, assertInstanceOf(HashRelay.Reply.class, decoded).chunks().size());
	}

	@Test
	void aRequestNamesAtLeastOneChunkAndNeverMoreThanTheBound() {
		assertThrows(IllegalArgumentException.class, () -> new HashRelay.Request(OVERWORLD, List.of()));
		assertThrows(IllegalArgumentException.class, () -> new HashRelay.Request(OVERWORLD, asks(
			HashRelay.MAX_CHUNKS + 1)));
		new HashRelay.Request(OVERWORLD, asks(HashRelay.MAX_CHUNKS));
	}

	@Test
	void aRequestCannotAskForTheSameChunkTwice() {
		assertThrows(IllegalArgumentException.class, () -> new HashRelay.Request(OVERWORLD,
			List.of(new HashRelay.Ask(1, 1), new HashRelay.Ask(1, 1))));
	}

	@Test
	void aReplyNeverCarriesMoreThanTheBound() {
		var held = new ArrayList<HashRelay.Held>(HashRelay.MAX_CHUNKS + 1);
		for (int index = 0; index <= HashRelay.MAX_CHUNKS; index++) {
			held.add(new HashRelay.Held(index, 0, digest(1)));
		}

		assertThrows(IllegalArgumentException.class, () -> new HashRelay.Reply(OVERWORLD, held));
	}

	@Test
	void aRequestNamesItsOwnPayloadType() {
		var request = new HashRelay.Request(OVERWORLD, List.of(new HashRelay.Ask(0, 0)));

		assertEquals(HashRelay.Request.TYPE, request.type());
	}

	@Test
	void aReplyNamesItsOwnPayloadType() {
		var reply = new HashRelay.Reply(OVERWORLD, List.of());

		assertEquals(HashRelay.Reply.TYPE, reply.type());
	}

	@Test
	void aReplyCarriesUpToTheBoundInclusive() {
		var held = new ArrayList<HashRelay.Held>(HashRelay.MAX_CHUNKS);
		for (int index = 0; index < HashRelay.MAX_CHUNKS; index++) {
			held.add(new HashRelay.Held(index, 0, digest(1)));
		}

		assertEquals(HashRelay.MAX_CHUNKS, new HashRelay.Reply(OVERWORLD, held).chunks().size());
	}

	@Test
	void aHeldHashIsExactlyOneDigestAndIsCopied() {
		byte[] given = digest(1);
		var held = new HashRelay.Held(0, 0, given);

		given[0] = (byte) 99;
		assertArrayEquals(digest(1), held.digest(), "the constructor keeps its own copy");

		assertThrows(IllegalArgumentException.class, () -> new HashRelay.Held(0, 0, new byte[31]));
	}

	@Test
	void aDamagedFrameIsRefusedRatherThanRepaired() {
		FriendlyByteBuf buf = new FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
		HashRelay.Request.CODEC.encode(buf, new HashRelay.Request(OVERWORLD, List.of(new HashRelay.Ask(0, 0))));
		buf.writeByte(0);
		byte[] body = new byte[buf.readableBytes()];
		buf.readBytes(body);
		byte[] frame = new byte[body.length + 1];
		frame[0] = HandoverRelay.HASH_REQUEST;
		System.arraycopy(body, 0, frame, 1, body.length);

		assertThrows(IllegalArgumentException.class, () -> HandoverRelay.payload(frame));
	}

	@Test
	void aChunkKeyThatIsNotInTheRequestCannotBeAnsweredFor() {
		// The reply carries only what it is asked for; a count the bytes cannot carry is refused.
		FriendlyByteBuf buf = new FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
		buf.writeUtf(OVERWORLD.toString());
		buf.writeVarInt(HashRelay.MAX_CHUNKS);

		assertThrows(IllegalArgumentException.class, () -> HashRelay.Reply.CODEC.decode(buf));
	}

	@Test
	void aFrameWithAnUnknownTagIsRefused() {
		byte[] frame = {99, 0, 0};

		assertThrows(IllegalArgumentException.class, () -> HandoverRelay.payload(frame));
	}

	private static List<HashRelay.Ask> asks(int count) {
		var asks = new ArrayList<HashRelay.Ask>(count);
		for (int index = 0; index < count; index++) asks.add(new HashRelay.Ask(index, 0));
		return asks;
	}

	private static byte[] digest(int seed) {
		byte[] digest = new byte[RejoinPackets.HASH_BYTES];
		for (int index = 0; index < digest.length; index++) digest[index] = (byte) (seed * 13 + index);
		return digest;
	}
}
