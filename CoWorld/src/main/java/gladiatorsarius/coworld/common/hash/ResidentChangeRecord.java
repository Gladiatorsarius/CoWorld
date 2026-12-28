package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles;
import net.minecraft.core.BlockPos;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * The canonical payload of one resident single-slot change, and the completed-cycle record that carries it.
 *
 * <p>A cycle's record has to travel to the real server and let it apply the same change, so the payload carries what
 * the replay needs and nothing else: the selected slot, the state it held and the state it now holds, and the digest
 * of the producer's complete result at that tick. The envelope's own fields already carry the target, generation,
 * tick and base version, so repeating them in the payload would create a second place for them to disagree.
 *
 * <p>The format is versioned and canonical: a fixed order, length-prefixed identifiers, no trailing bytes and no
 * platform-dependent encoding. Decoding refuses anything it does not recognise - another version, an unsupported
 * block id, a state paired with itself, a digest that is not lowercase SHA-256 hex, a truncated body or trailing
 * bytes - by returning empty rather than guessing at a change.
 *
 * <p>This is a payload format, not a proof. Nothing here establishes that the change happened, that its digest covers
 * the producer's complete result, or that the receiver may apply it.
 */
public final class ResidentChangeRecord {
	/** This payload's format version. A receiver refuses a version it does not know. */
	public static final int VERSION = 1;
	/** The longest canonical state string a payload may name. */
	public static final int MAX_STATE_CHARS = 512;
	private static final Pattern CANONICAL_SHA256 = Pattern.compile("[0-9a-f]{64}");

	/** What the payload carries: the slot, the state before and after, and the producer's complete-result digest. */
	public record Payload(BlockPos selected, PlainSlotState from, PlainSlotState to, String fullResultSha256) {
		public Payload {
			selected = Objects.requireNonNull(selected, "selected").immutable();
			Objects.requireNonNull(from, "from");
			Objects.requireNonNull(to, "to");
			if (from.equals(to) || !CANONICAL_SHA256.matcher(Objects.requireNonNull(fullResultSha256,
				"fullResultSha256")).matches()) {
				throw new IllegalArgumentException("invalid resident change payload");
			}
		}
	}

	private ResidentChangeRecord() {
	}

	/** The canonical bytes of one payload. */
	public static byte[] encode(Payload payload) {
		Objects.requireNonNull(payload, "payload");
		var bytes = new ByteArrayOutputStream();
		try (var out = new DataOutputStream(bytes)) {
			out.writeInt(VERSION);
			out.writeInt(payload.selected().getX());
			out.writeInt(payload.selected().getY());
			out.writeInt(payload.selected().getZ());
			out.writeUTF(payload.from().id());
			out.writeUTF(payload.to().id());
			out.writeUTF(payload.fullResultSha256());
			out.flush();
		} catch (IOException impossible) {
			throw new IllegalStateException("resident change payload could not be written", impossible);
		}
		return bytes.toByteArray();
	}

	/** The payload these bytes carry, or empty when they are not one this version understands. */
	public static Optional<Payload> decode(byte[] bytes) {
		if (bytes == null || bytes.length == 0) return Optional.empty();
		try (var in = new DataInputStream(new ByteArrayInputStream(bytes))) {
			if (in.readInt() != VERSION) return Optional.empty();
			var selected = new BlockPos(in.readInt(), in.readInt(), in.readInt());
			var from = readState(in);
			var to = readState(in);
			String digest = in.readUTF();
			if (from.isEmpty() || to.isEmpty() || in.available() != 0) return Optional.empty();
			return Optional.of(new Payload(selected, from.get(), to.get(), digest));
		} catch (IOException | RuntimeException malformed) {
			return Optional.empty();
		}
	}

	/**
	 * The completed-cycle record for one resident change. The caller must have established that this change is the
	 * one its producer reported, that it continues the advertised base version, and that its digest covers the
	 * producer's complete result; this method only carries those facts into the record's own fields.
	 */
	public static CompletedCycles.Change record(ResidentChunkDeltaInstall.Change change) {
		Objects.requireNonNull(change, "change");
		var metadata = change.metadata();
		var scope = metadata.scope();
		var target = new CompletedCycles.Chunk(scope.dimension().toString(), scope.position().x(),
			scope.position().z());
		var payload = new Payload(change.selected(), new PlainSlotState(change.from().id()),
			new PlainSlotState(change.to().id()), change.fullResultSha256());
		return new CompletedCycles.Change(target, scope.generation(), metadata.result().completedTick(),
			metadata.baseVersion(), encode(payload));
	}

	/** One state's canonical string, or empty when it is not one a single block write may carry. */
	private static Optional<PlainSlotState> readState(DataInputStream in) throws IOException {
		String id = in.readUTF();
		if (id.isEmpty() || id.length() > MAX_STATE_CHARS) return Optional.empty();
		try {
			return Optional.of(new PlainSlotState(id));
		} catch (IllegalArgumentException notAState) {
			return Optional.empty();
		}
	}
}
