package gladiatorsarius.coworld.common.inputsync;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.DataInput;
import java.io.DataOutput;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** The byte, count and value boundaries of the snapshot format, pinned on both sides of each limit. */
class InputSnapshotLimitsTest {
	private static final UUID OWNER = new UUID(0, 1);
	private static final UUID FIRST = new UUID(1, 1);
	private static final long GENERATION = 7;
	private static final String EMPTY = "empty";
	private static final InputScope<String> SCOPE = new InputScope<>(EMPTY, OWNER, GENERATION);
	private static final InputWatermark<String> FLOOR = new InputWatermark<>(SCOPE, 0);
	// Version, owner, generation, applied watermark, the target frame length, and the two counts.
	private static final int FIXED_BYTES = 48;

	/** Writes nothing, so a snapshot carries no value bytes at all. */
	private static final InputSnapshotCodec.ValueCodec<String> NO_BYTES = new InputSnapshotCodec.ValueCodec<>() {
		@Override public void write(DataOutput out, String value) {}
		@Override public String read(DataInput in) { return EMPTY; }
	};

	private static final InputSnapshotCodec.ValueCodec<String> TEXT = new InputSnapshotCodec.ValueCodec<>() {
		@Override public void write(DataOutput out, String value) throws IOException { out.writeUTF(value); }
		@Override public String read(DataInput in) throws IOException { return in.readUTF(); }
	};

	@Test
	void acceptsASnapshotOfExactlyTheSmallestSize() throws IOException {
		var codec = codec(FIXED_BYTES, 0, 0, 0, NO_BYTES, NO_BYTES);
		byte[] bytes = codec.encode(new InputReplayWindow<String, String>(SCOPE).snapshot());

		assertEquals(FIXED_BYTES, bytes.length, "a snapshot without value bytes is the fixed header alone");
		var decoded = codec.decode(bytes, FLOOR);
		assertEquals(FLOOR, decoded.watermark());
		assertEquals(List.of(), decoded.appliedCauses());
		assertEquals(List.of(), decoded.pendingInputs());
	}

	@Test
	void acceptsAPendingInputWhoseFramesExactlyFillTheByteLimit() throws IOException {
		var window = new InputReplayWindow<String, String>(SCOPE);
		window.offer(new InputDelivery<>(SCOPE, 1, FIRST, "no payload bytes"));
		int exact = FIXED_BYTES + (Long.BYTES + 2 * Long.BYTES + Integer.BYTES);
		var codec = codec(exact, 0, 1, 0, NO_BYTES, NO_BYTES);

		byte[] bytes = codec.encode(window.snapshot());

		assertEquals(exact, bytes.length, "the pending entry and its empty frame are the whole tail");
		assertEquals(1, codec.decode(bytes, FLOOR).pendingInputs().size());
		assertThrows(IOException.class,
			() -> codec(exact - 1, 0, 1, 0, NO_BYTES, NO_BYTES).encode(window.snapshot()),
			"one byte less than the frames need is refused");
	}

	@Test
	void refusesASnapshotThatCannotFitBeforeEncodingTheTarget() {
		var window = new InputReplayWindow<String, String>(SCOPE);
		window.offer(new InputDelivery<>(SCOPE, 1, FIRST, "a"));
		window.offer(new InputDelivery<>(SCOPE, 2, new UUID(1, 2), "b"));
		window.offer(new InputDelivery<>(SCOPE, 3, new UUID(1, 3), "c"));
		window.applyTick(ignored -> {});
		window.offer(new InputDelivery<>(SCOPE, 4, new UUID(1, 4), "d"));
		var unencodable = new InputSnapshotCodec.ValueCodec<String>() {
			@Override public void write(DataOutput out, String value) { fail("the header already exceeds the byte limit"); }
			@Override public String read(DataInput in) { return fail("nothing to read"); }
		};
		var codec = new InputSnapshotCodec<>(new InputSnapshotCodec.Limits(100, 3, 1, 32), unencodable, unencodable);

		var refused = assertThrows(IOException.class, () -> codec.encode(window.snapshot()));
		assertEquals("input snapshot exceeds byte limit", refused.getMessage());
	}

	@Test
	void namesATruncatedAppliedPrefix() {
		byte[] bytes = wire(1, 1, 0, 13);
		var codec = codec(256, 8, 8, 0, NO_BYTES, NO_BYTES);

		var refused = assertThrows(IOException.class, () -> codec.decode(bytes, FLOOR));
		assertEquals("incomplete applied input prefix", refused.getMessage());
	}

