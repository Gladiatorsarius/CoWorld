package gladiatorsarius.coworld.common.inputsync;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.DataInput;
import java.io.DataOutput;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.*;

class InputSnapshotCodecTest {
	private static final UUID OWNER = new UUID(0, 1);
	private static final UUID FIRST = new UUID(1, 1);
	private static final UUID SECOND = new UUID(1, 2);
	private static final UUID THIRD = new UUID(1, 3);
	private static final InputScope<String> SCOPE = new InputScope<>("overworld:0,0", OWNER, 7);
	private static final InputWatermark<String> FLOOR = new InputWatermark<>(SCOPE, 0);
	private static final InputSnapshotCodec.ValueCodec<String> TEXT = new InputSnapshotCodec.ValueCodec<>() {
		@Override public void write(DataOutput out, String value) throws IOException { out.writeUTF(value); }
		@Override public String read(DataInput in) throws IOException { return in.readUTF(); }
	};
	private static final InputSnapshotCodec<String, String> CODEC = codec(260, 8, 8, 32);

	@Test
	void roundTripsCompletePrefixAndPendingAfterAGap() throws IOException {
		var window = new InputReplayWindow<String, String>(SCOPE);
		window.offer(delivery(SCOPE, 1, FIRST, "place"));
		window.offer(delivery(SCOPE, 2, SECOND, "break"));
		var watermark = window.applyTick(input -> {});
		var fifth = delivery(SCOPE, 5, new UUID(1, 5), "fifth");
		var fourth = delivery(SCOPE, 4, THIRD, "fourth");
		window.offer(fifth);
		window.offer(fourth);
		byte[] bytes = CODEC.encode(window.snapshot());
		var decoded = CODEC.decode(bytes, watermark);
		Arrays.fill(bytes, (byte) 0);

		assertEquals(watermark, decoded.watermark());
		assertEquals(List.of(FIRST, SECOND), decoded.appliedCauses());
		assertEquals(List.of(fourth, fifth), decoded.pendingInputs());
		assertThrows(UnsupportedOperationException.class, () -> decoded.appliedCauses().set(0, THIRD));
		assertThrows(UnsupportedOperationException.class, () -> decoded.pendingInputs().clear());
	}

	@Test
	void exportsEveryCauseAcrossCompletedPagesAndATail() throws IOException {
		var window = new InputReplayWindow<String, String>(SCOPE);
		List<UUID> expected = LongStream.rangeClosed(1, 257).mapToObj(i -> new UUID(1, i)).toList();
		LongStream.rangeClosed(1, 257).forEach(i -> window.offer(delivery(SCOPE, i, expected.get((int) i - 1), "x")));
		var watermark = window.applyTick(input -> {});
		var codec = codec(8192, 257, 0, 32);
		assertEquals(expected, codec.decode(codec.encode(window.snapshot()), watermark).appliedCauses());
	}

	@Test
	void sameCauseAndSequenceRemainIndependentForDifferentDimensions() throws IOException {
		var other = new InputScope<>("nether:0,0", OWNER, 7);
		var a = new InputReplayWindow<String, String>(SCOPE);
		var b = new InputReplayWindow<String, String>(other);
		var left = delivery(SCOPE, 3, FIRST, "left");
		var right = delivery(other, 3, FIRST, "right");
		a.offer(left);
		b.offer(right);
		assertEquals(List.of(left), CODEC.decode(CODEC.encode(a.snapshot()), FLOOR).pendingInputs());
		assertEquals(List.of(right), CODEC.decode(CODEC.encode(b.snapshot()), new InputWatermark<>(other, 0)).pendingInputs());
		assertThrows(IOException.class, () -> CODEC.decode(CODEC.encode(b.snapshot()), FLOOR));
	}

	@Test
	void rejectsWrongSessionOrGenerationAndWatermarksBelowTheFloor() throws IOException {
		byte[] bytes = wire(1, 0, List.of(), List.of());
		assertThrows(IOException.class, () -> CODEC.decode(bytes, new InputWatermark<>(SCOPE, 1)));
		var anotherSession = new InputScope<>(SCOPE.target(), SECOND, SCOPE.generation());
		var anotherGeneration = new InputScope<>(SCOPE.target(), OWNER, SCOPE.generation() + 1);
		assertThrows(IOException.class, () -> CODEC.decode(bytes, new InputWatermark<>(anotherSession, 0)));
		assertThrows(IOException.class, () -> CODEC.decode(bytes, new InputWatermark<>(anotherGeneration, 0)));
	}

