package gladiatorsarius.coworld.common.cyclesync;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalLong;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Boundary;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Change;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Frontier;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Group;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Header;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Target;

/**
 * Detached wire codec for one complete completed-cycle envelope: the {@link Header}, its opaque change
 * records and the explicit final marker. It is not a packet, a registration, a coordinator, a fragmenter
 * or an installer; the caller still feeds the decoded parts to {@link CompletedCycles}, which keeps all
 * session, frontier and install admission.
 *
 * <p>Layout: magic, format version, one header frame, one record frame per inventory target, then the
 * marker frame. Encoding computes the exact envelope size, including every frame header and opaque
 * payload, and refuses anything above the byte limit before an output buffer exists. Decoding reads
 * bounded frame views over the received bytes, checks every count against both its cap and a
 * conservative lower bound of the bytes it needs, and decodes dimension names as strict UTF-8. Frame
 * views avoid duplicating frames, but a decoded value still owns its copies: each dimension name, each
 * opaque record payload, and the envelope the encoder finally returns. The decoded header accounts the
 * exact bytes of the received header frame; a declared size is never read from the wire. Independent
 * histories keep their own ticks.
 */
public final class CycleEnvelopeCodec {
	public static final int MAGIC = 0x43574345;
	public static final int FORMAT_VERSION = 1;
	public static final int FRAME_HEADER = 1;
	public static final int FRAME_RECORD = 2;
	public static final int FRAME_MARKER = 3;
	/** Frame type byte plus the frame payload length. */
	public static final int FRAME_OVERHEAD = Byte.BYTES + Integer.BYTES;
	public static final int CHUNK_TARGET = 1;
	public static final int GROUP_TARGET = 2;

	// Conservative lower bounds on one serialized entry. The count guard divides the remaining bytes by
	// them, so it can only reject counts the rest of the frame cannot possibly hold; a count it accepts
	// still fails on the first short read.
	private static final int MIN_HISTORY_BYTES = Integer.BYTES + Byte.BYTES + 2 * Long.BYTES + 2 * Long.BYTES
		+ 2 * Integer.BYTES;
	private static final int MIN_CHUNK_BYTES = 2 * Integer.BYTES + 2 * Long.BYTES;
	private static final int MIN_GROUP_BYTES = 2 * Long.BYTES;
	private static final int MIN_TARGET_BYTES = Byte.BYTES + Integer.BYTES + Byte.BYTES;

	public record Limits(int maxEnvelopeBytes, int maxHistories, int maxChunksPerHistory,
						 int maxEntityGroupsPerHistory, int maxInventoryTargets, int maxDimensionBytes,
						 int maxRecordBytes) {
		public Limits {
			if (maxEnvelopeBytes < FRAME_OVERHEAD || maxHistories < 1 || maxChunksPerHistory < 0
				|| maxEntityGroupsPerHistory < 0 || maxInventoryTargets < 0 || maxDimensionBytes < 1
				|| maxRecordBytes < 1) {
				throw new IllegalArgumentException("invalid cycle envelope limits");
			}
		}
	}

	public static final Limits DEFAULT_LIMITS = new Limits(8_000_000, 64, 1_024, 256, 1_024, 256, 1_000_000);

	/** One decoded envelope. {@link #header()} already carries the measured header-frame bytes. */
	public record Envelope(Header header, Map<Target, Change> records) {
		public Envelope {
			Objects.requireNonNull(header);
			records = Map.copyOf(records);
		}
	}

	private final Limits limits;

	public CycleEnvelopeCodec() {
		this(DEFAULT_LIMITS);
	}

	public CycleEnvelopeCodec(Limits limits) {
		this.limits = Objects.requireNonNull(limits);
	}

