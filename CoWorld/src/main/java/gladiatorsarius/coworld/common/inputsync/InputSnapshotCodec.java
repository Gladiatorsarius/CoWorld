package gladiatorsarius.coworld.common.inputsync;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInput;
import java.io.DataInputStream;
import java.io.DataOutput;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Detached outside-input bookkeeping for one source scope. This format is not a packet or an install receipt. */
public final class InputSnapshotCodec<T, P> {
	private static final int VERSION = 1;
	private static final int UUID_BYTES = 2 * Long.BYTES;
	private static final int FIXED_BYTES = UUID_BYTES + 2 * Long.BYTES + 4 * Integer.BYTES;
	private static final int PENDING_FIXED_BYTES = Long.BYTES + UUID_BYTES + Integer.BYTES;

	/** Byte caps include frame headers in the total but not in the individual value cap. */
	public record Limits(int totalBytes, int appliedCount, int pendingCount, int valueBytes) {
		public Limits {
			if (totalBytes < FIXED_BYTES || appliedCount < 0 || pendingCount < 0
					|| valueBytes < 0 || valueBytes > totalBytes) {
				throw new IllegalArgumentException("invalid input snapshot limits");
			}
		}
	}

	/**
	 * Agreed separately by the caller. Each value has a bounded frame. Implementations must also bound
	 * their own allocations/work, reject invalid values, and return detached immutable values with content
	 * equality. Never keep the input/output or use this callback to mutate live state.
	 */
	public interface ValueCodec<V> {
		void write(DataOutput out, V value) throws IOException;
		V read(DataInput in) throws IOException;
	}

	/** The cause at index i belongs to applied sequence i + 1. Pending deliveries retain the exact source scope. */
	public static final class Decoded<T, P> {
		private final InputWatermark<T> watermark;
		private final List<UUID> appliedCauses;
		private final List<InputDelivery<T, P>> pendingInputs;

		private Decoded(InputWatermark<T> watermark, List<UUID> appliedCauses, List<InputDelivery<T, P>> pendingInputs) {
			this.watermark = watermark;
			this.appliedCauses = List.copyOf(appliedCauses);
			this.pendingInputs = List.copyOf(pendingInputs);
		}

		public InputWatermark<T> watermark() { return watermark; }
		public List<UUID> appliedCauses() { return appliedCauses; }
		public List<InputDelivery<T, P>> pendingInputs() { return pendingInputs; }
	}

	private final Limits limits;
	private final ValueCodec<T> targetCodec;
	private final ValueCodec<P> payloadCodec;

	public InputSnapshotCodec(Limits limits, ValueCodec<T> targetCodec, ValueCodec<P> payloadCodec) {
		this.limits = Objects.requireNonNull(limits);
		this.targetCodec = Objects.requireNonNull(targetCodec);
		this.payloadCodec = Objects.requireNonNull(payloadCodec);
	}

	/** Export a replay snapshot captured with the completed world state it describes. Never omit an entry to fit. */
	public byte[] encode(InputReplayWindow.Snapshot<T, P> snapshot) throws IOException {
		var watermark = snapshot.watermark();
		var scope = watermark.scope();
		var pending = snapshot.pendingInputs();
		long applied = watermark.lastAppliedSequence();
		if (applied > limits.appliedCount() || pending.size() > limits.pendingCount()) {
			throw new IOException("input snapshot counts exceed limits");
		}
		long entryBytes = applied * UUID_BYTES + (long) pending.size() * PENDING_FIXED_BYTES;
		if (FIXED_BYTES + entryBytes > limits.totalBytes()) throw new IOException("input snapshot exceeds byte limit");

		var bytes = new CappedBytes(limits.totalBytes());
		var out = new DataOutputStream(bytes);
		out.writeInt(VERSION);
		writeUuid(out, scope.ownerSession());
		out.writeLong(scope.generation());
		out.writeLong(applied);
		writeValue(out, bytes, targetCodec, scope.target());
		if (entryBytes + 2 * Integer.BYTES > bytes.remaining()) throw new IOException("input snapshot exceeds byte limit");
		out.writeInt((int) applied);
		for (UUID cause : snapshot.copyAppliedCauses()) writeUuid(out, cause);
		out.writeInt(pending.size());
		for (var input : pending) {
			out.writeLong(input.sequence());
			writeUuid(out, input.cause());
			writeValue(out, bytes, payloadCodec, input.payload());
		}
		return bytes.buffer.toByteArray();
	}

	/**
	 * Check the exact expected source scope and caller-provided applied floor. The caller owns the bytes
	 * during this call and authenticates the state and its matching world boundary independently. Successful
	 * decoding does not authorize installation, acknowledgement, retirement, rebinding, or replay.
	 */
	public Decoded<T, P> decode(byte[] bytes, InputWatermark<T> expectedFloor) throws IOException {
		return decode(bytes, expectedFloor, false);
	}

