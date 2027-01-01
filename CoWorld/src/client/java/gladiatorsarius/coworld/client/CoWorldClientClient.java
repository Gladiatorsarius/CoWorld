package gladiatorsarius.coworld.client;

import gladiatorsarius.coworld.client.log.CoWorldLog;
import gladiatorsarius.coworld.client.sync.ClientSyncBridge;
import gladiatorsarius.coworld.client.sync.ClientSyncRegistration;
import net.fabricmc.api.ClientModInitializer;

public class CoWorldClientClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		CoWorldLog.info("Client loading");
		ClientSyncBridge syncBridge = ClientSyncRegistration.create();
		new ClientSyncRegistration(syncBridge).register();
		new ClientNetworkBridge(syncBridge).register();
	}
}