package gladiatorsarius.coworld.common.protocol;

import gladiatorsarius.coworld.common.protocol.SnapshotPackets.Snapshot;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.LongSupplier;

/**
 * The loopback-link frames that carry one chunk snapshot from the client to its child.
 *
 * <p>Same shape as the other link frames: one tag byte and the payload's own encoding, with a tag outside the
 * handover and cycle ranges so a reader routes it without decoding it as something else. A snapshot that fits the
 * link's frame bound travels as one {@link #SNAPSHOT} frame. One that does not - the wire allows a snapshot up to
 * {@link SnapshotPackets#SNAPSHOT_LIMIT}, which is larger than the link's bound - travels as a series of
 * {@link #SNAPSHOT_PART} frames instead, and the child reassembles them with {@link Assembler} before its intake
 * sees one snapshot. Nothing is truncated, the link's frame bound stays the same for every frame, and no existing
 * frame changes shape.
 *
 * <p>The link carries a hand-back state the other way too, and a state can be larger than one frame: one that does not
 * fit travels as the {@link #STATE_PART} frames of the part payload the real server's gate assembles. That part is the
 * packet's own, sized to the packet's part bound rather than to the link's, so it has a tag of its own instead of
 * sharing {@link #SNAPSHOT_PART}: the two frames carry different encodings of a differently sized part.
 */
public final class SnapshotRelay {
	/** Frame tag for one chunk snapshot. Distinct from every handover tag and from the cycle tag. */
	public static final byte SNAPSHOT = 0x41;
	/**
	 * Frame tag for one part of a snapshot too large for one link frame. It is a frame kind of its own rather than a
	 * larger frame, so the link bound every other frame is held to stays where it is.
	 */
	public static final byte SNAPSHOT_PART = 0x44;
	/** Parts one snapshot may arrive in, so a total cannot ask the child for unbounded state. */
	public static final int MAX_PARTS = SnapshotPackets.SNAPSHOT_LIMIT / SubServerLink.MAX_FRAME_BYTES + 2;
	/**
	 * Frame tag for one part of a hand-back state travelling up the link. It is a frame kind of its own rather than
	 * {@link #SNAPSHOT_PART}, because the two carry different parts: a downward part is the link's own, sized to the
	 * link bound, and this one is the packet part the real server's gate assembles, sized to the packet's part bound
	 * and encoded by the packet's own codec.
	 */
	public static final byte STATE_PART = 0x47;

	private SnapshotRelay() {
	}

	/** The frame that carries this snapshot whole. A snapshot too large for one frame is refused here. */
	public static byte[] frame(Snapshot snapshot) {
		byte[] body = body(snapshot);
		// The frame is the tag plus the body, so the body has to leave room for that one byte.
		if (body.length >= SubServerLink.MAX_FRAME_BYTES) {
			throw new IllegalArgumentException("snapshot does not fit a link frame");
		}
		return tagged(SNAPSHOT, body);
	}

	/**
	 * The frames that carry this snapshot: one whole {@link #SNAPSHOT} frame when it fits the link's bound, and
	 * otherwise the {@link #SNAPSHOT_PART} frames it is split into, in index order. Every frame is within the bound.
	 *
	 * <p>The snapshot id is the caller's: it names the set, so the child can tell one snapshot's parts from another's
	 * and refuse a part that belongs to neither.
	 */
	public static List<byte[]> frames(Snapshot snapshot, long snapshotId) {
		byte[] body = body(snapshot);
		if (body.length + 1 <= SubServerLink.MAX_FRAME_BYTES) {
			return List.of(tagged(SNAPSHOT, body));
		}
		byte[] canonical = snapshot.canonical();
		int partBytes = maxPartBytes(snapshot, snapshotId);
		int total = (canonical.length + partBytes - 1) / partBytes;
		// No separate count check: the snapshot bound and the frame bound keep a legal snapshot at 17 parts at most,
		// and the part itself refuses a total above MAX_PARTS.
		var frames = new ArrayList<byte[]>(total);
		for (int index = 0; index < total; index++) {
			int from = index * partBytes;
			int length = Math.min(partBytes, canonical.length - from);
			byte[] bytes = new byte[length];
			System.arraycopy(canonical, from, bytes, 0, length);
			// No bound check on the frame here: `partFrame` refuses a part that would exceed the link bound, so a frame
			// it returns is within the bound by construction. The check that used to sit here could never fire, and a
			// branch no test can reach is a branch that stays uncovered however many tests are written.
			frames.add(partFrame(new Part(snapshot.sessionId(), snapshotId, index, total, snapshot.dimension(),
				snapshot.x(), snapshot.z(), snapshot.completedTick(), snapshot.version(), snapshot.generation(),
				bytes)));
		}
		return frames;
	}

