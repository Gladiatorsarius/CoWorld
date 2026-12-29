package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.hash.ResidentChunkSourceDriver.Attempt;
import gladiatorsarius.coworld.common.hash.ResidentChunkSourceDriver.Baseline;
import gladiatorsarius.coworld.common.hash.ResidentChunkSourceDriver.Changed;
import gladiatorsarius.coworld.common.hash.ResidentChunkSourceDriver.CheckedUnchanged;
import gladiatorsarius.coworld.common.hash.ResidentChunkSourceDriver.Output;
import gladiatorsarius.coworld.common.hash.ResidentChunkSourceDriver.Sink;
import gladiatorsarius.coworld.common.sync.ChunkCatchUp;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** Holds one provisional resident source output until the very driver call that offered it succeeds. */
public final class ResidentChunkSourceOutputStaging {
	private final ServerLevel level;
	private final ResidentChunkSourceDriver driver;
	private Stage active;

	/** The driver applies these limits to each canonical baseline before it offers that baseline. */
	public ResidentChunkSourceOutputStaging(ServerLevel level, CanonicalReader.Limits limits) {
		this.level = Objects.requireNonNull(level);
		driver = new ResidentChunkSourceDriver(level, limits);
	}

	/** Server thread only. Replacement drops the old attempt; supply a fresh baseline ID. */
	public Attempt begin(LevelChunk chunk, ChunkCatchUp.Scope scope, BlockPos selected,
			ChunkCatchUp.Boundary first, RngCapture.Partitions partitions, BooleanSupplier current) {
		requireThread();
		if (active != null) retire(active.attempt);
		Stage stage = new Stage(scope, first);
		Attempt attempt = driver.begin(chunk, scope, selected, first, partitions, current, stage);
		stage.bind(attempt);
		active = stage;
		return attempt;
	}

	/**
	 * Call on the actual level tail under the driver's native input and authority rules, with the logical tick this
	 * tail completes. An empty result for the
	 * active attempt or an exception retires it, except for a publication in progress: that one propagates and leaves
	 * the attempt standing for the next tail. A stale call cannot consume or retire its replacement. Returning
	 * an output makes it available to this caller only; the caller owns any later delivery and recovery.
	 */
	public Optional<Output> onTail(Attempt attempt, long logical, List<? extends Entity> entities) {
		requireThread();
		Stage stage = active;
		if (stage == null || stage.attempt != attempt) return Optional.empty();
		try {
			return stage.run(() -> driver.onTail(attempt, logical, entities));
		} finally {
			if (stage.retired) retire(attempt);
		}
	}

	/** Server thread only. Also retire on unload when no further tails will arrive. */
	public void retire(Attempt attempt) {
		requireThread();
		if (active == null || active.attempt != attempt) return;
		active.retire();
		active = null;
		driver.retire(attempt);
	}

	private void requireThread() {
		if (!level.getServer().isSameThread()) throw new IllegalStateException("not the native level's server thread");
	}

	// Package-local so the driver's synchronous callback/return contract can be tested without starting a server.
	static final class Stage implements Sink {
		private final ChunkCatchUp.Scope scope;
		private final ChunkCatchUp.Boundary first;
		private Attempt attempt;
		private ChunkCatchUp.Boundary accepted;
		private ChunkCatchUp.Boundary next;
		private Output provisional;
		private boolean running;
		private boolean retired;

		Stage(ChunkCatchUp.Scope scope, ChunkCatchUp.Boundary first) {
			this.scope = Objects.requireNonNull(scope);
			this.first = Objects.requireNonNull(first);
		}

		void bind(Attempt attempt) {
			this.attempt = Objects.requireNonNull(attempt);
		}

		Optional<Output> run(BooleanSupplier drive) {
			if (retired) return Optional.empty();
			if (running) {
				retire();
				throw new IllegalStateException("reentrant resident source output staging");
			}
			running = true;
			boolean committed = false;
			boolean refused = false;
			try {
				if (!drive.getAsBoolean() || provisional == null) return Optional.empty();
				var result = Optional.of(provisional);
				accepted = next;
				committed = true;
				return result;
			} catch (PublishedLightGate.Busy busy) {
				// The tail could not read its capture because the engine is publishing, so nothing was staged and nothing
				// was lost: the attempt stays for the next tail instead of being retired with the failed ones.
				refused = true;
				throw busy;
			} finally {
				running = false;
				provisional = null;
				next = null;
				if (!committed && !refused) retire();
			}
		}

		@Override
		public boolean accept(Attempt attempt, Output output) {
			if (retired || !running || this.attempt == null || this.attempt != attempt) return false;
			if (provisional == null) {
				next = nextBoundary(output);
				if (next != null) {
					provisional = output;
					return true;
				}
			}
			retire();
			return false;
		}

		void retire() {
			retired = true;
			provisional = null;
			next = null;
		}

		private ChunkCatchUp.Boundary nextBoundary(Output output) {
			if (accepted == null) {
				return output instanceof Baseline baseline && scope.equals(baseline.scope())
					&& first.equals(baseline.boundary()) ? first : null;
			}
			if (output instanceof CheckedUnchanged checked && scope.equals(checked.scope())) {
				var boundary = checked.boundary();
				if (consecutive(boundary) && boundary.version() == accepted.version()) return boundary;
			}
			if (output instanceof Changed changed && changed.change() != null) {
				var delta = changed.change().metadata();
				var boundary = delta.result();
				if (scope.equals(delta.scope()) && consecutive(boundary) && delta.baseVersion() == accepted.version()
					&& boundary.version() - accepted.version() == 1) return boundary;
			}
			return null;
		}

		private boolean consecutive(ChunkCatchUp.Boundary boundary) {
			return boundary != null && boundary.completedTick() - accepted.completedTick() == 1;
		}
	}
}
