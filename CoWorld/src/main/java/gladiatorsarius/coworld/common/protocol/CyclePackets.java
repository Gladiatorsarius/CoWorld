package gladiatorsarius.coworld.common.protocol;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Boundary;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Change;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Frontier;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Group;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Header;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Target;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.UUID;

/**
 * One completed simulation cycle as the owner reports it, designed in docs/delta-sync.md.
 *
 * <p>A cycle is a session-scoped sequence, the frontier of every logical history the owner holds, and the changed
 * records of that cycle keyed by target. The heartbeat is the same message with no records: a cycle that changed
 * nothing still proves the simulator completed a tick, which is why the frontiers travel whether or not there are
 * records. The record inventory is the record key set, so a declared inventory that disagrees with the records is
 * refused rather than trusted.
 *
 * <p>Nothing here decides admission, installation, ownership or liveness: {@code CompletedCycles} admits, the
 * installer installs, and the receiver accounts bytes from the envelope it actually received rather than from any
 * size a peer declares. Every record must belong to a frontier the same message advertises, so a cycle cannot
 * carry a change for a unit it does not claim to hold.
 *
 * <p>Encodings are canonical and fail closed: histories, chunks, entity groups and records travel in one defined
 * order, a payload out of that order, repeating a key, exceeding a bound or leaving trailing bytes is refused as a
 * whole. The order check refuses a repeat and a regression alike, so one comparison decides both instead of two
 * guards that could disagree.
 */
public final class CyclePackets {
	/** Envelope bound for one cycle. A cycle is one tick's changes, not a resend history. */
	public static final int CYCLE_PAYLOAD_LIMIT = 64 * 1024 * 1024;
	public static final int MAX_DIMENSION_CHARS = 256;
	public static final int MAX_HISTORIES = 65_536;
	public static final int MAX_CHUNKS = 65_536;
	public static final int MAX_GROUPS = 65_536;
	public static final int MAX_RECORDS = 65_536;
	public static final int MAX_RECORD_BYTES = 16 * 1024 * 1024;

	private static final Comparator<UUID> UUID_ORDER = (first, second) -> {
		int high = Long.compareUnsigned(first.getMostSignificantBits(), second.getMostSignificantBits());
		return high != 0 ? high
			: Long.compareUnsigned(first.getLeastSignificantBits(), second.getLeastSignificantBits());
	};
	// Written out rather than composed with thenComparing: one call per comparison instead of a chain of
	// captured lambdas, on a comparator the encoder runs once per frontier entry per cycle.
	private static final Comparator<History> HISTORY_ORDER = (first, second) -> {
		int dimension = first.dimension().compareTo(second.dimension());
		return dimension != 0 ? dimension : UUID_ORDER.compare(first.id(), second.id());
	};
	private static final Comparator<Chunk> CHUNK_ORDER = (first, second) -> {
		int dimension = first.dimension().compareTo(second.dimension());
		if (dimension != 0) return dimension;
		int x = Integer.compare(first.x(), second.x());
		return x != 0 ? x : Integer.compare(first.z(), second.z());
	};
	private static final Comparator<Group> GROUP_ORDER = (first, second) -> {
		int dimension = first.dimension().compareTo(second.dimension());
		return dimension != 0 ? dimension : UUID_ORDER.compare(first.id(), second.id());
	};
	private static final Comparator<Target> TARGET_ORDER = (first, second) -> {
		if (first instanceof Chunk left && second instanceof Chunk right) return CHUNK_ORDER.compare(left, right);
		if (first instanceof Group left && second instanceof Group right) return GROUP_ORDER.compare(left, right);
		return first instanceof Chunk ? -1 : 1;
	};

	private CyclePackets() {
	}

	/**
	 * One completed cycle. {@code sequence} is strictly increasing per session; {@code frontiers} is every logical
	 * history the owner holds and their progress; {@code records} are the changes this cycle produced.
	 */
	public record Cycle(long sequence, Map<History, Frontier> frontiers, Map<Target, Change> records)
		implements CustomPacketPayload {
		public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "completed_cycle");
		public static final Type<Cycle> TYPE = new Type<>(ID);
		public static final StreamCodec<FriendlyByteBuf, Cycle> CODEC =
			StreamCodec.of(CyclePackets::encode, CyclePackets::decode);

		public Cycle {
			if (sequence < 1) throw new IllegalArgumentException("invalid cycle sequence");
			frontiers = Map.copyOf(frontiers);
			records = Map.copyOf(records);
			for (var target : records.keySet()) {
				if (!covered(frontiers, target)) {
					throw new IllegalArgumentException("record outside every advertised frontier");
				}
			}
		}

