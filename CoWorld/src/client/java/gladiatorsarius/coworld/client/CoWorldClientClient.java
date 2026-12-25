package gladiatorsarius.coworld.client;

import gladiatorsarius.coworld.client.log.CoWorldLog;
import gladiatorsarius.coworld.client.sync.ClientSyncBridge;
import net.fabricmc.api.ClientModInitializer;

public class CoWorldClientClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		CoWorldLog.info("Client loading");
		ClientSyncBridge syncBridge = new ClientSyncBridge();
		syncBridge.register();
		new ClientNetworkBridge(syncBridge).register();
	}
}