	/**
	 * Encode one complete cycle. The record map must hold exactly the header inventory, one record per
	 * target, and the marker always carries the header sequence.
	 */
	public byte[] encode(Header header, Map<Target, Change> records) {
		Objects.requireNonNull(header);
		Objects.requireNonNull(records);
		for (var entry : records.entrySet()) {
			if (!entry.getKey().equals(entry.getValue().target())) {
				throw new IllegalArgumentException("record key does not match its target");
			}
		}
		if (!header.inventory().equals(records.keySet())) {
			throw new IllegalArgumentException("records do not match the cycle inventory");
		}
		int headerPayload = headerPayloadBytes(header);
		int size = envelopeBytes(headerPayload, records.values());
		var owners = ownership(header.frontiers());
		for (Target target : header.inventory()) {
			if (!owners.containsKey(target)) throw new IllegalArgumentException("cycle inventory target is not owned");
		}
		var envelope = new ByteArrayOutputStream(size);
		writeInt(envelope, MAGIC);
		envelope.write(FORMAT_VERSION);
		envelope.write(FRAME_HEADER);
		writeInt(envelope, headerPayload);
		writeHeader(envelope, header);
		for (Target target : sortedTargets(records.keySet())) {
			Change change = records.get(target);
			envelope.write(FRAME_RECORD);
			writeInt(envelope, recordPayloadBytes(change));
			writeRecord(envelope, change);
		}
		envelope.write(FRAME_MARKER);
		writeInt(envelope, Long.BYTES);
		writeLong(envelope, header.sequence());
		byte[] encoded = envelope.toByteArray();
		if (encoded.length != size) throw new IllegalStateException("cycle envelope size mismatch");
		return encoded;
	}

	/**
	 * Decode one complete envelope. A batch is only exposed when the header, every inventory record and the
	 * matching final marker are present; anything else is refused before a caller can offer it.
	 */
	public Envelope decode(byte[] encoded) {
		Objects.requireNonNull(encoded);
		if (encoded.length > limits.maxEnvelopeBytes) throw new IllegalArgumentException("cycle envelope exceeds limit");
		var reader = new Reader(encoded);
		if (reader.remaining() < Integer.BYTES + Byte.BYTES) throw new IllegalArgumentException("truncated cycle envelope");
		if (reader.readInt() != MAGIC) throw new IllegalArgumentException("invalid cycle envelope magic");
		if (reader.readUnsignedByte() != FORMAT_VERSION) throw new IllegalArgumentException("unsupported cycle envelope version");
		Header header = null;
		var records = new HashMap<Target, Change>();
		boolean marked = false;
		while (reader.remaining() > 0) {
			if (marked) throw new IllegalArgumentException("trailing cycle envelope bytes");
			reader.require(FRAME_OVERHEAD);
			int type = reader.readUnsignedByte();
			int length = reader.readInt();
			switch (type) {
				case FRAME_HEADER -> {
					if (header != null || !records.isEmpty()) throw new IllegalArgumentException("misplaced cycle header");
					header = decodeHeader(reader.slice(length), (long) FRAME_OVERHEAD + length);
				}
				case FRAME_RECORD -> {
					if (header == null) throw new IllegalArgumentException("record before cycle header");
					Change change = decodeRecord(reader.slice(length));
					if (!header.inventory().contains(change.target())) {
						throw new IllegalArgumentException("record outside the cycle inventory");
					}
					if (records.putIfAbsent(change.target(), change) != null) {
						throw new IllegalArgumentException("duplicate cycle record");
					}
				}
				case FRAME_MARKER -> {
					if (header == null) throw new IllegalArgumentException("marker before cycle header");
					if (length != Long.BYTES) throw new IllegalArgumentException("invalid final marker");
					long sequence = reader.slice(length).readLong();
					if (sequence != header.sequence()) throw new IllegalArgumentException("marker does not match the cycle header");
					marked = true;
				}
				default -> throw new IllegalArgumentException("unknown cycle frame");
			}
		}
		if (header == null) throw new IllegalArgumentException("missing cycle header");
		if (!marked) throw new IllegalArgumentException("missing final marker");
		if (records.size() != header.inventory().size()) throw new IllegalArgumentException("incomplete cycle record set");
		return new Envelope(header, records);
	}

	/**
	 * Exact envelope bytes the header frame occupies; this is what a decoded header accounts. Refused when
	 * the envelope preamble, this header frame and the marker frame alone already exceed the byte limit,
	 * without building any of them.
	 */
	public int headerFrameBytes(Header header) {
		Objects.requireNonNull(header);
		int payload = headerPayloadBytes(header);
		long minimum = (long) Integer.BYTES + Byte.BYTES + FRAME_OVERHEAD + payload + FRAME_OVERHEAD + Long.BYTES;
		if (minimum > limits.maxEnvelopeBytes) throw new IllegalArgumentException("cycle envelope exceeds limit");
		return FRAME_OVERHEAD + payload;
	}

