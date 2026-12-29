package gladiatorsarius.coworld.common.protocol;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Input;

import java.util.Objects;
import java.util.UUID;

/**
 * One player's input for one tick, on its way to the side that simulates them.
 *
 * <p>{@code docs/player-border-handover.md} line 15: "Both sides receive the same player inputs and current player
 * state, including position, rotation, velocity, health, inventory, and effects." While a player stands in a
 * child-owned chunk the child is their authoritative simulator, so the input has to reach it - and the input the child
 * has today carries block edits, not movement.
 *
 * <p>The keys are the game's own {@link Input} record rather than a set of booleans of our own, so what crosses the
 * link is exactly what the client reported and exactly what a server applies. Yaw and pitch travel with it because a
 * movement direction is meaningless without the facing it was taken in.
 *
 * <p>Everything is bounded and a message that is not is refused rather than clamped: a non-finite or out-of-range
 * rotation is not a rotation a player had, and a negative tick is not a tick. A message names the session and the
 * player it belongs to, so the receiving side can refuse one that is not for its own player.
 */
public record PlayerInput(UUID sessionId, UUID playerId, long tick, Input keys, float yaw, float pitch)
	implements CustomPacketPayload {
	public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "player_input");
	public static final Type<PlayerInput> TYPE = new Type<>(ID);
	public static final StreamCodec<FriendlyByteBuf, PlayerInput> CODEC = StreamCodec.of(PlayerInput::encode,
		PlayerInput::decode);
	/** A rotation beyond this is not a rotation: yaw wraps within a turn and pitch cannot leave the vertical. */
	public static final float MAX_YAW = 360.0f;
	public static final float MAX_PITCH = 90.0f;

	public PlayerInput {
		Objects.requireNonNull(sessionId, "sessionId");
		Objects.requireNonNull(playerId, "playerId");
		Objects.requireNonNull(keys, "keys");
		if (tick < 0) throw new IllegalArgumentException("negative input tick");
		if (!Float.isFinite(yaw) || Math.abs(yaw) > MAX_YAW) {
			throw new IllegalArgumentException("player input yaw outside any world");
		}
		if (!Float.isFinite(pitch) || Math.abs(pitch) > MAX_PITCH) {
			throw new IllegalArgumentException("player input pitch outside any world");
		}
	}

	/** Whether this message is for that session's own player, which is the only one a receiver may apply it to. */
	public boolean forPlayer(UUID session, UUID player) {
		return sessionId.equals(session) && playerId.equals(player);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	private static void encode(FriendlyByteBuf buf, PlayerInput value) {
		buf.writeUUID(value.sessionId);
		buf.writeUUID(value.playerId);
		buf.writeVarLong(value.tick);
		Input.STREAM_CODEC.encode(buf, value.keys);
		buf.writeFloat(value.yaw);
		buf.writeFloat(value.pitch);
	}

	private static PlayerInput decode(FriendlyByteBuf buf) {
		UUID session = buf.readUUID();
		UUID player = buf.readUUID();
		long tick = buf.readVarLong();
		Input keys = Input.STREAM_CODEC.decode(buf);
		float yaw = buf.readFloat();
		float pitch = buf.readFloat();
		if (buf.isReadable()) throw new IllegalArgumentException("trailing player input bytes");
		return new PlayerInput(session, player, tick, keys, yaw, pitch);
	}
}