		/**
		 * The header the receiver admits, carrying the envelope's own byte count: a peer-declared size is not
		 * evidence of what arrived.
		 */
		public Header header(long accountedBytes) {
			return new Header(sequence, frontiers, records.keySet(), accountedBytes);
		}

		@Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	/**
	 * The bytes this message carries, counted from what was decoded rather than from a size any peer declared. The
	 * receiver accounts admission against this: a header's own number is not evidence of what arrived, and a decoded
	 * message no longer knows its envelope length. The count is the encoder's own field layout, so a message that is
	 * re-encoded cannot come out larger than this says.
	 */
	public static long accountedBytes(Cycle cycle) {
		long bytes = varLong(cycle.sequence());
		bytes += varInt(cycle.frontiers().size());
		for (var entry : cycle.frontiers().entrySet()) {
			var history = entry.getKey();
			var frontier = entry.getValue();
			bytes += utf(history.dimension()) + 16L + varLong(frontier.generation()) + varLong(frontier.tick());
			bytes += varInt(frontier.chunks().size());
			for (var chunk : frontier.chunks().keySet()) {
				bytes += utf(chunk.dimension()) + 8L + varLong(frontier.chunks().get(chunk).version())
					+ varLong(frontier.chunks().get(chunk).lastAppliedInput());
			}
			bytes += varInt(frontier.entityGroups().size()) + 16L * frontier.entityGroups().size();
		}
		bytes += varInt(cycle.records().size());
		for (var entry : cycle.records().entrySet()) {
			var target = entry.getKey();
			var change = entry.getValue();
			bytes += target instanceof Chunk chunk ? 1L + utf(chunk.dimension()) + 8L : 1L + utf(((Group) target).dimension()) + 16L;
			bytes += varLong(change.generation()) + varLong(change.tick()) + 1L;
			if (change.baseVersion().isPresent()) bytes += varLong(change.baseVersion().getAsLong());
			bytes += varInt(change.length()) + change.length();
		}
		return bytes;
	}

	/** A varint's wire size: one byte per seven bits, closed form rather than a loop. */
	static int varInt(int value) {
		return (31 - Integer.numberOfLeadingZeros(value | 1)) / 7 + 1;
	}

	/** A varlong's wire size: one byte per seven bits, closed form rather than a loop. */
	static int varLong(long value) {
		return (70 - Long.numberOfLeadingZeros(value | 1)) / 7;
	}

	/** One string's wire size: its UTF-8 byte length as a varint, then the bytes. */
	static int utf(String value) {
		int bytes = io.netty.buffer.ByteBufUtil.utf8Bytes(value);
		return varInt(bytes) + bytes;
	}

	private static void encode(FriendlyByteBuf buf, Cycle value) {
		buf.writeVarLong(value.sequence);
		buf.writeVarInt(value.frontiers.size());
		for (var entry : sortedEntries(value.frontiers, HISTORY_ORDER)) {
			var history = entry.getKey();
			var frontier = entry.getValue();
			buf.writeUtf(history.dimension(), MAX_DIMENSION_CHARS);
			buf.writeUUID(history.id());
			buf.writeVarLong(frontier.generation());
			buf.writeVarLong(frontier.tick());
			buf.writeVarInt(frontier.chunks().size());
			for (var chunkEntry : sortedEntries(frontier.chunks(), CHUNK_ORDER)) {
				var chunk = chunkEntry.getKey();
				var boundary = chunkEntry.getValue();
				buf.writeUtf(chunk.dimension(), MAX_DIMENSION_CHARS);
				buf.writeInt(chunk.x());
				buf.writeInt(chunk.z());
				buf.writeVarLong(boundary.version());
				buf.writeVarLong(boundary.lastAppliedInput());
			}
			buf.writeVarInt(frontier.entityGroups().size());
			for (var group : sortedGroups(frontier.entityGroups())) {
				buf.writeUUID(group);
			}
		}
		buf.writeVarInt(value.records.size());
		for (var entry : sortedEntries(value.records, TARGET_ORDER)) {
			var target = entry.getKey();
			var change = entry.getValue();
			writeTarget(buf, target);
			buf.writeVarLong(change.generation());
			buf.writeVarLong(change.tick());
			buf.writeBoolean(change.baseVersion().isPresent());
			if (change.baseVersion().isPresent()) {
				buf.writeVarLong(change.baseVersion().getAsLong());
			}
			buf.writeByteArray(change.encodedPayload());
		}
	}

	/** One map's entries in the order the wire requires, without a stream pipeline per frontier per cycle. */
	private static <K, V> List<Map.Entry<K, V>> sortedEntries(Map<K, V> map, Comparator<K> order) {
		var entries = new ArrayList<Map.Entry<K, V>>(map.entrySet());
		entries.sort((left, right) -> order.compare(left.getKey(), right.getKey()));
		return entries;
	}

