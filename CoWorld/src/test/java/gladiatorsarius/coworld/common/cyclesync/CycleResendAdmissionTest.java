package gladiatorsarius.coworld.common.cyclesync;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static gladiatorsarius.coworld.common.cyclesync.CompletedCycles.*;
import static org.junit.jupiter.api.Assertions.*;

class CycleResendAdmissionTest {
	// The fixture supplies one session; neither the envelope nor resend history authenticates it.
	private static final UUID SESSION = new UUID(0, 1);
	private static final UUID OTHER_SESSION = new UUID(0, 2);
	private static final String DIMENSION = "minecraft:overworld";
	private static final History HISTORY = new History(DIMENSION, new UUID(0, 3));
	private static final Chunk A = new Chunk(DIMENSION, 0, 0);
	private static final Chunk B = new Chunk(DIMENSION, 1, 0);
	private static final long GENERATION = 7;
	private static final Map<History, Frontier> BASELINE = frontiers(10, 4, 6);

	private final CycleEnvelopeCodec codec = new CycleEnvelopeCodec();

	@Test
	void completeInclusiveResendPreservesExactEnvelopeBytesInOrder() {
		var history = new CycleResendHistory(5, 2_048);
		var first = encodeCycle(1);
		var second = encodeCycle(2);
		retain(history, 1, first, 101);
		retain(history, 2, second, 102);

		var batches = history.resend(1, 2, 103).orElseThrow();

		assertEquals(List.of(1L, 2L), batches.stream().map(CycleResendHistory.Batch::sequence).toList());
		assertArrayEquals(first, batches.getFirst().encoded());
		assertArrayEquals(second, batches.getLast().encoded());
	}

	@Test
	void interiorResendGapReturnsNoPartialRange() {
		var history = new CycleResendHistory(5, 2_048);
		retain(history, 1, encodeCycle(1), 101);
		retain(history, 3, encodeCycle(3), 103);
		retain(history, 4, encodeCycle(4), 104);

		assertTrue(history.resend(1, 3, 104).isEmpty());
		assertEquals(1, history.resend(1, 1, 104).orElseThrow().getFirst().sequence());
		assertEquals(3, history.resend(3, 3, 104).orElseThrow().getFirst().sequence());
	}

	@Test
	void ageEvictionReturnsNoPartialRangeEvenWhileSuccessorRemains() {
		var history = new CycleResendHistory(5, 2_048);
		retain(history, 1, encodeCycle(1), 101);
		var second = encodeCycle(2);
		retain(history, 2, second, 102);

		assertTrue(history.resend(1, 2, 106).isEmpty());
		assertArrayEquals(second, history.resend(2, 2, 106).orElseThrow().getFirst().encoded());
	}

	@Test
	void retainedNextEnvelopePreparesOneExactCandidateWithoutInstalling() {
		var history = new CycleResendHistory(5, 2_048);
		retain(history, 1, encodeCycle(1), 101);
		retain(history, 2, encodeCycle(2), 102);
		var receiver = receiver();
		var batch = history.resend(1, 2, 103).orElseThrow().getFirst();
		var envelope = codec.decode(batch.encoded());

		assertEquals(Admission.ADVANCED, receiver.offerHeader(SESSION, envelope.header(), 103));
		assertEquals(Admission.BUFFERED, receiver.offerRecord(SESSION, envelope.header().sequence(), envelope.records().get(A)));
		assertTrue(receiver.ready().isEmpty());
		assertEquals(Admission.BUFFERED, receiver.offerFinalMarker(SESSION, envelope.header().sequence()));

		var candidate = receiver.ready().orElseThrow();
		assertSame(candidate, receiver.ready().orElseThrow());
		assertEquals(1, candidate.header().sequence());
		assertEquals(frontiers(11, 5, 6), candidate.header().frontiers());
		assertEquals(Set.of(A), candidate.header().inventory());
		assertEquals(Set.of(A), candidate.records().keySet());
		var record = candidate.records().get(A);
		assertEquals(A, record.target());
		assertEquals(GENERATION, record.generation());
		assertEquals(11, record.tick());
		assertEquals(4, record.baseVersion().orElseThrow());
		assertArrayEquals(new byte[]{1}, record.encoded());
		assertBaseline(receiver);
	}

	@Test
	void retainedSuccessorWithNoPredecessorCannotPrepareCandidate() {
		var receiver = receiver();
		var envelope = codec.decode(resendOne(2, encodeCycle(2)));

		assertEquals(Admission.ADVANCED, receiver.offerHeader(SESSION, envelope.header(), 103));
		assertEquals(Admission.BUFFERED, receiver.offerRecord(SESSION, envelope.header().sequence(), envelope.records().get(A)));
		assertEquals(Admission.BUFFERED, receiver.offerFinalMarker(SESSION, envelope.header().sequence()));

		assertEquals(2, receiver.advertised().orElseThrow().sequence());
		assertNotReadyOrInstalled(receiver);
	}

