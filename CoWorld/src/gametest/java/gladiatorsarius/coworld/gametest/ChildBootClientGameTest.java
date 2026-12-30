package gladiatorsarius.coworld.gametest;

import java.util.List;

import gladiatorsarius.coworld.gametest.support.ClientChain;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/**
 * The child boot link: the accepted revision is staged and the client starts its child, which then has to run on the
 * real server's own settings. A child that boots on its own defaults simulates a different world from the one it
 * offloads, so the settings the real server carried are asserted from the scaffold the client wrote for the child.
 *
 * <p>The world link has three legitimate outcomes and all of them are waited for: a client that has an integrated save
 * copies it into the child, a join the real server offered no world transfer to has none so the child generates its own
 * world, and a join the real server sent its world to installs that world into the level directory the child runs.
 * Nothing of a generated world is ever treated as synced data. What must not happen is a launch that stops before the
 * process starts, and that line is what this test carries when it fails.
 */
@SuppressWarnings("UnstableApiUsage")
public final class ChildBootClientGameTest implements FabricClientGameTest {
	/** The gameplay keys the real server carries into the child's own settings. */
	private static final List<String> CARRIED_KEYS =
		List.of("difficulty=", "hardcore=", "max-chained-neighbor-updates=", "max-tick-time=");

	@Override
	public void runTest(ClientGameTestContext context) {
		ClientChain.begin("ChildBootClientGameTest");
		try (ClientChain.Capture capture = ClientChain.Capture.install()) {
			ClientChain.joinAndSync(context, capture);
			ClientChain.await(context, capture,
				List.of(ClientChain.WORLD_BOOTSTRAP_INSTALLED, ClientChain.CHILD_GENERATES_ITS_WORLD,
					ClientChain.WORLD_TRANSFER_INSTALLED),
				List.of(ClientChain.CHILD_LAUNCH_FAILED, ClientChain.LAUNCH_REFUSED), ClientChain.CHILD_TIMEOUT_TICKS,
				"child boot: the client never decided what world its child runs, so the launch stopped before the"
					+ " process started");
			// The link's own line is the child's, and the client forwards it with the child's tag in front, so it is
			// waited for as a substring in both logs rather than as a prefix in the client's alone.
			ClientChain.awaitChildLine(context, capture, List.of(ClientChain.LINK_ESTABLISHED),
				List.of(ClientChain.CHILD_LAUNCH_FAILED, ClientChain.LAUNCH_REFUSED,
					ClientChain.SNAPSHOT_RELAY_FAILED),
				List.of(ClientChain.SNAPSHOT_REFUSED), ClientChain.CHILD_TIMEOUT_TICKS,
				// Two failures end this wait and they are not the same one: the link never coming up, and the child
				// refusing the snapshots that arrived over a link that is up. The sentence names both, and the line
				// quoted after it says which happened.
				"child boot: the child's loopback link never came up, or the child refused the snapshots it received"
					+ " over it, so this client has no child to relay a handover to");
			// A child that reached its starting hook is not a child that runs: it is a whole server of its own, and
			// one that dies there leaves the link up for a moment and then takes it down. The line waited for here is
			// the one this job's own server start waits for, so a child that never finishes starting fails this test
			// instead of leaving it to the next link to notice.
			ClientChain.awaitChildLine(context, capture, List.of(ClientChain.CHILD_FINISHED_STARTING),
				ClientChain.CHILD_TIMEOUT_TICKS,
				"child boot: the child never finished starting, so it died in its starting hook instead of running"
					+ " the world this client staged for it");
			String properties = ClientChain.stagedServerProperties();
			if (properties == null) {
				throw new AssertionError("child boot: the child's working directory under " + ClientChain.cacheRoot()
					+ " has no server.properties, so the launch scaffold this client wrote cannot be checked");
			}
			boolean carried = CARRIED_KEYS.stream().anyMatch(properties::contains);
			if (!carried) {
				throw new AssertionError("child boot: the child's derived settings carry none of the real server's"
					+ " gameplay keys (" + CARRIED_KEYS + "), so the child would simulate the world on its own defaults."
					+ " The scaffold is: " + properties.replace("\n", " | "));
			}
			// A child that runs and takes nothing is a child the client has nothing to relay to. The server sends this
			// session chunk snapshots from the moment its revision is published, so the client is already holding them
			// when the child starts; the child reports its intake room at its first tick tail and the hold drains into it.
			// The row here is the receipt, not the install: a chunk installs only where this child is authorized for it,
			// and a child boot test claims nothing, so an install belongs to the claim test. Nothing of this is visible
			// on the child's side alone, which is why the client reports every snapshot it receives with the room it saw.
			ClientChain.awaitChildLine(context, capture, List.of(ClientChain.CHILD_SNAPSHOT_RECEIVED),
				ClientChain.SNAPSHOT_TIMEOUT_TICKS,
				"child boot: the child took no snapshot over the link, so this client has a child that runs but has been"
					+ " handed none of the world it was offered");
			ClientChain.leave(context);
		}
	}
}
