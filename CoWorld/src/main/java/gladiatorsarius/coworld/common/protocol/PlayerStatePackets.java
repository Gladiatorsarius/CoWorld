package gladiatorsarius.coworld.common.protocol;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * The complete final state of one player at a transfer boundary, as {@code docs/player-border-handover.md} describes it.
 *
 * <p>The doc fixes both boundaries this carries. "A teleport is a synchronization point, not a predictable continuous
 * crossing. Send the destination owner the complete final player state at the teleport boundary, including the
 * destination position and relevant dimension. Authority changes at the next tick boundary only after that state is
 * installed." And for a crossing: "The current owner finishes tick N, including the movement that places the player in
 * the destination chunk. It remains the sole player authority for that complete tick. The destination begins with N+1
 * after applying the final authoritative player state through N."
 *
 * <p>What "complete" means is fixed by the doc too: "The complete player state a transfer carries is the player's own
 * saved data, which is what vanilla writes for that player and so covers inventory, experience, food and saturation,
 * the selected slot, the ender chest and everything else it saves, plus what that data omits and a transfer needs: at
 * least the cursor stack and the velocity." So this message carries that saved data whole, as the bytes vanilla's own
 * save writes, and the cursor stack beside it because vanilla does not save the stack a player carries on the cursor.
 * Position, rotation, velocity, health, experience, food and the inventory are inside the saved data; the header only
 * adds what a receiver needs before it parses any of it - who, which session, which tick, which dimension and which
 * owner generation, so an install can be matched to the ticket that produced it.
 *
 * <p>"A transfer is whole or it is refused." Nothing here sends part of a player: the saved data is one value, the
 * cursor stack is one value, and a caller that cannot encode either has nothing to send. Both are bounded, so a
 * message cannot grow past what one payload carries.
 *
 * <p>It is registered as a payload, sent down when a player is frozen for a child, sent back up when that child hands
 * them home, and installed through {@code PlayerStateInstall}. A transfer is only installed if this server sent it,
 * for the session the player is frozen for.
 */
public final class PlayerStatePackets {
	public static final int MAX_IDENTIFIER_CHARS = 256;
	/**
	 * The most the whole transfer may be: one link frame, because one frame is what carries it.
	 *
	 * <p>The two field caps below are chosen so that a state at both of them at once is still a state the link can
	 * frame. Sized independently they would not be: the relay refuses a payload larger than a frame, and that refusal
	 * is the same one an unknown payload gets, so a state that only broke the size rule would look like a broken
	 * message. A player's real save is far smaller than either cap.
	 */
	public static final int MAX_TOTAL_BYTES = SubServerLink.MAX_FRAME_BYTES - 512;
	/** What the network layer must be willing to carry for this payload: one frame's worth. */
	public static final int TRANSFER_PAYLOAD_LIMIT = SubServerLink.MAX_FRAME_BYTES;
	/** The most the cursor stack's encoded form may be: one stack with its components. */
	public static final int MAX_CURSOR_BYTES = 256 * 1024;
	/** The most a player's saved data may be: what is left of a frame once the cursor stack is accounted for. */
	public static final int MAX_SAVED_DATA_BYTES = MAX_TOTAL_BYTES - MAX_CURSOR_BYTES;
	/** The most a velocity component may be: far beyond any movement a player can have, inside a double's range. */
	public static final double MAX_VELOCITY = 3.0e7;

	private PlayerStatePackets() {
	}

	/**
	 * One player's complete final state at one completed tick, addressed to the destination owner.
	 *
	 * @param playerId the player this state belongs to
	 * @param sessionId the destination session the state is sent to, so a receiver can only install its own
	 * @param completedTick the last tick this state includes; the destination's first tick is the next one
	 * @param dimension the dimension the player is in at that boundary
	 * @param velocityX the player's horizontal velocity in blocks per tick, which the doc names explicitly
	 * @param velocityY the player's vertical velocity in blocks per tick
	 * @param velocityZ the player's second horizontal velocity in blocks per tick
	 * @param destinationGeneration the owner generation the state is transferred to, which is the ticket's own
	 * @param teleport whether a teleport rather than a continuous crossing produced this state
	 * @param savedData the player's own saved data as vanilla's save writes it, whole
	 * @param cursorStack the stack on the player's cursor, which that saved data does not contain
	 */
	public record Transfer(UUID playerId, UUID sessionId, long completedTick, Identifier dimension, double velocityX,
						   double velocityY, double velocityZ, long destinationGeneration, boolean teleport,
						   byte[] savedData, byte[] cursorStack)
		implements CustomPacketPayload {
		public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "player_state_transfer");
		public static final Type<Transfer> TYPE = new Type<>(ID);
		public static final StreamCodec<FriendlyByteBuf, Transfer> CODEC =
			StreamCodec.of(Transfer::encode, Transfer::decode);