	/** Whether this frame is a snapshot, so a reader can route it without trying to decode it. */
	public static boolean isSnapshotFrame(byte[] frame) {
		return frame != null && frame.length >= 2 && frame[0] == SNAPSHOT;
	}

	/** The snapshot one frame carries. Another kind of frame, a truncated one or one with trailing bytes is refused. */
	public static Snapshot payload(byte[] frame) {
		if (!isSnapshotFrame(frame) || frame.length > SubServerLink.MAX_FRAME_BYTES) {
			throw new IllegalArgumentException("not a snapshot frame");
		}
		FriendlyByteBuf body = new FriendlyByteBuf(Unpooled.wrappedBuffer(frame, 1, frame.length - 1));
		try {
			Snapshot snapshot = Snapshot.CODEC.decode(body);
			if (body.isReadable()) throw new IllegalArgumentException("trailing bytes after a snapshot");
			return snapshot;
		} finally {
			body.release();
		}
	}

	/** The frame that carries one part of a snapshot. A part that does not fit the link bound is refused. */
	public static byte[] partFrame(Part part) {
		Objects.requireNonNull(part, "part");
		FriendlyByteBuf body = new FriendlyByteBuf(Unpooled.buffer());
		try {
			encodePart(body, part);
			int length = body.readableBytes();
			if (length + 1 > SubServerLink.MAX_FRAME_BYTES) {
				throw new IllegalArgumentException("snapshot part does not fit a link frame");
			}
			byte[] frame = new byte[length + 1];
			frame[0] = SNAPSHOT_PART;
			body.getBytes(body.readerIndex(), frame, 1, length);
			return frame;
		} finally {
			body.release();
		}
	}

	/** Whether this frame is one part of a snapshot, so a reader can route it without trying to decode it. */
	public static boolean isPartFrame(byte[] frame) {
		return frame != null && frame.length >= 2 && frame[0] == SNAPSHOT_PART;
	}

	/** The frame that carries one part of a hand-back state up the link. */
	public static byte[] statePartFrame(SnapshotPackets.SnapshotPart part) {
		Objects.requireNonNull(part, "part");
		FriendlyByteBuf body = new FriendlyByteBuf(Unpooled.buffer());
		try {
			SnapshotPackets.SnapshotPart.CODEC.encode(body, part);
			int length = body.readableBytes();
			// No frame-bound check: a packet part carries at most MAX_PART_BYTES, far below the link bound, so the
			// frame this produces is within the bound by construction and a check here could never fire.
			byte[] frame = new byte[length + 1];
			frame[0] = STATE_PART;
			body.getBytes(body.readerIndex(), frame, 1, length);
			return frame;
		} finally {
			body.release();
		}
	}

	/** Whether this frame is one part of a hand-back state, so a reader can route it without decoding it. */
	public static boolean isStatePartFrame(byte[] frame) {
		return frame != null && frame.length >= 2 && frame[0] == STATE_PART;
	}

	/** The hand-back state part one frame carries. Another kind of frame, a truncated one or a trailing one is refused. */
	public static SnapshotPackets.SnapshotPart statePartPayload(byte[] frame) {
		// No frame-bound check: a state part frame carries at most MAX_PART_BYTES plus its header, far below the link
		// bound, so a check here could never fire - and the codec refuses a declared length the frame cannot hold.
		if (!isStatePartFrame(frame)) {
			throw new IllegalArgumentException("not a state part frame");
		}
		FriendlyByteBuf body = new FriendlyByteBuf(Unpooled.wrappedBuffer(frame, 1, frame.length - 1));
		try {
			SnapshotPackets.SnapshotPart part = SnapshotPackets.SnapshotPart.CODEC.decode(body);
			if (body.isReadable()) throw new IllegalArgumentException("trailing bytes after a state part");
			return part;
		} finally {
			body.release();
		}
	}

	/** The part one frame carries. Another kind of frame, a truncated one or one with trailing bytes is refused. */
	public static Part partPayload(byte[] frame) {
		if (!isPartFrame(frame) || frame.length > SubServerLink.MAX_FRAME_BYTES) {
			throw new IllegalArgumentException("not a snapshot part frame");
		}
		FriendlyByteBuf body = new FriendlyByteBuf(Unpooled.wrappedBuffer(frame, 1, frame.length - 1));
		try {
			return decodePart(body);
		} finally {
			body.release();
		}
	}

