package gladiatorsarius.coworld.server.deltasync;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles;
import gladiatorsarius.coworld.common.inputsync.InputWatermark;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Server-side projection of the input sequencer's acknowledged watermarks into the per-chunk input floors one
 * completed-cycle baseline must carry. This is read-only: it submits or acknowledges no input, fences no source,
 * holds no producer and installs nothing. The caller reads the watermarks and validates the baseline under the
 * same serialized ownership transition, and it owns every decision taken from the result.
 *
 * <p>The caller states one expectation per baseline chunk, naming that chunk's exact dimension and position, the
 * sequencer target, the owner session and the owner generation. That caller is trusted to prove the opaque
 * target-to-chunk and dimension mapping: this class only validates the supplied mapping's coverage and one-to-one
 * uniqueness plus each watermark's exact scope, and it never parses, resolves or encodes a target. Coverage is
 * exact, so every baseline chunk has exactly one expectation, one target cannot name two chunks, and an
 * expectation for a chunk outside the baseline is refused.
 *
 * <p>Nothing about a chunk's expected source is inferred from the baseline's own frontier, from another chunk or
 * from a peer: a watermark whose target or owner session differs from the expectation, whose generation is older
 * than the expectation, and whose generation is newer than it are each refused. After a source scope change the
 * caller names the prior authoritative scope explicitly, and only that scope is compared; the scope that replaced
 * it is refused rather than accepted as the nearer authority.
 *
 * <p>A sequence of zero is a real floor and is projected as zero. A chunk with no authoritative watermark is
 * refused instead of defaulting to zero, because an absent floor is not "no input applied yet".
 */
public final class BaselineInputFloors {
	/** One baseline chunk's exact authoritative source, stated explicitly by the serialized authorized caller. */
	public record Expectation<T>(CompletedCycles.Chunk chunk, T target, UUID ownerSession, long generation) {
		public Expectation {
			Objects.requireNonNull(chunk, "chunk");
			Objects.requireNonNull(target, "target");
			Objects.requireNonNull(ownerSession, "ownerSession");
			if (generation < 0) throw new IllegalArgumentException("negative owner generation");
		}
	}

	/** Why nothing was projected. The caller keeps its baseline unpublished and resolves this first. */
	public enum Refusal {
		/** Two expectations name the same baseline chunk, so its source is ambiguous. */
		DUPLICATE_EXPECTATION,
		/** An expectation names a chunk this baseline does not contain. */
		UNEXPECTED_CHUNK,
		/** A baseline chunk has no expectation, so its floor could only be guessed. */
		MISSING_EXPECTATION,
		/** One target names more than one baseline chunk, so the supplied mapping is not one-to-one. */
		REUSED_TARGET,
		/** No authoritative watermark was supplied for the expected target. */
		MISSING_WATERMARK,
		/** The supplied watermark's own scope names another target. */
		FOREIGN_TARGET,
		/** The supplied watermark belongs to another owner session. */
		FOREIGN_SESSION,
		/** The supplied watermark's generation is older than the expectation. */
		STALE_GENERATION,
		/** The supplied watermark's generation is newer than the expectation. */
		AHEAD_GENERATION
	}

	public sealed interface Result permits Projected, Refused { }

	/** Per-chunk floors, ready for a completed-cycle baseline's acknowledged-input map. */
	public record Projected(Map<CompletedCycles.Chunk, Long> floors) implements Result {
		public Projected {
			floors = Map.copyOf(floors);
		}
	}

	/** Nothing was projected; no partial floor map escapes. */
	public record Refused(Refusal refusal) implements Result {
		public Refused {
			Objects.requireNonNull(refusal, "refusal");
		}
	}

	/**
	 * Project the floors for one baseline. {@code baseline} is the frontier map being validated, {@code expectations}
	 * is the caller's explicit per-chunk source list, and {@code acknowledged} holds the authoritative watermark per
	 * expected target. A refusal returns no floors at all.
	 */
	public static <T> Result project(Map<CompletedCycles.History, CompletedCycles.Frontier> baseline,
			List<Expectation<T>> expectations, Map<T, InputWatermark<T>> acknowledged) {
		Objects.requireNonNull(baseline, "baseline");
		Objects.requireNonNull(expectations, "expectations");
		Objects.requireNonNull(acknowledged, "acknowledged");
		var chunks = new HashSet<CompletedCycles.Chunk>();
		for (CompletedCycles.Frontier frontier : baseline.values()) chunks.addAll(frontier.chunks().keySet());
		var seen = new HashMap<CompletedCycles.Chunk, Expectation<T>>();
		var targets = new HashMap<T, CompletedCycles.Chunk>();
		for (Expectation<T> expectation : expectations) {
			Objects.requireNonNull(expectation, "expectation");
			if (seen.putIfAbsent(expectation.chunk(), expectation) != null) return new Refused(Refusal.DUPLICATE_EXPECTATION);
			if (!chunks.contains(expectation.chunk())) return new Refused(Refusal.UNEXPECTED_CHUNK);
			CompletedCycles.Chunk mapped = targets.putIfAbsent(expectation.target(), expectation.chunk());
			if (mapped != null && !mapped.equals(expectation.chunk())) return new Refused(Refusal.REUSED_TARGET);
		}
		if (seen.size() != chunks.size()) return new Refused(Refusal.MISSING_EXPECTATION);
		var floors = new HashMap<CompletedCycles.Chunk, Long>();
		for (Expectation<T> expectation : expectations) {
			InputWatermark<T> watermark = acknowledged.get(expectation.target());
			if (watermark == null) return new Refused(Refusal.MISSING_WATERMARK);
			var scope = watermark.scope();
			if (!scope.target().equals(expectation.target())) return new Refused(Refusal.FOREIGN_TARGET);
			if (!scope.ownerSession().equals(expectation.ownerSession())) return new Refused(Refusal.FOREIGN_SESSION);
			if (scope.generation() < expectation.generation()) return new Refused(Refusal.STALE_GENERATION);
			if (scope.generation() > expectation.generation()) return new Refused(Refusal.AHEAD_GENERATION);
			floors.put(expectation.chunk(), watermark.lastAppliedSequence());
		}
		return new Projected(floors);
	}
}
