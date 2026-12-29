package gladiatorsarius.coworld.server.playerborder;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;

import com.mojang.authlib.GameProfile;

import java.util.UUID;

/**
 * Players for game tests that are not the level's.
 *
 * <p>A mock built by the helper is registered with the level: the level ticks it and saves it, and it is still there
 * for every case that runs afterwards. Only a case whose subject is the level's own tick needs that. Everything else
 * only needs a player to read and write state on, and that player should leave nothing behind.
 *
 * <p>It carries a connection that goes nowhere for the same reason the child's simulated player does: vanilla code
 * reaches for the connection on paths that have nothing to do with ticking, and a player without one is a null
 * dereference waiting for the first of them.
 */
public final class GametestPlayers {
	private GametestPlayers() {
	}

	public static ServerPlayer unregistered(GameTestHelper helper) {
		var level = helper.getLevel();
		var player = new ServerPlayer(level.getServer(), level,
			new GameProfile(UUID.randomUUID(), "coworld-gametest"), ClientInformation.createDefault());
		var connection = new Connection(PacketFlow.SERVERBOUND);
		((gladiatorsarius.coworld.server.mixin.ConnectionChannelAccessor) connection)
			.coworld$setChannel(new io.netty.channel.embedded.EmbeddedChannel());
		player.connection = new SimulatedPlayerConnection(level.getServer(), connection, player,
			CommonListenerCookie.createInitial(player.getGameProfile(), false));
		return player;
	}
}
