package gladiatorsarius.coworld.server.handover;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import gladiatorsarius.coworld.common.protocol.SnapshotPackets;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

/**
 * The bounded buffer behind {@link HandBackSnapshotIntake}: what a source sent for one member of one live hand-back
 * attempt, assembled into the exact state the destination's install seam consumes.
 *
 * <p>A member arrives either whole in one payload or in parts that all carry the same boundary, and the state is
 * complete only when every index arrived exactly once and the parts add up to no more than {@link
 * SnapshotPackets#SNAPSHOT_LIMIT}. A second boundary for the same member, a repeated index, an index outside its
 * count and a total that would exceed the limit are each refused on their own, so a half-assembled member is never
 * handed on as if it were complete. Buffering is bounded by the attempt's own unit: {@code members *
 * SNAPSHOT_LIMIT} bytes in total, and one member may never hold more than {@link SnapshotPackets#SNAPSHOT_LIMIT}.
 *
 * <p>Nothing here installs, attests or authorizes: it holds bytes until the seam that owns the destination chunk
 * takes them, and {@link #forget(long)} drops an attempt the moment it ends. Server thread only.
 */
public final class HandBackSnapshotAssembly {
	/** What one payload did to the buffer. */
	public enum Result {
		/** Kept: the member is still incomplete, or this completed it. */
		STORED,
		/** The member is now complete and can be taken with {@link #take}. */
		COMPLETE,
		/** This index was already held for the member. */
		DUPLICATE_PART,
		/** The payload's boundary disagrees with the boundary already held for the member. */
		MIXED_BOUNDARY,
		/** The member, or the attempt, would hold more bytes than its bound allows. */
		TOO_LARGE,
		/** The index lies outside the count the payload declared. */
		UNKNOWN_PART,
		/** The attempt holds no member of that name, so there is nothing to assemble. */
		NO_MEMBER
	}

	/** One member's complete state, ready for the install seam. */
	public record Assembled(long attemptId, Identifier dimension, ChunkPos chunk, long completedTick, long version,
			long generation, byte[] canonical) {
		public Assembled {
			Objects.requireNonNull(dimension, "dimension");
			Objects.requireNonNull(chunk, "chunk");
			canonical = canonical.clone();
		}

		@Override
		public byte[] canonical() {
			return canonical.clone();
		}
	}

	private record Boundary(long completedTick, long version, long generation) {
		private boolean sameAs(Boundary other) {
			return other != null && completedTick == other.completedTick && version == other.version
				&& generation == other.generation;
		}
	}

	private static final class Member {
		private final Boundary boundary;
		private final byte[] whole;
		private final int total;
		private final Map<Integer, byte[]> parts;
		private int held;

		private Member(Boundary boundary, byte[] whole, int total) {
			this.boundary = boundary;
			this.whole = whole;
			this.total = total;
			this.parts = whole == null ? new HashMap<>() : Map.of();
			this.held = whole == null ? 0 : whole.length;
		}

		private boolean complete() {
			return whole != null || parts.size() == total;
		}

		private byte[] bytes() {
			if (whole != null) return whole;
			int length = 0;
			for (var part : parts.values()) length += part.length;
			var joined = new byte[length];
			int at = 0;
			for (int index = 0; index < total; index++) {
				var part = parts.get(index);
				System.arraycopy(part, 0, joined, at, part.length);
				at += part.length;
			}
			return joined;
		}
	}

	private record Key(long attemptId, Identifier dimension, ChunkPos chunk) {}

	private final Map<Key, Member> members = new HashMap<>();
	private final Map<Long, Long> attemptBytes = new HashMap<>();

	/** One whole-chunk payload for a member the intake already accepted. */
	public Result whole(OwnershipLedger.Offer offer, Identifier dimension, int x, int z, long completedTick,
			long version, long generation, byte[] canonical) {
		var key = new Key(offer.id(), dimension, new ChunkPos(x, z));
		var boundary = new Boundary(completedTick, version, generation);
		var existing = members.get(key);
		if (existing != null) {
			return existing.boundary.sameAs(boundary) ? Result.DUPLICATE_PART : Result.MIXED_BOUNDARY;
		}
		if (canonical == null || canonical.length < 1 || canonical.length > SnapshotPackets.SNAPSHOT_LIMIT) {
			return Result.TOO_LARGE;
		}
		if (!spend(offer, canonical.length)) return Result.TOO_LARGE;
		var member = new Member(boundary, canonical.clone(), 1);
		members.put(key, member);
		return member.complete() ? Result.COMPLETE : Result.STORED;
	}

