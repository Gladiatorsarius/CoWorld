package gladiatorsarius.coworld.validation;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets.Accept;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets.Hello;
import gladiatorsarius.coworld.common.protocol.ProtocolVersion;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.networking.v1.FabricServerConfigurationPacketListenerImpl;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.client.multiplayer.ClientConfigurationPacketListenerImpl;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.network.ConfigurationTask;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

public final class ListenerLifecycleTest implements FabricClientGameTest {
	private static final ConfigurationTask.Type HOLD = new ConfigurationTask.Type("coworld_validation:hold");
	private static final int DEADLINE_TICKS = 200;
	private static volatile Object bridge;

	public static void captureBridge(Object productionBridge) {
		bridge = productionBridge;
	}

	private record State(Object play, UUID session) { }
	private record HelloReply(ServerGamePacketListenerImpl listener, UUID session) { }

	@Override
	public void runTest(ClientGameTestContext client) {
		var reply = new AtomicReference<HelloReply>();
		var hold = new AtomicReference<FabricServerConfigurationPacketListenerImpl>();
		ServerConfigurationConnectionEvents.CONFIGURE.register((listener, server) -> {
			if (!ServerConfigurationNetworking.isReconfiguring(listener)) return;
			var configuration = (FabricServerConfigurationPacketListenerImpl) listener;
			configuration.addTask(new ConfigurationTask() {
				@Override public Type type() { return HOLD; }
				@Override public void start(Consumer<Packet<?>> send) { hold.set(configuration); }
			});
		});

		try (var server = client.worldBuilder().createServer()) {
			// Fixture server answers each real CoWorld Hello with a distinct Accept, without the
			// adapter, ping or disk sync. This test verifies the production client over a real socket.
			server.runOnServer(ignored -> {
				ServerPlayNetworking.unregisterGlobalReceiver(Hello.TYPE.id());
				if (!ServerPlayNetworking.registerGlobalReceiver(Hello.TYPE, (hello, context) -> {
					UUID id = UUID.randomUUID();
					reply.set(new HelloReply(context.player().connection, id));
					context.responseSender().sendPacket(new Accept(ProtocolVersion.CURRENT, 0, 0, id));
				})) throw new AssertionError("could not install fixture Hello responder");
			});

			Connection oldTransport;
			UUID oldSession;
			try (var first = server.connect()) {
				oldSession = awaitAccept(client, reply, server.computeOnServer(game -> first.getServerPlayer().connection), null);
				oldTransport = client.computeOnClient(game -> game.getConnection().getConnection());
			}
			client.waitFor(game -> !oldTransport.isConnected() && retired(), DEADLINE_TICKS);
			server.waitFor(game -> game.getPlayerList().getPlayers().isEmpty(), DEADLINE_TICKS);

			try (var second = server.connect()) {
				var serverPlay = server.computeOnServer(game -> second.getServerPlayer().connection);
				UUID secondSession = awaitAccept(client, reply, serverPlay, oldSession);
				ClientPacketListener secondListener = client.computeOnClient(game -> game.getConnection());
				Connection transport = secondListener.getConnection();
				if (transport == oldTransport) throw new AssertionError("reconnect reused closed transport");
				System.out.println("COWORLD_LIFECYCLE reconnect: old state retired, fresh transport and Accept");

				server.runOnServer(game -> ServerPlayNetworking.reconfigure(serverPlay));
				client.waitFor(game -> hold.get() != null && transport.isConnected()
					&& transport.getPacketListener() instanceof ClientConfigurationPacketListenerImpl
					&& retired(), DEADLINE_TICKS);
				System.out.println("COWORLD_LIFECYCLE configuration: bridge retired on still-open transport");
				server.runOnServer(game -> hold.get().completeTask(HOLD));
				client.waitFor(game -> game.getConnection() != null && game.getConnection() != secondListener
					&& game.getConnection().getConnection() == transport, DEADLINE_TICKS);
				client.waitFor(game -> {
					HelloReply current = reply.get();
					return current != null && current.listener() != serverPlay
						&& !secondSession.equals(current.session()) && current.session().equals(state().session());
				}, DEADLINE_TICKS);
				System.out.println("COWORLD_LIFECYCLE return to play: replacement listener, same transport, fresh Accept");
			}
		}
	}

	private static UUID awaitAccept(ClientGameTestContext client, AtomicReference<HelloReply> reply,
			ServerGamePacketListenerImpl expected, UUID previous) {
		client.waitFor(game -> {
			HelloReply current = reply.get();
			return current != null && current.listener() == expected && !current.session().equals(previous)
				&& current.session().equals(state().session());
		}, DEADLINE_TICKS);
		return reply.get().session();
	}

	private static boolean retired() {
		State state = state();
		return state.play() == null && state.session() == null;
	}

	private static State state() {
		Object instance = bridge;
		if (instance == null) throw new AssertionError("production bridge was not captured");
		synchronized (instance) {
			return new State(read(instance, "play"), (UUID) read(instance, "acceptedSession"));
		}
	}

	private static Object read(Object instance, String name) {
		try {
			var field = instance.getClass().getDeclaredField(name);
			field.setAccessible(true);
			return field.get(instance);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError("cannot observe production bridge field " + name, e);
		}
	}
}
