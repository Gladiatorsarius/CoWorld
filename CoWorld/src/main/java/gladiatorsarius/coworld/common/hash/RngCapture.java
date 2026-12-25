package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.hash.AdapterAccessor.FieldAccessor;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.MarsagliaPolarGaussian;
import net.minecraft.world.level.levelgen.SingleThreadedRandomSource;
import net.minecraft.world.level.levelgen.ThreadSafeLegacyRandomSource;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Capture and restore of the {@code random} compound, per adapter.md. All accessors belong to
 * site category 1 and are verified once at startup. Capture is snapshot-time only, never per tick.
 */
@SuppressWarnings("deprecation")
public final class RngCapture {
	public static final int SITES = 1;

	private static FieldAccessor legacySeed;
	private static FieldAccessor legacyGaussian;
	private static FieldAccessor threadSafeSeed;
	private static FieldAccessor threadSafeGaussian;
	private static FieldAccessor singleThreadedSeed;
	private static FieldAccessor singleThreadedGaussian;
	private static FieldAccessor nextNextGaussian;
	private static FieldAccessor haveNextNextGaussian;
	private static volatile boolean verified;

	private RngCapture() {
	}

	public static synchronized void verify() throws AdapterAccessor.Mismatch {
		if (verified) return;
		legacySeed = AdapterAccessor.field(SITES, LegacyRandomSource.class, "seed", AtomicLong.class);
		legacyGaussian = AdapterAccessor.field(SITES, LegacyRandomSource.class, "gaussianSource",
			MarsagliaPolarGaussian.class);
		threadSafeSeed = AdapterAccessor.field(SITES, ThreadSafeLegacyRandomSource.class, "seed",
			AtomicLong.class);
		threadSafeGaussian = AdapterAccessor.field(SITES, ThreadSafeLegacyRandomSource.class,
			"gaussianSource", MarsagliaPolarGaussian.class);
		singleThreadedSeed = AdapterAccessor.field(SITES, SingleThreadedRandomSource.class, "seed", long.class);
		singleThreadedGaussian = AdapterAccessor.field(SITES, SingleThreadedRandomSource.class,
			"gaussianSource", MarsagliaPolarGaussian.class);
		nextNextGaussian = AdapterAccessor.field(SITES, MarsagliaPolarGaussian.class,
			"nextNextGaussian", double.class);
		haveNextNextGaussian = AdapterAccessor.field(SITES, MarsagliaPolarGaussian.class,
			"haveNextNextGaussian", boolean.class);
		verified = true;
	}

	public static Optional<State> capture(RandomSource source) {
		ensureVerified();
		if (source.getClass() == LegacyRandomSource.class) {
			return Optional.of(captureLegacy(source, legacySeed, legacyGaussian));
		}
		if (source.getClass() == ThreadSafeLegacyRandomSource.class) {
			return Optional.of(captureLegacy(source, threadSafeSeed, threadSafeGaussian));
		}
		if (source.getClass() == SingleThreadedRandomSource.class) {
			MarsagliaPolarGaussian gaussian =
				(MarsagliaPolarGaussian) singleThreadedGaussian.get(source);
			if (gaussian == null) {
				return Optional.of(new State(State.SINGLE_THREADED, (long) singleThreadedSeed.get(source),
					false, 0.0));
			}
			return Optional.of(new State(State.SINGLE_THREADED, (long) singleThreadedSeed.get(source),
				(boolean) haveNextNextGaussian.get(gaussian),
				(double) nextNextGaussian.get(gaussian)));
		}
		return Optional.empty();
	}

	public static void restore(RandomSource source, State state) {
		ensureVerified();
		if (State.LEGACY.equals(state.kind())) {
			if (source.getClass() == LegacyRandomSource.class) {
				restoreLegacy(source, legacySeed, legacyGaussian, state);
			} else if (source.getClass() == ThreadSafeLegacyRandomSource.class) {
				restoreLegacy(source, threadSafeSeed, threadSafeGaussian, state);
			} else {
				throw new IllegalArgumentException("legacy state for " + source.getClass().getName());
			}
		} else if (source.getClass() == SingleThreadedRandomSource.class) {
			singleThreadedSeed.set(source, state.seed());
			MarsagliaPolarGaussian gaussian =
				(MarsagliaPolarGaussian) singleThreadedGaussian.get(source);
			if (gaussian == null) {
				gaussian = new MarsagliaPolarGaussian(source);
				singleThreadedGaussian.set(source, gaussian);
			}
			writeGaussian(gaussian, state);
		} else {
			throw new IllegalArgumentException(
				"single_threaded state for " + source.getClass().getName());
		}
	}

