package gladiatorsarius.coworld.client;

import gladiatorsarius.coworld.client.log.CoWorldLog;
import net.fabricmc.api.ClientModInitializer;

public class CoWorldClientClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		CoWorldLog.info("Client loading");
		new ClientNetworkBridge().register();
		new gladiatorsarius.coworld.client.sync.ClientSyncBridge().register();
	}
}