	@Test
	void rejectsMissingOrRepeatedAppliedCauses() throws IOException {
		byte[] missing = wire(1, 2, List.of(FIRST), List.of());
		byte[] repeated = wire(1, 2, List.of(FIRST, FIRST), List.of());
		assertThrows(IOException.class, () -> CODEC.decode(missing, FLOOR));
		assertThrows(IOException.class, () -> CODEC.decode(repeated, FLOOR));
	}

	@Test
	void rejectsPendingAliasesAndNonIncreasingSequences() throws IOException {
		var a = delivery(SCOPE, 2, SECOND, "a");
		var sameSequence = delivery(SCOPE, 2, THIRD, "a");
		var sameCause = delivery(SCOPE, 3, SECOND, "b");
		var appliedCause = delivery(SCOPE, 3, FIRST, "b");
		var appliedSequence = delivery(SCOPE, 1, THIRD, "b");
		byte[] duplicate = wire(1, 1, List.of(FIRST), List.of(a, a));
		byte[] conflict = wire(1, 1, List.of(FIRST), List.of(a, sameSequence));
		byte[] decreasing = wire(1, 1, List.of(FIRST), List.of(sameCause, a));
		byte[] reusedPending = wire(1, 1, List.of(FIRST), List.of(a, sameCause));
		byte[] reusedApplied = wire(1, 1, List.of(FIRST), List.of(appliedCause));
		byte[] oldSequence = wire(1, 1, List.of(FIRST), List.of(appliedSequence));
		assertThrows(IOException.class, () -> CODEC.decode(duplicate, FLOOR));
		assertThrows(IOException.class, () -> CODEC.decode(conflict, FLOOR));
		assertThrows(IOException.class, () -> CODEC.decode(decreasing, FLOOR));
		assertThrows(IOException.class, () -> CODEC.decode(reusedPending, FLOOR));
		assertThrows(IOException.class, () -> CODEC.decode(reusedApplied, FLOOR));
		assertThrows(IOException.class, () -> CODEC.decode(oldSequence, FLOOR));
	}

	@Test
	void rejectsUnknownVersionAndTruncatedOrTrailingBytes() throws IOException {
		byte[] future = wire(2, 0, List.of(), List.of());
		byte[] valid = wire(1, 0, List.of(), List.of(delivery(SCOPE, 1, FIRST, "abc")));
		assertThrows(IOException.class, () -> CODEC.decode(future, FLOOR));
		assertThrows(IOException.class, () -> CODEC.decode(Arrays.copyOf(valid, valid.length - 1), FLOOR));
		assertThrows(IOException.class, () -> CODEC.decode(Arrays.copyOf(valid, valid.length + 1), FLOOR));
	}

	@Test
	void rejectsCountsAndByteOveragesOnBothSidesAndAcceptsExactSize() throws IOException {
		var window = new InputReplayWindow<String, String>(SCOPE);
		window.offer(delivery(SCOPE, 1, FIRST, "x"));
		window.applyTick(input -> {});
		window.offer(delivery(SCOPE, 3, SECOND, "oversized pending payload"));
		var snapshot = window.snapshot();
		byte[] bytes = CODEC.encode(snapshot);
		var noApplied = codec(260, 0, 8, 32);
		var noPending = codec(260, 8, 0, 32);
		var tooShort = codec(bytes.length - 1, 8, 8, 32);
		var valueTooShort = codec(260, 8, 8, 16);
		var exact = codec(bytes.length, 1, 1, 27);

		assertArrayEquals(bytes, exact.encode(snapshot));
		assertEquals(snapshot.pendingInputs(), exact.decode(bytes, FLOOR).pendingInputs());
		assertThrows(IOException.class, () -> noApplied.encode(snapshot));
		assertThrows(IOException.class, () -> noApplied.decode(bytes, FLOOR));
		assertThrows(IOException.class, () -> noPending.encode(snapshot));
		assertThrows(IOException.class, () -> noPending.decode(bytes, FLOOR));
		assertThrows(IOException.class, () -> tooShort.encode(snapshot));
		assertThrows(IOException.class, () -> tooShort.decode(bytes, FLOOR));
		assertThrows(IOException.class, () -> valueTooShort.encode(snapshot));
		assertThrows(IOException.class, () -> valueTooShort.decode(bytes, FLOOR));
	}

