package gladiatorsarius.coworld.common.hash;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.PositionalRandomFactory;
import net.minecraft.world.level.levelgen.SingleThreadedRandomSource;
import net.minecraft.world.level.levelgen.ThreadSafeLegacyRandomSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.HexFormat;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.DoubleStream;
import java.util.stream.IntStream;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SuppressWarnings("deprecation")
class RngCaptureTest {
	private static int[] ints(RandomSource source) {
		return IntStream.generate(source::nextInt).limit(64).toArray();
	}

	private static long[] longs(RandomSource source) {
		return LongStream.generate(source::nextLong).limit(64).toArray();
	}

	private static double[] doubles(RandomSource source) {
		return DoubleStream.generate(source::nextDouble).limit(64).toArray();
	}

	private static float[] floats(RandomSource source) {
		float[] values = new float[64];
		for (int i = 0; i < values.length; i++) values[i] = source.nextFloat();
		return values;
	}

	private static RngCapture.State capture(RandomSource source) {
		return RngCapture.capture(source).orElseThrow();
	}

	/**
	 * adapter.md's test plan names Gaussian parity beside the bit-exact doubles: a legacy source that has drawn an odd
	 * number of Gaussians holds the next one in its own two fields, and a capture that reads only the seed loses it, so
	 * the restored stream answers a different Gaussian while its ints still match.
	 */
	@ParameterizedTest
	@ValueSource(longs = {0L, 7L, -1L, 25214903917L, 281474976710655L, 0x123456789ABCL})
	void restoresThePendingGaussianAndItsParity(long seed) {
		LegacyRandomSource original = new LegacyRandomSource(seed);
		// An odd count leaves the next Gaussian cached in the source, which is the state the capture has to carry.
		original.nextGaussian();
		RngCapture.State state = capture(original);
		assertTrue(state.haveNextNextGaussian(), "an odd draw count must leave a cached Gaussian in the state");
		assertEquals(original.nextGaussian(), restored(state).nextGaussian(),
			"the restored stream must answer the cached Gaussian the source was holding");

		LegacyRandomSource even = new LegacyRandomSource(seed);
		even.nextGaussian();
		even.nextGaussian();
		RngCapture.State evenState = capture(even);
		assertFalse(evenState.haveNextNextGaussian(),
			"an even draw count must leave no cached Gaussian in the state");
		assertEquals(even.nextGaussian(), restored(evenState).nextGaussian(),
			"a stream with no cached Gaussian must restore the one it would have drawn next");
	}

	private static RandomSource restored(RngCapture.State state) {
		RandomSource source = new LegacyRandomSource(0);
		RngCapture.restore(source, state);
		return source;
	}

	@ParameterizedTest
	@ValueSource(longs = {0L, 1L, -1L, 25214903917L, 281474976710655L, 0x123456789ABCL})
	void restoresLegacyIntContinuation(long seed) {
		LegacyRandomSource original = new LegacyRandomSource(seed);
		original.nextLong();
		RngCapture.State state = capture(original);
		LegacyRandomSource restored = new LegacyRandomSource(seed ^ 0x55L);
		RngCapture.restore(restored, state);

		assertArrayEquals(ints(original), ints(restored));
	}

	@ParameterizedTest
	@ValueSource(longs = {0L, 1L, -1L, 25214903917L, 281474976710655L, 0x123456789ABCL})
	void restoresLegacyLongContinuation(long seed) {
		LegacyRandomSource original = new LegacyRandomSource(seed);
		original.nextInt();
		RngCapture.State state = capture(original);
		LegacyRandomSource restored = new LegacyRandomSource(seed ^ 0x55L);
		RngCapture.restore(restored, state);

		assertArrayEquals(longs(original), longs(restored));
	}

	@ParameterizedTest
	@ValueSource(longs = {0L, 1L, -1L, 25214903917L, 281474976710655L, 0x123456789ABCL})
	void restoresLegacyDoubleContinuation(long seed) {
		LegacyRandomSource original = new LegacyRandomSource(seed);
		original.nextLong();
		RngCapture.State state = capture(original);
		LegacyRandomSource restored = new LegacyRandomSource(seed ^ 0x55L);
		RngCapture.restore(restored, state);

		assertArrayEquals(doubles(original), doubles(restored));
	}

