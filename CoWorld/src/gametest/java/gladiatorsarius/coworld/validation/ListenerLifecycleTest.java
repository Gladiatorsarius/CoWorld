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

	private record State(Object listener, UUID session) { }
	private record Observation(ClientPacketListener play, Connection transport, UUID session) { }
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

		System.out.println("COWORLD_FIXTURE starting dedicated server");
		try (var server = client.worldBuilder().createServer()) {
			System.out.println("COWORLD_FIXTURE dedicated server ready");
			// Fixture server answers each real CoWorld Hello with a distinct Accept, without the
			// adapter, ping or disk sync. This test verifies the production client over a real socket.
			server.runOnServer(ignored -> {
				ServerPlayNetworking.unregisterGlobalReceiver(Hello.TYPE.id());
				if (!ServerPlayNetworking.registerGlobalReceiver(Hello.TYPE, (hello, context) -> {
					if (!hello.valid() || hello.protocolVersion() != ProtocolVersion.CURRENT
						|| !ProtocolVersion.V1_SCHEMA_ID.equals(hello.schemaId())
						|| hello.schemaVersion() != ProtocolVersion.V1_SCHEMA_VERSION) {
						throw new AssertionError("fixture received invalid CoWorld Hello");
					}
					UUID id = UUID.randomUUID();
					reply.set(new HelloReply(context.player().connection, id));
					context.responseSender().sendPacket(new Accept(ProtocolVersion.CURRENT, 0, 0, id));
				})) throw new AssertionError("could not install fixture Hello responder");
			});

			Observation firstPlay;
			System.out.println("COWORLD_FIXTURE opening first client connection");
			try (var first = server.connect()) {
				var serverPlay = server.computeOnServer(game -> first.getServerPlayer().connection);
				firstPlay = awaitAccept(client, reply, serverPlay, null, null);
			}
			client.waitFor(game -> !firstPlay.transport().isConnected() && retired(), DEADLINE_TICKS);
			server.waitFor(game -> game.getPlayerList().getPlayers().isEmpty(), DEADLINE_TICKS);

			System.out.println("COWORLD_FIXTURE opening second client connection");
			try (var second = server.connect()) {
				var serverPlay = server.computeOnServer(game -> second.getServerPlayer().connection);
				Observation secondPlay = awaitAccept(client, reply, serverPlay, null, firstPlay);
				Connection transport = secondPlay.transport();
				if (transport == firstPlay.transport()) throw new AssertionError("reconnect reused closed transport");
				System.out.println("COWORLD_LIFECYCLE graceful reconnect: old state retired, fresh transport and Accept");

				server.runOnServer(game -> ServerPlayNetworking.reconfigure(serverPlay));
				client.waitFor(game -> hold.get() != null && transport.isConnected()
					&& transport.getPacketListener() instanceof ClientConfigurationPacketListenerImpl
					&& retired(), DEADLINE_TICKS);
				System.out.println("COWORLD_LIFECYCLE configuration: bridge retired on still-open transport");
				server.runOnServer(game -> hold.get().completeTask(HOLD));
				awaitAccept(client, reply, null, serverPlay, secondPlay);
				System.out.println("COWORLD_LIFECYCLE return to play: replacement listener, same transport, fresh Accept");
			}
		}
		System.out.println("COWORLD_LIFECYCLE completed: client connection and server closed");
	}

	private static Observation awaitAccept(ClientGameTestContext client, AtomicReference<HelloReply> reply,
			ServerGamePacketListenerImpl expected, ServerGamePacketListenerImpl replaced, Observation previous) {
		var result = new AtomicReference<Observation>();
		client.waitFor(game -> {
			HelloReply current = reply.get();
			ClientPacketListener play = game.getConnection();
			if (current == null || play == null || (expected != null && current.listener() != expected)
				|| (replaced != null && current.listener() == replaced)) return false;
			Connection transport = play.getConnection();
			State state = state();
			if (!transport.isConnected() || transport.getPacketListener() != play || state.listener() != play
				|| !current.session().equals(state.session())) return false;
			if (previous != null && (current.session().equals(previous.session()) || play == previous.play())) return false;
			if (replaced != null && transport != previous.transport()) return false;
			result.set(new Observation(play, transport, current.session()));
			return true;
		}, DEADLINE_TICKS);
		return result.get();
	}

	private static boolean retired() {
		State state = state();
		return state.listener() == null && state.session() == null;
	}

	private static State state() {
		Object instance = bridge;
		if (instance == null) throw new AssertionError("production bridge was not captured");
		synchronized (instance) {
			Object play = read(instance, "play");
			return new State(play == null ? null : read(play, "listener"), (UUID) read(instance, "acceptedSession"));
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
