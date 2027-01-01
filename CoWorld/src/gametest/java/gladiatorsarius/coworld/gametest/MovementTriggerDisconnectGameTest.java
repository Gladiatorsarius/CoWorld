package gladiatorsarius.coworld.gametest;

import com.mojang.authlib.GameProfile;
import gladiatorsarius.coworld.server.CoWorldServer;
import gladiatorsarius.coworld.server.ownership.MovementClaims;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

import java.util.List;
import java.util.UUID;

/**
 * The movement trigger's other live seam: what a disconnect does to the sample it keeps of a player.
 *
 * <p>MovementClaimsTest states the trigger's own rule - a player seen for the first time is a join and not a movement -
 * and this asks the server whether it holds up its end of it. The sample a tick takes is dropped by the DISCONNECT
 * handler, which is the only place that knows a player left, and nothing in a unit test runs that handler: it is
 * registered on the server's own connection events. So this joins a player over a real listener the way
 * HandshakeServerGameTest does, samples them through the trigger the tick loop samples, disconnects them through the
 * event the server registered, and rejoins them six chunks away. A trigger that kept the departed sample reads that
 * rejoin as a crossing and names two chunks as movement seeds; a trigger that dropped it reads a join and names none.
 */
public final class MovementTriggerDisconnectGameTest {
	private static final UUID PLAYER_ID = UUID.fromString("00000000-0000-0000-0000-0000000000d0");

	@GameTest
	public void aPlayerWhoLeavesAndRejoinsFarAwayIsAJoin(GameTestHelper helper) {
		var server = helper.getLevel().getServer();
		var player = new ServerPlayer(server, helper.getLevel(),
			new GameProfile(PLAYER_ID, "coworld-movement"), ClientInformation.createDefault());
		var listener = new ServerGamePacketListenerImpl(server, new Connection(PacketFlow.SERVERBOUND), player,
			CommonListenerCookie.createInitial(player.getGameProfile(), false));
		var start = helper.absolutePos(new BlockPos(8, 100, 8));
		player.setPos(start.getX() + 0.5, start.getY(), start.getZ() + 0.5);
		var trigger = CoWorldServer.movementTrigger();
		// The trigger is the server's own, so another case in the same batch may already have sampled a player into it:
		// this case starts from the count it found, and drops its own player first so the sample below is a join.
		trigger.forget(PLAYER_ID);
		int trackedBefore = trigger.tracked();

		helper.assertTrue(trigger.entered(List.of(MovementClaims.standing(player))).isEmpty(),
			"the first sighting of a player was not a join");
		helper.assertTrue(trigger.tracked() == trackedBefore + 1,
			"the trigger does not track the player it just sampled: before=" + trackedBefore + " after=" + trigger.tracked());

		ServerPlayConnectionEvents.DISCONNECT.invoker().onPlayDisconnect(listener, server);

		helper.assertTrue(trigger.tracked() == trackedBefore,
			"the trigger still tracks the player who left: tracked=" + trigger.tracked() + " before=" + trackedBefore);
		var away = helper.absolutePos(new BlockPos(8 + 16 * 6, 100, 8));
		player.setPos(away.getX() + 0.5, away.getY(), away.getZ() + 0.5);
		var seeds = trigger.entered(List.of(MovementClaims.standing(player)));
		helper.assertTrue(seeds.isEmpty(), "the rejoin was read as a crossing and named " + seeds);
		helper.succeed();
	}
}