	@ParameterizedTest
	@ValueSource(longs = {0L, 1L, -1L, 25214903917L, 281474976710655L, 0x123456789ABCL})
	void restoresLegacyFloatContinuation(long seed) {
		LegacyRandomSource original = new LegacyRandomSource(seed);
		original.nextLong();
		RngCapture.State state = capture(original);
		LegacyRandomSource restored = new LegacyRandomSource(seed ^ 0x55L);
		RngCapture.restore(restored, state);

		assertArrayEquals(floats(original), floats(restored));
	}

	@ParameterizedTest
	@ValueSource(longs = {0L, 1L, -1L, 25214903917L, 281474976710655L, 0x123456789ABCL})
	void restoresSingleThreadedIntContinuation(long seed) {
		SingleThreadedRandomSource original = new SingleThreadedRandomSource(seed);
		original.nextLong();
		RngCapture.State state = capture(original);
		SingleThreadedRandomSource restored = new SingleThreadedRandomSource(seed ^ 0x55L);
		RngCapture.restore(restored, state);

		assertArrayEquals(ints(original), ints(restored));
	}

	@Test
	void picksVanillaChunkPosition() {
		RngCapture.PositionRandom random = new RngCapture.PositionRandom(0);

		assertEquals(new BlockPos(-9, 27, 44), random.nextPosition(-16, 16, 32, 15));
	}

	@Test
	void requiresPositionStateOnChunkRestore() {
		CompoundTag tag = new CompoundTag();
		new RngCapture.State("legacy", 1, false, 0).writeTo(tag);

		assertThrows(IllegalStateException.class, () -> RngCapture.PartitionState.read(tag));
	}

	@Test
	void readsCapturedChunkPositionState() {
		CompoundTag tag = new CompoundTag();
		new RngCapture.State("legacy", 1, false, 0).writeTo(tag);
		tag.putInt("position_state", -7);

		assertEquals(-7, RngCapture.PartitionState.read(tag).positionState());
	}

	@ParameterizedTest
	@ValueSource(longs = {-1L, 1L << 48})
	void rejectsPartitionSeedOutsideNativeRange(long seed) {
		CompoundTag tag = new CompoundTag();
		new RngCapture.State("legacy", seed, false, 0).writeTo(tag);
		tag.putInt("position_state", 0);

		assertThrows(IllegalArgumentException.class, () -> RngCapture.PartitionState.read(tag));
	}

	@Test
	void roundTripsChunkPartitionThroughCompoundTag() {
		var state = new RngCapture.PartitionState(
			new RngCapture.State("legacy", (1L << 48) - 1, true, -0.0), -7);
		CompoundTag tag = new CompoundTag();

		state.writeTo(tag);

		assertEquals(state, RngCapture.PartitionState.read(tag));
	}

	@ParameterizedTest
	@ValueSource(longs = {-1L, 1L << 48})
	void rejectsEntitySeedOutsideNativeRange(long seed) {
		CompoundTag tag = new CompoundTag();
		new RngCapture.State("legacy", seed, false, 0).writeTo(tag);

		assertThrows(IllegalArgumentException.class, () -> RngCapture.State.read(tag));
	}

	@Test
	void rejectsChunkPositionFieldInEntityRandomState() {
		CompoundTag tag = new CompoundTag();
		new RngCapture.PartitionState(new RngCapture.State("legacy", 1, false, 0), 0).writeTo(tag);

		assertThrows(IllegalStateException.class, () -> RngCapture.State.read(tag));
	}

	@Test
	void rejectsUndeclaredChunkRandomField() {
		CompoundTag tag = new CompoundTag();
		new RngCapture.PartitionState(new RngCapture.State("legacy", 1, false, 0), 0).writeTo(tag);
		tag.putInt("unknown", 1);

		assertThrows(IllegalStateException.class, () -> RngCapture.PartitionState.read(tag));
	}

	@Test
	void releasesAndResumesTheChunkPartition() {
		var partitions = new RngCapture.Partitions();
		ChunkPos chunk = new ChunkPos(-1, 2);
		var state = new RngCapture.PartitionState(new RngCapture.State("legacy", 1, false, 0), 0);
		partitions.install(chunk, state);
		var current = partitions.require(chunk);
		current.draws().nextInt();

		var released = partitions.release(chunk);
		assertThrows(IllegalStateException.class, () -> partitions.require(chunk));
		partitions.install(chunk, released);

		assertEquals(current.draws().nextInt(), partitions.require(chunk).draws().nextInt());
	}

