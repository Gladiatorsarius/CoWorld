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
		// The expectations are built here, not read back through the accessor that produced them: a digest accessor
		// that returned null would otherwise compare equal to itself and survive.
		int[] seeds = {1, 2, 3};
		int[] xs = {0, -3, Integer.MIN_VALUE};
		int[] zs = {0, 12, Integer.MAX_VALUE};
		for (int index = 0; index < entries.size(); index++) {
			assertEquals(xs[index], decoded.entries().get(index).x());
			assertEquals(zs[index], decoded.entries().get(index).z());
			assertArrayEquals(digestOf(seeds[index]), decoded.entries().get(index).digest());
		}
	}

	@Test
	void anEntryReturnsTheHashItWasGivenAndKeepsItsOwnCopy() {
		byte[] given = digestOf(7);
		var entry = new Entry(1, -2, given);

		assertArrayEquals(digestOf(7), entry.digest());

		given[0] = (byte) 99;
		assertArrayEquals(digestOf(7), entry.digest(), "the constructor keeps its own copy");

		byte[] returned = entry.digest();
		returned[1] = (byte) 98;
		assertArrayEquals(digestOf(7), entry.digest(), "the accessor hands out a copy");
	}

	@Test
	void aMessageReturnsItsEntriesInOrder() {
		var value = new ChunkHashes(SESSION, OVERWORLD,
			List.of(new Entry(4, 5, digestOf(1)), new Entry(-6, -7, digestOf(2))));

		List<Entry> held = value.entries();

		assertEquals(2, held.size());
		assertEquals(4, held.get(0).x());
		assertEquals(5, held.get(0).z());
		assertArrayEquals(digestOf(1), held.get(0).digest());
		assertEquals(-6, held.get(1).x());
		assertEquals(-7, held.get(1).z());
		assertArrayEquals(digestOf(2), held.get(1).digest());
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
	void anAnswerMessageCountsTheBytesItCarries() {
		var answers = new ChunkAnswers(SESSION, OVERWORLD,
			List.of(new Answer(0, 0, Decision.REUSE), new Answer(300000, -300000, Decision.REPLACEMENT)));

		long accounted = RejoinPackets.accountedBytes(answers);
		FriendlyByteBuf buf = Wire.buffer();
		ChunkAnswers.CODEC.encode(buf, answers);

		assertEquals(buf.readableBytes(), accounted, "the count is the encoder's own field layout");
	}

	@Test
	void anAnswerMessageCountsEveryWidthOfACoordinate() {
		// Every width of a coordinate, and the widest values an int coordinate can take: a count that stops early, or
		// that never stops, cannot equal what the encoder wrote here.
		int[] coordinates = {0, 1, 127, 128, 16_383, 16_384, 2_097_151, 2_097_152, Integer.MAX_VALUE,
			Integer.MIN_VALUE};
		var answers = new java.util.ArrayList<Answer>();
		for (int coordinate : coordinates) answers.add(new Answer(coordinate, -coordinate, Decision.REUSE));
		var message = new ChunkAnswers(SESSION, OVERWORLD, answers);

		long accounted = RejoinPackets.accountedBytes(message);
		FriendlyByteBuf buf = Wire.buffer();
		ChunkAnswers.CODEC.encode(buf, message);

		assertEquals(buf.readableBytes(), accounted, "the count at every coordinate width");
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

	@Test
	void eachMessageNamesItsOwnPayloadType() {
		// The type accessor is what the wire registration keys on: a message whose type() returned null would
		// encode under no id at all, and nothing else in this test exercises that accessor.
		var hashes = new ChunkHashes(SESSION, OVERWORLD, List.of(entry(0, 0, 1)));
		var answers = new ChunkAnswers(SESSION, OVERWORLD, List.of(new Answer(0, 0, Decision.REUSE)));

		assertEquals(ChunkHashes.TYPE, hashes.type());
		assertEquals(ChunkAnswers.TYPE, answers.type());
		assertEquals(ChunkHashes.ID, hashes.type().id());
		assertEquals(ChunkAnswers.ID, answers.type().id());
	}

	private static ChunkAnswers roundTripAnswers(ChunkAnswers value) {
		FriendlyByteBuf buf = Wire.buffer();
		ChunkAnswers.CODEC.encode(buf, value);
		return ChunkAnswers.CODEC.decode(buf);
	}

	private static Entry entry(int x, int z, int seed) {
		return new Entry(x, z, digestOf(seed));
	}

	/** The digest an entry with this seed carries, built without going through any accessor. */
	private static byte[] digestOf(int seed) {
		byte[] digest = new byte[RejoinPackets.HASH_BYTES];
		for (int index = 0; index < digest.length; index++) digest[index] = (byte) (seed + index);
		return digest;
	}
}
