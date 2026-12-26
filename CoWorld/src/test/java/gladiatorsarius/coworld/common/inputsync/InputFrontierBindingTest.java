package gladiatorsarius.coworld.common.inputsync;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Boundary;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.inputsync.InputFrontierBinding.CompletedState;
import gladiatorsarius.coworld.common.inputsync.InputSnapshotCodec.ValueCodec;
import org.junit.jupiter.api.Test;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class InputFrontierBindingTest {
	private static final UUID OWNER = new UUID(0, 1);
	private static final UUID APPLIED = new UUID(1, 1);
	private static final UUID PENDING = new UUID(1, 3);
	private static final Chunk TARGET = new Chunk("minecraft:overworld", 3, -2);
	private static final InputScope<Chunk> SCOPE = new InputScope<>(TARGET, OWNER, 7);
	private static final ValueCodec<Chunk> CHUNK = new ValueCodec<>() {
		@Override public void write(DataOutput out, Chunk value) throws IOException {
			out.writeUTF(value.dimension());
			out.writeInt(value.x());
			out.writeInt(value.z());
		}
		@Override public Chunk read(DataInput in) throws IOException {
			return new Chunk(in.readUTF(), in.readInt(), in.readInt());
		}
	};
	private static final ValueCodec<String> TEXT = new ValueCodec<>() {
		@Override public void write(DataOutput out, String value) throws IOException { out.writeUTF(value); }
		@Override public String read(DataInput in) throws IOException { return in.readUTF(); }
	};
	private static final InputSnapshotCodec.Limits LIMITS = new InputSnapshotCodec.Limits(256, 4, 4, 32);
	private static final InputSnapshotCodec<Chunk, String> CODEC = new InputSnapshotCodec<>(LIMITS, CHUNK, TEXT);

	@Test
	void pairsTheExactObservationWithDetachedCausesAndPendingGaps() throws IOException {
		var source = new InputReplayWindow<Chunk, String>(SCOPE);
		source.offer(new InputDelivery<>(SCOPE, 1, APPLIED, "first"));
		var applied = source.applyTick(input -> {});
		var pending = new InputDelivery<>(SCOPE, 3, PENDING, "third");
		source.offer(pending);
		byte[] bytes = CODEC.encode(source.snapshot());
		var observation = observation(SCOPE, 1);

		var candidate = InputFrontierBinding.bind(CODEC, bytes, observation);
		Arrays.fill(bytes, (byte) 0);

		assertSame(observation, candidate.completedState());
		assertEquals(applied, candidate.bookkeeping().watermark());
		assertEquals(List.of(APPLIED), candidate.bookkeeping().appliedCauses());
		assertEquals(List.of(pending), candidate.bookkeeping().pendingInputs());
		assertEquals(applied, source.snapshot().watermark());
		assertEquals(List.of(pending), source.snapshot().pendingInputs());
	}

	@Test
	void acceptsZeroForACompletedStateWithNoAppliedInputs() throws IOException {
		var observation = new CompletedState(SCOPE, 0, new Boundary(0, 0));
		var candidate = InputFrontierBinding.bind(CODEC, emptyBytes(SCOPE), observation);
		assertEquals(new InputWatermark<>(SCOPE, 0), candidate.bookkeeping().watermark());
	}

	@Test
	void refusesAWatermarkAheadOfTheObservationBeforeReadingValues() throws IOException {
		var source = new InputReplayWindow<Chunk, String>(SCOPE);
		source.offer(new InputDelivery<>(SCOPE, 1, APPLIED, "first"));
		source.applyTick(input -> {});
		byte[] bytes = CODEC.encode(source.snapshot());
		var unreadable = new ValueCodec<Chunk>() {
			@Override public void write(DataOutput out, Chunk value) { fail("not encoding"); }
			@Override public Chunk read(DataInput in) { return fail("must refuse the header before decoding the target"); }
		};
		var codec = new InputSnapshotCodec<>(LIMITS, unreadable, TEXT);

		assertEquals(1, CODEC.decode(bytes, new InputWatermark<>(SCOPE, 0)).watermark().lastAppliedSequence());
		assertThrows(IOException.class, () -> InputFrontierBinding.bind(codec, bytes, observation(SCOPE, 0)));
	}

	@Test
	void refusesAWatermarkBehindTheObservation() throws IOException {
		byte[] bytes = emptyBytes(SCOPE);
		assertThrows(IOException.class, () -> InputFrontierBinding.bind(CODEC, bytes, observation(SCOPE, 1)));
	}

	@Test
	void refusesIdenticalCoordinatesInAnotherDimension() throws IOException {
		var nether = new InputScope<>(new Chunk("minecraft:the_nether", TARGET.x(), TARGET.z()), OWNER, 7);
		byte[] bytes = emptyBytes(nether);
		assertThrows(IOException.class, () -> InputFrontierBinding.bind(CODEC, bytes, observation(SCOPE, 0)));
	}

	@Test
	void refusesAnotherChunkInTheSameDimension() throws IOException {
		var other = new InputScope<>(new Chunk(TARGET.dimension(), TARGET.x(), 2), OWNER, 7);
		byte[] bytes = emptyBytes(other);
		assertThrows(IOException.class, () -> InputFrontierBinding.bind(CODEC, bytes, observation(SCOPE, 0)));
	}

	@Test
	void refusesAnotherSourceSession() throws IOException {
		byte[] bytes = emptyBytes(new InputScope<>(TARGET, new UUID(0, 2), 7));
		assertThrows(IOException.class, () -> InputFrontierBinding.bind(CODEC, bytes, observation(SCOPE, 0)));
	}

	@Test
	void refusesAnotherSourceGeneration() throws IOException {
		byte[] bytes = emptyBytes(new InputScope<>(TARGET, OWNER, 8));
		assertThrows(IOException.class, () -> InputFrontierBinding.bind(CODEC, bytes, observation(SCOPE, 0)));
	}

	@Test
	void refusesMalformedBytesEvenWithAMatchingHeader() throws IOException {
		byte[] valid = emptyBytes(SCOPE);
		byte[] trailing = Arrays.copyOf(valid, valid.length + 1);
		assertThrows(IOException.class, () -> InputFrontierBinding.bind(CODEC, trailing, observation(SCOPE, 0)));
	}

	@Test
	void refusesAnObservationWithoutAValidCompletedTick() {
		assertThrows(IllegalArgumentException.class, () -> new CompletedState(SCOPE, -1, new Boundary(0, 0)));
	}

	private static CompletedState observation(InputScope<Chunk> scope, long applied) {
		return new CompletedState(scope, 51, new Boundary(13, applied));
	}

	private static byte[] emptyBytes(InputScope<Chunk> scope) throws IOException {
		return CODEC.encode(new InputReplayWindow<Chunk, String>(scope).snapshot());
	}
}