	@Test
	void decodedEnvelopeOfferedWithWrongSessionDoesNotAdvance() {
		var receiver = receiver();
		var envelope = codec.decode(resendOne(1, encodeCycle(1)));

		assertEquals(Admission.WRONG_SESSION, receiver.offerHeader(OTHER_SESSION, envelope.header(), 103));
		assertEquals(Admission.WRONG_SESSION, receiver.offerRecord(OTHER_SESSION, envelope.header().sequence(), envelope.records().get(A)));
		assertEquals(Admission.WRONG_SESSION, receiver.offerFinalMarker(OTHER_SESSION, envelope.header().sequence()));

		assertTrue(receiver.advertised().isEmpty());
		assertNotReadyOrInstalled(receiver);
	}

	@Test
	void decodedRecordWithWrongGenerationCannotCompleteCycle() {
		var receiver = receiver();
		var header = new Header(1, frontiers(11, 5, 6), Set.of(A), 1);
		var wrongRecord = new Change(A, GENERATION - 1, 11, 4, new byte[]{1});
		var envelope = codec.decode(resendOne(1, codec.encode(header, Map.of(A, wrongRecord))));

		assertEquals(Admission.ADVANCED, receiver.offerHeader(SESSION, envelope.header(), 103));
		assertEquals(Admission.INVALID, receiver.offerRecord(SESSION, envelope.header().sequence(), envelope.records().get(A)));
		assertEquals(Admission.BUFFERED, receiver.offerFinalMarker(SESSION, envelope.header().sequence()));

		assertNotReadyOrInstalled(receiver);
	}

	@Test
	void duplicateDecodedRecordCannotStandInForAnotherInventoryMember() {
		var receiver = receiver();
		var header = new Header(1, frontiers(11, 5, 7), Set.of(A, B), 1);
		var records = Map.<Target, Change>of(A, new Change(A, GENERATION, 11, 4, new byte[]{1}),
			B, new Change(B, GENERATION, 11, 6, new byte[]{2}));
		var envelope = codec.decode(resendOne(1, codec.encode(header, records)));
		var record = envelope.records().get(A);

		assertEquals(Admission.ADVANCED, receiver.offerHeader(SESSION, envelope.header(), 103));
		assertEquals(Admission.BUFFERED, receiver.offerRecord(SESSION, envelope.header().sequence(), record));
		assertEquals(Admission.DUPLICATE, receiver.offerRecord(SESSION, envelope.header().sequence(), record));
		assertEquals(Admission.BUFFERED, receiver.offerFinalMarker(SESSION, envelope.header().sequence()));

		assertNotReadyOrInstalled(receiver);
	}

	@Test
	void truncatedRetainedEnvelopeNeverReachesAdmission() {
		var receiver = receiver();
		var encoded = encodeCycle(1);
		var retained = resendOne(1, Arrays.copyOf(encoded, encoded.length - 1));

		assertThrows(IllegalArgumentException.class, () -> decodeAndOfferHeader(receiver, retained));

		assertTrue(receiver.advertised().isEmpty());
		assertNotReadyOrInstalled(receiver);
	}

	@Test
	void retainedEnvelopeWithTrailingBytesNeverReachesAdmission() {
		var receiver = receiver();
		var encoded = encodeCycle(1);
		var retained = resendOne(1, Arrays.copyOf(encoded, encoded.length + 1));

		assertThrows(IllegalArgumentException.class, () -> decodeAndOfferHeader(receiver, retained));

		assertTrue(receiver.advertised().isEmpty());
		assertNotReadyOrInstalled(receiver);
	}

	private void decodeAndOfferHeader(CompletedCycles receiver, byte[] retained) {
		var envelope = codec.decode(retained);
		receiver.offerHeader(SESSION, envelope.header(), 103);
	}

	private byte[] encodeCycle(long sequence) {
		long tick = 10 + sequence;
		long version = 4 + sequence;
		var header = new Header(sequence, frontiers(tick, version, 6), Set.of(A), 1);
		var change = new Change(A, GENERATION, tick, version - 1, new byte[]{(byte) sequence});
		return codec.encode(header, Map.of(A, change));
	}

	private static byte[] resendOne(long sequence, byte[] encoded) {
		var history = new CycleResendHistory(5, 2_048);
		retain(history, sequence, encoded, 101);
		return history.resend(sequence, sequence, 103).orElseThrow().getFirst().encoded();
	}

	private static void retain(CycleResendHistory history, long sequence, byte[] encoded, long tick) {
		assertTrue(history.retain(sequence, encoded, encoded.length, tick));
	}

	private static Map<History, Frontier> frontiers(long tick, long firstVersion, long secondVersion) {
		return Map.of(HISTORY, new Frontier(GENERATION, tick,
			Map.of(A, new Boundary(firstVersion, 0), B, new Boundary(secondVersion, 0)), Set.of()));
	}

	private static CompletedCycles receiver() {
		return new CompletedCycles(SESSION, 0, BASELINE, Set.of(), Map.of(A, 0L, B, 0L), 100, 5, 8, 2_048);
	}

	private static void assertNotReadyOrInstalled(CompletedCycles receiver) {
		assertTrue(receiver.ready().isEmpty());
		assertBaseline(receiver);
	}

	private static void assertBaseline(CompletedCycles receiver) {
		assertEquals(0, receiver.installedSequence());
		assertEquals(BASELINE, receiver.installed());
	}
}
