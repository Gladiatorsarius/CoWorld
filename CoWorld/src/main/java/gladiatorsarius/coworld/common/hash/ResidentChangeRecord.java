package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles;
import net.minecraft.core.BlockPos;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * The canonical payload of one resident chunk's plain-slot changes for one tick, and the completed-cycle record that
 * carries it.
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
	public static final int VERSION = 2;
	/** The longest canonical state string a payload may name. */
	public static final int MAX_STATE_CHARS = 512;
	/**
	 * The most plain-slot changes one record may carry. A redstone tick moves many slots of a chunk at once (22 was
	 * seen in a single tick), so a record carries a set rather than one slot; the bound is what keeps a record inside
	 * the envelope limits and stops a decode from allocating on a count a sender invented. A tick that changed more
	 * than this cannot be expressed as one record and the producer refuses the chunk instead of splitting it, because
	 * one record per chunk per tick is what gives the chunk one version for that tick.
	 */
	public static final int MAX_SLOTS = 64;
	private static final Pattern CANONICAL_SHA256 = Pattern.compile("[0-9a-f]{64}");

	/**
	 * One plain-slot change: the position, the state it held and the state it now holds. The envelope already carries
	 * the chunk, so a position names the cell inside it.
	 */
	public record Slot(BlockPos position, PlainSlotState from, PlainSlotState to) {
		public Slot {
			position = Objects.requireNonNull(position, "position").immutable();
			Objects.requireNonNull(from, "from");
			Objects.requireNonNull(to, "to");
			if (from.equals(to)) throw new IllegalArgumentException("a slot change names two different states");
		}
	}

	/**
	 * What the payload carries: the slots this tick changed and the producer's complete-result digest. A single-slot
	 * change is the same payload with one entry, so there is one format and one decoder rather than two.
	 */
	public record Payload(List<Slot> slots, String fullResultSha256) {
		public Payload {
			Objects.requireNonNull(slots, "slots");
			slots = List.copyOf(slots);
			if (slots.isEmpty() || slots.size() > MAX_SLOTS) {
				throw new IllegalArgumentException("a resident change payload carries 1.." + MAX_SLOTS + " slots");
			}
			var positions = new HashSet<BlockPos>();
			for (Slot slot : slots) {
				Objects.requireNonNull(slot, "slot");
				if (!positions.add(slot.position())) {
					throw new IllegalArgumentException("a resident change payload names one position twice");
				}
			}
			if (!CANONICAL_SHA256.matcher(Objects.requireNonNull(fullResultSha256,
				"fullResultSha256")).matches()) {
				throw new IllegalArgumentException("invalid resident change payload");
			}
		}

		/** The one slot a single-slot payload carries. */
		public Payload(BlockPos selected, PlainSlotState from, PlainSlotState to, String fullResultSha256) {
			this(List.of(new Slot(selected, from, to)), fullResultSha256);
		}

		/** The position of a payload that carries exactly one slot. */
		public BlockPos selected() {
			return onlySlot().position();
		}

		/** The state the slot of a single-slot payload held. */
		public PlainSlotState from() {
			return onlySlot().from();
		}

		/** The state the slot of a single-slot payload now holds. */
		public PlainSlotState to() {
			return onlySlot().to();
		}

		private Slot onlySlot() {
			if (slots.size() != 1) {
				throw new IllegalStateException("payload carries " + slots.size() + " slots, not one");
			}
			return slots.get(0);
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
			out.writeInt(payload.slots().size());
			for (Slot slot : payload.slots()) {
				out.writeInt(slot.position().getX());
				out.writeInt(slot.position().getY());
				out.writeInt(slot.position().getZ());
				out.writeUTF(slot.from().id());
				out.writeUTF(slot.to().id());
			}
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
			int count = in.readInt();
			if (count < 1 || count > MAX_SLOTS) return Optional.empty();
			var slots = new ArrayList<Slot>(count);
			for (int index = 0; index < count; index++) {
				var position = new BlockPos(in.readInt(), in.readInt(), in.readInt());
				var from = readState(in);
				var to = readState(in);
				if (from.isEmpty() || to.isEmpty()) return Optional.empty();
				slots.add(new Slot(position, from.get(), to.get()));
			}
			String digest = in.readUTF();
			if (in.available() != 0) return Optional.empty();
			try {
				return Optional.of(new Payload(slots, digest));
			} catch (IllegalArgumentException malformed) {
				return Optional.empty();
			}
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
		var slots = new ArrayList<Slot>(change.slots().size());
		for (var slot : change.slots()) {
			slots.add(new Slot(slot.position(), new PlainSlotState(slot.from().id()),
				new PlainSlotState(slot.to().id())));
		}
		var payload = new Payload(slots, change.fullResultSha256());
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