	@Test
	void routesScheduledDrawByNegativeBlockPosition() {
		var partitions = new RngCapture.Partitions();
		ChunkPos west = new ChunkPos(-1, 0);
		ChunkPos east = new ChunkPos(0, 0);
		var state = new RngCapture.PartitionState(new RngCapture.State("legacy", 1, false, 0), 0);
		partitions.install(west, state);
		partitions.install(east, state);

		assertSame(partitions.require(west).draws(), partitions.drawsAt(new BlockPos(-1, 64, 0)));
	}

	@Test
	void rejectsPositionDrawForUnownedChunk() {
		var partitions = new RngCapture.Partitions();

		assertThrows(IllegalStateException.class, () -> partitions.nextPosition(new ChunkPos(-1, 0), 64, 15));
	}

	@Test
	void capturesUnitPartitionsWithoutReleasingOwnership() {
		var partitions = new RngCapture.Partitions();
		ChunkPos owned = new ChunkPos(-1, 0);
		var state = new RngCapture.PartitionState(new RngCapture.State("legacy", 1, false, 0), 0);
		partitions.install(owned, state);

		assertEquals(Map.of(owned, state), partitions.captureAll(List.of(owned)));
		assertEquals(state, partitions.require(owned).capture());
	}

	@Test
	void preservesOwnedPartitionWhenUnitReleaseFails() {
		var partitions = new RngCapture.Partitions();
		ChunkPos owned = new ChunkPos(-1, 0);
		ChunkPos missing = new ChunkPos(0, 0);
		var state = new RngCapture.PartitionState(new RngCapture.State("legacy", 1, false, 0), 0);
		partitions.install(owned, state);

		assertThrows(IllegalStateException.class, () -> partitions.releaseAll(List.of(owned, missing)));
		assertEquals(state, partitions.require(owned).capture());
	}

	@Test
	void declinesUnitInstallWithoutPublishingEarlierPartitions() {
		var partitions = new RngCapture.Partitions();
		ChunkPos fresh = new ChunkPos(-1, 0);
		ChunkPos owned = new ChunkPos(0, 0);
		var state = new RngCapture.PartitionState(new RngCapture.State("legacy", 1, false, 0), 0);
		partitions.install(owned, state);
		Map<ChunkPos, RngCapture.PartitionState> incoming = new LinkedHashMap<>();
		incoming.put(fresh, state);
		incoming.put(owned, state);

		assertThrows(IllegalStateException.class, () -> partitions.installAll(incoming));
		assertThrows(IllegalStateException.class, () -> partitions.require(fresh));
	}

	@Test
	void rejectsDuplicateCoordinatesFromIdentityMap() {
		var partitions = new RngCapture.Partitions();
		Map<ChunkPos, RngCapture.PartitionState> incoming = new IdentityHashMap<>();
		var state = new RngCapture.PartitionState(new RngCapture.State("legacy", 1, false, 0), 0);
		incoming.put(new ChunkPos(-1, 0), state);
		incoming.put(new ChunkPos(-1, 0), state);

		assertThrows(IllegalStateException.class, () -> partitions.installAll(incoming));
	}

	@Test
	void declinesSecondInstallOfOwnedChunk() {
		var partitions = new RngCapture.Partitions();
		ChunkPos chunk = new ChunkPos(0, 0);
		var state = new RngCapture.PartitionState(new RngCapture.State("legacy", 1, false, 0), 0);
		partitions.install(chunk, state);

		assertThrows(IllegalStateException.class, () -> partitions.install(chunk, state));
	}

	@Test
	void resumesBothChunkStreamsFromOneSnapshot() {
		RngCapture.Partition source = new RngCapture.Partition(new LegacyRandomSource(42),
			new RngCapture.PositionRandom(-7));
		source.draws().nextGaussian();
		source.positions().nextPosition(-16, 0, 32, 15);

		RngCapture.Partition restored = source.capture().restore();

		assertEquals(source.positions().nextPosition(-16, 0, 32, 15),
			restored.positions().nextPosition(-16, 0, 32, 15));
		assertEquals(source.draws().nextGaussian(), restored.draws().nextGaussian());
		assertArrayEquals(ints(source.draws()), ints(restored.draws()));
	}

