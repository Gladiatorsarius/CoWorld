package gladiatorsarius.coworld.common.handover;

import gladiatorsarius.coworld.common.protocol.RejoinPackets;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import net.minecraft.world.level.ChunkPos;

/**
 * The two messages a client and its child exchange so a rejoin can skip chunks the child still holds.
 *
 * <p>{@code docs/rejoin.md} wants "one hash for each completed cached chunk in this area", and after a restart the
 * only place that content exists is the child's own world. So the client asks, and the child answers with the hash of
 * each chunk it could still produce; the client declares exactly those, through the exchange the real server already
 * answers. Nothing here reports state upward: {@code docs/rejoin.md} also says "Cached state is never uploaded to
 * replace the server's version", so a reply carries hashes only.
 *
 * <p>Both messages are bounded so one request cannot ask a child for a whole world: at most {@link #MAX_CHUNKS}
 * positions in one dimension, and a reply never carries more than it was asked for.
 */
public final class HashRelay {
	/** The most chunks one request or one reply may name. */
	public static final int MAX_CHUNKS = 64;
	public static final int MAX_DIMENSION_CHARS = 256;

	private HashRelay() {
	}

	/** One chunk the child may be able to produce: its key inside the message's dimension. */
	public record Ask(int x, int z) {
	}

	/** One chunk the child could produce, with the format-1 digest of the content it holds. */
	public record Held(int x, int z, byte[] digest) {
		public Held {
			if (digest == null || digest.length != RejoinPackets.HASH_BYTES) {
				throw new IllegalArgumentException("a held hash is exactly " + RejoinPackets.HASH_BYTES + " bytes");
			}
			digest = digest.clone();
		}

		@Override
		public byte[] digest() {
			return digest.clone();
		}
	}

	/** The client's question: what do you still hold of these chunks? */
	public record Request(Identifier dimension, List<Ask> chunks) implements CustomPacketPayload {
		public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "hash_request");
		public static final Type<Request> TYPE = new Type<>(ID);
		public static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.of(Request::encode,
			Request::decode);

		public Request {
			Objects.requireNonNull(dimension, "dimension");
			if (chunks == null || chunks.isEmpty() || chunks.size() > MAX_CHUNKS) {
				throw new IllegalArgumentException("invalid hash request count");
			}
			Set<ChunkPos> keys = new HashSet<>();
			for (Ask ask : chunks) {
				Objects.requireNonNull(ask, "ask");
				if (!keys.add(new ChunkPos(ask.x(), ask.z()))) {
					throw new IllegalArgumentException("duplicate hash request chunk");
				}
			}
			chunks = List.copyOf(chunks);
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}

		private static void encode(FriendlyByteBuf buf, Request value) {
			buf.writeUtf(value.dimension.toString(), MAX_DIMENSION_CHARS);
			buf.writeVarInt(value.chunks.size());
			for (Ask ask : value.chunks) {
				buf.writeVarInt(ask.x());
				buf.writeVarInt(ask.z());
			}
		}

		private static Request decode(FriendlyByteBuf buf) {
			Identifier dimension = parseDimension(buf.readUtf(MAX_DIMENSION_CHARS));
			int count = buf.readVarInt();
			if (count < 1 || count > MAX_CHUNKS || count * 2L > buf.readableBytes()) {
				throw new IllegalArgumentException("invalid hash request count");
			}
			var chunks = new ArrayList<Ask>(count);
			for (int index = 0; index < count; index++) chunks.add(new Ask(buf.readVarInt(), buf.readVarInt()));
			if (buf.isReadable()) throw new IllegalArgumentException("trailing hash request bytes");
			return new Request(dimension, chunks);
		}
	}

	/** The child's answer: the chunks it could still produce, and nothing about the ones it could not. */
	public record Reply(Identifier dimension, List<Held> chunks) implements CustomPacketPayload {
		public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "hash_reply");
		public static final Type<Reply> TYPE = new Type<>(ID);
		public static final StreamCodec<FriendlyByteBuf, Reply> CODEC = StreamCodec.of(Reply::encode, Reply::decode);

		public Reply {
			Objects.requireNonNull(dimension, "dimension");
			if (chunks == null || chunks.size() > MAX_CHUNKS) {
				throw new IllegalArgumentException("invalid hash reply count");
			}
			chunks = List.copyOf(chunks);
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}

		private static void encode(FriendlyByteBuf buf, Reply value) {
			buf.writeUtf(value.dimension.toString(), MAX_DIMENSION_CHARS);
			buf.writeVarInt(value.chunks.size());
			for (Held held : value.chunks) {
				buf.writeVarInt(held.x());
				buf.writeVarInt(held.z());
				buf.writeBytes(held.digest);
			}
		}

		private static Reply decode(FriendlyByteBuf buf) {
			Identifier dimension = parseDimension(buf.readUtf(MAX_DIMENSION_CHARS));
			int count = buf.readVarInt();
			if (count < 0 || count > MAX_CHUNKS || count * (RejoinPackets.HASH_BYTES + 2L) > buf.readableBytes()) {
				throw new IllegalArgumentException("invalid hash reply count");
			}
			var chunks = new ArrayList<Held>(count);
			for (int index = 0; index < count; index++) {
				int x = buf.readVarInt();
				int z = buf.readVarInt();
				byte[] digest = new byte[RejoinPackets.HASH_BYTES];
				buf.readBytes(digest);
				chunks.add(new Held(x, z, digest));
			}
			if (buf.isReadable()) throw new IllegalArgumentException("trailing hash reply bytes");
			return new Reply(dimension, chunks);
		}
	}

	private static Identifier parseDimension(String value) {
		Identifier parsed = Identifier.tryParse(value);
		if (parsed == null) throw new IllegalArgumentException("invalid hash relay dimension");
		return parsed;
	}
}