	/** Exact envelope size including every frame header and opaque payload, refused before any output buffer exists. */
	private int envelopeBytes(int headerPayloadBytes, Collection<Change> records) {
		long total = (long) Integer.BYTES + Byte.BYTES + FRAME_OVERHEAD + headerPayloadBytes;
		for (Change change : records) {
			total += (long) FRAME_OVERHEAD + recordPayloadBytes(change);
			if (total > limits.maxEnvelopeBytes) throw new IllegalArgumentException("cycle envelope exceeds limit");
		}
		total += (long) FRAME_OVERHEAD + Long.BYTES;
		if (total > limits.maxEnvelopeBytes) throw new IllegalArgumentException("cycle envelope exceeds limit");
		return (int) total;
	}

	private int recordPayloadBytes(Change change) {
		long opaque = change.length();
		if (opaque > limits.maxRecordBytes) throw new IllegalArgumentException("record payload exceeds limit");
		long base = change.baseVersion().isPresent() ? Long.BYTES : 0;
		long total = (long) targetBytes(change.target()) + 2 * Long.BYTES + Byte.BYTES + base + Integer.BYTES + opaque;
		if (total > limits.maxEnvelopeBytes) throw new IllegalArgumentException("cycle envelope exceeds limit");
		return Math.toIntExact(total);
	}

	private int targetBytes(Target target) {
		long identity = target instanceof Chunk ? 2L * Integer.BYTES : 2L * Long.BYTES;
		long total = Byte.BYTES + (long) Integer.BYTES + dimensionLength(dimensionOf(target)) + identity;
		if (total > limits.maxEnvelopeBytes) throw new IllegalArgumentException("cycle envelope exceeds limit");
		return Math.toIntExact(total);
	}

	/** Exact header payload size from validated counts and encoded names; no header-sized buffer is built. */
	private int headerPayloadBytes(Header header) {
		var frontiers = header.frontiers();
		if (frontiers.isEmpty() || frontiers.size() > limits.maxHistories) throw new IllegalArgumentException("invalid history count");
		long total = (long) Long.BYTES + Integer.BYTES;
		for (var entry : frontiers.entrySet()) {
			History history = entry.getKey();
			Frontier frontier = entry.getValue();
			total += (long) Integer.BYTES + dimensionLength(history.dimension()) + 2L * Long.BYTES + 2L * Long.BYTES;
			Map<Chunk, Boundary> chunks = frontier.chunks();
			if (chunks.size() > limits.maxChunksPerHistory) throw new IllegalArgumentException("too many chunks in history");
			for (Chunk chunk : chunks.keySet()) {
				if (!history.dimension().equals(chunk.dimension())) throw new IllegalArgumentException("history dimension mismatch");
			}
			total += Integer.BYTES + (long) chunks.size() * (2 * Integer.BYTES + 2 * Long.BYTES);
			Set<UUID> groups = frontier.entityGroups();
			if (groups.size() > limits.maxEntityGroupsPerHistory) throw new IllegalArgumentException("too many entity groups in history");
			total += Integer.BYTES + (long) groups.size() * 2 * Long.BYTES;
			if (total > limits.maxEnvelopeBytes) throw new IllegalArgumentException("cycle envelope exceeds limit");
		}
		var inventory = header.inventory();
		if (inventory.size() > limits.maxInventoryTargets) throw new IllegalArgumentException("too many inventory targets");
		total += Integer.BYTES;
		if (total > limits.maxEnvelopeBytes) throw new IllegalArgumentException("cycle envelope exceeds limit");
		for (Target target : inventory) {
			total += targetBytes(target);
			if (total > limits.maxEnvelopeBytes) throw new IllegalArgumentException("cycle envelope exceeds limit");
		}
		return (int) total;
	}

	private void writeHeader(ByteArrayOutputStream out, Header header) {
		writeLong(out, header.sequence());
		writeInt(out, header.frontiers().size());
		for (var entry : sortedHistories(header.frontiers())) {
			History history = entry.getKey();
			Frontier frontier = entry.getValue();
			writeDimension(out, history.dimension());
			writeUuid(out, history.id());
			writeLong(out, frontier.generation());
			writeLong(out, frontier.tick());
			writeInt(out, frontier.chunks().size());
			for (var chunk : sortedChunks(frontier.chunks())) {
				writeInt(out, chunk.getKey().x());
				writeInt(out, chunk.getKey().z());
				writeLong(out, chunk.getValue().version());
				writeLong(out, chunk.getValue().lastAppliedInput());
			}
			writeInt(out, frontier.entityGroups().size());
			for (UUID group : new TreeSet<>(frontier.entityGroups())) writeUuid(out, group);
		}
		writeInt(out, header.inventory().size());
		for (Target target : sortedTargets(header.inventory())) writeTarget(out, target);
	}

