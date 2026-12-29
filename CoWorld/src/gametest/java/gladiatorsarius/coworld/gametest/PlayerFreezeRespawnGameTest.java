package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.server.playerborder.GametestPlayers;
import gladiatorsarius.coworld.server.playerborder.PlayerFreeze;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundClientCommandPacket;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

/**
 * Proves a frozen player who dies can respawn, and that a living one cannot end their freeze that way.
 *
 * <p>The client-command guard cancels every client command while a player is frozen, and the respawn is one of them:
 * a player who died in a child-owned chunk would sit on a death screen with no way off it. So a real death lifts the
 * freeze first and the respawn goes through. The other half matters as much: the same command carries a return
 * through the end portal, and that player is alive, so their freeze has to stand - otherwise a live player is handed
 * back to this server while the child still owns the chunk they stand in.
 *
 * <p>This is the only way to reach it: the guard is a mixin on the packet handler, so a unit test has no handler to
 * call, and the player here is a real one with a real listener.
 */
public final class PlayerFreezeRespawnGameTest {
	private static final int VERDICT_TICKS = 100;
	private static final UUID SESSION = new UUID(0, 77);

	@GameTest(maxTicks = VERDICT_TICKS)
	public void aDeadFrozenPlayerRespawnsAndIsUnfrozen(GameTestHelper helper) {
		ServerPlayer player = GametestPlayers.unregistered(helper);
		var freeze = PlayerFreeze.server();
		freeze.setEnabled(true);
		freeze.freeze(player.getUUID(), SESSION, 5L);
		player.setHealth(0.0F);

		player.connection.handleClientCommand(new ServerboundClientCommandPacket(
			ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));

		boolean frozen = freeze.frozen(player.getUUID());
		freeze.unfreeze(player.getUUID(), PlayerFreeze.Reason.RECLAIMED);
		helper.assertTrue(!frozen, "a dead frozen player was still frozen after asking to respawn");
		helper.succeed();
	}

	@GameTest(maxTicks = VERDICT_TICKS)
	public void aLivingFrozenPlayerStaysFrozenThroughTheRespawnCommand(GameTestHelper helper) {
		ServerPlayer player = GametestPlayers.unregistered(helper);
		var freeze = PlayerFreeze.server();
		freeze.setEnabled(true);
		freeze.freeze(player.getUUID(), SESSION, 6L);
		player.setHealth(20.0F);

		player.connection.handleClientCommand(new ServerboundClientCommandPacket(
			ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));

		boolean frozen = freeze.frozen(player.getUUID());
		freeze.unfreeze(player.getUUID(), PlayerFreeze.Reason.RECLAIMED);
		helper.assertTrue(frozen, "a living player's freeze ended because they sent the respawn command");
		helper.succeed();
	}

	@GameTest(maxTicks = VERDICT_TICKS)
	public void aPlayerReturningThroughTheEndStaysFrozen(GameTestHelper helper) {
		// The same command comes back from the end portal with the player alive. That player is not dead, so their
		// freeze stands: ending it here would hand a live player back to this server while the child still owns the
		// chunk they stand in. wonGame is set to show it is not what the lift looks at - a dead player who has won is
		// still dead, and freezing them for ever would be the bug.
		ServerPlayer player = GametestPlayers.unregistered(helper);
		var freeze = PlayerFreeze.server();
		freeze.setEnabled(true);
		freeze.freeze(player.getUUID(), SESSION, 7L);
		player.setHealth(20.0F);
		player.wonGame = true;
		double x = player.getX();
		double z = player.getZ();

		player.connection.handleClientCommand(new ServerboundClientCommandPacket(
			ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));

		boolean frozen = freeze.frozen(player.getUUID());
		boolean moved = player.getX() != x || player.getZ() != z;
		player.wonGame = false;
		freeze.unfreeze(player.getUUID(), PlayerFreeze.Reason.RECLAIMED);
		helper.assertTrue(frozen, "a player who came back through the end portal was unfrozen while still alive");
		helper.assertTrue(!moved, "the end-portal return moved a player this server has stopped publishing");
		helper.succeed();
	}
}
