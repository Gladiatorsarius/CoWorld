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
 * Joins a real out-of-process dedicated server and checks what CoWorld's handshake did. The
 * server must be running the mod with its server entrypoint loaded, which an in-process server in a
 * client JVM never does, so the address comes from the harness (COWORLD_GAMETEST_SERVER).
 *
 * <p>The same test runs twice in the client job. By default it expects the server's Accept. With
 * {@code COWORLD_GAMETEST_EXPECT=decline} it expects the Decline a server sends when offloading is
 * switched off in its config ({@code offload_enabled=false}), names the reason it must carry
 * ({@code COWORLD_GAMETEST_DECLINE_REASON}) and still requires the player to be in the world, because
 * a Decline is not a rejection: the client plays normally without a child.
 */
@SuppressWarnings("UnstableApiUsage")
public final class HandshakeClientGameTest implements FabricClientGameTest {
	private static final String ACCEPTED = "[handshake] accepted";
	private static final String DECLINED = "[handshake] declined";
	private static final int HANDSHAKE_TIMEOUT_TICKS = 1_200;
	/** {@code accept} for a server that admits this client, {@code decline} for one that turns offloading off. */
	private static final String EXPECT = "COWORLD_GAMETEST_EXPECT";
	/** The reason the server must name in its Decline, as the client prints it. */
	private static final String DECLINE_REASON = "COWORLD_GAMETEST_DECLINE_REASON";
	private static final String DEFAULT_DECLINE_REASON = "offloading disabled";

	@Override
	public void runTest(ClientGameTestContext context) {
		String address = System.getenv().getOrDefault("COWORLD_GAMETEST_SERVER", "127.0.0.1:25565");
		List<String> lines = new CopyOnWriteArrayList<>();
		Logger root = (Logger) LogManager.getRootLogger();
		AbstractAppender capture = new AbstractAppender("coworld-gametest", null, null, true) {
			@Override
			public void append(LogEvent event) {
				lines.add(event.getMessage().getFormattedMessage());
			}
		};
		capture.start();
		root.addAppender(capture);
		try {
			String expect = System.getenv().getOrDefault(EXPECT, "accept");
			String reason = System.getenv().getOrDefault(DECLINE_REASON, DEFAULT_DECLINE_REASON);
			context.runOnClient(client -> connect(client, address));
			context.waitFor(client -> client.player != null, HANDSHAKE_TIMEOUT_TICKS);
			if ("decline".equals(expect)) {
				context.waitFor(client -> lines.stream().anyMatch(
					line -> line.startsWith(DECLINED) && line.contains("reason=" + reason)), HANDSHAKE_TIMEOUT_TICKS);
				for (String line : lines) {
					if (line.startsWith(ACCEPTED)) {
						throw new AssertionError("the server accepted a client it should have declined: " + line);
					}
				}
			} else {
				context.waitFor(client -> lines.stream().anyMatch(line -> line.startsWith(ACCEPTED)),
					HANDSHAKE_TIMEOUT_TICKS);
				for (String line : lines) {
					if (line.startsWith(DECLINED)) {
						throw new AssertionError("CoWorld declined the handshake: " + line);
					}
				}
			}
			context.runOnClient(client -> {
				if (client.getConnection() != null) {
					client.getConnection().getConnection().disconnect(Component.literal("coworld gametest done"));
				}
			});
			// The harness fails a test that finishes while still connected, and the disconnect is asynchronous,
			// so wait for the client to actually leave before returning, then go back to the title screen the
			// harness expects a finished test to be on.
			context.waitFor(client -> client.player == null, HANDSHAKE_TIMEOUT_TICKS);
			// The client lands on DisconnectedScreen; the harness wants a finished test on the title screen.
			// 26.3 has no Minecraft.setScreen, so clear the level onto the title screen the way leaving a
			// world does, then wait for the harness-visible screen.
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
