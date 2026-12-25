package gladiatorsarius.coworld.client;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets.Accept;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets.Decline;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets.Hello;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import gladiatorsarius.coworld.common.protocol.ProtocolVersion;
import gladiatorsarius.coworld.client.config.ClientSettings;
import gladiatorsarius.coworld.client.handshake.HelloSender;
import gladiatorsarius.coworld.client.sync.ClientSyncBridge;
import gladiatorsarius.coworld.client.log.CoWorldLog;
import gladiatorsarius.coworld.common.config.CoWorldDefaults;
import gladiatorsarius.coworld.common.hash.SnapshotAdapter;

public final class ClientNetworkBridge {
	private final ClientSyncBridge syncBridge;

	public ClientNetworkBridge(ClientSyncBridge syncBridge) {
		this.syncBridge = syncBridge;
	}

	public void register() {
		ClientPlayConnectionEvents.JOIN.register((listener, sender, client) -> {
			int simulationDistance = client.options.simulationDistance().get();
			ClientSettings settings = ClientSettings.load(simulationDistance);
			if (SnapshotAdapter.load().isEmpty()) {
				settings = new ClientSettings(false, 0, simulationDistance);
			}
			syncBridge.configure(settings.diskAllowance());
			sendHello(new HelloSender(CoWorldDefaults.releaseVersion(),
				ProtocolVersion.V1_SCHEMA_ID, ProtocolVersion.V1_SCHEMA_VERSION)
				.build(settings));
		});
		ClientPlayNetworking.registerGlobalReceiver(Accept.TYPE, (payload, context) -> {
			CoWorldLog.info("[handshake] accepted");
			context.client().execute(() -> syncBridge.accept(payload.sessionId()));
		});
		ClientPlayNetworking.registerGlobalReceiver(Decline.TYPE, (payload, context) ->
			CoWorldLog.info("[handshake] declined reason={}", payload.reasonName()));
		ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> syncBridge.disconnect());
	}

	public void sendHello(Hello hello) {
		ClientPlayNetworking.send(hello);
	}
}
