package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.common.protocol.PlayerPosition;
import net.minecraft.server.level.ServerPlayer;

import java.util.Objects;

/**
 * A real player as {@link PlayerPositionApplier} sees them.
 *
 * <p>Moving them without a packet is the ordinary case: their client is already predicting the same movement, so it
 * needs to be told nothing. A correction is vanilla's own {@code connection.teleport}, the same call a server makes when
 * it puts a player somewhere they did not walk to, so the client handles it exactly as it handles any other correction.
 *
 * <p>Server thread only.
 */
public final class ServerPlayerPositionTarget implements PlayerPositionApplier.Target {
	private final ServerPlayer player;

	public ServerPlayerPositionTarget(ServerPlayer player) {
		this.player = Objects.requireNonNull(player, "player");
	}

	@Override
	public double x() {
		return player.getX();
	}

	@Override
	public double y() {
		return player.getY();
	}

	@Override
	public double z() {
		return player.getZ();
	}

	@Override
	public void moveTo(double x, double y, double z, float yaw, float pitch) {
		player.setPos(x, y, z);
		player.setYRot(yaw);
		player.setXRot(pitch);
	}

	@Override
	public void correct(PlayerPosition position) {
		var connection = player.connection;
		if (connection == null) {
			// A player with no connection has no client to correct: a child-side copy, which never reaches this.
			moveTo(position.x(), position.y(), position.z(), position.yaw(), position.pitch());
			return;
		}
		connection.teleport(position.x(), position.y(), position.z(), position.yaw(), position.pitch());
	}
}
