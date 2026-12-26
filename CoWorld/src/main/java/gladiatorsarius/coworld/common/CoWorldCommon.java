package gladiatorsarius.coworld.common;

import gladiatorsarius.coworld.common.hash.NativeTailCapture;
import gladiatorsarius.coworld.common.log.CoWorldLog;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets;
import gladiatorsarius.coworld.common.protocol.SyncPackets;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;

import net.minecraft.resources.Identifier;

public class CoWorldCommon implements ModInitializer {
	public static final String MOD_ID = "coworld";

	@Override
	public void onInitialize() {
		PayloadTypeRegistry.serverboundPlay().registerLarge(CoWorldPackets.Hello.TYPE, CoWorldPackets.Hello.CODEC,
			CoWorldPackets.HELLO_PAYLOAD_LIMIT);
		PayloadTypeRegistry.clientboundPlay().register(CoWorldPackets.Accept.TYPE, CoWorldPackets.Accept.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(CoWorldPackets.Decline.TYPE, CoWorldPackets.Decline.CODEC);
		PayloadTypeRegistry.clientboundPlay().registerLarge(SyncPackets.SyncManifest.TYPE,
			SyncPackets.SyncManifest.CODEC, SyncPackets.SYNC_MANIFEST_LIMIT);
		PayloadTypeRegistry.clientboundPlay().register(SyncPackets.SyncFilePart.TYPE,
			SyncPackets.SyncFilePart.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(SyncPackets.SyncCacheStatus.TYPE,
			SyncPackets.SyncCacheStatus.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(SyncPackets.SyncAdmissionResult.TYPE,
			SyncPackets.SyncAdmissionResult.CODEC);
		NativeTailCapture.register();
		CoWorldLog.info("Common loading");
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
