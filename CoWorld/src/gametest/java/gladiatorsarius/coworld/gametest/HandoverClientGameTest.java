package gladiatorsarius.coworld.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Joins a real out-of-process dedicated server and waits for the handover chain to reach this client: the handshake is
 * accepted, the session is bound, and a cycle the child produced is relayed back here and applied to this client's copy
 * of the chunks it does not simulate.
 *
 * <p>What this client can see is its own side. The proof that the server installed the child's cycle is asserted by the
 * job that runs this test, from the server's own log, because the server is a different process and its lines never
 * reach this one. Together the two are the chain: session accepted, snapshot delivered, child installs and produces a
 * cycle, the server installs it, and the other sessions get it relayed.
 */
@SuppressWarnings("UnstableApiUsage")
public final class HandoverClientGameTest implements FabricClientGameTest {
	private static final String ACCEPTED = "[handshake] accepted";
	private static final String DECLINED = "[handshake] declined";
	private static final String RELAYED = "[deltasync] relayed cycle applied=";
	private static final int CHAIN_TIMEOUT_TICKS = 2_400;

	@Override
	public void runTest(ClientGameTestContext context) {
		String address = System.getenv().getOrDefault("COWORLD_GAMETEST_SERVER", "127.0.0.1:25565");
		List<String> lines = new CopyOnWriteArrayList<>();
		Logger root = (Logger) LogManager.getRootLogger();
		AbstractAppender capture = new AbstractAppender("coworld-handover-gametest", null, null, true) {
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
			for (String line : lines) {
				if (line.startsWith(DECLINED)) {
					throw new AssertionError("CoWorld declined the handshake: " + line);
				}
			}
			try {
				context.waitFor(client -> lines.stream().anyMatch(line -> line.startsWith(RELAYED)),
					CHAIN_TIMEOUT_TICKS);
			} catch (AssertionError timeout) {
				throw new AssertionError("no relayed cycle reached this client: the chain stopped before another session's"
					+ " installed result could be applied here. The job's server-log assertion says which link was missing"
					+ " (no session, no handover adopted, or a handover without an installed cycle).", timeout);
			}
			for (String line : lines) {
				if (line.startsWith(RELAYED) && !line.endsWith("dropped=0")) {
					throw new AssertionError("a relayed cycle was not applied whole: " + line);
				}
			}
			context.runOnClient(client -> {
				if (client.getConnection() != null) {
					client.getConnection().getConnection().disconnect(Component.literal("coworld handover gametest done"));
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

	private static void connect(Minecraft client, String address) {
		ConnectScreen.startConnecting(client.gui.screen(), client, ServerAddress.parseString(address),
			new ServerData("coworld-gametest", address, ServerData.Type.OTHER), false, null);
	}
}
