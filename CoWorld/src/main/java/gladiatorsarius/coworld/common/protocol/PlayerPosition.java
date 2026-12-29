package gladiatorsarius.coworld.common.protocol;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.Objects;
import java.util.UUID;

/**
 * Where a frozen player is, according to the child simulating them.
 *
 * <p>{@code docs/player-border-handover.md} line 15: "Both sides receive the same player inputs and current player
 * state, including position, rotation, velocity, health, inventory, and effects." Input travels one way; this is the
 * other half while a player is frozen, so their client is shown where the child actually has them instead of the
 * position this server stopped updating.
 *
 * <p>It carries one tick's worth of movement and nothing else: no inventory, no health, no effects. Those come home
 * whole with the state transfer, which is the only thing that moves authority. A message that is not for the session's
 * own frozen player is refused by the receiver, and a non-finite value is not a position a player had, so it is refused
 * rather than clamped. The tick is what makes a late message stale rather than applied: newest wins, and an older tick
 * is dropped, never queued.
 */
public record PlayerPosition(UUID sessionId, UUID playerId, long tick, double x, double y, double z, double velocityX,
							 double velocityY, double velocityZ, float yaw, float pitch, boolean onGround)
	implements CustomPacketPayload {
	public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "player_position");
	public static final Type<PlayerPosition> TYPE = new Type<>(ID);
	public static final StreamCodec<FriendlyByteBuf, PlayerPosition> CODEC = StreamCodec.of(PlayerPosition::encode,
		PlayerPosition::decode);
	/** No world extends past this, so a coordinate beyond it is not a coordinate. */
	public static final double MAX_COORDINATE = 30_000_000.0;
	/** A per-tick speed beyond this is not movement a player had; it is a value to refuse, not to clamp. */
	public static final double MAX_SPEED = 1_000.0;
	/** A rotation beyond this is not a rotation: yaw wraps within a turn and pitch cannot leave the vertical. */
	public static final float MAX_YAW = 360.0f;
	public static final float MAX_PITCH = 90.0f;

	public PlayerPosition {
		Objects.requireNonNull(sessionId, "sessionId");
		Objects.requireNonNull(playerId, "playerId");
		if (tick < 0) throw new IllegalArgumentException("negative position tick");
		if (!within(x) || !within(y) || !within(z)) {
			throw new IllegalArgumentException("player position outside any world");
		}
		if (!Float.isFinite(yaw) || Math.abs(yaw) > MAX_YAW) {
			throw new IllegalArgumentException("player position yaw outside any world");
		}
		if (!Float.isFinite(pitch) || Math.abs(pitch) > MAX_PITCH) {
			throw new IllegalArgumentException("player position pitch outside any world");
		}
		if (!speed(velocityX) || !speed(velocityY) || !speed(velocityZ)) {
			throw new IllegalArgumentException("player velocity outside any world");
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

	private static boolean within(double coordinate) {
		return Double.isFinite(coordinate) && Math.abs(coordinate) <= MAX_COORDINATE;
	}

	private static boolean speed(double velocity) {
		return Double.isFinite(velocity) && Math.abs(velocity) <= MAX_SPEED;
	}

	private static void encode(FriendlyByteBuf buf, PlayerPosition value) {
		buf.writeUUID(value.sessionId);
		buf.writeUUID(value.playerId);
		buf.writeVarLong(value.tick);
		buf.writeDouble(value.x);
		buf.writeDouble(value.y);
		buf.writeDouble(value.z);
		buf.writeDouble(value.velocityX);
		buf.writeDouble(value.velocityY);
		buf.writeDouble(value.velocityZ);
		buf.writeFloat(value.yaw);
		buf.writeFloat(value.pitch);
		buf.writeBoolean(value.onGround);
	}

	private static PlayerPosition decode(FriendlyByteBuf buf) {
		UUID session = buf.readUUID();
		UUID player = buf.readUUID();
		long tick = buf.readVarLong();
		double x = buf.readDouble();
		double y = buf.readDouble();
		double z = buf.readDouble();
		double velocityX = buf.readDouble();
		double velocityY = buf.readDouble();
		double velocityZ = buf.readDouble();
		float yaw = buf.readFloat();
		float pitch = buf.readFloat();
		boolean onGround = buf.readBoolean();
		if (buf.isReadable()) throw new IllegalArgumentException("trailing player position bytes");
		return new PlayerPosition(session, player, tick, x, y, z, velocityX, velocityY, velocityZ, yaw, pitch,
			onGround);
	}
}
