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

	/** One transfer this server sent: the session it belonged to and the generation it carried. */
	private record Sent(UUID sessionId, long destinationGeneration) {
	}

	private final Players players;
	private final LongSupplier tick;
	/**
	 * What this server has sent, per player.
	 *
	 * <p>A transfer arriving from a client is not evidence that this server ever produced one. A modded client can
	 * send a Transfer of its own at any time, with any state it likes; the only transfer that may install is one this
	 * server built, for this player, for this session and this generation. One record per player, so it is bounded by
	 * how many players a server has.
	 */
	private final java.util.Map<UUID, Sent> sent = new java.util.HashMap<>();
	/** The session each player's child was last asked to stop for, so a lift knows whether it still has to ask. */
	private final java.util.Map<UUID, UUID> released = new java.util.HashMap<>();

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
		try {
			PlayerStateRead.State state = new ServerPlayerTarget(here).state();
			// The construction is inside the same guard as the read: a state that reads but does not fit the payload -
			// a save over the size the format allows - throws here, and that throw would otherwise leave the caller's
			// tick. A state that cannot be sent is a crossing that changes nothing, not a crash.
			return Optional.of(new PlayerStatePackets.Transfer(playerId, sessionId, tick.getAsLong(),
				here.level().dimension().identifier(), state.velocityX(), state.velocityY(), state.velocityZ(),
				destinationGeneration, false, write(state.savedData()), write(state.cursorStack())));
		} catch (RuntimeException unreadable) {
			// A state this server cannot read, or cannot frame, is not one to freeze a player for: nobody could
			// publish them.
			return Optional.empty();
		}
	}

	@Override
	public void send(UUID playerId, PlayerStatePackets.Transfer transfer) {
		Objects.requireNonNull(playerId, "playerId");
		Objects.requireNonNull(transfer, "transfer");
		record(playerId, transfer);
		players.player(playerId).ifPresent(here -> ServerPlayNetworking.send(here, transfer));
	}

	@Override
	public void release(UUID playerId, UUID sessionId) {
		Objects.requireNonNull(playerId, "playerId");
		Objects.requireNonNull(sessionId, "sessionId");
		// Recorded before it is written: the caller is asking the child to stop, and the lift that follows a returned
		// state must not ask again. A send that throws still leaves the ask on the record, which is the same decision
		// the caller made.
		released.put(playerId, sessionId);
		players.player(playerId).ifPresent(here -> ServerPlayNetworking.send(here,
			new gladiatorsarius.coworld.common.protocol.PlayerRelease(sessionId, playerId)));
	}

	/** Forget the ask, because the freeze it belonged to has ended. */
	public void forgetRelease(UUID playerId) {
		released.remove(Objects.requireNonNull(playerId, "playerId"));
	}

	/**
	 * Whether this server asked this player's child to stop for this session.
	 *
	 * <p>The difference between "the child handed the player back" and "a state arrived that looks like the one the
	 * child would send": both lift the freeze, but only the first is a child that has already stopped.
	 */
	public boolean released(UUID playerId, UUID sessionId) {
		Objects.requireNonNull(playerId, "playerId");
		Objects.requireNonNull(sessionId, "sessionId");
		return sessionId.equals(released.get(playerId));
	}

	/**
	 * Record that this transfer left for this player, without writing to a connection.
	 *
	 * <p>{@link #send} records and then writes, so this is the same record split out for a caller that has no
	 * connection to write to - a game test driving the round trip through the real ownership check, rather than
	 * bypassing it with a predicate that says yes. Nothing else should call it: a record that no transfer went with
	 * would let a client install a state this server never produced, which is the whole point of the record.
	 */
	public void record(UUID playerId, PlayerStatePackets.Transfer transfer) {
		Objects.requireNonNull(playerId, "playerId");
		Objects.requireNonNull(transfer, "transfer");
		sent.put(playerId, new Sent(transfer.sessionId(), transfer.destinationGeneration()));
	}

	/**
	 * Whether this server sent exactly this transfer for this player.
	 *
	 * <p>Compared on the session and the generation the server recorded, not on anything the message carries: a
	 * transfer that names the right player and the right session but a state the server never produced is still not
	 * this server's transfer.
	 */
	public boolean wasSent(PlayerStatePackets.Transfer transfer) {
		Objects.requireNonNull(transfer, "transfer");
		Sent recorded = sent.get(transfer.playerId());
		if (recorded == null || !recorded.sessionId().equals(transfer.sessionId())) return false;
		// Two generations are this server's own transfer coming back: the one it sent, and the one the child sends
		// home with the state it simulated, which is that generation plus one so the install moves the player
		// forward. Anything else was not produced from a transfer this server sent.
		long generation = transfer.destinationGeneration();
		return generation == recorded.destinationGeneration()
			|| generation == recorded.destinationGeneration() + 1;
	}

	/** Forget what was sent for this player, so a freeze that ends does not leave a record behind. */
	public void forget(UUID playerId) {
		sent.remove(Objects.requireNonNull(playerId, "playerId"));
		released.remove(Objects.requireNonNull(playerId, "playerId"));
	}

	static byte[] write(CompoundTag tag) {
		var bytes = new ByteArrayOutputStream();
		try (var out = new DataOutputStream(bytes)) {
			NbtIo.write(tag, out);
		} catch (IOException impossible) {
			throw new IllegalStateException(impossible);
		}
		return bytes.toByteArray();
	}
}