	private static State captureLegacy(Object source, FieldAccessor seed, FieldAccessor gaussianSource) {
		MarsagliaPolarGaussian gaussian = (MarsagliaPolarGaussian) gaussianSource.get(source);
		return new State(State.LEGACY, ((AtomicLong) seed.get(source)).get(),
			(boolean) haveNextNextGaussian.get(gaussian),
			(double) nextNextGaussian.get(gaussian));
	}

	private static void restoreLegacy(Object source, FieldAccessor seed, FieldAccessor gaussianSource,
									  State state) {
		((AtomicLong) seed.get(source)).set(state.seed());
		writeGaussian((MarsagliaPolarGaussian) gaussianSource.get(source), state);
	}

	private static void writeGaussian(MarsagliaPolarGaussian gaussian, State state) {
		nextNextGaussian.set(gaussian, state.nextNextGaussian());
		haveNextNextGaussian.set(gaussian, state.haveNextNextGaussian());
	}

	private static void ensureVerified() {
		if (verified) return;
		try {
			verify();
		} catch (AdapterAccessor.Mismatch mismatch) {
			throw new IllegalStateException("accessor mismatch site=" + mismatch.site()
				+ " target=" + mismatch.target() + " member=" + mismatch.member(), mismatch);
		}
	}

	/** The independent vanilla position stream for random ticks and precipitation. */
	public static final class PositionRandom {
		private int state;

		public PositionRandom(int state) {
			this.state = state;
		}

		public int state() {
			return state;
		}

		public BlockPos nextPosition(int x, int y, int z, int yMask) {
			state = state * 3 + 1013904223;
			int bits = state >> 2;
			return new BlockPos(x + (bits & 15), y + ((bits >> 16) & yMask), z + ((bits >> 8) & 15));
		}
	}

	/** Both live streams of a single simulator-owned chunk. */
	public record Partition(RandomSource draws, PositionRandom positions) {
		public Partition {
			Objects.requireNonNull(draws);
			Objects.requireNonNull(positions);
		}

		public PartitionState capture() {
			State state = RngCapture.capture(draws)
				.orElseThrow(() -> new IllegalStateException("unknown partition random"));
			return new PartitionState(state, positions.state());
		}
	}

	/** The owned partitions of one simulator dimension. Confined to its simulation thread. */
	public static final class Partitions {
		private final Long2ObjectOpenHashMap<Partition> owned = new Long2ObjectOpenHashMap<>();

		public void install(ChunkPos chunk, PartitionState state) {
			long key = chunk.pack();
			if (owned.containsKey(key)) throw new IllegalStateException("chunk random partition already installed");
			owned.put(key, state.restore());
		}

		public void installAll(Map<ChunkPos, PartitionState> snapshots) {
			var staged = new Long2ObjectOpenHashMap<Partition>(snapshots.size());
			for (var entry : snapshots.entrySet()) {
				long key = entry.getKey().pack();
				if (owned.containsKey(key) || staged.containsKey(key)) {
					throw new IllegalStateException("chunk random partition already installed");
				}
				staged.put(key, entry.getValue().restore());
			}
			owned.putAll(staged);
		}

		public Map<ChunkPos, PartitionState> releaseAll(List<ChunkPos> chunks) {
			Map<ChunkPos, PartitionState> snapshots = captureAll(chunks);
			for (ChunkPos chunk : snapshots.keySet()) owned.remove(chunk.pack());
			return snapshots;
		}

		/** Captures the unit for verification or handover while it remains owned. */
		public Map<ChunkPos, PartitionState> captureAll(List<ChunkPos> chunks) {
			Map<ChunkPos, PartitionState> snapshots = new LinkedHashMap<>();
			for (ChunkPos chunk : chunks) {
				if (snapshots.containsKey(chunk)) throw new IllegalArgumentException("duplicate partition capture");
				snapshots.put(chunk, require(chunk).capture());
			}
			return Collections.unmodifiableMap(snapshots);
		}

