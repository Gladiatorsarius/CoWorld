package gladiatorsarius.coworld.server.playerborder;

import com.mojang.authlib.GameProfile;
import gladiatorsarius.coworld.common.protocol.PlayerStatePackets;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.Objects;
import java.util.Optional;

/**
 * A player a child simulates for someone who is not connected to it.
 *
 * <p>{@code docs/player-border-handover.md}: "A player's authoritative simulator is the owner of the chunk containing
 * their position", and "Both sides receive the same player inputs and current player state". While a player stands in
 * a child-owned chunk the child is that simulator, so it needs a player of its own - not a connection, just the entity
 * and its state.
 *
 * <p>The player is built directly on the child's level with a connection that goes nowhere: vanilla's own constructor
 * leaves the connection field empty, and a player without one cannot be ticked - {@code ServerPlayer.tick} reads it on
 * its first line, and the level's chunk tracking sends to it. The stub is an embedded channel with no peer, so every
 * packet written to it is discarded and nothing here creates a socket, a listener or a login. It starts as exactly the state
 * the transfer carries, through the same whole-or-refuse read and the same apply that the real server uses, so a
 * transfer that does not read produces no player at all rather than a half-built one.
 *
 * <p>A child creates one when the real server freezes a player for it, and the child's tick then simulates it through
 * {@link #simulate}. The freeze is what makes that safe: a simulated player with no freeze would be a second authority
 * over the same inventory.
 *
 * <p>Server thread only.
 */
public final class ChildSidePlayer {
	/** The name a child's copy carries; it is never shown, and it is not the player's own profile name. */
	private static final String NAME = "coworld-simulated";

	private ChildSidePlayer() {
	}

	/**
	 * Run one tick of the player's own simulation.
	 *
	 * <p>Vanilla splits a server player's tick in two: the level ticks the entity ({@code commonTick} and
	 * {@code ServerPlayer.tick}), and the player's connection ticks the player's simulation - its movement, its
	 * interaction with the world - by calling {@code ServerPlayer.doTick} from
	 * {@code ServerGamePacketListenerImpl.tickPlayer}. A player a child simulates has a connection that goes nowhere, so
	 * nothing ever calls that second half: without this the player is ticked, its input is applied, and it stands still.
	 *
	 * <p>So the child's tick calls this once per tick, next to the level's tick of the same player, and the pair is
	 * exactly what a connected player gets.
	 *
	 * <p>Server thread only.
	 */
	public static void simulate(ServerPlayer player) {
		Objects.requireNonNull(player, "player");
		player.doTick();
	}

	/**
	 * The player this transfer describes, on this level, holding exactly the state the transfer carries.
	 *
	 * @return the player, or empty when the transfer does not read or cannot be applied, in which case no player was
	 * 	created
	 */
	public static Optional<ServerPlayer> spawn(ServerLevel level, PlayerStatePackets.Transfer transfer) {
		Objects.requireNonNull(level, "level");
		Objects.requireNonNull(transfer, "transfer");
		PlayerStateRead.State state;
		try {
			state = PlayerStateRead.read(transfer);
		} catch (IllegalArgumentException unreadable) {
			return Optional.empty();
		}
		var player = new ServerPlayer(level.getServer(), level, new GameProfile(transfer.playerId(), NAME),
			ClientInformation.createDefault());
		try {
			new ServerPlayerTarget(player).restore(state);
		} catch (RuntimeException unappliable) {
			return Optional.empty();
		}
		// A connection that goes nowhere. The player has to have one: ServerPlayer.tick dereferences it on its first
		// line, and the level's chunk tracking sends to it as soon as anything is added in a chunk the player is
		// watching - so a connection-less player either cannot be ticked at all or takes the world tick down with a
		// null dereference. This one is an embedded channel with no peer: every packet written to it is discarded.
		var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
		((gladiatorsarius.coworld.server.mixin.ConnectionChannelAccessor) connection)
			.coworld$setChannel(new io.netty.channel.embedded.EmbeddedChannel());
		player.connection = new SimulatedPlayerConnection(level.getServer(), connection, player,
			net.minecraft.server.network.CommonListenerCookie.createInitial(player.getGameProfile(), false));
		// Registered with the level, which is what makes it a player the level ticks and tracks. Constructing a
		// ServerPlayer is not enough: an unregistered one is an entity nothing simulates, so it would stand still
		// forever while its position was published as if it were moving.
		level.addNewPlayer(player);
		return Optional.of(player);
	}
}