	@Test
	void resumesPositionStreamFromRawState() {
		RngCapture.PositionRandom original = new RngCapture.PositionRandom(Integer.MAX_VALUE);
		original.nextPosition(-16, 16, 32, 15);
		RngCapture.PositionRandom restored = new RngCapture.PositionRandom(original.state());

		assertEquals(original.nextPosition(-16, 16, 32, 15), restored.nextPosition(-16, 16, 32, 15));
	}

	@Test
	void restoresPendingGaussian() {
		LegacyRandomSource original = new LegacyRandomSource(42);
		original.nextGaussian();
		RngCapture.State state = capture(original);
		LegacyRandomSource restored = new LegacyRandomSource(7);
		RngCapture.restore(restored, state);

		assertTrue(state.haveNextNextGaussian());
		assertArrayEquals(doubles(original), doubles(restored));
		assertArrayEquals(ints(original), ints(restored));
	}

	@Test
	void restoresSpentGaussian() {
		LegacyRandomSource original = new LegacyRandomSource(42);
		original.nextGaussian();
		original.nextGaussian();
		RngCapture.State state = capture(original);
		LegacyRandomSource restored = new LegacyRandomSource(7);
		RngCapture.restore(restored, state);

		assertFalse(state.haveNextNextGaussian());
		assertArrayEquals(doubles(original), doubles(restored));
		assertArrayEquals(ints(original), ints(restored));
	}

	@Test
	void restoresSingleThreadedPendingGaussian() {
		SingleThreadedRandomSource original = new SingleThreadedRandomSource(42);
		original.nextGaussian();
		RngCapture.State state = capture(original);
		SingleThreadedRandomSource restored = new SingleThreadedRandomSource(7);
		RngCapture.restore(restored, state);

		assertTrue(state.haveNextNextGaussian());
		assertArrayEquals(doubles(original), doubles(restored));
		assertArrayEquals(ints(original), ints(restored));
	}

	@Test
	void capturesLazySingleThreadedGaussianAsSpent() {
		RngCapture.State state = capture(new SingleThreadedRandomSource(1));

		assertFalse(state.haveNextNextGaussian());
		assertEquals(0.0, state.nextNextGaussian());
	}

	@Test
	void capturesLegacyKind() {
		assertEquals("legacy", capture(new LegacyRandomSource(1)).kind());
	}

	@Test
	void capturesSingleThreadedKind() {
		assertEquals("single_threaded", capture(new SingleThreadedRandomSource(1)).kind());
	}

	@Test
	void mapsThreadSafeLegacyToLegacyKind() {
		assertEquals("legacy", capture(new ThreadSafeLegacyRandomSource(1)).kind());
	}

	@Test
	void restoresThreadSafeLegacyContinuation() {
		ThreadSafeLegacyRandomSource original = new ThreadSafeLegacyRandomSource(42);
		original.nextLong();
		RngCapture.State state = capture(original);
		ThreadSafeLegacyRandomSource restored = new ThreadSafeLegacyRandomSource(7);
		RngCapture.restore(restored, state);

		assertArrayEquals(ints(original), ints(restored));
	}

	@Test
	void writesRawSeedWithoutMasking() {
		RngCapture.State state = new RngCapture.State("legacy", 0x123456789ABCDEFL, false, 0.0);
		LegacyRandomSource source = new LegacyRandomSource(0);
		RngCapture.restore(source, state);

		assertEquals(0x123456789ABCDEFL, capture(source).seed());
	}

	@Test
	void preservesNegativeZeroGaussianBits() {
		RngCapture.State state = new RngCapture.State("legacy", 1, true, -0.0);
		LegacyRandomSource source = new LegacyRandomSource(0);
		RngCapture.restore(source, state);

		assertEquals(Double.doubleToRawLongBits(-0.0),
			Double.doubleToRawLongBits(capture(source).nextNextGaussian()));
	}

	@Test
	void preservesNanPayload() {
		double nan = Double.longBitsToDouble(0x7ff8000000000001L);
		RngCapture.State state = new RngCapture.State("legacy", 1, true, nan);
		LegacyRandomSource source = new LegacyRandomSource(0);
		RngCapture.restore(source, state);

		assertEquals(Double.doubleToRawLongBits(nan),
			Double.doubleToRawLongBits(capture(source).nextNextGaussian()));
	}

