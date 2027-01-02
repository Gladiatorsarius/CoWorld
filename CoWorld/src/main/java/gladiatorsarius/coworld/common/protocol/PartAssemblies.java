package gladiatorsarius.coworld.common.protocol;

import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.LongSupplier;

/**
 * The receiving side's part assemblies, shared by the packet's {@link SnapshotParts.Assembler} and the link's
 * {@link SnapshotRelay.Assembler}.
 *
 * <p>Both sides put the same parts back together: at most one assembly per set, a cap on how many sets are in flight,
 * a duplicate index refused, a part that disagrees with its set's boundary refused, the set held to the snapshot bound,
 * and one concatenation at completion. The sides differ in one thing only - which field names a set - so the key is
 * the caller's: the packet keys by the session it is serving, the link by the snapshot id.
 *
 * <p>A complete set is the only thing handed back; a set that never completes is dropped, never installed. {@link
 * Outcome} and {@link Result} are what both sides hand back, so a caller reads one result type whichever side put its
 * parts together.
 */
public final class PartAssemblies {
	/**
	 * The most sets one receiver assembles at once. A part names its own set, so without a cap a peer could make this
	 * hold an assembly per invented id, each up to the snapshot bound.
	 */
	static final int MAX_ASSEMBLIES = 4;

	private PartAssemblies() {
	}

	/** What one part did to an assembly. */
	public enum Outcome {
		/** The part was stored; the set is not complete yet. */
		PART,
		/** The part completed the set, which is returned. */
		COMPLETE,
		/** The part was refused: it does not belong, it duplicates one that arrived, or it breaks the bounds. */
		REFUSED
	}

	/** One part's result: the set when it completed it, and the reason when it refused the part. */
	public record Result(Outcome outcome, SnapshotPackets.Snapshot snapshot, String reason) {
		static Result part() {
			return new Result(Outcome.PART, null, "");
		}

		static Result complete(SnapshotPackets.Snapshot snapshot) {
			return new Result(Outcome.COMPLETE, snapshot, "");
		}

		static Result refused(String reason) {
			return new Result(Outcome.REFUSED, null, reason);
		}
	}

	/**
	 * The fields an assembly needs from one part, whichever frame or packet carries it. The boundary travels in every
	 * part, so a part that disagrees with its set is refused on its own.
	 */
	interface Part {
		/**
		 * The unit's member identities the sender named on this part, which the assembled snapshot carries to the
		 * install. A part that names none answers empty: the install then knows only what the snapshot's own rows say.
		 */
		default java.util.List<UUID> unitMembers() {
			return java.util.List.of();
		}

		long snapshotId();

		UUID sessionId();

		int index();

		int total();

		Identifier dimension();

		int x();

		int z();

		long completedTick();

		long version();

		long generation();

		/** How long the part is, without copying it. */
		int partLength();

		/** The part's own bytes, for this package's assembler: it only stores and reads them. */
		byte[] partBytes();
	}

	/** The sets being assembled, keyed by whatever names a set on this side. */
	static final class Assembler<K> {
		/** How long an incomplete set may sit before it is dropped rather than waited on. */
		private final long idleTimeoutNanos;
		private final LongSupplier nanoTime;
		private final Map<K, Assembly> assemblies = new HashMap<>();

		Assembler(long idleTimeoutNanos, LongSupplier nanoTime) {
			if (idleTimeoutNanos < 1) throw new IllegalArgumentException("non-positive idle timeout");
			this.idleTimeoutNanos = idleTimeoutNanos;
			this.nanoTime = Objects.requireNonNull(nanoTime, "nanoTime");
		}

		/** Accept one part of the set {@code key} names, returning the snapshot when the set is complete. */
		synchronized Result accept(K key, Part part) {
			Objects.requireNonNull(part, "part");
			long now = nanoTime.getAsLong();
			Assembly existing = assemblies.get(key);
			if (existing != null && now - existing.lastPartNanos > idleTimeoutNanos) {
				assemblies.remove(key);
				existing = null;
			}
			if (existing == null) {
				// Every accept sweeps, so an abandoned assembly cannot occupy a slot until its own set returns.
				assemblies.values().removeIf(assembly -> now - assembly.lastPartNanos > idleTimeoutNanos);
				if (assemblies.size() >= MAX_ASSEMBLIES) {
					return Result.refused("too many assemblies in flight");
				}
				// The declared count needs no separate check: a part refuses a count above MAX_PARTS, so the array
				// allocated here is bounded by that same cap.
				existing = new Assembly(part, now);
				assemblies.put(key, existing);
			}
			Result result = existing.accept(part, now);
			if (result.outcome() == Outcome.COMPLETE) assemblies.remove(key);
			return result;
		}

		/** Drop this set's assembly: its session disconnected, or its link ended. */
		synchronized boolean drop(K key) {
			return assemblies.remove(key) != null;
		}

		/** Drop every assembly: the connection ended, so no part of any of them can complete. */
		synchronized void clear() {
			assemblies.clear();
		}

		/** How many sets have an assembly in flight. */
		synchronized int assemblyCount() {
			return assemblies.size();
		}
	}

	/** One set being assembled: the boundary its first part carried, and the parts that have arrived since. */
	private static final class Assembly {
		private final UUID session;
		private final long snapshotId;
		private final int total;
		private final byte[][] parts;
		private final Identifier dimension;
		private final int x;
		private final int z;
		private final long completedTick;
		private final long version;
		private final long generation;
		private int received;
		private int bytes;
		private long lastPartNanos;

		private Assembly(Part first, long now) {
			this.session = first.sessionId();
			this.snapshotId = first.snapshotId();
			this.total = first.total();
			this.parts = new byte[total][];
			this.dimension = first.dimension();
			this.x = first.x();
			this.z = first.z();
			this.completedTick = first.completedTick();
			this.version = first.version();
			this.generation = first.generation();
			this.lastPartNanos = now;
		}

		private Result accept(Part part, long now) {
			if (part.snapshotId() != snapshotId) return Result.refused("another snapshot's part");
			if (part.total() != total) return Result.refused("part count disagrees with the assembly");
			if (!part.sessionId().equals(session) || !part.dimension().equals(dimension) || part.x() != x
				|| part.z() != z || part.completedTick() != completedTick || part.version() != version
				|| part.generation() != generation) {
				return Result.refused("part boundary disagrees with the assembly");
			}
			if (parts[part.index()] != null) return Result.refused("duplicate part index");
			int length = part.partLength();
			if (bytes + length > SnapshotPackets.SNAPSHOT_LIMIT) return Result.refused("snapshot exceeds its bound");
			parts[part.index()] = part.partBytes();
			bytes += length;
			received++;
			lastPartNanos = now;
			if (received < total) return Result.part();
			byte[] canonical = new byte[bytes];
			int at = 0;
			for (byte[] stored : parts) {
				System.arraycopy(stored, 0, canonical, at, stored.length);
				at += stored.length;
			}
			// A complete set is returned and the assembly is gone: a repeated part starts a fresh set, never a reuse.
			return Result.complete(new SnapshotPackets.Snapshot(session, dimension, x, z, completedTick, version,
				generation, canonical, part.unitMembers()));
		}
	}
}
