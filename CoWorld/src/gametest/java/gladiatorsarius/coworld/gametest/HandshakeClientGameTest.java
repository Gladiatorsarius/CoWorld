package gladiatorsarius.coworld.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Joins a real dedicated server with a real modded client and checks that CoWorld's handshake
 * completes. The server runs in the same process, so the mod's own log line is the observable
 * proof that the negotiation reached Accept rather than a Decline or a Rejection.
 */
@SuppressWarnings("UnstableApiUsage")
public final class HandshakeClientGameTest implements FabricClientGameTest {
	private static final String ACCEPTED = "[handshake] accepted player=";
	private static final String REJECTED = "[handshake] rejected player=";
	private static final String DECLINED = "[handshake] declined player=";
	private static final int HANDSHAKE_TIMEOUT_TICKS = 600;

	@Override
	public void runTest(ClientGameTestContext context) {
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
		try (TestDedicatedServerContext server = context.worldBuilder().createServer();
			 TestDedicatedServerConnection connection = server.connect()) {
			connection.waitForChunksRender();
			context.waitFor(client -> client.player != null, HANDSHAKE_TIMEOUT_TICKS);
			server.waitFor(minecraftServer -> !minecraftServer.getPlayerList().getPlayers().isEmpty(),
				HANDSHAKE_TIMEOUT_TICKS);
			String player = server.computeOnServer(minecraftServer ->
				minecraftServer.getPlayerList().getPlayers().getFirst().getGameProfile().name());

			context.waitFor(client -> lines.stream().anyMatch(line -> line.startsWith(ACCEPTED)
				&& line.contains(player)), HANDSHAKE_TIMEOUT_TICKS);

			for (String line : lines) {
				if ((line.startsWith(REJECTED) || line.startsWith(DECLINED)) && line.contains(player)) {
					throw new AssertionError("CoWorld did not accept " + player + ": " + line);
				}
			}
		} finally {
			root.removeAppender(capture);
			capture.stop();
		}
	}
}
