package gladiatorsarius.coworld.server.playerborder;

import io.netty.channel.ChannelFutureListener;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

/**
 * The listener a child's simulated player is given, which sends nothing and times nothing out.
 *
 * <p>A simulated player is a real {@code ServerPlayer} on a real level, so vanilla expects them to have a connection:
 * {@code ServerPlayer.tick} reads it on its first line, and the level's chunk tracking sends to it. What vanilla does
 * not know is that nobody is on the other end. The load timeout is the dangerous half - a connection that never becomes
 * active is exactly what that timeout is for, and it answers by disconnecting the player, which would stop the very
 * simulation this exists for.
 *
 * <p>So both are overridden to do nothing: every send is dropped, and no timeout is ever reached. Nothing here opens a
 * socket; the underlying connection's channel is an embedded channel with no peer.
 */
final class SimulatedPlayerConnection extends ServerGamePacketListenerImpl {
	SimulatedPlayerConnection(MinecraftServer server, Connection connection, ServerPlayer player,
			CommonListenerCookie cookie) {
		super(server, connection, player, cookie);
	}

	@Override
	public void tickClientLoadTimeout() {
		// A simulated player is never waiting for a client that is loading a world.
	}

	@Override
	public void send(Packet<?> packet) {
		// Nobody is on the other end.
	}

	@Override
	public void send(Packet<?> packet, ChannelFutureListener listener) {
		// Nobody is on the other end, and there is no future to report on.
	}
}
