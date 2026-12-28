package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.common.protocol.PlayerStatePackets;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.level.ServerPlayer;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.LongSupplier;

/**
 * A real player's state, read whole and sent down to the child that has to simulate them.
 *
 * <p>{@code docs/player-border-handover.md} line 17: the state moves whole or the transfer is refused. The state read
 * here is the same one a handover uses - vanilla's own player save plus the cursor stack - and it goes down the
 * player's own connection, where their client relays it into the child's link.
 *
 * <p>A player who is not here to read produces no transfer rather than an empty one: a child told to simulate a player
 * whose state never arrived has nothing to simulate.
 *
 * <p>Server thread only.
 */
public final class ServerPlayerStateTransfer implements PlayerBorderFreezes.Transfers {
	/** Where a player comes from. */
	public interface Players {
		Optional<ServerPlayer> player(UUID playerId);
	}

	private final Players players;
	private final LongSupplier tick;

	public ServerPlayerStateTransfer(Players players, LongSupplier tick) {
		this.players = Objects.requireNonNull(players, "players");
		this.tick = Objects.requireNonNull(tick, "tick");
	}

	@Override
	public Optional<PlayerStatePackets.Transfer> stateFor(UUID playerId, UUID sessionId, long destinationGeneration) {
		Objects.requireNonNull(playerId, "playerId");
		Objects.requireNonNull(sessionId, "sessionId");
		Optional<ServerPlayer> player = players.player(playerId);
		if (player.isEmpty()) return Optional.empty();
		ServerPlayer here = player.get();
		PlayerStateRead.State state;
		try {
			state = new ServerPlayerTarget(here).state();
		} catch (RuntimeException unreadable) {
			// A state this server cannot read is not one to freeze a player for: nobody could publish them.
			return Optional.empty();
		}
		return Optional.of(new PlayerStatePackets.Transfer(playerId, sessionId, tick.getAsLong(),
			here.level().dimension().identifier(), state.velocityX(), state.velocityY(), state.velocityZ(),
			destinationGeneration, false, write(state.savedData()), write(state.cursorStack())));
	}

	@Override
	public void send(UUID playerId, PlayerStatePackets.Transfer transfer) {
		Objects.requireNonNull(playerId, "playerId");
		Objects.requireNonNull(transfer, "transfer");
		players.player(playerId).ifPresent(here -> ServerPlayNetworking.send(here, transfer));
	}

	private static byte[] write(CompoundTag tag) {
		var bytes = new ByteArrayOutputStream();
		try (var out = new DataOutputStream(bytes)) {
			NbtIo.write(tag, out);
		} catch (IOException impossible) {
			throw new IllegalStateException(impossible);
		}
		return bytes.toByteArray();
	}
}
