package gladiatorsarius.coworld.common.protocol;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * The rejoin hash exchange: the client's content hashes for the completed cached chunks it holds, and the real
 * server's answer per chunk.
 *
 * <p>{@code docs/rejoin.md} fixes both sides. "The client sends one hash for each completed cached chunk in this area,
 * keyed by dimension and chunk X/Z", which is {@link ChunkHashes} and its one dimension. "The real server compares
 * against a consistent completed-tick snapshot of its authoritative stored chunk state. A matching hash confirms that
 * snapshot/version without resending its payload. A differing hash makes the server send the full chunk; missing
 * chunks use the same initial-sync snapshot path", which is {@link ChunkAnswers}. "Send the 32 digest bytes; a text
 * diagnostic uses exactly 64 lowercase hexadecimal characters", so a digest is exactly {@link #HASH_BYTES} bytes.
 *
 * <p>Everything a client declares here is untrusted: a message is bounded in count and in encoded size before a byte
 * of it is used, duplicate chunk keys are refused rather than merged, and the only thing an entry can ever do is ask
 * the server to compare one chunk. Nothing in this format can name a version, a boundary, an owner or a payload, so a
 * client cannot claim what the server holds or what it should send.
 */
public final class RejoinPackets {
	/** One content hash is one SHA-256 digest, and nothing else. */
	public static final int HASH_BYTES = 32;
	/**
	 * The most chunks one message may name. It bounds the work one untrusted message can ask for, and it keeps a full
	 * message inside the 32 KiB a serverbound custom payload may carry: an entry is at most 5 + 5 coordinate bytes
	 * plus the digest, so a full message is under 22 KiB and needs no large-payload registration.
	 */
	public static final int MAX_CHUNKS = 512;
	/** The vanilla serverbound custom payload limit a message of this kind has to stay inside. */
	public static final int MAX_ENCODED_BYTES = 32 * 1024;
	public static final int MAX_DIMENSION_CHARS = 256;
	/**
	 * How long a client waits for the child's cached-chunk answer before it leaves without one, in ticks.
	 *
	 * <p>It lives here because both ends have to agree on it and they are built from different source sets: the client
	 * waits this long, and the child's own deadlines for a chunk it cannot resolve ({@code ChildChunkHashes}'
	 * {@code HOLD_TIMEOUT_TICKS} and {@code UNPROBED_TIMEOUT_NANOS}) have to fall inside it. The child sends its answer
	 * only when every chunk it was asked about is answered or given up, so a deadline past this number is a question
	 * that can never be answered in time: run 53075665086 waited 300 ticks for an answer whose chunks were held for 400
	 * and 20 s, answered 5, and left without one 16 times out of 19.
	 */
	public static final int ANSWER_WAIT_TICKS = 300;

	private RejoinPackets() {
	}

	/** The server's answer for one chunk the client declared. */
	public enum Decision {
		/** The server's authoritative state hashed the same: the client keeps its copy and catches up from the boundary. */
		REUSE,
		/** The server's state differs: the client is sent the full chunk. */
		REPLACEMENT,
		/** The server has no authoritative state to compare with, so the chunk takes the initial-sync path. */
		MISSING
	}

	/** One declared chunk: its key inside the message's dimension, and the digest of the client's cached copy. */
	public record Entry(int x, int z, byte[] digest) {
		public Entry {
			if (digest == null || digest.length != HASH_BYTES) {
				throw new IllegalArgumentException("a declared hash is exactly " + HASH_BYTES + " bytes");
			}
			digest = digest.clone();
		}

		@Override
		public byte[] digest() {
			return digest.clone();
		}
	}

	/** One answer for one declared chunk. */
	public record Answer(int x, int z, Decision decision) {
		public Answer {
			Objects.requireNonNull(decision, "decision");
		}
	}

	/** The client's hashes for the completed cached chunks it holds in one dimension. */
	public record ChunkHashes(UUID sessionId, Identifier dimension, List<Entry> entries)
		implements CustomPacketPayload {
		public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "rejoin_chunk_hashes");
		public static final Type<ChunkHashes> TYPE = new Type<>(ID);
		public static final StreamCodec<FriendlyByteBuf, ChunkHashes> CODEC =
			StreamCodec.of(ChunkHashes::encode, ChunkHashes::decode);

		public ChunkHashes {
			if (sessionId == null || dimension == null) {
				throw new IllegalArgumentException("incomplete rejoin hash message");
			}
			if (entries == null || entries.size() > MAX_CHUNKS) {
				throw new IllegalArgumentException("invalid rejoin hash count");
			}
			// No capacity hint: the set holds at most MAX_CHUNKS entries, and a capacity derived from the count is
			// arithmetic no test can observe, which makes it a mutation that survives for the wrong reason.
			Set<ChunkKey> keys = new HashSet<>();
			for (Entry entry : entries) {
				Objects.requireNonNull(entry, "entry");
				if (!keys.add(new ChunkKey(entry.x(), entry.z()))) {
					throw new IllegalArgumentException("duplicate rejoin chunk key");
				}
			}
			entries = List.copyOf(entries);
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}

