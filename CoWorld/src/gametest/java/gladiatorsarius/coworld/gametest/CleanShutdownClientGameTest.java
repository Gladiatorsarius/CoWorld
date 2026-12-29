package gladiatorsarius.coworld.gametest;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import gladiatorsarius.coworld.client.subserver.CleanShutdown;
import gladiatorsarius.coworld.client.subserver.CleanShutdownGate;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;

/**
 * A leave holds its connection close until the real server says this session's return is done, and the answer reaches a
 * client whose level is already gone.
 *
 * <p>Only a real connection can prove this, so the test joins a dedicated server out of process the way
 * {@link HandshakeClientGameTest} does and then leaves through the path the pause menu takes, {@code
 * Minecraft.disconnectFromWorld}: the held close is what that call runs first, the level teardown closes the packet
 * listener in the same breath, and the answer has to cross that closed listener to end the wait. The gate is installed
 * here with a child to hand back, because the child lane that would arm it cannot start in this client; everything
 * after that is the real leave.
 *
 * <p>The workflow runs this test twice. Against a server that offloads, the session is bound and the answer arrives.
 * Against one with offloading turned off there is no session, so nothing answers the marker and the bounded wait has to
 * close the connection on its own: a leave never hangs. Which of the two a run is against comes from
 * {@code COWORLD_GAMETEST_EXPECT=decline}, the same way {@link HandshakeClientGameTest} reads it, so the test waits for
 * the answer the server is supposed to send instead of guessing from whichever line had arrived.
 */
@SuppressWarnings("UnstableApiUsage")
public final class CleanShutdownClientGameTest implements FabricClientGameTest {
	private static final String ACCEPTED = "[handshake] accepted";
	/** The server refused the session, which is what the run with offloading turned off does on purpose. */
	private static final String DECLINED = "[handshake] declined";
	/** {@code accept} for a server that admits this client, {@code decline} for one that turns offloading off. */
	private static final String EXPECT = "COWORLD_GAMETEST_EXPECT";
	private static final String LEFT = "[disconnect] left received";
	private static final int TIMEOUT_TICKS = 600;
	/** The wait the client's own leave uses, so the timeout this test proves is the one a player gets. */
	private static final int WAIT_TICKS = 100;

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
			String expect = System.getenv().getOrDefault(EXPECT, "accept");
			boolean declined = "decline".equals(expect);
			context.runOnClient(client -> connect(client, address));
			context.waitFor(client -> client.player != null, TIMEOUT_TICKS);
			// The handshake answer arrives a tick or more after the player does, so the run's expectation decides
			// which answer this test waits for. Reading the log once the player exists sampled the decline a tick
			// early and took the accepting path against a server that had already declined.
			context.waitFor(client -> seen(lines, declined ? DECLINED : ACCEPTED), TIMEOUT_TICKS);
			for (String line : lines) {
				if (line.startsWith(declined ? ACCEPTED : DECLINED)) {
					throw new AssertionError("the server answered the handshake the other way: " + line);
				}
			}
			Connection[] connection = new Connection[1];
			context.runOnClient(client -> {
				ClientPacketListener listener = client.getConnection();
				if (listener == null) throw new AssertionError("no play connection to leave through");
				connection[0] = listener.getConnection();
				CleanShutdownGate.install(new CleanShutdownGate(new CleanShutdown(WAIT_TICKS), () -> true,
					() -> ClientPlayNetworking.send(new CoWorldPackets.Leaving())));
				client.disconnectFromWorld(Component.literal("coworld gametest leave"));
			});
			if (declined) {
				// Nothing is bound to answer the marker, so the bounded wait has to end the leave by itself.
				context.waitFor(client -> !connection[0].isConnected(), WAIT_TICKS + TIMEOUT_TICKS);
			} else {
				context.waitFor(client -> seen(lines, LEFT), TIMEOUT_TICKS);
				// The answer ended the wait, so the close it was holding has run and the connection is gone.
				context.waitFor(client -> !connection[0].isConnected(), TIMEOUT_TICKS);
			}
			context.runOnClient(client -> client.clearClientLevel(new TitleScreen()));
			context.waitForScreen(TitleScreen.class);
		} finally {
			CleanShutdownGate.uninstall();
			root.removeAppender(capture);
			capture.stop();
		}
	}

	private static boolean seen(List<String> lines, String prefix) {
		return lines.stream().anyMatch(line -> line.startsWith(prefix));
	}

	private static void connect(Minecraft client, String address) {
		ConnectScreen.startConnecting(client.gui.screen(), client, ServerAddress.parseString(address),
			new ServerData("coworld-gametest", address, ServerData.Type.OTHER), false, null);
	}
}
