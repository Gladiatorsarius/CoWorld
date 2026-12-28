package gladiatorsarius.coworld.gametest;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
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

/**
 * The real server answers a leaving marker: a client that says it is leaving is told when its session owns nothing.
 *
 * <p>Only a real connection can prove this, so the test joins a dedicated server out of process the way
 * {@link HandshakeClientGameTest} does, sends the marker a quit sends, and waits for the reply the server sends once
 * that session owns nothing. Sending the marker directly is what makes the test independent of the client's hold: a
 * fresh join owns no chunks, so the server answers at once instead of starting a hand-back that needs the install path.
 * What this does not prove is the client's hold and resume, which needs a child holding chunks and a real quit.
 */
@SuppressWarnings("UnstableApiUsage")
public final class CleanShutdownClientGameTest implements FabricClientGameTest {
	private static final String ACCEPTED = "[handshake] accepted";
	private static final String LEFT = "[disconnect] left received";
	private static final int TIMEOUT_TICKS = 600;

	@Override
	public void runTest(ClientGameTestContext context) {
		String address = System.getenv().getOrDefault("COWORLD_GAMETEST_SERVER", "127.0.0.1:25565");
		List<String> lines = new CopyOnWriteArrayList<>();
		Logger root = (Logger) LogManager.getRootLogger();
		AbstractAppender capture = new AbstractAppender("coworld-clean-shutdown-gametest", null, null, true) {
			@Override
			public void append(LogEvent event) {
				lines.add(event.getMessage().getFormattedMessage());
			}
		};
		capture.start();
		root.addAppender(capture);
		try {
			context.runOnClient(client -> connect(client, address));
			context.waitFor(client -> client.player != null, TIMEOUT_TICKS);
			context.waitFor(client -> lines.stream().anyMatch(line -> line.startsWith(ACCEPTED)), TIMEOUT_TICKS);
			context.runOnClient(client -> ClientPlayNetworking.send(new CoWorldPackets.Leaving()));
			context.waitFor(client -> lines.stream().anyMatch(line -> line.startsWith(LEFT)), TIMEOUT_TICKS);
			context.runOnClient(client -> {
				if (client.getConnection() != null) {
					client.getConnection().getConnection().disconnect(Component.literal("coworld gametest done"));
				}
			});
			// The harness fails a test that finishes while still connected, and the disconnect is asynchronous.
			context.waitFor(client -> client.player == null, TIMEOUT_TICKS);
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
