package gladiatorsarius.coworld.common.protocol;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.UUID;

/**
 * One external action sent to the chunk's owner, and the owner's acknowledgement of what it applied, as designed in
 * docs/delta-sync.md.
 *
 * <p>The real server assigns the sequence per target chunk and keeps a cause ID stable across retries; the owner
 * applies in sequence at a tick boundary and acknowledges the last applied sequence. Both messages carry the same
 * scope - the target chunk, the owner session and the owner generation - so a delivery for a superseded owner, or an
 * acknowledgement from one, is recognisable without asking anybody.
 *
 * <p>The action itself travels as opaque bounded bytes, the way a completed cycle's records do: the caller supplies
 * the codec for the action kind it is sequencing, so this message does not commit the protocol to one kind of action
 * and does not decode a payload it was not given a codec for.
 */
public final class InputPackets {
	/** One action is one edit; anything larger is not an input this lane carries. */
	public static final int ACTION_LIMIT = 64 * 1024;
	public static final int MAX_DIMENSION_CHARS = 256;

	private InputPackets() {
	}

	/** The scope both messages carry: which chunk, owned by which session, at which generation. */
	public record Scope(Identifier dimension, int x, int z, UUID ownerSession, long generation) {
		public Scope {
			if (dimension == null || ownerSession == null) throw new IllegalArgumentException("incomplete input scope");
			if (generation < 0) throw new IllegalArgumentException("negative input generation");
		}
	}

	/** One action for one target, at the sequence the real server assigned. */
	public record Delivery(Scope scope, long sequence, UUID cause, byte[] action) implements CustomPacketPayload {
		public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "input_delivery");
		public static final Type<Delivery> TYPE = new Type<>(ID);
		public static final StreamCodec<FriendlyByteBuf, Delivery> CODEC = StreamCodec.of(
			Delivery::encode, Delivery::decode);

		public Delivery {
			if (scope == null || cause == null) throw new IllegalArgumentException("incomplete input delivery");
			if (sequence < 1) throw new IllegalArgumentException("invalid input sequence");
			if (action == null || action.length == 0 || action.length > ACTION_LIMIT) {
				throw new IllegalArgumentException("invalid input action size");
			}
			action = action.clone();
		}

		@Override
		public byte[] action() {
			return action.clone();
		}

		@Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

		private static void encode(FriendlyByteBuf buf, Delivery value) {
			writeScope(buf, value.scope);
			buf.writeVarLong(value.sequence);
			buf.writeUUID(value.cause);
			buf.writeByteArray(value.action);
		}