	@Test
	void preservesNegativeZeroInEntityRandomTag() {
		CompoundTag tag = new CompoundTag();
		new RngCapture.State("legacy", 1, false, -0.0).writeTo(tag);

		assertEquals(Double.doubleToRawLongBits(-0.0),
			Double.doubleToRawLongBits(RngCapture.State.read(tag).nextNextGaussian()));
	}

	@Test
	void writesRandomCompoundAsCanonicalBytes() {
		RngCapture.State state = new RngCapture.State("legacy", 0x0000123456789abcL, true, -0.0);
		CanonicalWriter writer = new CanonicalWriter();
		writer.rootCompound().beginCompound("random");
		state.writeTo(writer);
		writer.end().end();

		assertArrayEquals(HexFormat.of().parseHex(
			"0a000000010000000672616e646f6d0a0000000400000017686176655f6e6578745f6e6578745f676175737369616e0101000000046b696e6408000000066c6567616379000000126e6578745f6e6578745f676175737369616e0680000000000000000000000473656564040000123456789abc"),
			writer.toByteArray());
	}

	@Test
	void rejectsUnknownKind() {
		assertThrows(IllegalArgumentException.class,
			() -> new RngCapture.State("mystery", 0, false, 0.0));
	}

	@Test
	void rejectsLegacyStateForSingleThreadedSource() {
		RngCapture.State state = new RngCapture.State("legacy", 1, false, 0.0);

		assertThrows(IllegalArgumentException.class,
			() -> RngCapture.restore(new SingleThreadedRandomSource(0), state));
	}

	@Test
	void declinesUnknownRandomSource() {
		assertTrue(RngCapture.capture(new UnknownRandomSource()).isEmpty());
	}

	@Test
	void rejectsNonBooleanGaussianFlag() {
		CompoundTag tag = new CompoundTag();
		new RngCapture.State("legacy", 1, false, 0.0).writeTo(tag);
		tag.putByte("have_next_next_gaussian", (byte) 2);

		assertThrows(IllegalStateException.class, () -> RngCapture.State.read(tag));
	}

	@Test
	void rejectsSeedEncodedAsInt() {
		CompoundTag tag = new CompoundTag();
		new RngCapture.State("legacy", 1, false, 0.0).writeTo(tag);
		tag.putInt("seed", 1);

		assertThrows(IllegalStateException.class, () -> RngCapture.State.read(tag));
	}

	@Test
	void rejectsGaussianEncodedAsFloat() {
		CompoundTag tag = new CompoundTag();
		new RngCapture.State("legacy", 1, false, 0.0).writeTo(tag);
		tag.putFloat("next_next_gaussian", 0.0F);

		assertThrows(IllegalStateException.class, () -> RngCapture.State.read(tag));
	}

	@Test
	void declinesUnknownLegacySubclass() {
		RandomSource custom = new LegacyRandomSource(0) {
			@Override
			public int next(int bits) {
				return 0;
			}
		};

		assertTrue(RngCapture.capture(custom).isEmpty());
	}

	@Test
	void rejectsRestoreIntoUnknownLegacySubclass() {
		RandomSource custom = new LegacyRandomSource(0) {};
		RngCapture.State state = new RngCapture.State("legacy", 1, false, 0.0);

		assertThrows(IllegalArgumentException.class, () -> RngCapture.restore(custom, state));
	}

	private static final class UnknownRandomSource implements RandomSource {
		@Override
		public RandomSource fork() {
			return this;
		}

		@Override
		public PositionalRandomFactory forkPositional() {
			return null;
		}

		@Override
		public void setSeed(long seed) {
		}

		@Override
		public int nextInt() {
			return 0;
		}

		@Override
		public int nextInt(int bound) {
			return 0;
		}

		@Override
		public long nextLong() {
			return 0;
		}

		@Override
		public boolean nextBoolean() {
			return false;
		}

		@Override
		public float nextFloat() {
			return 0;
		}

		@Override
		public double nextDouble() {
			return 0;
		}

		@Override
		public double nextGaussian() {
			return 0;
		}
	}
}
