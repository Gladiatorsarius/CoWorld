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
 * after applying the final authoritative player state through N." So one message is one player, one completed tick,
 * one position and the state that goes with it, and it names the destination and the generation it was transferred to
 * so an install can be matched to the ticket that produced it.
 *
 * <p>What it carries is what the doc lists as the player's current state: "position, rotation, velocity, health,
 * inventory, and effects". The inventory is not in this format yet, deliberately: an item stack is its item and its
 * component data, and a format that carries a partial stack could duplicate or lose items. It goes in as its own
 * bounded field once the component encoding is decided, and until then this message cannot be installed anywhere - it
 * is a format and its tests, not a path that moves a player.
 */
public final class PlayerStatePackets {
	/** The most effects one transfer may carry; a player has at most a few dozen. */
	public static final int MAX_EFFECTS = 64;
	public static final int MAX_IDENTIFIER_CHARS = 256;
	/** The most a position or velocity component may be: far outside any world, inside a double's own range. */
	private static final double MAX_COORDINATE = 3.0e7;

	private PlayerStatePackets() {
	}

	/** One active effect: what it is, how strong, and how long it has left in ticks. */
	public record Effect(Identifier id, int amplifier, int durationTicks) {
		public Effect {
			Objects.requireNonNull(id, "effect id");
			if (amplifier < 0 || durationTicks < 0) throw new IllegalArgumentException("negative effect state");
		}
	}

	/**
	 * One player's complete final state at one completed tick, addressed to the destination owner.
	 *
	 * @param playerId the player this state belongs to
	 * @param sessionId the destination session the state is sent to, so a receiver can only install its own
	 * @param completedTick the last tick this state includes; the destination's first tick is the next one
	 * @param destinationGeneration the owner generation the state is transferred to, which is the ticket's own
	 * @param teleport whether a teleport rather than a continuous crossing produced this state
	 */
	public record Transfer(UUID playerId, UUID sessionId, long completedTick, Identifier dimension, double x, double y,
						   double z, float yaw, float pitch, double velocityX, double velocityY, double velocityZ,
						   float health, List<Effect> effects, long destinationGeneration, boolean teleport)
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
			checkCoordinate(x);
			checkCoordinate(y);
			checkCoordinate(z);
			checkCoordinate(velocityX);
			checkCoordinate(velocityY);
			checkCoordinate(velocityZ);
			if (!Float.isFinite(yaw) || !Float.isFinite(pitch)) {
				throw new IllegalArgumentException("player state rotation is not finite");
			}
			if (!Float.isFinite(health) || health < 0) {
				throw new IllegalArgumentException("player state health is not a valid amount");
			}
			if (effects == null || effects.size() > MAX_EFFECTS) {
				throw new IllegalArgumentException("invalid player state effect count");
			}
			effects = List.copyOf(effects);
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
			buf.writeDouble(value.x);
			buf.writeDouble(value.y);
			buf.writeDouble(value.z);
			buf.writeFloat(value.yaw);
			buf.writeFloat(value.pitch);
			buf.writeDouble(value.velocityX);
			buf.writeDouble(value.velocityY);
			buf.writeDouble(value.velocityZ);
			buf.writeFloat(value.health);
			buf.writeVarInt(value.effects.size());
			for (Effect effect : value.effects) {
				buf.writeUtf(effect.id().toString(), MAX_IDENTIFIER_CHARS);
				buf.writeVarInt(effect.amplifier());
				buf.writeVarInt(effect.durationTicks());
			}
			buf.writeVarLong(value.destinationGeneration);
			buf.writeBoolean(value.teleport);
		}

		private static Transfer decode(FriendlyByteBuf buf) {
			UUID player = buf.readUUID();
			UUID session = buf.readUUID();
			long completedTick = buf.readVarLong();
			Identifier dimension = identifier(buf.readUtf(MAX_IDENTIFIER_CHARS));
			double x = buf.readDouble();
			double y = buf.readDouble();
			double z = buf.readDouble();
			float yaw = buf.readFloat();
			float pitch = buf.readFloat();
			double velocityX = buf.readDouble();
			double velocityY = buf.readDouble();
			double velocityZ = buf.readDouble();
			float health = buf.readFloat();
			int count = buf.readVarInt();
			if (count < 0 || count > MAX_EFFECTS) throw new IllegalArgumentException("invalid effect count");
			var effects = new ArrayList<Effect>(count);
			for (int index = 0; index < count; index++) {
				effects.add(new Effect(identifier(buf.readUtf(MAX_IDENTIFIER_CHARS)), buf.readVarInt(),
					buf.readVarInt()));
			}
			long generation = buf.readVarLong();
			boolean teleport = buf.readBoolean();
			if (buf.isReadable()) throw new IllegalArgumentException("trailing player state bytes");
			return new Transfer(player, session, completedTick, dimension, x, y, z, yaw, pitch, velocityX,
				velocityY, velocityZ, health, effects, generation, teleport);
		}
	}

	private static Identifier identifier(String value) {
		Identifier parsed = Identifier.tryParse(value);
		if (parsed == null) throw new IllegalArgumentException("invalid player state identifier");
		return parsed;
	}

	private static void checkCoordinate(double value) {
		if (!Double.isFinite(value) || Math.abs(value) > MAX_COORDINATE) {
			throw new IllegalArgumentException("player state coordinate outside any world");
		}
	}
}
