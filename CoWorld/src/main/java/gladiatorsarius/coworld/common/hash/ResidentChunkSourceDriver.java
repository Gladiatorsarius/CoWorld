package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.sync.ChunkCatchUp;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;

/** Drives one restricted resident source track from a caller-owned stream of actual completed level tails. */
public final class ResidentChunkSourceDriver {
	/** Identity of one local attempt. A late call with an old or foreign token does not affect its replacement. */
	public static final class Attempt {
		private Attempt() {}
	}

	public sealed interface Output permits Baseline, CheckedUnchanged, Changed {}

	/** Detached baseline for the same scope and boundary as the privately initialized track. */
	public static final class Baseline implements Output {
		private final ChunkCatchUp.Scope scope;
		private final ChunkCatchUp.Boundary boundary;
		private final byte[] bytes;

		private Baseline(ChunkCatchUp.Scope scope, ResidentChunkSourceTrack.Started started) {
			this(scope, started.boundary(), started.canonicalBytes());
		}

		/** A detached baseline for a caller that holds the same scope, boundary and bytes, such as a test. */
		public Baseline(ChunkCatchUp.Scope scope, ChunkCatchUp.Boundary boundary, byte[] canonicalBytes) {
			this.scope = Objects.requireNonNull(scope, "scope");
			this.boundary = Objects.requireNonNull(boundary, "boundary");
			this.bytes = Objects.requireNonNull(canonicalBytes, "canonicalBytes").clone();
		}

		public ChunkCatchUp.Scope scope() { return scope; }
		public ChunkCatchUp.Boundary boundary() { return boundary; }
		public byte[] canonicalBytes() { return bytes.clone(); }
	}

	/** A completed native tail was checked and the chunk version did not change. */
	public record CheckedUnchanged(ChunkCatchUp.Scope scope, ChunkCatchUp.Boundary boundary) implements Output {}

	/** The checked tail produced one supported change, including its resulting boundary. */
	public record Changed(ResidentChunkDeltaInstall.Change change) implements Output {}

	@FunctionalInterface
	public interface Sink {
		/**
		 * Stage one output synchronously. Return true only if accepted. Do not block, drive this driver or change
		 * eligibility during this call. Treat the output as provisional until onTail returns true; the driver
		 * cannot retract external effects. If an attempt fails, discard its staged work rather than relabel it.
		 */
		boolean accept(Attempt attempt, Output output);
	}

	private final ServerLevel level;
	private final CanonicalReader.Limits limits;
	private Pending active;
	private boolean inTail;

	public ResidentChunkSourceDriver(ServerLevel level, CanonicalReader.Limits limits) {
		this.level = Objects.requireNonNull(level);
		this.limits = Objects.requireNonNull(limits);
	}

	/**
	 * Replaces the active attempt without capturing or publishing. Use a fresh caller-owned baseline ID and supply
	 * the expected first native tail and its current chunk version. Call this and all other methods on this
	 * level's server thread. The guard represents attempt authority and native eligibility, not just load status.
	 * The caller keeps it and the supplied capture inputs valid throughout each tail and sink call.
	 */
	public Attempt begin(LevelChunk chunk, ChunkCatchUp.Scope scope, BlockPos selected,
			ChunkCatchUp.Boundary first, RngCapture.Partitions partitions, BooleanSupplier current, Sink sink) {
		requireThread();
		rejectReentry();
		dropActive();
		active = new Pending(Objects.requireNonNull(chunk), Objects.requireNonNull(scope),
			Objects.requireNonNull(selected).immutable(), Objects.requireNonNull(first),
			Objects.requireNonNull(partitions), Objects.requireNonNull(current), Objects.requireNonNull(sink));
		return active.attempt;
	}

