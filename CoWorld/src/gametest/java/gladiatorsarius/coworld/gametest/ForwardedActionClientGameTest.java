package gladiatorsarius.coworld.gametest;

import java.util.List;

import gladiatorsarius.coworld.gametest.support.ClientChain;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Plays a real player's block actions against a real dedicated server and leaves the server's half to the job.
 *
 * <p>The chunk a claim round committed is not something this client can see, so it acts across the ground around
 * itself: a line of placements and a break. Every one of them goes through the vanilla entry points, which is where
 * the server's own mark is set, so any of them that lands in an owned chunk is forwarded to that owner. The job then
 * asserts from the server's log that at least one action was forwarded and that a break's drop was confirmed, which is
 * the only place that half is visible, because the server is a different process.
 *
 * <p>What this client asserts is what it can see: the chain came up, a unit was committed to this client, and the
 * actions are accepted while it stays connected. The chain is the shared {@link ClientChain} one, because nothing can
 * be forwarded before a claim round has committed a unit and the child's own cycle for that unit is the line that
 * says so.
 */
@SuppressWarnings("UnstableApiUsage")
public final class ForwardedActionClientGameTest implements FabricClientGameTest {
	/** How far from the player the actions walk, in blocks. A committed unit is somewhere in this range. */
	private static final int REACH = 16;

	@Override
	public void runTest(ClientGameTestContext context) {
		ClientChain.begin("ForwardedActionClientGameTest");
		try (ClientChain.Capture capture = ClientChain.Capture.install()) {
			ClientChain.joinAndSync(context, capture);
			ClientChain.await(context, capture, List.of(ClientChain.LINK_ESTABLISHED),
				List.of(ClientChain.CHILD_LAUNCH_FAILED, ClientChain.LAUNCH_REFUSED,
					ClientChain.SNAPSHOT_RELAY_FAILED),
				List.of(ClientChain.SNAPSHOT_REFUSED), ClientChain.CHILD_TIMEOUT_TICKS,
				"forwarded action: the client never brought a child up, so no action could be forwarded");
			// The chain first: nothing can be forwarded before a claim round has committed a unit, and the child
			// producing a cycle for the unit it was given is that commit in this client's own log.
			ClientChain.awaitChildLine(context, capture, List.of(ClientChain.CHILD_CYCLE_SENT),
				List.of(ClientChain.CHILD_ABORT), ClientChain.CHILD_TIMEOUT_TICKS,
				"forwarded action: no unit was ever committed to this client, so no action could be forwarded");
			// Then the player's own actions, spread over a few ticks so each one is its own action on the server.
			for (int step = 0; step < REACH; step++) {
				int offset = step + 1;
				context.runOnClient(client -> act(client, offset));
				context.waitTicks(2);
			}
			context.waitTicks(40);
			ClientChain.leave(context);
		}
	}

	/**
	 * One placement and one break, both through the vanilla entry points a player's input reaches, at this step's
	 * distance from where the player stands.
	 */
	private static void act(Minecraft client, int offset) {
		var player = client.player;
		if (player == null || client.gameMode == null) return;
		var base = player.blockPosition();
		var ground = base.below();
		var place = new BlockPos(base.getX() + offset, ground.getY(), base.getZ());
		client.gameMode.useItemOn(player, InteractionHand.MAIN_HAND,
			new BlockHitResult(Vec3.atCenterOf(place).add(0, 0.5, 0), Direction.UP, place, false));
		client.gameMode.destroyBlock(ground);
	}
}