	/** One part of a member the intake already accepted. */
	public Result part(OwnershipLedger.Offer offer, Identifier dimension, int x, int z, int index, int total,
			long completedTick, long version, long generation, byte[] part) {
		if (total < 1 || total > SnapshotPackets.MAX_PARTS || index < 0 || index >= total) return Result.UNKNOWN_PART;
		if (part == null || part.length < 1 || part.length > SnapshotPackets.MAX_PART_BYTES) return Result.TOO_LARGE;
		var key = new Key(offer.id(), dimension, new ChunkPos(x, z));
		var boundary = new Boundary(completedTick, version, generation);
		var existing = members.get(key);
		if (existing == null) {
			if (!spend(offer, part.length)) return Result.TOO_LARGE;
			var member = new Member(boundary, null, total);
			member.parts.put(index, part.clone());
			member.held = part.length;
			members.put(key, member);
			return member.complete() ? Result.COMPLETE : Result.STORED;
		}
		if (!existing.boundary.sameAs(boundary) || existing.total != total) return Result.MIXED_BOUNDARY;
		if (existing.whole != null || existing.parts.containsKey(index)) return Result.DUPLICATE_PART;
		if (existing.held + part.length > SnapshotPackets.SNAPSHOT_LIMIT) return Result.TOO_LARGE;
		if (!spend(offer, part.length)) return Result.TOO_LARGE;
		existing.parts.put(index, part.clone());
		existing.held += part.length;
		return existing.complete() ? Result.COMPLETE : Result.STORED;
	}

	/**
	 * Take one member's complete state, if it is complete. The member is dropped from the buffer, so the seam takes
	 * it exactly once; a caller that installs it and then fails has to ask the source for a fresh state.
	 */
	public Assembled take(OwnershipLedger.Offer offer, Identifier dimension, int x, int z) {
		var key = new Key(offer.id(), dimension, new ChunkPos(x, z));
		var member = members.get(key);
		if (member == null || !member.complete()) return null;
		members.remove(key);
		return new Assembled(offer.id(), dimension, key.chunk(), member.boundary.completedTick(),
			member.boundary.version(), member.boundary.generation(), member.bytes());
	}

	/** One member's complete state without dropping it, for a caller that has to verify before it takes it. */
	public Assembled peek(long attemptId, Identifier dimension, ChunkPos chunk) {
		var member = members.get(new Key(attemptId, dimension, chunk));
		if (member == null || !member.complete()) return null;
		return new Assembled(attemptId, dimension, chunk, member.boundary.completedTick(), member.boundary.version(),
			member.boundary.generation(), member.bytes());
	}

	/** Take one member's complete state by attempt, which is what a caller that holds only the attempt id uses. */
	public Assembled take(long attemptId, Identifier dimension, ChunkPos chunk) {
		var key = new Key(attemptId, dimension, chunk);
		var member = members.get(key);
		if (member == null || !member.complete()) return null;
		members.remove(key);
		return new Assembled(attemptId, dimension, chunk, member.boundary.completedTick(), member.boundary.version(),
			member.boundary.generation(), member.bytes());
	}

	/** Whether this attempt holds anything for that member. */
	public boolean holding(OwnershipLedger.Offer offer, Identifier dimension, int x, int z) {
		return members.containsKey(new Key(offer.id(), dimension, new ChunkPos(x, z)));
	}

	/** Drop every member of an attempt, when it ended. */
	public void forget(long attemptId) {
		members.keySet().removeIf(key -> key.attemptId() == attemptId);
		attemptBytes.remove(attemptId);
	}

	/** Forget everything, when the server stops. */
	public void clear() {
		members.clear();
		attemptBytes.clear();
	}

	/** The members of an attempt still buffered, for a caller that reports what it holds. */
	public List<ChunkPos> buffered(long attemptId) {
		var chunks = new ArrayList<ChunkPos>();
		for (var key : members.keySet()) {
			if (key.attemptId() == attemptId) chunks.add(key.chunk());
		}
		return List.copyOf(chunks);
	}

	private boolean spend(OwnershipLedger.Offer offer, int bytes) {
		TransferUnit unit = offer.unit();
		long allowance = (long) unit.chunks().size() * SnapshotPackets.SNAPSHOT_LIMIT;
		long held = attemptBytes.getOrDefault(offer.id(), 0L);
		if (held + bytes > allowance) return false;
		attemptBytes.put(offer.id(), held + bytes);
		return true;
	}
}