		private static void encode(FriendlyByteBuf buf, ChunkHashes value) {
			buf.writeUUID(value.sessionId);
			buf.writeUtf(value.dimension.toString(), MAX_DIMENSION_CHARS);
			buf.writeVarInt(value.entries.size());
			for (Entry entry : value.entries) {
				buf.writeVarInt(entry.x());
				buf.writeVarInt(entry.z());
				buf.writeBytes(entry.digest);
			}
		}

		private static ChunkHashes decode(FriendlyByteBuf buf) {
			UUID session = buf.readUUID();
			Identifier dimension = parseDimension(buf.readUtf(MAX_DIMENSION_CHARS));
			int count = buf.readVarInt();
			if (count < 0 || count > MAX_CHUNKS || count * (long) (HASH_BYTES + 2) > buf.readableBytes()) {
				throw new IllegalArgumentException("invalid rejoin hash count");
			}
			var entries = new ArrayList<Entry>(count);
			for (int index = 0; index < count; index++) {
				int x = buf.readVarInt();
				int z = buf.readVarInt();
				byte[] digest = new byte[HASH_BYTES];
				buf.readBytes(digest);
				entries.add(new Entry(x, z, digest));
			}
			if (buf.isReadable()) throw new IllegalArgumentException("trailing rejoin hash bytes");
			return new ChunkHashes(session, dimension, entries);
		}
	}

	/** The server's answer for every chunk of one declared message it has decided. */
	public record ChunkAnswers(UUID sessionId, Identifier dimension, List<Answer> answers)
		implements CustomPacketPayload {
		public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "rejoin_chunk_answers");
		public static final Type<ChunkAnswers> TYPE = new Type<>(ID);
		public static final StreamCodec<FriendlyByteBuf, ChunkAnswers> CODEC =
			StreamCodec.of(ChunkAnswers::encode, ChunkAnswers::decode);

		public ChunkAnswers {
			if (sessionId == null || dimension == null) {
				throw new IllegalArgumentException("incomplete rejoin answer message");
			}
			if (answers == null || answers.isEmpty() || answers.size() > MAX_CHUNKS) {
				throw new IllegalArgumentException("invalid rejoin answer count");
			}
			answers = List.copyOf(answers);
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}

		private static void encode(FriendlyByteBuf buf, ChunkAnswers value) {
			buf.writeUUID(value.sessionId);
			buf.writeUtf(value.dimension.toString(), MAX_DIMENSION_CHARS);
			buf.writeVarInt(value.answers.size());
			for (Answer answer : value.answers) {
				buf.writeVarInt(answer.x());
				buf.writeVarInt(answer.z());
				buf.writeByte(answer.decision().ordinal());
			}
		}

		private static ChunkAnswers decode(FriendlyByteBuf buf) {
			UUID session = buf.readUUID();
			Identifier dimension = parseDimension(buf.readUtf(MAX_DIMENSION_CHARS));
			int count = buf.readVarInt();
			if (count < 1 || count > MAX_CHUNKS || count * 3L > buf.readableBytes()) {
				throw new IllegalArgumentException("invalid rejoin answer count");
			}
			var answers = new ArrayList<Answer>(count);
			Decision[] decisions = Decision.values();
			for (int index = 0; index < count; index++) {
				int x = buf.readVarInt();
				int z = buf.readVarInt();
				int decision = buf.readUnsignedByte();
				if (decision >= decisions.length) throw new IllegalArgumentException("invalid rejoin answer");
				answers.add(new Answer(x, z, decisions[decision]));
			}
			if (buf.isReadable()) throw new IllegalArgumentException("trailing rejoin answer bytes");
			return new ChunkAnswers(session, dimension, answers);
		}
	}

	/**
	 * The bytes one answer message carries, counted from what was decoded rather than from a size any peer declared, so
	 * the real server charges a session's transfer budget for the message it actually sends.
	 */
	public static long accountedBytes(ChunkAnswers value) {
		Objects.requireNonNull(value, "answers");
		long bytes = 16L + utf8(value.dimension().toString()) + VarInt.getByteSize(value.answers().size());
		for (Answer answer : value.answers()) {
			bytes += VarInt.getByteSize(answer.x()) + VarInt.getByteSize(answer.z()) + 1L;
		}
		return bytes;
	}

	private static long utf8(String value) {
		return 1L + value.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
	}


	private static Identifier parseDimension(String value) {
		Identifier dimension = Identifier.tryParse(value);
		if (dimension == null) throw new IllegalArgumentException("invalid rejoin dimension");
		return dimension;
	}

	/** One chunk's key inside a message: a value of its own rather than a packed long nothing can check. */
	private record ChunkKey(int x, int z) {
	}
}
