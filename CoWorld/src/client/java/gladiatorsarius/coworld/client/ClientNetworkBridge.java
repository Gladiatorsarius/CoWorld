package gladiatorsarius.coworld.client;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets.Accept;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets.CacheDeclaration;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets.Decline;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketSender;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.ServerData;
import gladiatorsarius.coworld.common.protocol.ProtocolVersion;
import gladiatorsarius.coworld.client.config.ClientSettings;
import gladiatorsarius.coworld.client.handshake.HelloSender;
import gladiatorsarius.coworld.client.handshake.SimulationDistanceSender;
import gladiatorsarius.coworld.client.sync.ClientSyncBridge;
import gladiatorsarius.coworld.client.log.CoWorldLog;
import gladiatorsarius.coworld.common.config.CoWorldDefaults;
import gladiatorsarius.coworld.common.hash.SnapshotAdapter;

public final class ClientNetworkBridge {
	private final ClientSyncBridge syncBridge;
	private final SimulationDistanceSender distanceUpdates = new SimulationDistanceSender();

	public ClientNetworkBridge(ClientSyncBridge syncBridge) {
		this.syncBridge = syncBridge;
	}

	/** The address this join used. Singleplayer has none, so there is no cache to declare. */
	private static String serverAddress(Minecraft client) {
		ServerData server = client.getCurrentServer();
		return server == null ? null : server.ip;
	}

	/** Sends Hello once the play listener is bound; reports why it did not when the join is multiplayer. */
	private void startHandshake(ClientPacketListener listener, PacketSender sender, Minecraft client,
								String address) {
		int simulationDistance = client.options.simulationDistance().get();
		ClientSettings settings = ClientSettings.load(simulationDistance);
		if (SnapshotAdapter.load().isEmpty()) {
			settings = new ClientSettings(false, 0, simulationDistance, CoWorldDefaults.SUBSERVER_DEFAULT_HEAP_MB);
		}
		ClientSyncBridge.JoinOutcome outcome = syncBridge.join(listener, sender, client,
			settings.diskAllowance(), address);
		if (outcome != ClientSyncBridge.JoinOutcome.BOUND) {
			if (address == null) {
				CoWorldLog.debug("[handshake] hello not sent reason={}", outcome);
			} else {
				CoWorldLog.info("[handshake] hello not sent address={} reason={}", address, outcome);
			}
			return;
		}
		CacheDeclaration cached = syncBridge.declaredCache(address);
		distanceUpdates.hello(settings.simulationDistance());
		syncBridge.sendHello(listener, new HelloSender(CoWorldDefaults.releaseVersion(),
			ProtocolVersion.V1_SCHEMA_ID, ProtocolVersion.V1_SCHEMA_VERSION).build(settings, cached));
	}

	public void register() {
		ClientPlayConnectionEvents.JOIN.register((listener, sender, client) -> {
			String address = serverAddress(client);
			try {
				startHandshake(listener, sender, client, address);
			} catch (RuntimeException failure) {
				// A throw here would otherwise leave the join silent on both sides.
				CoWorldLog.error("[handshake] hello failed address={} error={}", address,
					failure.getClass().getName());
				throw failure;
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(Accept.TYPE, (payload, context) -> {
			CoWorldLog.info("[handshake] accepted");
			PacketSender sender = context.responseSender();
			context.client().execute(() -> {
				distanceUpdates.accept(payload.sessionId());
				syncBridge.accept(sender, payload.sessionId());
			});
		});
		ClientPlayNetworking.registerGlobalReceiver(Decline.TYPE, (payload, context) ->
			CoWorldLog.info("[handshake] declined reason={}", payload.reasonName()));
		ClientTickEvents.END_CLIENT_TICK.register(client -> distanceUpdates
			.poll(client.options.simulationDistance().get())
			.ifPresent(ClientPlayNetworking::send));
		ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> distanceUpdates.disconnect());
	}
}
