package gladiatorsarius.coworld.common.protocol;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Splits a snapshot that is too large for one packet, and puts the parts back together on the receiving side.
 *
 * <p>A snapshot can be up to {@link SnapshotPackets#SNAPSHOT_LIMIT}, and one packet that size bypasses the session's
 * token bucket entirely: it is handed to the network in one send and pays nothing. Splitting it means every part pays
 * the bucket the way a sync file part does, so a large snapshot is paced like any other traffic instead of arriving as
 * one unbudgeted burst.
 *
 * <p>The receiving side holds at most one assembly per session, refuses a part before allocating anything when the
 * index, the total, the part size or the boundary does not fit, refuses a duplicate index, and drops an assembly on
 * session end or when it has been idle for too long. A complete set is the only thing it hands back; a set that never
 * completes is dropped, never installed.
 *
 * <p>Both sides are plain byte handling: nothing here reads a chunk, decides that a snapshot may be sent, or installs
 * one.
 */
public final class SnapshotParts {
	private SnapshotParts() {
	}

	/**
	 * The largest part this session can pay for in one go: the part bound, or the session's one-second capacity when
	 * that is smaller. A zero limit is the configured no-throttle mode and pays for any part.
	 *
	 * <p>Zero is returned when the session's limit cannot pay for one header and one byte. That is a configuration
	 * refusal, not a wait: a part is only sent when the bucket can pay for the whole of it, so such a session would
	 * starve forever without ever failing. The caller refuses it as a configuration error instead.
	 */
	public static int partBytes(long sessionLimit) {
		if (sessionLimit < 0) throw new IllegalArgumentException("negative session limit");
		if (sessionLimit == 0) return SnapshotPackets.MAX_PART_BYTES;
		long payable = sessionLimit - headerBytes();
		if (payable < 1) return 0;
		return (int) Math.min(SnapshotPackets.MAX_PART_BYTES, payable);
	}

	/** Whether a part names the session the receiver is serving, which is the only session it may assemble for. */
	public static boolean belongsToSession(UUID session, SnapshotPackets.SnapshotPart part) {
		return session != null && part != null && session.equals(part.sessionId());
	}

	/** The bytes one part costs the bucket beyond its content: the boundary and the framing around it. */
	public static int headerBytes() {
		return Long.BYTES + 2 + 2 + 2 + SnapshotPackets.MAX_DIMENSION_CHARS + 4 + 4 + 3 * Long.BYTES + 4;
	}

	/** How many parts a snapshot of this size needs at this part size. */
	public static int partCount(int size, int partBytes) {
		if (size < 1 || size > SnapshotPackets.SNAPSHOT_LIMIT) throw new IllegalArgumentException("invalid size");
		if (partBytes < 1 || partBytes > SnapshotPackets.MAX_PART_BYTES) {
			throw new IllegalArgumentException("invalid part size");
		}
		return (size + partBytes - 1) / partBytes;
	}

	/** Split one snapshot into parts of at most {@code partBytes}, numbered in order. */
	public static List<SnapshotPackets.SnapshotPart> split(SnapshotPackets.Snapshot snapshot, long snapshotId,
			int partBytes) {
		Objects.requireNonNull(snapshot, "snapshot");
		byte[] canonical = snapshot.canonical();
		int count = partCount(canonical.length, partBytes);
		var parts = new ArrayList<SnapshotPackets.SnapshotPart>(count);
		for (int index = 0; index < count; index++) {
			int from = index * partBytes;
			int length = Math.min(partBytes, canonical.length - from);
			byte[] part = new byte[length];
			System.arraycopy(canonical, from, part, 0, length);
			parts.add(new SnapshotPackets.SnapshotPart(snapshot.sessionId(), snapshotId, index, count,
				snapshot.dimension(), snapshot.x(), snapshot.z(), snapshot.completedTick(), snapshot.version(),
				snapshot.generation(), part));
		}
		return parts;
	}

	/** What one part did to an assembly. */
	public enum Outcome {
		/** The part was stored; the snapshot is not complete yet. */
		PART,
		/** The part completed the snapshot, which is returned. */
		COMPLETE,
		/** The part was refused: it does not belong, it duplicates one that arrived, or it breaks the bounds. */
		REFUSED
	}

	/** One snapshot being assembled. */
	public record Result(Outcome outcome, SnapshotPackets.Snapshot snapshot, String reason) {
		public Result {
			Objects.requireNonNull(outcome, "outcome");
			Objects.requireNonNull(reason, "reason");
		}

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
	 * The receiving side's assemblies: at most one per session, dropped on session end or after the idle timeout.
	 */
	public static final class Assembler {
		/**
		 * The most sessions one receiver assembles for at once. A part names its session, so without a cap a peer could
		 * make this hold an assembly per invented session id, each up to the snapshot bound.
		 */
		public static final int MAX_ASSEMBLIES = 4;

		/** How long an incomplete set may sit before it is dropped rather than waited on. */
		private final long idleTimeoutNanos;
		private final java.util.function.LongSupplier nanoTime;
		private final Map<UUID, Assembly> assemblies = new HashMap<>();

		public Assembler(long idleTimeoutNanos, java.util.function.LongSupplier nanoTime) {
			if (idleTimeoutNanos < 1) throw new IllegalArgumentException("non-positive idle timeout");
			this.idleTimeoutNanos = idleTimeoutNanos;
			this.nanoTime = Objects.requireNonNull(nanoTime, "nanoTime");
		}

		/** Accept one part, returning the snapshot when the set is complete. */
		public synchronized Result accept(SnapshotPackets.SnapshotPart part) {
			Objects.requireNonNull(part, "part");
			long now = nanoTime.getAsLong();
			Assembly existing = assemblies.get(part.sessionId());
			if (existing != null && now - existing.lastPartNanos > idleTimeoutNanos) {
				assemblies.remove(part.sessionId());
				existing = null;
			}
			if (existing != null) {
				// The sender keeps one snapshot per session and a newer one supersedes the one it has not finished
				// (SessionSnapshotParts.enqueue): the parts that follow a replacement belong to a snapshot this
				// receiver never saw the start of. Holding the old assembly would refuse every one of them and nothing
				// would assemble again, so a later id replaces the assembly and starts its own. An earlier id is a
				// stale part of a set that was already superseded: it is refused rather than allowed to displace the
				// newer one. Both comparisons are made for every part an assembly is already held for, including one
				// that names the same snapshot, so a change to either boundary changes what a plain part does.
				long incoming = part.snapshotId();
				long held = existing.snapshotId();
				if (incoming < held) return Result.refused("another snapshot's part");
				if (incoming != held) {
					assemblies.remove(part.sessionId());
					existing = null;
				}
			}
			if (existing == null) {
				// Every accept sweeps, so an abandoned assembly cannot occupy a slot until its own session returns.
				assemblies.values().removeIf(assembly -> now - assembly.lastPartNanos > idleTimeoutNanos);
				if (assemblies.size() >= MAX_ASSEMBLIES) {
					return Result.refused("too many assemblies in flight");
				}
				// The declared count needs no separate check: a part refuses a count above MAX_PARTS, so the array
				// allocated here is bounded by that same cap.
				existing = new Assembly(part, now);
				assemblies.put(part.sessionId(), existing);
			}
			Result result = existing.accept(part, now);
			if (result.outcome() == Outcome.COMPLETE) assemblies.remove(part.sessionId());
			return result;
		}

		/** Drop this session's assembly: it disconnected, or it will receive nothing more. */
		public synchronized boolean drop(UUID session) {
			return assemblies.remove(Objects.requireNonNull(session, "session")) != null;
		}

		/** Drop every assembly: the connection ended, so no part of any of them can complete. */
		public synchronized void clear() {
			assemblies.clear();
		}

		/** How many sessions have an assembly in flight. */
		public synchronized int assemblyCount() {
			return assemblies.size();
		}
	}

	private static final class Assembly {
		private final UUID session;
		private final long snapshotId;
		private final int total;
		private final byte[][] parts;
		private final net.minecraft.resources.Identifier dimension;
		private final int x;
		private final int z;
		private final long completedTick;
		private final long version;
		private final long generation;
		private int received;
		private int bytes;
		private long lastPartNanos;

		private Assembly(SnapshotPackets.SnapshotPart first, long now) {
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

		/** The snapshot this assembly belongs to, which a part naming a newer one replaces. */
		private long snapshotId() {
			return snapshotId;
		}

		private Result accept(SnapshotPackets.SnapshotPart part, long now) {
			// The id is the assembler's to compare: it is the only caller, and it never hands a part of another
			// snapshot to an assembly. Everything below is the boundary of the snapshot this assembly belongs to.
			if (part.total() != total) return Result.refused("part count disagrees with the assembly");
			if (!part.dimension().equals(dimension) || part.x() != x || part.z() != z
				|| part.completedTick() != completedTick || part.version() != version
				|| part.generation() != generation) {
				return Result.refused("part boundary disagrees with the assembly");
			}
			if (parts[part.index()] != null) return Result.refused("duplicate part index");
			int length = part.part().length;
			if (bytes + length > SnapshotPackets.SNAPSHOT_LIMIT) return Result.refused("snapshot exceeds its bound");
			parts[part.index()] = part.part();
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
				generation, canonical));
		}
	}
}
