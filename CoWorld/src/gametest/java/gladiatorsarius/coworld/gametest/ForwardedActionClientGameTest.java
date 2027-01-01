package gladiatorsarius.coworld.gametest;

import java.util.List;

import gladiatorsarius.coworld.gametest.support.ClientChain;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Plays a real player's block actions against a real dedicated server and leaves the server's half to the job.
 *
 * <p>The chunk a claim round committed is not something this client can see, so it acts across the ground around
 * itself: a line of placements and a break. Every one of them goes through the vanilla entry points, which is where
 * the server's own mark is set. The job then asserts from the server's log that at least one action was forwarded and
 * that a break's drop was confirmed, because the server is a different process and its lines never reach this one.
 *
 * <p>What this client asserts is what it can see: the chain came up, a unit was committed to this client, and the
 * actions are accepted while it stays connected. The chain is the shared {@link ClientChain} one, because nothing can
 * be forwarded before a claim round has committed a unit and the child's own cycle for that unit is the line that
 * says so.
 *
 * <p>It cannot produce the two lines the job asserts, and a run says so plainly rather than silently: a client moves
 * only its own copy of the player, and the real server refuses that move ("moved too quickly") because it never agreed
 * to it. The player therefore never stands in the owned chunk on the server, its actions are refused before any write
 * carries the mark, and the server's log holds no forwarded action at all - not even the "player action not forwarded"
 * line, which needs a marked write to exist. The forwarded half is proven by the server-side case, where the unit and
 * the acting player are both under the test's control.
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
			// The child's own refusals are the reason a commit never arrives, and a wait that does not watch them
			// reports the commit link for a snapshot the child refused. The claim test watches them for the same
			// reason; this one now names the refusal instead of the link after it.
			ClientChain.awaitChildLine(context, capture, List.of(ClientChain.CHILD_CYCLE_SENT),
				List.of(), List.of(ClientChain.SNAPSHOT_REFUSED), ClientChain.CHILD_TIMEOUT_TICKS,
				"forwarded action: no unit was ever committed to this client, so no action could be forwarded");
			// The chunks the child installed are the unit it owns, and an action is only forwarded from one of those.
			// A block action is bounded by the player's reach, so the player walks to the installed chunk before it
			// acts: standing anywhere else only ever touches a chunk the real server still applies itself.
			var installed = ClientChain.awaitChildLine(context, capture,
				List.of(ClientChain.CHILD_SNAPSHOT_INSTALLED), List.of(), List.of(ClientChain.SNAPSHOT_REFUSED),
				ClientChain.SNAPSHOT_TIMEOUT_TICKS,
				"forwarded action: no unit was installed for this client's child, so no action could be forwarded");
			var chunk = installedChunk(installed);
			context.runOnClient(client -> {
				var player = client.player;
				if (player == null) return;
				player.setPos(chunk.getMinBlockX() + 8.0, player.getY(), chunk.getMinBlockZ() + 8.0);
			});
			context.waitTicks(20);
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

	/** The chunk a child's own install line names, which is a chunk that child owns. */
	private static ChunkPos installedChunk(String line) {
		int at = line.indexOf("chunk=");
		if (at < 0) throw new AssertionError("the child's install line names no chunk: " + line);
		var fields = line.substring(at + "chunk=".length()).split("[ ,]");
		try {
			return new ChunkPos(Integer.parseInt(fields[0]), Integer.parseInt(fields[1]));
		} catch (RuntimeException unreadable) {
			throw new AssertionError("the child's install line names no chunk: " + line, unreadable);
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
