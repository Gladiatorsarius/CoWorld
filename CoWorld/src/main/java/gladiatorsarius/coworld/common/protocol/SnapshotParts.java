package gladiatorsarius.coworld.common.protocol;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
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
		byte[] canonical = snapshot.canonicalBytes();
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

		/** This side's result for what the shared assembly did. */
		static Result of(PartAssemblies.Result result) {
			return switch (result.outcome()) {
				case PART -> part();
				case COMPLETE -> complete(result.snapshot());
				case REFUSED -> refused(result.reason());
			};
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
	 *
	 * <p>The assemblies themselves are {@link PartAssemblies}'s; this side only names a set by its session.
	 */
	public static final class Assembler {
		/**
		 * The most sessions one receiver assembles for at once. A part names its session, so without a cap a peer could
		 * make this hold an assembly per invented session id, each up to the snapshot bound.
		 */
		public static final int MAX_ASSEMBLIES = PartAssemblies.MAX_ASSEMBLIES;

		private final PartAssemblies.Assembler<UUID> assemblies;

		public Assembler(long idleTimeoutNanos, java.util.function.LongSupplier nanoTime) {
			this.assemblies = new PartAssemblies.Assembler<>(idleTimeoutNanos, nanoTime);
		}

		/** Accept one part, returning the snapshot when the set is complete. */
		public synchronized Result accept(SnapshotPackets.SnapshotPart part) {
			Objects.requireNonNull(part, "part");
			return Result.of(assemblies.accept(part.sessionId(), part));
		}

		/** Drop this session's assembly: it disconnected, or it will receive nothing more. */
		public synchronized boolean drop(UUID session) {
			return assemblies.drop(Objects.requireNonNull(session, "session"));
		}

		/** Drop every assembly: the connection ended, so no part of any of them can complete. */
		public synchronized void clear() {
			assemblies.clear();
		}

		/** How many sessions have an assembly in flight. */
		public synchronized int assemblyCount() {
			return assemblies.assemblyCount();
		}
	}
}
