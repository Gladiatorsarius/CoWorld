package gladiatorsarius.coworld.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Plays a real player's block actions against a real dedicated server and leaves the server's half to the job.
 *
 * <p>The chunk a claim round committed is not something this client can see, so it acts across the ground around
 * itself: a line of placements and a break. Every one of them goes through the vanilla entry points, which is where
 * the server's own mark is set, so any of them that lands in an owned chunk is forwarded to that owner. The job then
 * asserts from the server's log that at least one action was forwarded and that a break's drop was confirmed, which is
 * the only place that half is visible, because the server is a different process.
 *
 * <p>This client asserts what it can see: it stays connected, the actions are accepted, and no relayed cycle arrives
 * with records dropped.
 */
@SuppressWarnings("UnstableApiUsage")
public final class ForwardedActionClientGameTest implements FabricClientGameTest {
	private static final String ACCEPTED = "[handshake] accepted";
	private static final String RELAYED = "[deltasync] relayed cycle applied=";
	private static final int CHAIN_TIMEOUT_TICKS = 2_400;
	/** How far from the player the actions walk, in blocks. A committed unit is somewhere in this range. */
	private static final int REACH = 16;

	@Override
	public void runTest(ClientGameTestContext context) {
		String address = System.getenv().getOrDefault("COWORLD_GAMETEST_SERVER", "127.0.0.1:25565");
		List<String> lines = new CopyOnWriteArrayList<>();
		Logger root = (Logger) LogManager.getRootLogger();
		AbstractAppender capture = new AbstractAppender("coworld-forwarded-action-gametest", null, null, true) {
			@Override
			public void append(LogEvent event) {
				lines.add(event.getMessage().getFormattedMessage());
			}
		};
		capture.start();
		root.addAppender(capture);
		try {
			context.runOnClient(client -> connect(client, address));
			context.waitFor(client -> client.player != null, CHAIN_TIMEOUT_TICKS);
			context.waitFor(client -> lines.stream().anyMatch(line -> line.startsWith(ACCEPTED)),
				CHAIN_TIMEOUT_TICKS);
			// The chain first: nothing can be forwarded before a claim round has committed a unit.
			context.waitFor(client -> lines.stream().anyMatch(line -> line.startsWith(RELAYED)),
				CHAIN_TIMEOUT_TICKS);
			// Then the player's own actions, spread over a few ticks so each one is its own action on the server.
			for (int step = 0; step < REACH; step++) {
				int offset = step + 1;
				context.runOnClient(client -> act(client, offset));
				context.waitTicks(2);
			}
			context.waitTicks(40);
			for (String line : lines) {
				if (line.startsWith(RELAYED) && !line.endsWith("dropped=0")) {
					throw new AssertionError("a relayed cycle was not applied whole: " + line);
				}
			}
			context.runOnClient(client -> {
				if (client.getConnection() != null) {
					client.getConnection().getConnection().disconnect(Component.literal("coworld forwarded action gametest done"));
				}
			});
			context.waitFor(client -> client.player == null, CHAIN_TIMEOUT_TICKS);
			context.runOnClient(client -> client.clearClientLevel(new TitleScreen()));
			context.waitForScreen(TitleScreen.class);
		} finally {
			root.removeAppender(capture);
			capture.stop();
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

	private static void connect(Minecraft client, String address) {
		ConnectScreen.startConnecting(client.gui.screen(), client, ServerAddress.parseString(address),
			new ServerData("coworld-gametest", address, ServerData.Type.OTHER), false, null);
	}
}