	/**
	 * Call at every actual tail of this exact level while the attempt is active, with the logical tick this tail
	 * completes and the complete eligible entities for it. The level is read at its own game time, which the offset
	 * the baseline fixed turns into that logical tick; the caller establishes the exclusion and native input rules.
	 * Returns false for a late token or declined/invalidated acceptance. Capture and callback exceptions propagate.
	 * Every failure of the active attempt drops the track; a new attempt always needs a fresh baseline.
	 * Does not arm a capture hook or manage dispatch, buffering, transport, or catch-up.
	 */
	public boolean onTail(Attempt attempt, long logical, List<? extends Entity> entities) {
		requireThread();
		Pending pending = active;
		if (pending == null || pending.attempt != attempt) return false;
		rejectReentry();
		inTail = true;
		boolean accepted = false;
		try {
			Output output;
			try {
				if (pending.track == null) {
					var started = ResidentChunkSourceTrack.startAtTickTail(level, pending.chunk, pending.scope,
						pending.selected, pending.first, entities, pending.partitions, limits, () -> current(pending));
					pending.track = started.track();
					output = new Baseline(pending.scope, started);
				} else {
					var change = pending.track.captureNextAtTickTail(logical, entities);
					output = change.isPresent() ? new Changed(change.orElseThrow())
						: new CheckedUnchanged(pending.scope, pending.track.boundary());
				}
			} catch (ResidentChunkSourceTrack.SourceExpired expired) {
				// The track says the capture was not authorized and cannot say which of the conditions failed, because it
				// only holds a boolean. The reason is what the next run needs: a child that owns a unit and never
				// simulates it turns on exactly which one expired (run 53192450985: every cycle capture dropped with the
				// one message, no chunk tracking line, and no way to tell an unloaded chunk from a replaced attempt).
				throw new ResidentChunkSourceTrack.SourceExpired(expired.getMessage() + ": " + expiry(pending));
			}
			accepted = pending.sink.accept(attempt, output) && current(pending);
			return accepted;
		} finally {
			inTail = false;
			if (!accepted) dropActive();
		}
	}

	/** Retire exactly this attempt, including on unload when no subsequent tail is guaranteed. */
	public void retire(Attempt attempt) {
		requireThread();
		if (active != null && active.attempt == attempt) dropActive();
	}

	private void rejectReentry() {
		if (!inTail) return;
		dropActive();
		throw new IllegalStateException("reentrant native source tail driver call");
	}

	private void dropActive() {
		Pending pending = active;
		active = null;
		if (pending != null && pending.track != null) pending.track.retire();
	}

	private boolean current(Pending pending) {
		return resident(pending) && pending.current.getAsBoolean() && resident(pending);
	}

	/**
	 * Which condition refused the capture, named. It is the same check {@link #current(Pending)} makes, in the order it
	 * makes it, so the reason describes the condition that actually failed.
	 */
	private String expiry(Pending pending) {
		if (active != pending) return "another attempt is active for this chunk";
		if (level.getServer().getLevel(level.dimension()) != level) return "the level is not this server's";
		if (pending.chunk.getLevel() != level) return "the chunk belongs to another level";
		var pos = pending.chunk.getPos();
		if (level.getChunkSource().getChunkNow(pos.x(), pos.z()) != pending.chunk) {
			return "the chunk is not loaded or was replaced";
		}
		if (!pending.current.getAsBoolean()) return "the caller's authority says no";
		return "no condition is failing now";
	}

	private boolean resident(Pending pending) {
		var pos = pending.chunk.getPos();
		return active == pending && level.getServer().getLevel(level.dimension()) == level
			&& pending.chunk.getLevel() == level && level.getChunkSource().getChunkNow(pos.x(), pos.z()) == pending.chunk;
	}

	private void requireThread() {
		if (!level.getServer().isSameThread()) throw new IllegalStateException("not the native level's server thread");
	}

	private static final class Pending {
		final Attempt attempt = new Attempt();
		final LevelChunk chunk;
		final ChunkCatchUp.Scope scope;
		final BlockPos selected;
		final ChunkCatchUp.Boundary first;
		final RngCapture.Partitions partitions;
		final BooleanSupplier current;
		final Sink sink;
		ResidentChunkSourceTrack track;

		Pending(LevelChunk chunk, ChunkCatchUp.Scope scope, BlockPos selected, ChunkCatchUp.Boundary first,
				RngCapture.Partitions partitions, BooleanSupplier current, Sink sink) {
			this.chunk = chunk;
			this.scope = scope;
			this.selected = selected;
			this.first = first;
			this.partitions = partitions;
			this.current = current;
			this.sink = sink;
		}
	}
}