		private static Delivery decode(FriendlyByteBuf buf) {
			var scope = readScope(buf);
			long sequence = buf.readVarLong();
			UUID cause = buf.readUUID();
			int length = buf.readVarInt();
			if (length < 1 || length > ACTION_LIMIT) throw new IllegalArgumentException("invalid input action size");
			byte[] action = new byte[length];
			buf.readBytes(action);
			if (buf.isReadable()) throw new IllegalArgumentException("trailing input delivery bytes");
			return new Delivery(scope, sequence, cause, action);
		}
	}

	/**
	 * The bytes one delivery carries, counted from what was decoded rather than from a size any peer declared. The
	 * real server charges a session's transfer budget for the message it actually sends, and a decoded message no
	 * longer knows its envelope length; the count is the encoder's own field layout, so a re-encoded delivery cannot
	 * come out larger than this says.
	 */
	public static long accountedBytes(Delivery delivery) {
		java.util.Objects.requireNonNull(delivery, "delivery");
		var scope = delivery.scope();
		long bytes = utf8(scope.dimension().toString()) + 4L + 4L + 16L + varLong(scope.generation());
		bytes += varLong(delivery.sequence()) + 16L + varInt(delivery.action().length);
		return bytes + delivery.action().length;
	}

	private static long utf8(String value) {
		return 1L + value.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
	}

	/**
	 * The bytes a varint occupies: one for a value that fits in seven bits, five for a negative one, and the width of
	 * the value in groups of seven in between. Counted rather than shifted so there is no loop that a wrong value could
	 * keep running.
	 */
	private static long varInt(int value) {
		if (value < 0) return 5;
		return (63 - Long.numberOfLeadingZeros(value)) / 7 + 1;
	}

	/** The bytes a varlong occupies: ten for a negative value, otherwise the width of the value in groups of seven. */
	private static long varLong(long value) {
		if (value < 0) return 10;
		return (63 - Long.numberOfLeadingZeros(value)) / 7 + 1;
	}

	/** What the owner applied last on one target, so the real server can hold it to that floor. */
	public record Watermark(Scope scope, long lastAppliedSequence) implements CustomPacketPayload {
		public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "input_watermark");
		public static final Type<Watermark> TYPE = new Type<>(ID);
		public static final StreamCodec<FriendlyByteBuf, Watermark> CODEC = StreamCodec.of(
			Watermark::encode, Watermark::decode);

		public Watermark {
			if (scope == null) throw new IllegalArgumentException("incomplete input watermark");
			if (lastAppliedSequence < 0) throw new IllegalArgumentException("negative applied sequence");
		}

		@Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

		private static void encode(FriendlyByteBuf buf, Watermark value) {
			writeScope(buf, value.scope);
			buf.writeVarLong(value.lastAppliedSequence);
		}

		private static Watermark decode(FriendlyByteBuf buf) {
			var scope = readScope(buf);
			long applied = buf.readVarLong();
			if (buf.isReadable()) throw new IllegalArgumentException("trailing input watermark bytes");
			return new Watermark(scope, applied);
		}
	}

	/**
	 * The first action kind: one block becomes another state. The state travels as its canonical string, so it means
	 * the same thing on both sides of a revision change and an unknown state is refused rather than defaulted.
	 */
	public record BlockUpdate(int x, int y, int z, String state) {
		public static final int MAX_STATE_CHARS = 256;
		public static final StreamCodec<FriendlyByteBuf, BlockUpdate> CODEC = StreamCodec.of(
			BlockUpdate::encode, BlockUpdate::decode);

		public BlockUpdate {
			if (state == null || state.isEmpty() || state.length() > MAX_STATE_CHARS) {
				throw new IllegalArgumentException("invalid block update state");
			}
		}

		private static void encode(FriendlyByteBuf buf, BlockUpdate value) {
			buf.writeInt(value.x);
			buf.writeInt(value.y);
			buf.writeInt(value.z);
			buf.writeUtf(value.state, MAX_STATE_CHARS);
		}

		private static BlockUpdate decode(FriendlyByteBuf buf) {
			var update = new BlockUpdate(buf.readInt(), buf.readInt(), buf.readInt(), buf.readUtf(MAX_STATE_CHARS));
			if (buf.isReadable()) throw new IllegalArgumentException("trailing block update bytes");
			return update;
		}

		/**
		 * The state this update names, parsed against the block registry. An unknown block, property or value is an
		 * exception, so a receiver never applies a default state in place of one it did not understand.
		 */
		public net.minecraft.world.level.block.state.BlockState parseState(
				net.minecraft.core.HolderLookup<net.minecraft.world.level.block.Block> blocks) {
			try {
				return net.minecraft.commands.arguments.blocks.BlockStateParser
					.parseForBlock(blocks, state, false).blockState();
			} catch (com.mojang.brigadier.exceptions.CommandSyntaxException unknown) {
				throw new IllegalArgumentException("unknown block state: " + state, unknown);
			}
		}
	}

	private static void writeScope(FriendlyByteBuf buf, Scope scope) {
		buf.writeUtf(scope.dimension.toString(), MAX_DIMENSION_CHARS);
		buf.writeInt(scope.x);
		buf.writeInt(scope.z);
		buf.writeUUID(scope.ownerSession);
		buf.writeVarLong(scope.generation);
	}

	private static Scope readScope(FriendlyByteBuf buf) {
		return new Scope(Identifier.parse(buf.readUtf(MAX_DIMENSION_CHARS)), buf.readInt(), buf.readInt(),
			buf.readUUID(), buf.readVarLong());
	}
}