	private void writeRecord(ByteArrayOutputStream out, Change change) {
		writeTarget(out, change.target());
		writeLong(out, change.generation());
		writeLong(out, change.tick());
		if (change.baseVersion().isPresent()) {
			out.write(1);
			writeLong(out, change.baseVersion().getAsLong());
		} else {
			out.write(0);
		}
		byte[] opaque = change.encoded();
		writeInt(out, opaque.length);
		out.writeBytes(opaque);
	}

	private Header decodeHeader(Reader reader, long accountedBytes) {
		long sequence = reader.readLong();
		if (sequence < 1) throw new IllegalArgumentException("invalid cycle sequence");
		int historyCount = reader.readCount(limits.maxHistories, MIN_HISTORY_BYTES);
		if (historyCount < 1) throw new IllegalArgumentException("invalid history count");
		var frontiers = new HashMap<History, Frontier>(historyCount);
		for (int index = 0; index < historyCount; index++) {
			String dimension = reader.readDimension(limits.maxDimensionBytes);
			History history = new History(dimension, reader.readUuid());
			long generation = reader.readLong();
			long tick = reader.readLong();
			int chunkCount = reader.readCount(limits.maxChunksPerHistory, MIN_CHUNK_BYTES);
			var chunks = new HashMap<Chunk, Boundary>(chunkCount);
			for (int chunk = 0; chunk < chunkCount; chunk++) {
				int x = reader.readInt();
				int z = reader.readInt();
				long version = reader.readLong();
				long lastAppliedInput = reader.readLong();
				if (chunks.putIfAbsent(new Chunk(dimension, x, z), new Boundary(version, lastAppliedInput)) != null) {
					throw new IllegalArgumentException("duplicate cycle chunk");
				}
			}
			int groupCount = reader.readCount(limits.maxEntityGroupsPerHistory, MIN_GROUP_BYTES);
			var groups = new HashSet<UUID>(groupCount);
			for (int group = 0; group < groupCount; group++) {
				if (!groups.add(reader.readUuid())) throw new IllegalArgumentException("duplicate cycle entity group");
			}
			if (frontiers.putIfAbsent(history, new Frontier(generation, tick, chunks, groups)) != null) {
				throw new IllegalArgumentException("duplicate cycle history");
			}
		}
		int inventoryCount = reader.readCount(limits.maxInventoryTargets, MIN_TARGET_BYTES);
		var inventory = new HashSet<Target>(inventoryCount);
		for (int index = 0; index < inventoryCount; index++) {
			if (!inventory.add(reader.readTarget(limits.maxDimensionBytes))) {
				throw new IllegalArgumentException("duplicate cycle inventory target");
			}
		}
		reader.requireFullyRead();
		var owners = ownership(frontiers);
		for (Target target : inventory) {
			if (!owners.containsKey(target)) throw new IllegalArgumentException("cycle inventory target is not owned");
		}
		return new Header(sequence, frontiers, inventory, accountedBytes);
	}

	/** One dimension-scoped owner per chunk and entity group; the same index serves encoding and decoding. */
	private static Map<Target, History> ownership(Map<History, Frontier> frontiers) {
		var owners = new HashMap<Target, History>();
		for (var entry : frontiers.entrySet()) {
			History history = entry.getKey();
			Frontier frontier = entry.getValue();
			for (Chunk chunk : frontier.chunks().keySet()) {
				if (!history.dimension().equals(chunk.dimension())) throw new IllegalArgumentException("history dimension mismatch");
				if (owners.putIfAbsent(chunk, history) != null) throw new IllegalArgumentException("ambiguous cycle ownership");
			}
			for (UUID group : frontier.entityGroups()) {
				if (owners.putIfAbsent(new Group(history.dimension(), group), history) != null) {
					throw new IllegalArgumentException("ambiguous cycle ownership");
				}
			}
		}
		return owners;
	}

