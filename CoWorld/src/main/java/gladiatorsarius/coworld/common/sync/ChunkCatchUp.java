package gladiatorsarius.coworld.common.sync;

import java.util.Objects;
import java.util.UUID;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

/** Orders changed deltas against one installed chunk snapshot. Use on the serialized install thread. */
public final class ChunkCatchUp {
	/**
	 * The baseline ID partitions caller-managed work. It is not remote lineage proof unless the
	 * protocol defines it. The scope describes the producer expected for subsequent deltas.
	 */
	public record Scope(UUID baselineId, Identifier dimension, ChunkPos position, long generation) {
		public Scope {
			Objects.requireNonNull(baselineId, "baselineId");
			Objects.requireNonNull(dimension, "dimension");
			Objects.requireNonNull(position, "position");
			if (generation < 0) throw new IllegalArgumentException("negative owner generation");
		}
	}

	public record Boundary(long completedTick, long version) {
		public Boundary {
			if (completedTick < 0 || version < 0) throw new IllegalArgumentException("negative chunk boundary");
		}
	}

	/**
	 * Metadata for a changed tick, not a payload, a no-change heartbeat, or an installation receipt.
	 * Read the producer's own dimension, position, generation, tick and versions. Do not fill them
	 * from the cursor's expected values. Bind the producer's data to the local baseline separately.
	 */
	public record Delta(Scope scope, long baseVersion, Boundary result) {
		public Delta {
			Objects.requireNonNull(scope, "scope");
			Objects.requireNonNull(result, "result");
			if (baseVersion < 0) throw new IllegalArgumentException("negative base version");
		}
	}

	public enum Decision { NEXT, GAP, ALREADY_REPRESENTED, WRONG_SCOPE, INVALID_BOUNDARY }

	private final Scope scope;
	private Boundary installed;

	/**
	 * Create only after this snapshot is installed. A replacement snapshot needs a fresh baseline ID.
	 * After handover commits, expect the new committed owner's generation for incoming deltas, even
	 * if the installed snapshot was captured under the previous generation.
	 */
	public ChunkCatchUp(Scope scope, Boundary installedSnapshot) {
		this.scope = Objects.requireNonNull(scope, "scope");
		this.installed = Objects.requireNonNull(installedSnapshot, "installedSnapshot");
	}

	public Boundary installed() {
		return installed;
	}

	/** Classifies the supplied metadata without changing the installed boundary. */
	public Decision classify(Delta delta) {
		if (!scope.equals(delta.scope())) return Decision.WRONG_SCOPE;
		Boundary result = delta.result();
		// Both versions are non-negative, so subtraction cannot wrap across the signed range.
		if (result.version() - delta.baseVersion() != 1) return Decision.INVALID_BOUNDARY;
		if (result.version() <= installed.version()) {
			return result.completedTick() <= installed.completedTick()
				? Decision.ALREADY_REPRESENTED : Decision.INVALID_BOUNDARY;
		}
		if (result.completedTick() <= installed.completedTick()) return Decision.INVALID_BOUNDARY;
		return delta.baseVersion() > installed.version() ? Decision.GAP : Decision.NEXT;
	}

	/**
	 * Record an externally successful install of a delta classified as NEXT. The caller must serialize
	 * validation, installation and this call, and must not relabel old buffered data with a new scope.
	 * This cursor does not apply data, validate ownership or declare that a chunk is caught up.
	 */
	public boolean noteInstalled(Delta delta) {
		if (classify(delta) != Decision.NEXT) return false;
		installed = delta.result();
		return true;
	}
}