	/**
	 * One part of a snapshot that did not fit one link frame.
	 *
	 * <p>The boundary travels in every part, not only the first, so a part that disagrees with its set is refused on
	 * its own, and a duplicate is refused by its index. A set is complete only when every index arrived exactly once
	 * and the parts add up to no more than the snapshot bound.
	 */
	public record Part(UUID sessionId, long snapshotId, int index, int total, Identifier dimension, int x, int z,
					   long completedTick, long version, long generation, byte[] bytes) {
		public Part {
			if (sessionId == null || dimension == null) throw new IllegalArgumentException("missing snapshot identity");
			if (total < 1 || total > MAX_PARTS) throw new IllegalArgumentException("invalid part count");
			if (index < 0 || index >= total) throw new IllegalArgumentException("part index outside its count");
			if (bytes == null || bytes.length == 0 || bytes.length > SubServerLink.MAX_FRAME_BYTES) {
				throw new IllegalArgumentException("invalid part size");
			}
			if (completedTick < 0 || version < 0 || generation < 0) {
				throw new IllegalArgumentException("negative snapshot boundary");
			}
			bytes = bytes.clone();
		}

		@Override
		public byte[] bytes() {
			return bytes.clone();
		}

		/** How long the part is, without copying it. */
		public int length() {
			return bytes.length;
		}
	}

	/** What one part did to an assembly. */
	public enum Outcome {
		/** The part was stored; the snapshot is not complete yet. */
		PART,
		/** The part completed the snapshot, which is returned. */
		COMPLETE,
		/** The part was refused: it duplicates one that arrived, or it breaks the set's own boundary or bound. */
		REFUSED
	}

	/** One part's result: the snapshot when it completed the set, and the reason when it was refused. */
	public record Result(Outcome outcome, Snapshot snapshot, String reason) {
		public Result {
			Objects.requireNonNull(outcome, "outcome");
			Objects.requireNonNull(reason, "reason");
		}

		static Result part() {
			return new Result(Outcome.PART, null, "");
		}

		static Result complete(Snapshot snapshot) {
			return new Result(Outcome.COMPLETE, snapshot, "");
		}

		static Result refused(String reason) {
			return new Result(Outcome.REFUSED, null, reason);
		}
	}

	/**
	 * The child's assemblies: one per snapshot id, dropped when it has been idle too long or when the link ends.
	 *
	 * <p>A set is keyed by its snapshot id, so the parts of two snapshots that arrive at once cannot mix, and a part
	 * that names a boundary its set does not carry is refused on its own.
	 */
	public static final class Assembler {
		/**
		 * The most sets one child assembles at once. A part names its own set, so without a cap a peer could make this
		 * hold an assembly per invented id, each up to the snapshot bound.
		 */
		public static final int MAX_ASSEMBLIES = 4;

		private final long idleTimeoutNanos;
		private final LongSupplier nanoTime;
		private final Map<Long, Assembly> assemblies = new HashMap<>();

		public Assembler(long idleTimeoutNanos, LongSupplier nanoTime) {
			if (idleTimeoutNanos < 1) throw new IllegalArgumentException("non-positive idle timeout");
			this.idleTimeoutNanos = idleTimeoutNanos;
			this.nanoTime = Objects.requireNonNull(nanoTime, "nanoTime");
		}

		/** Accept one part, returning the snapshot when the set is complete. */
		public synchronized Result accept(Part part) {
			Objects.requireNonNull(part, "part");
			long now = nanoTime.getAsLong();
			Assembly existing = assemblies.get(part.snapshotId());
			if (existing != null && now - existing.lastPartNanos > idleTimeoutNanos) {
				assemblies.remove(part.snapshotId());
				existing = null;
			}
			if (existing == null) {
				// Every accept sweeps, so an abandoned assembly cannot occupy a slot until its own set returns.
				assemblies.values().removeIf(assembly -> now - assembly.lastPartNanos > idleTimeoutNanos);
				if (assemblies.size() >= MAX_ASSEMBLIES) {
					return Result.refused("too many assemblies in flight");
				}
				existing = new Assembly(part, now);
				assemblies.put(part.snapshotId(), existing);
			}
			Result result = existing.accept(part, now);
			if (result.outcome() == Outcome.COMPLETE) assemblies.remove(part.snapshotId());
			return result;
		}

		/** Drop every assembly: the link ended, so no part of any of them can complete. */
		public synchronized void clear() {
			assemblies.clear();
		}