		public Transfer {
			if (playerId == null || sessionId == null || dimension == null) {
				throw new IllegalArgumentException("incomplete player state");
			}
			if (completedTick < 0 || destinationGeneration < 0) {
				throw new IllegalArgumentException("negative player state tick or generation");
			}
			checkVelocity(velocityX);
			checkVelocity(velocityY);
			checkVelocity(velocityZ);
			if (savedData == null || savedData.length == 0 || savedData.length > MAX_SAVED_DATA_BYTES) {
				throw new IllegalArgumentException("invalid player saved data size");
			}
			if (cursorStack == null || cursorStack.length > MAX_CURSOR_BYTES) {
				throw new IllegalArgumentException("invalid cursor stack size");
			}
			savedData = savedData.clone();
			cursorStack = cursorStack.clone();
		}

		@Override
		public byte[] savedData() {
			return savedData.clone();
		}

		@Override
		public byte[] cursorStack() {
			return cursorStack.clone();
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}

		private static void encode(FriendlyByteBuf buf, Transfer value) {
			buf.writeUUID(value.playerId);
			buf.writeUUID(value.sessionId);
			buf.writeVarLong(value.completedTick);
			buf.writeUtf(value.dimension.toString(), MAX_IDENTIFIER_CHARS);
			buf.writeDouble(value.velocityX);
			buf.writeDouble(value.velocityY);
			buf.writeDouble(value.velocityZ);
			buf.writeVarLong(value.destinationGeneration);
			buf.writeBoolean(value.teleport);
			buf.writeVarInt(value.savedData.length);
			buf.writeBytes(value.savedData);
			buf.writeVarInt(value.cursorStack.length);
			buf.writeBytes(value.cursorStack);
		}

		private static Transfer decode(FriendlyByteBuf buf) {
			UUID player = buf.readUUID();
			UUID session = buf.readUUID();
			long completedTick = buf.readVarLong();
			Identifier dimension = identifier(buf.readUtf(MAX_IDENTIFIER_CHARS));
			double velocityX = buf.readDouble();
			double velocityY = buf.readDouble();
			double velocityZ = buf.readDouble();
			long generation = buf.readVarLong();
			boolean teleport = buf.readBoolean();
			byte[] savedData = bytes(buf, MAX_SAVED_DATA_BYTES, 1);
			byte[] cursorStack = bytes(buf, MAX_CURSOR_BYTES, 0);
			if (buf.isReadable()) throw new IllegalArgumentException("trailing player state bytes");
			return new Transfer(player, session, completedTick, dimension, velocityX, velocityY, velocityZ,
				generation, teleport, savedData, cursorStack);
		}
	}

	/** A length-prefixed byte field, refused when the length it declares cannot be in this message. */
	private static byte[] bytes(FriendlyByteBuf buf, int max, int min) {
		int length = buf.readVarInt();
		if (length < min || length > max || length > buf.readableBytes()) {
			throw new IllegalArgumentException("invalid player state field size");
		}
		byte[] value = new byte[length];
		buf.readBytes(value);
		return value;
	}

	/** A velocity outside any world is not a velocity a player had, and a non-finite one is not a number. */
	private static void checkVelocity(double velocity) {
		if (!Double.isFinite(velocity) || Math.abs(velocity) > MAX_VELOCITY) {
			throw new IllegalArgumentException("player state velocity outside any world");
		}
	}

	private static Identifier identifier(String value) {
		Identifier parsed = Identifier.tryParse(value);
		if (parsed == null) throw new IllegalArgumentException("invalid player state identifier");
		return parsed;
	}

}