	private static UUID[] sortedGroups(java.util.Set<UUID> groups) {
		UUID[] sorted = groups.toArray(new UUID[0]);
		java.util.Arrays.sort(sorted, UUID_ORDER);
		return sorted;
	}

	private static Cycle decode(FriendlyByteBuf buf) {
		long sequence = buf.readVarLong();
		int historyCount = count(buf, MAX_HISTORIES, "histories");
		var frontiers = new LinkedHashMap<History, Frontier>();
		History previousHistory = null;
		for (int index = 0; index < historyCount; index++) {
			var history = new History(buf.readUtf(MAX_DIMENSION_CHARS), buf.readUUID());
			previousHistory = requireOrder(previousHistory, history, HISTORY_ORDER, "histories");
			long generation = buf.readVarLong();
			long tick = buf.readVarLong();
			int chunkCount = count(buf, MAX_CHUNKS, "frontier chunks");
			var chunks = new LinkedHashMap<Chunk, Boundary>();
			Chunk previousChunk = null;
			for (int position = 0; position < chunkCount; position++) {
				var chunk = new Chunk(buf.readUtf(MAX_DIMENSION_CHARS), buf.readInt(), buf.readInt());
				previousChunk = requireOrder(previousChunk, chunk, CHUNK_ORDER, "frontier chunks");
				chunks.put(chunk, new Boundary(buf.readVarLong(), buf.readVarLong()));
			}
			int groupCount = count(buf, MAX_GROUPS, "entity groups");
			var groups = new LinkedHashSet<UUID>();
			UUID previousGroup = null;
			for (int position = 0; position < groupCount; position++) {
				var group = buf.readUUID();
				previousGroup = requireOrder(previousGroup, group, UUID_ORDER, "entity groups");
				groups.add(group);
			}
			frontiers.put(history, new Frontier(generation, tick, chunks, groups));
		}
		int recordCount = count(buf, MAX_RECORDS, "records");
		var records = new LinkedHashMap<Target, Change>();
		Target previousTarget = null;
		for (int index = 0; index < recordCount; index++) {
			var target = readTarget(buf);
			previousTarget = requireOrder(previousTarget, target, TARGET_ORDER, "records");
			long generation = buf.readVarLong();
			long tick = buf.readVarLong();
			OptionalLong base = buf.readBoolean() ? OptionalLong.of(buf.readVarLong()) : OptionalLong.empty();
			byte[] encoded = buf.readByteArray(MAX_RECORD_BYTES);
			records.put(target, new Change(target, generation, tick, base, encoded));
		}
		if (buf.isReadable()) throw new IllegalArgumentException("trailing cycle bytes");
		return new Cycle(sequence, frontiers, records);
	}

	private static void writeTarget(FriendlyByteBuf buf, Target target) {
		if (target instanceof Chunk chunk) {
			buf.writeByte(0);
			buf.writeUtf(chunk.dimension(), MAX_DIMENSION_CHARS);
			buf.writeInt(chunk.x());
			buf.writeInt(chunk.z());
		} else if (target instanceof Group group) {
			buf.writeByte(1);
			buf.writeUtf(group.dimension(), MAX_DIMENSION_CHARS);
			buf.writeUUID(group.id());
		} else {
			throw new IllegalArgumentException("unknown target kind");
		}
	}

	private static Target readTarget(FriendlyByteBuf buf) {
		int kind = buf.readUnsignedByte();
		return switch (kind) {
			case 0 -> new Chunk(buf.readUtf(MAX_DIMENSION_CHARS), buf.readInt(), buf.readInt());
			case 1 -> new Group(buf.readUtf(MAX_DIMENSION_CHARS), buf.readUUID());
			default -> throw new IllegalArgumentException("unknown target kind");
		};
	}

	private static int count(FriendlyByteBuf buf, int bound, String what) {
		int count = buf.readVarInt();
		if (count < 0 || count > bound) throw new IllegalArgumentException("invalid " + what + " count");
		return count;
	}

	/** Refuses a repeat or a regression, and returns the element the next comparison starts from. */
	private static <T> T requireOrder(T previous, T current, Comparator<T> order, String what) {
		if (previous != null && order.compare(previous, current) >= 0) {
			throw new IllegalArgumentException("unordered or repeated " + what);
		}
		return current;
	}

	/** Whether a record's target belongs to a frontier this same message advertises. */
	private static boolean covered(Map<History, Frontier> frontiers, Target target) {
		for (var entry : frontiers.entrySet()) {
			var history = entry.getKey();
			var frontier = entry.getValue();
			if (target instanceof Chunk chunk && frontier.chunks().containsKey(chunk)) return true;
			if (target instanceof Group group && group.dimension().equals(history.dimension())
					&& frontier.entityGroups().contains(group.id())) return true;
		}
		return false;
	}
}