	/**
	 * Decode only if the bytes name exactly this watermark, which is what a caller comparing against a certified source
	 * observation needs: a snapshot that is merely at or above the expected floor is refused rather than accepted.
	 * The caller still owns provenance, installation and every effect; a successful decode authorizes none of them.
	 */
	public Decoded<T, P> decodeExact(byte[] bytes, InputWatermark<T> expected) throws IOException {
		return decode(bytes, expected, true);
	}

	private Decoded<T, P> decode(byte[] bytes, InputWatermark<T> expectedWatermark, boolean exact) throws IOException {
		if (bytes.length < FIXED_BYTES || bytes.length > limits.totalBytes()) {
			throw new IOException("invalid input snapshot size");
		}
		var in = new DataInputStream(new ByteArrayInputStream(bytes));
		if (in.readInt() != VERSION) throw new IOException("unsupported input snapshot version");
		var expected = expectedWatermark.scope();
		UUID session = readUuid(in);
		long generation = in.readLong();
		long applied = in.readLong();
		if (!expected.ownerSession().equals(session) || expected.generation() != generation) {
			throw new IOException("wrong input snapshot session or generation");
		}
		if (exact && applied != expectedWatermark.lastAppliedSequence()) {
			throw new IOException("input snapshot watermark does not match the completed boundary");
		}
		if (applied < expectedWatermark.lastAppliedSequence() || applied > limits.appliedCount()) {
			throw new IOException("input snapshot watermark outside limits or below floor");
		}
		T target = readValue(in, targetCodec);
		if (!expected.target().equals(target)) throw new IOException("wrong input snapshot target");
		var scope = new InputScope<>(target, session, generation);

		int appliedCount = in.readInt();
		if (appliedCount != applied || ((long) appliedCount * UUID_BYTES + Integer.BYTES) > in.available()) {
			throw new IOException("incomplete applied input prefix");
		}
		var causes = new HashSet<UUID>();
		var appliedCauses = new ArrayList<UUID>(appliedCount);
		for (int i = 0; i < appliedCount; i++) {
			UUID cause = readUuid(in);
			if (!causes.add(cause)) throw new IOException("duplicate applied input cause");
			appliedCauses.add(cause);
		}

		int pendingCount = in.readInt();
		if (pendingCount < 0 || pendingCount > limits.pendingCount()
				|| (long) pendingCount * PENDING_FIXED_BYTES > in.available()) {
			throw new IOException("invalid pending input count");
		}
		var pending = new ArrayList<InputDelivery<T, P>>(pendingCount);
		long previous = applied;
		for (int i = 0; i < pendingCount; i++) {
			long sequence = in.readLong();
			UUID cause = readUuid(in);
			if (sequence <= previous || !causes.add(cause)) throw new IOException("conflicting pending input");
			pending.add(new InputDelivery<>(scope, sequence, cause, readValue(in, payloadCodec)));
			previous = sequence;
		}
		if (in.available() != 0) throw new IOException("trailing input snapshot data");
		return new Decoded<>(new InputWatermark<>(scope, applied), appliedCauses, pending);
	}

	private <V> V readValue(DataInputStream in, ValueCodec<V> codec) throws IOException {
		int length = in.readInt();
		if (length < 0 || length > limits.valueBytes() || length > in.available()) {
			throw new IOException("invalid input snapshot value length");
		}
		var frame = new DataInputStream(new ByteArrayInputStream(in.readNBytes(length)));
		V value = codec.read(frame);
		if (value == null || frame.available() != 0) throw new IOException("invalid input snapshot value");
		return value;
	}

	private <V> void writeValue(DataOutputStream out, CappedBytes bytes, ValueCodec<V> codec, V value)
			throws IOException {
		int remaining = bytes.remaining() - Integer.BYTES;
		if (remaining < 0) throw new IOException("input snapshot exceeds byte limit");
		var frame = new CappedBytes(Math.min(limits.valueBytes(), remaining));
		codec.write(new DataOutputStream(frame), value);
		if (frame.limitExceeded) throw new IOException("input snapshot value exceeds byte limit");
		out.writeInt(frame.buffer.size());
		frame.buffer.writeTo(out);
	}

	private static void writeUuid(DataOutput out, UUID id) throws IOException {
		out.writeLong(id.getMostSignificantBits());
		out.writeLong(id.getLeastSignificantBits());
	}

	private static UUID readUuid(DataInput in) throws IOException {
		return new UUID(in.readLong(), in.readLong());
	}

	private static final class CappedBytes extends OutputStream {
		private final ByteArrayOutputStream buffer;
		private final int limit;
		private boolean limitExceeded;

		private CappedBytes(int limit) {
			this.limit = limit;
			buffer = new ByteArrayOutputStream(Math.min(32, limit));
		}

		private int remaining() { return limit - buffer.size(); }

		private void check(int length) throws IOException {
			if (length > remaining()) {
				limitExceeded = true;
				throw new IOException("input snapshot exceeds byte limit");
			}
		}

		@Override public void write(int value) throws IOException {
			check(1);
			buffer.write(value);
		}

		@Override public void write(byte[] data, int offset, int length) throws IOException {
			Objects.checkFromIndexSize(offset, length, data.length);
			check(length);
			buffer.write(data, offset, length);
		}
	}
}
