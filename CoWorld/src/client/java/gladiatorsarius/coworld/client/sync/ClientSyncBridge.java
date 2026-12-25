package gladiatorsarius.coworld.client.sync;

import java.io.IOException;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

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
import net.minecraft.client.Minecraft;

/**
 * Receives the execution-file revision into an isolated per-server cache. Writes and hashes run on
 * one bounded background thread; the client thread only accepts payloads and sends the result. It
 * never loads or executes the published files.
 */
public final class ClientSyncBridge {
	private static final int PENDING_PARTS = 256;

	private final ExecutorService ioExecutor = new ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS,
		new ArrayBlockingQueue<>(PENDING_PARTS), task -> {
			Thread thread = new Thread(task, "coworld-sync-io");
			thread.setDaemon(true);
			return thread;
		}, new ThreadPoolExecutor.AbortPolicy());

	private UUID acceptedSession;
	private long diskAllowance;
	private boolean attempted;
	private SyncAllowance allowance;
	private volatile ClientSyncReceiver receiver;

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
		if (sessionId != null && sessionId.equals(acceptedSession)) {
			CoWorldLog.warn("[sync] repeated Accept for the same session; keeping the current attempt");
			return;
		}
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
			if (allowance == null) {
				Path allCaches = FabricLoader.getInstance().getGameDir().resolve("coworld-cache");
				allowance = new SyncAllowance(diskAllowance,
					Math.min(diskAllowance, CacheUsage.committedBytes(allCaches)));
			}
			receiver = new ClientSyncReceiver(new CachePublisher(cacheRoot), allowance);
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
		ClientSyncReceiver active = receiver;
		if (active == null) {
			CoWorldLog.warn("[sync] part without a manifest");
			return;
		}
		try {
			ioExecutor.execute(() -> handlePart(active, part));
		} catch (RejectedExecutionException exception) {
			fail(active, part.sessionId(), part.revisionId(), SyncPackets.REJECT_WRITE_FAILURE,
				"the sync write queue is full");
		}
	}

	private void handlePart(ClientSyncReceiver active, SyncFilePart part) {
		if (receiver != active) {
			return;
		}
		try {
			active.onPart(part);
			if (!active.isComplete()) {
				return;
			}
			active.finish();
			onClientThread(() -> admitted(active, part));
		} catch (SyncFailure failure) {
			onClientThread(() -> fail(active, part.sessionId(), part.revisionId(), failure.reason(),
				failure.getMessage()));
		} catch (IOException exception) {
			onClientThread(() -> fail(active, part.sessionId(), part.revisionId(),
				SyncPackets.REJECT_WRITE_FAILURE, exception.getMessage()));
		}
	}

	private void admitted(ClientSyncReceiver active, SyncFilePart part) {
		if (receiver != active) {
			return;
		}
		receiver = null;
		ClientPlayNetworking.send(SyncAdmissionResult.accept(part.sessionId(), part.revisionId()));
		CoWorldLog.info("[sync] execution files admitted");
	}

	private static void onClientThread(Runnable task) {
		Minecraft.getInstance().execute(task);
	}

	/** Drops the current receiver; its cleanup runs on the write thread, after any in-flight work. */
	private void abortReceiver() {
		ClientSyncReceiver active = receiver;
		receiver = null;
		if (active == null) {
			return;
		}
		try {
			ioExecutor.execute(() -> discard(active));
		} catch (RejectedExecutionException exception) {
			discard(active);
		}
	}

	private void discard(ClientSyncReceiver active) {
		try {
			active.abort();
		} catch (IOException exception) {
			CoWorldLog.warn("[sync] staging cleanup failed detail={}", exception.getMessage());
		}
	}

	private void fail(UUID sessionId, byte[] revisionId, int reason, String message) {
		fail(receiver, sessionId, revisionId, reason, message);
	}

	private void fail(ClientSyncReceiver active, UUID sessionId, byte[] revisionId, int reason,
					  String message) {
		if (active != null && receiver != active) {
			return;
		}
		CoWorldLog.warn("[sync] admission failed reason={} detail={}", reason, message);
		abortReceiver();
		ClientPlayNetworking.send(SyncAdmissionResult.reject(sessionId, revisionId, reason));
	}
}
