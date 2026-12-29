package gladiatorsarius.coworld.common.protocol;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.Objects;
import java.util.UUID;

/**
 * Tells a child that it no longer simulates a player.
 *
 * <p>{@code docs/player-border-handover.md}: only the current owner publishes authoritative results, and authority
 * comes home when the state does. Once the real server has the player's state back and publishes them again, the child
 * must stop: a child that keeps simulating a player the real server has taken back is a second authority over the same
 * player, and it would keep a player registered in its own level that nobody asked it to tick.
 *
 * <p>It names the session as well as the player, so a child that has moved on to another session cannot be told to
 * stop simulating somebody on the strength of a message meant for its predecessor.
 */
public record PlayerRelease(UUID sessionId, UUID playerId) implements CustomPacketPayload {
	public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "player_release");
	public static final Type<PlayerRelease> TYPE = new Type<>(ID);
	public static final StreamCodec<FriendlyByteBuf, PlayerRelease> CODEC =
		StreamCodec.of(PlayerRelease::encode, PlayerRelease::decode);

	public PlayerRelease {
		Objects.requireNonNull(sessionId, "sessionId");
		Objects.requireNonNull(playerId, "playerId");
	}

	/** Whether this message is about that session's own player, which is the only one a child may act on. */
	public boolean forPlayer(UUID session, UUID player) {
		return sessionId.equals(session) && playerId.equals(player);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	private static void encode(FriendlyByteBuf buf, PlayerRelease value) {
		buf.writeUUID(value.sessionId);
		buf.writeUUID(value.playerId);
	}

	private static PlayerRelease decode(FriendlyByteBuf buf) {
		UUID session = buf.readUUID();
		UUID player = buf.readUUID();
		if (buf.isReadable()) throw new IllegalArgumentException("trailing player release bytes");
		return new PlayerRelease(session, player);
	}
}