		public RandomSource drawsAt(BlockPos pos) {
			return require(ChunkPos.pack(pos)).draws();
		}

		public BlockPos nextPosition(ChunkPos chunk, int y, int yMask) {
			return require(chunk).positions().nextPosition(chunk.getMinBlockX(), y, chunk.getMinBlockZ(), yMask);
		}

		public Partition require(ChunkPos chunk) {
			return require(chunk.pack());
		}

		private Partition require(long key) {
			Partition partition = owned.get(key);
			if (partition == null) throw new IllegalStateException("missing chunk random partition");
			return partition;
		}

		public PartitionState release(ChunkPos chunk) {
			PartitionState state = require(chunk).capture();
			owned.remove(chunk.pack());
			return state;
		}
	}

	private static void requireNativeSeed(long seed) {
		if (seed < 0 || seed >= (1L << 48)) {
			throw new IllegalArgumentException("random seed outside 48-bit range");
		}
	}

	/** The complete random root, with the position stream kept out of entity RNG overlays. */
	public record PartitionState(State draws, int positionState) {
		public PartitionState {
			requireNativeSeed(draws.seed());
		}

		public Partition restore() {
			RandomSource restored = State.LEGACY.equals(draws.kind())
				? new LegacyRandomSource(0) : new SingleThreadedRandomSource(0);
			RngCapture.restore(restored, draws);
			return new Partition(restored, new PositionRandom(positionState));
		}

		public static PartitionState read(CompoundTag tag) {
			if (tag.size() != 5 || !(tag.get("position_state") instanceof IntTag position)) {
				throw new IllegalStateException("invalid random position state");
			}
			return new PartitionState(State.readFields(tag), position.value());
		}

		/** Writes the in-memory snapshot tree. Format-1 encoding preserves raw IEEE-754 bits. */
		public void writeTo(CompoundTag tag) {
			draws.writeTo(tag);
			tag.putInt("position_state", positionState);
		}

		public void writeTo(CanonicalWriter writer) {
			draws.writeTo(writer);
			writer.putInt("position_state", positionState);
		}
	}

	public record State(String kind, long seed, boolean haveNextNextGaussian, double nextNextGaussian) {
		public static final String LEGACY = "legacy";
		public static final String SINGLE_THREADED = "single_threaded";

		public State {
			if (!LEGACY.equals(kind) && !SINGLE_THREADED.equals(kind)) {
				throw new IllegalArgumentException("unknown rng kind");
			}
		}

		public void writeTo(CanonicalWriter writer) {
			writer.putString("kind", kind)
				.putLong("seed", seed)
				.putByte("have_next_next_gaussian", (byte) (haveNextNextGaussian ? 1 : 0))
				.putDouble("next_next_gaussian", nextNextGaussian);
		}

		@SuppressWarnings("removal") // DoubleTag.valueOf folds negative zero.
		public void writeTo(CompoundTag tag) {
			tag.putString("kind", kind);
			tag.putLong("seed", seed);
			tag.putBoolean("have_next_next_gaussian", haveNextNextGaussian);
			tag.put("next_next_gaussian", new DoubleTag(nextNextGaussian));
		}

		public static State read(CompoundTag tag) {
			if (tag.size() != 4) throw invalid("field count");
			State state = readFields(tag);
			requireNativeSeed(state.seed());
			return state;
		}

		private static State readFields(CompoundTag tag) {
			if (!(tag.get("have_next_next_gaussian") instanceof ByteTag flag)
				|| (flag.value() != 0 && flag.value() != 1)) {
				throw new IllegalStateException("invalid gaussian flag");
			}
			if (!(tag.get("seed") instanceof LongTag seed)) throw invalid("seed");
			if (!(tag.get("next_next_gaussian") instanceof DoubleTag gaussian)) {
				throw invalid("next_next_gaussian");
			}
			return new State(tag.getString("kind").orElseThrow(() -> invalid("kind")),
				seed.value(), flag.value() == 1, gaussian.value());
		}

		private static IllegalStateException invalid(String field) {
			return new IllegalStateException("invalid random state " + field);
		}
	}
}