	@Test
	void rejectsAnImpossibleFootprintAfterTheTargetBeforeEncodingAnyPendingPayload() {
		var payload = new InputSnapshotCodec.ValueCodec<String>() {
			@Override public void write(DataOutput out, String value) { fail("pending payload should not be encoded"); }
			@Override public String read(DataInput in) { return "ignored"; }
		};
		// 104 fixed bytes fit, but the 15-byte target value leaves too little room for both pending frames.
		var codec = new InputSnapshotCodec<>(new InputSnapshotCodec.Limits(109, 0, 2, 32), TEXT, payload);
		var window = new InputReplayWindow<String, String>(SCOPE);
		window.offer(delivery(SCOPE, 1, FIRST, "x"));
		window.offer(delivery(SCOPE, 2, SECOND, "y"));
		assertThrows(IOException.class, () -> codec.encode(window.snapshot()));
	}

	@Test
	void refusesInvalidLengthsBeforeReadingAValue() throws IOException {
		byte[] negativeLength = wire(1, 0, List.of(), List.of());
		byte[] impossibleLength = negativeLength.clone();
		int targetLengthOffset = Integer.BYTES + 4 * Long.BYTES;
		ByteBuffer.wrap(negativeLength).putInt(targetLengthOffset, -1);
		ByteBuffer.wrap(impossibleLength).putInt(targetLengthOffset, Integer.MAX_VALUE);
		assertThrows(IOException.class, () -> CODEC.decode(negativeLength, FLOOR));
		assertThrows(IOException.class, () -> CODEC.decode(impossibleLength, FLOOR));
	}

	@Test
	void refusesSilentlyTruncatedEncodeEvenIfTheValueCodecCatchesTheOverflow() {
		var truncatingPayload = new InputSnapshotCodec.ValueCodec<String>() {
			@Override public void write(DataOutput out, String value) throws IOException {
				out.writeByte(1);
				try {
					out.write(new byte[32]);
				} catch (IOException ignored) {
					// The outer encoder must not accept this partial value.
				}
			}
			@Override public String read(DataInput in) { return "ignored"; }
		};
		var codec = new InputSnapshotCodec<>(new InputSnapshotCodec.Limits(260, 8, 8, 32), TEXT, truncatingPayload);
		var window = new InputReplayWindow<String, String>(SCOPE);
		window.offer(delivery(SCOPE, 1, FIRST, "x"));
		assertThrows(IOException.class, () -> codec.encode(window.snapshot()));
	}

	@Test
	void rejectsCodecThatDoesNotReadTheWholePayloadFrame() throws IOException {
		var payloadReader = new InputSnapshotCodec.ValueCodec<String>() {
			@Override public void write(DataOutput out, String value) throws IOException { out.writeUTF(value); }
			@Override public String read(DataInput in) { return "ignored"; }
		};
		var codec = new InputSnapshotCodec<>(new InputSnapshotCodec.Limits(260, 8, 8, 32), TEXT, payloadReader);
		byte[] bytes = wire(1, 0, List.of(), List.of(delivery(SCOPE, 1, FIRST, "abc")));
		assertThrows(IOException.class, () -> codec.decode(bytes, FLOOR));
	}

	private static InputSnapshotCodec<String, String> codec(int maxBytes, int maxApplied, int maxPending, int maxValue) {
		return new InputSnapshotCodec<>(new InputSnapshotCodec.Limits(maxBytes, maxApplied, maxPending, maxValue), TEXT, TEXT);
	}

	private static InputDelivery<String, String> delivery(InputScope<String> scope, long sequence, UUID cause, String payload) {
		return new InputDelivery<>(scope, sequence, cause, payload);
	}

	private static byte[] wire(int version, long sequence, List<UUID> applied, List<InputDelivery<String, String>> pending)
			throws IOException {
		var bytes = new ByteArrayOutputStream();
		var out = new DataOutputStream(bytes);
		out.writeInt(version);
		writeUuid(out, OWNER);
		out.writeLong(SCOPE.generation());
		out.writeLong(sequence);
		writeText(out, SCOPE.target());
		out.writeInt(applied.size());
		for (UUID cause : applied) writeUuid(out, cause);
		out.writeInt(pending.size());
		for (var input : pending) {
			out.writeLong(input.sequence());
			writeUuid(out, input.cause());
			writeText(out, input.payload());
		}
		return bytes.toByteArray();
	}

	private static void writeUuid(DataOutput out, UUID id) throws IOException {
		out.writeLong(id.getMostSignificantBits());
		out.writeLong(id.getLeastSignificantBits());
	}

	private static void writeText(DataOutput out, String value) throws IOException {
		var frame = new ByteArrayOutputStream();
		new DataOutputStream(frame).writeUTF(value);
		out.writeInt(frame.size());
		out.write(frame.toByteArray());
	}
}