		/** How many sets are in flight. */
		public synchronized int assemblyCount() {
			return assemblies.size();
		}
	}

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
			if (part.total() != total) return Result.refused("part count disagrees with the assembly");
			if (!part.sessionId().equals(session) || !part.dimension().equals(dimension) || part.x() != x
				|| part.z() != z || part.completedTick() != completedTick || part.version() != version
				|| part.generation() != generation) {
				return Result.refused("part boundary disagrees with the assembly");
			}
			if (parts[part.index()] != null) return Result.refused("duplicate part index");
			int length = part.length();
			if (bytes + length > SnapshotPackets.SNAPSHOT_LIMIT) return Result.refused("snapshot exceeds its bound");
			parts[part.index()] = part.bytes();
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

	private static byte[] body(Snapshot snapshot) {
		if (snapshot == null) throw new IllegalArgumentException("no snapshot to frame");
		FriendlyByteBuf body = new FriendlyByteBuf(Unpooled.buffer());
		try {
			Snapshot.CODEC.encode(body, snapshot);
			byte[] bytes = new byte[body.readableBytes()];
			body.getBytes(body.readerIndex(), bytes);
			return bytes;
		} finally {
			body.release();
		}
	}

	private static byte[] tagged(byte tag, byte[] body) {
		byte[] frame = new byte[body.length + 1];
		frame[0] = tag;
		System.arraycopy(body, 0, frame, 1, body.length);
		return frame;
	}

	/**
	 * The most bytes one part may carry for this snapshot. The header is measured by encoding a part with a one-byte
	 * payload, so a long dimension identifier costs its own room instead of a guessed margin.
	 */
	/**
	 * The payload bytes one part may carry for this snapshot. Package-private so the bounds test can pin the
	 * arithmetic at its edge: a part of exactly this size must fit the link, and the two bytes the length prefix can
	 * grow into must be the only slack - one more byte past them is refused.
	 */
	static int maxPartBytes(Snapshot snapshot, long snapshotId) {
		// The probe carries this part's real header, down to the id and the values that are varints: their width grows
		// with the value, so a probe built from zeros measured a header several bytes shorter than the part it was
		// sizing, and a real part then overflowed the frame it was supposed to fit. The index and the total are probed
		// at their largest legal values for the same reason - the last index of the largest count, because a part whose
		// index equals its count is not a legal part at all and the probe would throw instead of measuring.
		int probe = partFrame(new Part(snapshot.sessionId(), snapshotId, MAX_PARTS - 1, MAX_PARTS, snapshot.dimension(),
			snapshot.x(), snapshot.z(), snapshot.completedTick(), snapshot.version(), snapshot.generation(),
			new byte[]{0})).length;
		// The probe is the tag, the header, a one-byte length prefix and one payload byte. A full part replaces that
		// one-byte prefix with up to a three-byte one for the sizes this bound allows, so two bytes are reserved for
		// that growth on top of the probe. A header that ate the whole frame would leave one byte per part, which the
		// part count then refuses.
		return Math.max(1, SubServerLink.MAX_FRAME_BYTES - probe - 2);
	}

	private static void encodePart(FriendlyByteBuf buf, Part part) {
		buf.writeUUID(part.sessionId());
		buf.writeVarLong(part.snapshotId());
		buf.writeVarInt(part.index());
		buf.writeVarInt(part.total());
		buf.writeUtf(part.dimension().toString(), SnapshotPackets.MAX_DIMENSION_CHARS);
		buf.writeInt(part.x());
		buf.writeInt(part.z());
		buf.writeVarLong(part.completedTick());
		buf.writeVarLong(part.version());
		buf.writeVarLong(part.generation());
		buf.writeByteArray(part.bytes());
	}

	private static Part decodePart(FriendlyByteBuf buf) {
		UUID session = buf.readUUID();
		long snapshotId = buf.readVarLong();
		int index = buf.readVarInt();
		int total = buf.readVarInt();
		Identifier dimension = Identifier.parse(buf.readUtf(SnapshotPackets.MAX_DIMENSION_CHARS));
		int x = buf.readInt();
		int z = buf.readInt();
		long completedTick = buf.readVarLong();
		long version = buf.readVarLong();
		long generation = buf.readVarLong();
		int length = buf.readVarInt();
		// Bounded by what this frame carries, so a declared length can never ask for an array the frame cannot hold.
		if (length < 1 || length > buf.readableBytes()) {
			throw new IllegalArgumentException("invalid part size");
		}
		byte[] bytes = new byte[length];
		buf.readBytes(bytes);
		if (buf.isReadable()) throw new IllegalArgumentException("trailing bytes after a snapshot part");
		return new Part(session, snapshotId, index, total, dimension, x, z, completedTick, version, generation, bytes);
	}
}
