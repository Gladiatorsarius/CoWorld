package gladiatorsarius.coworld.client.sync;

import java.io.IOException;
import java.nio.file.Path;
import java.util.UUID;

import gladiatorsarius.coworld.client.log.CoWorldLog;
import gladiatorsarius.coworld.common.protocol.SyncPackets;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncAdmissionResult;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncFilePart;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncManifest;
import gladiatorsarius.coworld.common.sync.CachePublisher;
import gladiatorsarius.coworld.common.sync.CacheUsage;
import gladiatorsarius.coworld.common.sync.ClientSyncReceiver;
import gladiatorsarius.coworld.common.sync.SyncAllowance;
import gladiatorsarius.coworld.common.sync.SyncFailure;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Receives the execution-file revision into an isolated per-server cache. It only stages, verifies
 * and publishes files; it never loads them or starts an integrated server. Everything it accepts is
 * bound to the session the handshake accepted on this connection.
 */
public final class ClientSyncBridge {
	private UUID acceptedSession;
	private long diskAllowance;
	private boolean attempted;
	private SyncAllowance allowance;
	private ClientSyncReceiver receiver;

	public void register() {
		ClientPlayNetworking.registerGlobalReceiver(SyncManifest.TYPE, (payload, context) ->
			context.client().execute(() -> onManifest(payload)));
		ClientPlayNetworking.registerGlobalReceiver(SyncFilePart.TYPE, (payload, context) ->
			context.client().execute(() -> onPart(payload)));
	}

	/** Records the disk allowance this connection declared in Hello, before any revision arrives. */
	public void configure(long declaredAllowance) {
		diskAllowance = Math.max(0, declaredAllowance);
	}

	/** Records the session the handshake accepted; only that session may offer one revision. */
	public void accept(UUID sessionId) {
		abortReceiver();
		acceptedSession = sessionId;
		attempted = false;
	}

	/** Drops any staged revision when the connection ends. */
	public void disconnect() {
		abortReceiver();
		acceptedSession = null;
		attempted = false;
		allowance = null;
	}

	private void onManifest(SyncManifest manifest) {
		if (acceptedSession == null || !acceptedSession.equals(manifest.sessionId())) {
			CoWorldLog.warn("[sync] manifest for an unaccepted session; refusing it");
			ClientPlayNetworking.send(SyncAdmissionResult.reject(manifest.sessionId(),
				manifest.revisionId(), SyncPackets.REJECT_PROTOCOL_VIOLATION));
			return;
		}
		if (receiver != null || attempted) {
			CoWorldLog.warn("[sync] manifest while a revision is in flight or done; ignoring it");
			return;
		}
		attempted = true;
		try {
			Path cacheRoot = FabricLoader.getInstance().getGameDir().resolve("coworld-cache")
				.resolve(manifest.serverUuid().toString()).resolve(manifest.worldUuid().toString());
			CachePublisher publisher = new CachePublisher(cacheRoot);
			if (allowance == null) {
				Path allCaches = FabricLoader.getInstance().getGameDir().resolve("coworld-cache");
				allowance = new SyncAllowance(diskAllowance,
					Math.min(diskAllowance, CacheUsage.committedBytes(allCaches)));
			}
			receiver = new ClientSyncReceiver(publisher, allowance);
			receiver.onManifest(manifest);
			CoWorldLog.debug("[sync] manifest received session={} entries={}",
				manifest.sessionId(), manifest.manifest().size());
		} catch (SyncFailure failure) {
			fail(manifest.sessionId(), manifest.revisionId(), failure.reason(), failure.getMessage());
		} catch (IOException exception) {
			fail(manifest.sessionId(), manifest.revisionId(), SyncPackets.REJECT_WRITE_FAILURE,
				exception.getMessage());
		}
	}

	private void onPart(SyncFilePart part) {
		if (receiver == null) {
			CoWorldLog.warn("[sync] part without a manifest");
			return;
		}
		try {
			receiver.onPart(part);
			if (receiver.isComplete()) {
				receiver.finish();
				ClientPlayNetworking.send(SyncAdmissionResult.accept(part.sessionId(), part.revisionId()));
				CoWorldLog.info("[sync] execution files admitted");
				receiver = null;
			}
		} catch (SyncFailure failure) {
			fail(part.sessionId(), part.revisionId(), failure.reason(), failure.getMessage());
		} catch (IOException exception) {
			fail(part.sessionId(), part.revisionId(), SyncPackets.REJECT_WRITE_FAILURE,
				exception.getMessage());
		}
	}

	private void abortReceiver() {
		if (receiver != null) {
			try {
				receiver.abort();
			} catch (IOException exception) {
				CoWorldLog.warn("[sync] staging cleanup failed detail={}", exception.getMessage());
			}
		}
		receiver = null;
	}

	private void fail(UUID sessionId, byte[] revisionId, int reason, String message) {
		CoWorldLog.warn("[sync] admission failed reason={} detail={}", reason, message);
		try {
			if (receiver != null) {
				receiver.abort();
			}
		} catch (IOException exception) {
			CoWorldLog.warn("[sync] staging cleanup failed detail={}", exception.getMessage());
		}
		receiver = null;
		ClientPlayNetworking.send(SyncAdmissionResult.reject(sessionId, revisionId, reason));
	}
}