	private Change decodeRecord(Reader reader) {
		Target target = reader.readTarget(limits.maxDimensionBytes);
		long generation = reader.readLong();
		long tick = reader.readLong();
		OptionalLong baseVersion = switch (reader.readUnsignedByte()) {
			case 0 -> OptionalLong.empty();
			case 1 -> OptionalLong.of(reader.readLong());
			default -> throw new IllegalArgumentException("invalid record base flag");
		};
		int length = reader.readInt();
		if (length < 1 || length > limits.maxRecordBytes) throw new IllegalArgumentException("invalid record payload length");
		byte[] opaque = reader.readBytes(length);
		reader.requireFullyRead();
		return new Change(target, generation, tick, baseVersion, opaque);
	}

	private void writeTarget(ByteArrayOutputStream out, Target target) {
		switch (target) {
			case Chunk chunk -> {
				out.write(CHUNK_TARGET);
				writeDimension(out, chunk.dimension());
				writeInt(out, chunk.x());
				writeInt(out, chunk.z());
			}
			case Group group -> {
				out.write(GROUP_TARGET);
				writeDimension(out, group.dimension());
				writeUuid(out, group.id());
			}
			default -> throw new IllegalArgumentException("unsupported cycle target");
		}
	}

	private void writeDimension(ByteArrayOutputStream out, String dimension) {
		byte[] bytes = dimensionBytes(dimension);
		writeInt(out, bytes.length);
		out.writeBytes(bytes);
	}

	/** Strict UTF-8 byte length without allocating; a malformed or unpaired UTF-16 name is refused here. */
	private int dimensionLength(String dimension) {
		long bytes = 0;
		for (int index = 0; index < dimension.length(); index++) {
			char current = dimension.charAt(index);
			int width;
			if (current < 0x80) {
				width = 1;
			} else if (current < 0x800) {
				width = 2;
			} else if (Character.isHighSurrogate(current)) {
				if (index + 1 >= dimension.length() || !Character.isLowSurrogate(dimension.charAt(index + 1))) {
					throw new IllegalArgumentException("invalid dimension encoding");
				}
				index++;
				width = 4;
			} else if (Character.isLowSurrogate(current)) {
				throw new IllegalArgumentException("invalid dimension encoding");
			} else {
				width = 3;
			}
			bytes += width;
			if (bytes > limits.maxDimensionBytes) throw new IllegalArgumentException("invalid dimension length");
		}
		if (bytes < 1) throw new IllegalArgumentException("invalid dimension length");
		return (int) bytes;
	}

	/** Strict UTF-8 bytes of a name whose length preflight already passed; the only dimension allocation. */
	private byte[] dimensionBytes(String dimension) {
		int expected = dimensionLength(dimension);
		try {
			ByteBuffer encoded = StandardCharsets.UTF_8.newEncoder()
				.onMalformedInput(CodingErrorAction.REPORT)
				.onUnmappableCharacter(CodingErrorAction.REPORT)
				.encode(CharBuffer.wrap(dimension));
			if (encoded.remaining() != expected) throw new IllegalStateException("dimension length mismatch");
			byte[] bytes = new byte[expected];
			encoded.get(bytes);
			return bytes;
		} catch (CharacterCodingException exception) {
			throw new IllegalArgumentException("invalid dimension encoding", exception);
		}
	}

	private static String dimensionOf(Target target) {
		return target instanceof Chunk chunk ? chunk.dimension() : ((Group) target).dimension();
	}

	private static List<Target> sortedTargets(Collection<? extends Target> targets) {
		var sorted = new ArrayList<Target>(targets);
		sorted.sort(CycleEnvelopeCodec::compareTargets);
		return sorted;
	}

	private static int compareTargets(Target left, Target right) {
		int kind = Integer.compare(targetKind(left), targetKind(right));
		if (kind != 0) return kind;
		int dimension = dimensionOf(left).compareTo(dimensionOf(right));
		if (dimension != 0) return dimension;
		if (left instanceof Chunk chunk) {
			int x = Integer.compare(chunk.x(), ((Chunk) right).x());
			return x != 0 ? x : Integer.compare(chunk.z(), ((Chunk) right).z());
		}
		return ((Group) left).id().compareTo(((Group) right).id());
	}

