package gladiatorsarius.coworld.client.sync;

import java.util.concurrent.Executors;

import gladiatorsarius.coworld.client.cache.CacheDirectoryManager;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncAdmissionResult;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncFilePart;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncManifest;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import gladiatorsarius.coworld.common.sync.SyncAttempt;
import net.fabricmc.fabric.api.networking.v1.PacketSender;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Binds the bridge to Fabric's client events and play-channel receivers. Every call here needs a running client, so
 * no unit test can reach it; it is kept out of the bridge so the bridge's own logic is what the mutation check
 * measures.
 */
public final class ClientSyncRegistration {
	private final ClientSyncBridge bridge;

	public ClientSyncRegistration(ClientSyncBridge bridge) {
		this.bridge = bridge;
	}

	/** The bridge for this client: its own single-threaded writer and the game directory's cache root. */
	public static ClientSyncBridge create() {
		return new ClientSyncBridge(new SyncAttempt.WriteQueue(Executors.newSingleThreadExecutor(task -> {
			Thread thread = new Thread(task, "coworld-sync-io");
			thread.setDaemon(true);
			return thread;
		}), 256), () -> CacheDirectoryManager.rootFor(FabricLoader.getInstance().getGameDir()), System::nanoTime);
	}

	public void register() {
		ClientTickEvents.END_CLIENT_TICK.register(client -> bridge.tick());
		ClientPlayConnectionEvents.INIT.register((listener, client) -> bridge.initialize(listener));
		ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> bridge.disconnect(listener));
		ClientPlayNetworking.registerGlobalReceiver(SyncManifest.TYPE, (payload, context) -> {
			PacketSender sender = context.responseSender();
			context.client().execute(() -> bridge.onManifest(sender, payload));
		});
		ClientPlayNetworking.registerGlobalReceiver(SyncFilePart.TYPE, (payload, context) -> {
			PacketSender sender = context.responseSender();
			context.client().execute(() -> bridge.onPart(sender, payload));
		});
		ClientPlayNetworking.registerGlobalReceiver(SyncAdmissionResult.TYPE, (payload, context) ->
			context.client().execute(() -> bridge.onAdmissionRejected(payload)));
	}
}
