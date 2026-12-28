package gladiatorsarius.coworld.common.protocol;

import gladiatorsarius.coworld.common.protocol.RejoinPackets.Answer;
import gladiatorsarius.coworld.common.protocol.RejoinPackets.ChunkAnswers;
import gladiatorsarius.coworld.common.protocol.RejoinPackets.ChunkHashes;
import gladiatorsarius.coworld.common.protocol.RejoinPackets.Decision;
import gladiatorsarius.coworld.common.protocol.RejoinPackets.Entry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RejoinPacketsTest {
	private static final UUID SESSION = new UUID(0, 7);
	private static final Identifier OVERWORLD = Identifier.withDefaultNamespace("overworld");

	@Test
	void hashesRoundTripEveryEntry() {
		var entries = List.of(entry(0, 0, 1), entry(-3, 12, 2), entry(Integer.MIN_VALUE, Integer.MAX_VALUE, 3));
		var value = new ChunkHashes(SESSION, OVERWORLD, entries);

		ChunkHashes decoded = roundTrip(value);

		assertEquals(SESSION, decoded.sessionId());
		assertEquals(OVERWORLD, decoded.dimension());
		assertEquals(entries.size(), decoded.entries().size());
		for (int index = 0; index < entries.size(); index++) {
			assertEquals(entries.get(index).x(), decoded.entries().get(index).x());
			assertEquals(entries.get(index).z(), decoded.entries().get(index).z());
			assertArrayEquals(entries.get(index).digest(), decoded.entries().get(index).digest());
		}
	}

	@Test
	void emptyHashesRoundTrip() {
		assertEquals(0, roundTrip(new ChunkHashes(SESSION, OVERWORLD, List.of())).entries().size());
	}

	@Test
	void rejectsDuplicateChunkKeys() {
		Check.rejects(() -> new ChunkHashes(SESSION, OVERWORLD,
			List.of(entry(1, 2, 1), entry(1, 2, 2))));
	}

	@Test
	void rejectsADigestThatIsNotOneHash() {
		Check.rejects(() -> new Entry(0, 0, new byte[31]));
		Check.rejects(() -> new Entry(0, 0, new byte[33]));
		Check.rejects(() -> new Entry(0, 0, null));
	}

	@Test
	void rejectsMoreChunksThanOneMessageMayName() {
		var entries = new ArrayList<Entry>(RejoinPackets.MAX_CHUNKS + 1);
		for (int index = 0; index <= RejoinPackets.MAX_CHUNKS; index++) entries.add(entry(index, 0, index));
		Check.rejects(() -> new ChunkHashes(SESSION, OVERWORLD, entries));
	}

	@Test
	void aFullHashMessageStaysInsideTheServerboundPayloadLimit() {
		var entries = new ArrayList<Entry>(RejoinPackets.MAX_CHUNKS);
		for (int index = 0; index < RejoinPackets.MAX_CHUNKS; index++) {
			entries.add(entry(Integer.MIN_VALUE + index, Integer.MAX_VALUE - index, index));
		}
		FriendlyByteBuf buf = Wire.buffer();
		ChunkHashes.CODEC.encode(buf, new ChunkHashes(SESSION, OVERWORLD, entries));

		assertTrue(buf.readableBytes() < RejoinPackets.MAX_ENCODED_BYTES,
			"a full message must fit one serverbound payload: " + buf.readableBytes() + " bytes");
	}

	@Test
	void aFullAnswerMessageStaysInsideTheServerboundPayloadLimit() {
		var answers = new ArrayList<Answer>(RejoinPackets.MAX_CHUNKS);
		for (int index = 0; index < RejoinPackets.MAX_CHUNKS; index++) {
			answers.add(new Answer(Integer.MIN_VALUE + index, Integer.MAX_VALUE - index,
				Decision.values()[index % Decision.values().length]));
		}
		FriendlyByteBuf buf = Wire.buffer();
		ChunkAnswers.CODEC.encode(buf, new ChunkAnswers(SESSION, OVERWORLD, answers));

		assertTrue(buf.readableBytes() < RejoinPackets.MAX_ENCODED_BYTES);
	}

	@Test
	void refusesToDecodeACountLargerThanTheBytesCarry() {
		FriendlyByteBuf buf = Wire.buffer();
		buf.writeUUID(SESSION);
		buf.writeUtf(OVERWORLD.toString());
		buf.writeVarInt(RejoinPackets.MAX_CHUNKS);

		Check.rejects(() -> ChunkHashes.CODEC.decode(buf));
	}

	@Test
	void refusesTrailingBytes() {
		FriendlyByteBuf buf = Wire.buffer();
		ChunkHashes.CODEC.encode(buf, new ChunkHashes(SESSION, OVERWORLD, List.of(entry(0, 0, 1))));
		buf.writeByte(0);

		Check.rejects(() -> ChunkHashes.CODEC.decode(buf));
	}

	@Test
	void refusesAnInvalidDimension() {
		Check.rejects(() -> new ChunkHashes(SESSION, null, List.of()));
		FriendlyByteBuf buf = Wire.buffer();
		buf.writeUUID(SESSION);
		buf.writeUtf("Not A Dimension");
		buf.writeVarInt(0);

		Check.rejects(() -> ChunkHashes.CODEC.decode(buf));
	}

	@Test
	void answersRoundTripEveryDecision() {
		var answers = List.of(new Answer(0, 0, Decision.REUSE), new Answer(-1, 5, Decision.REPLACEMENT),
			new Answer(200, -200, Decision.MISSING));

		ChunkAnswers decoded = roundTripAnswers(new ChunkAnswers(SESSION, OVERWORLD, answers));

		assertEquals(SESSION, decoded.sessionId());
		assertEquals(OVERWORLD, decoded.dimension());
		assertEquals(answers, decoded.answers());
	}

	@Test
	void rejectsAnEmptyAnswerMessage() {
		Check.rejects(() -> new ChunkAnswers(SESSION, OVERWORLD, List.of()));
	}

	@Test
	void refusesAnUnknownDecisionOnTheWire() {
		FriendlyByteBuf buf = Wire.buffer();
		buf.writeUUID(SESSION);
		buf.writeUtf(OVERWORLD.toString());
		buf.writeVarInt(1);
		buf.writeVarInt(0);
		buf.writeVarInt(0);
		buf.writeByte(9);

		Check.rejects(() -> ChunkAnswers.CODEC.decode(buf));
	}

	private static ChunkHashes roundTrip(ChunkHashes value) {
		FriendlyByteBuf buf = Wire.buffer();
		ChunkHashes.CODEC.encode(buf, value);
		return ChunkHashes.CODEC.decode(buf);
	}

	private static ChunkAnswers roundTripAnswers(ChunkAnswers value) {
		FriendlyByteBuf buf = Wire.buffer();
		ChunkAnswers.CODEC.encode(buf, value);
		return ChunkAnswers.CODEC.decode(buf);
	}

	private static Entry entry(int x, int z, int seed) {
		byte[] digest = new byte[RejoinPackets.HASH_BYTES];
		for (int index = 0; index < digest.length; index++) digest[index] = (byte) (seed + index);
		return new Entry(x, z, digest);
	}
}