	private static int targetKind(Target target) {
		if (target instanceof Chunk) return CHUNK_TARGET;
		if (target instanceof Group) return GROUP_TARGET;
		throw new IllegalArgumentException("unsupported cycle target");
	}

	private static List<Map.Entry<History, Frontier>> sortedHistories(Map<History, Frontier> frontiers) {
		var entries = new ArrayList<>(frontiers.entrySet());
		entries.sort((left, right) -> {
			int dimension = left.getKey().dimension().compareTo(right.getKey().dimension());
			return dimension != 0 ? dimension : left.getKey().id().compareTo(right.getKey().id());
		});
		return entries;
	}

	private static List<Map.Entry<Chunk, Boundary>> sortedChunks(Map<Chunk, Boundary> chunks) {
		var entries = new ArrayList<>(chunks.entrySet());
		entries.sort((left, right) -> {
			int x = Integer.compare(left.getKey().x(), right.getKey().x());
			return x != 0 ? x : Integer.compare(left.getKey().z(), right.getKey().z());
		});
		return entries;
	}

	private static void writeInt(ByteArrayOutputStream out, int value) {
		out.write(value >>> 24);
		out.write(value >>> 16);
		out.write(value >>> 8);
		out.write(value);
	}

	private static void writeLong(ByteArrayOutputStream out, long value) {
		writeInt(out, (int) (value >>> 32));
		writeInt(out, (int) value);
	}

	private static void writeUuid(ByteArrayOutputStream out, UUID id) {
		writeLong(out, id.getMostSignificantBits());
		writeLong(out, id.getLeastSignificantBits());
	}

	/** Bounded view over one envelope; slices share the received bytes instead of duplicating frames. */
	private static final class Reader {
		private final byte[] data;
		private final int limit;
		private int position;

		Reader(byte[] data) {
			this(data, 0, data.length);
		}

		private Reader(byte[] data, int offset, int length) {
			this.data = data;
			this.position = offset;
			this.limit = offset + length;
		}

		int remaining() {
			return limit - position;
		}

		void require(int length) {
			if (length < 0 || length > remaining()) throw new IllegalArgumentException("truncated cycle envelope");
		}

		Reader slice(int length) {
			require(length);
			Reader view = new Reader(data, position, length);
			position += length;
			return view;
		}

		int readUnsignedByte() {
			require(Byte.BYTES);
			return data[position++] & 0xFF;
		}

		int readInt() {
			require(Integer.BYTES);
			int value = (data[position] & 0xFF) << 24 | (data[position + 1] & 0xFF) << 16
				| (data[position + 2] & 0xFF) << 8 | (data[position + 3] & 0xFF);
			position += Integer.BYTES;
			return value;
		}

		long readLong() {
			return (long) readInt() << 32 | readInt() & 0xFFFFFFFFL;
		}

		UUID readUuid() {
			return new UUID(readLong(), readLong());
		}

		int readCount(int max, int minBytes) {
			int count = readInt();
			if (count < 0 || count > max || count > remaining() / minBytes) {
				throw new IllegalArgumentException("invalid cycle count");
			}
			return count;
		}

		String readDimension(int maxBytes) {
			int length = readInt();
			if (length < 1 || length > maxBytes || length > remaining()) throw new IllegalArgumentException("invalid dimension length");
			byte[] bytes = readBytes(length);
			try {
				return StandardCharsets.UTF_8.newDecoder()
					.onMalformedInput(CodingErrorAction.REPORT)
					.onUnmappableCharacter(CodingErrorAction.REPORT)
					.decode(ByteBuffer.wrap(bytes))
					.toString();
			} catch (CharacterCodingException exception) {
				throw new IllegalArgumentException("invalid dimension encoding", exception);
			}
		}

		Target readTarget(int maxDimensionBytes) {
			int kind = readUnsignedByte();
			String dimension = readDimension(maxDimensionBytes);
			return switch (kind) {
				case CHUNK_TARGET -> new Chunk(dimension, readInt(), readInt());
				case GROUP_TARGET -> new Group(dimension, readUuid());
				default -> throw new IllegalArgumentException("unknown cycle target kind");
			};
		}

		byte[] readBytes(int length) {
			require(length);
			byte[] bytes = Arrays.copyOfRange(data, position, position + length);
			position += length;
			return bytes;
		}

		void requireFullyRead() {
			if (position != limit) throw new IllegalArgumentException("trailing cycle frame bytes");
		}
	}
}