	@Test
	void namesAnImpossiblePendingCount() {
		byte[] bytes = wire(0, 0, 1, 13);
		var codec = codec(256, 8, 8, 0, NO_BYTES, NO_BYTES);

		var refused = assertThrows(IOException.class, () -> codec.decode(bytes, FLOOR));
		assertEquals("invalid pending input count", refused.getMessage());
	}

	@Test
	void refusesAValueThatWritesOneBytePastItsFrame() {
		var nineBytes = new InputSnapshotCodec.ValueCodec<String>() {
			@Override public void write(DataOutput out, String value) throws IOException {
				for (int i = 0; i < 9; i++) out.writeByte(1);
			}
			@Override public String read(DataInput in) { return fail("nothing to read"); }
		};
		var window = new InputReplayWindow<String, String>(SCOPE);
		window.offer(new InputDelivery<>(SCOPE, 1, FIRST, "nine"));
		var codec = codec(200, 0, 1, 8, NO_BYTES, nineBytes);

		assertThrows(IOException.class, () -> codec.encode(window.snapshot()));
	}

	@Test
	void refusesAValueLargerThanTheRoomLeftForItsFrame() {
		var fortyTwoBytes = new InputSnapshotCodec.ValueCodec<String>() {
			@Override public void write(DataOutput out, String value) {
				for (int i = 0; i < 42; i++) {
					try {
						out.writeByte(1);
					} catch (IOException full) {
						return;
					}
				}
			}
			@Override public String read(DataInput in) { return fail("nothing to read"); }
		};
		var window = new InputReplayWindow<String, String>(SCOPE);
		window.offer(new InputDelivery<>(SCOPE, 1, FIRST, "wide"));
		// At the last frame 44 bytes are left: 4 for the length, 40 for the value, so 42 does not fit.
		var codec = codec(116, 0, 1, 42, NO_BYTES, fortyTwoBytes);

		var refused = assertThrows(IOException.class, () -> codec.encode(window.snapshot()));
		assertEquals("input snapshot value exceeds byte limit", refused.getMessage());
	}

	@Test
	void acceptsTheSmallestLimitsTheFormatAllows() {
		assertDoesNotThrow(() -> new InputSnapshotCodec.Limits(FIXED_BYTES, 0, 0, 0));
		assertDoesNotThrow(() -> new InputSnapshotCodec.Limits(FIXED_BYTES, 0, 0, FIXED_BYTES));
	}

	@Test
	void refusesLimitsOutsideTheFormat() {
		assertThrows(IllegalArgumentException.class, () -> new InputSnapshotCodec.Limits(FIXED_BYTES - 1, 0, 0, 0));
		assertThrows(IllegalArgumentException.class, () -> new InputSnapshotCodec.Limits(FIXED_BYTES, -1, 0, 0));
		assertThrows(IllegalArgumentException.class, () -> new InputSnapshotCodec.Limits(FIXED_BYTES, 0, -1, 0));
		assertThrows(IllegalArgumentException.class, () -> new InputSnapshotCodec.Limits(FIXED_BYTES, 0, 0, -1));
		assertThrows(IllegalArgumentException.class,
			() -> new InputSnapshotCodec.Limits(FIXED_BYTES, 0, 0, FIXED_BYTES + 1));
	}

	private static InputSnapshotCodec<String, String> codec(int maxBytes, int maxApplied, int maxPending, int maxValue,
			InputSnapshotCodec.ValueCodec<String> target, InputSnapshotCodec.ValueCodec<String> payload) {
		return new InputSnapshotCodec<>(new InputSnapshotCodec.Limits(maxBytes, maxApplied, maxPending, maxValue),
			target, payload);
	}

	/** A header that claims the applied and pending counts it is given, followed by that many filler bytes. */
	private static byte[] wire(long applied, int appliedCount, int pendingCount, int filler) {
		try {
			var bytes = new ByteArrayOutputStream();
			var out = new DataOutputStream(bytes);
			out.writeInt(1);
			out.writeLong(OWNER.getMostSignificantBits());
			out.writeLong(OWNER.getLeastSignificantBits());
			out.writeLong(GENERATION);
			out.writeLong(applied);
			out.writeInt(0);
			out.writeInt(appliedCount);
			out.writeInt(pendingCount);
			out.write(new byte[filler]);
			return bytes.toByteArray();
		} catch (IOException impossible) {
			throw new AssertionError(impossible);
		}
	}
}
