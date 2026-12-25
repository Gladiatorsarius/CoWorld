package gladiatorsarius.coworld.client.sync;

import java.io.IOException;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import gladiatorsarius.coworld.client.log.CoWorldLog;
import gladiatorsarius.coworld.common.protocol.SyncPackets;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncAdmissionResult;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncFilePart;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncManifest;
import gladiatorsarius.coworld.common.sync.CacheUsage;
import gladiatorsarius.coworld.common.sync.SyncAllowance;
import gladiatorsarius.coworld.common.sync.SyncAttempt;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

/**
 * Binds the execution-file admission exchange to one play connection. The client thread only accepts
 * payloads and sends the single result; one background thread owns all disk work for the current
 * attempt, and every callback carries the connection generation it belongs to.
 */
public final class ClientSyncBridge {
	private static final int PENDING_PARTS = 256;

	private final ExecutorService writeExecutor = new ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS,
		new ArrayBlockingQueue<>(PENDING_PARTS), task -> {
			Thread thread = new Thread(task, "coworld-sync-io");
			thread.setDaemon(true);
			return thread;
		}, new ThreadPoolExecutor.AbortPolicy());

	private volatile SyncAttempt attempt;
	private UUID acceptedSession;
	private long generation;
	private long diskAllowance;
	private long acceptedAllowance;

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

	/** Binds the bridge to the session the handshake accepted; a repeat of it changes nothing. */
	public void accept(UUID sessionId) {
		if (sessionId != null && sessionId.equals(acceptedSession)) {
			CoWorldLog.warn("[sync] repeated Accept for the same session; keeping the current attempt");
			return;
		}
		retire();
		generation++;
		acceptedSession = sessionId;
		acceptedAllowance = diskAllowance;
	}

	/** Ends the connection: the attempt is retired and its cleanup runs after any in-flight write. */
	public void disconnect() {
		retire();
		generation++;
		acceptedSession = null;
		acceptedAllowance = 0L;
	}

	private void onManifest(SyncManifest manifest) {
		if (acceptedSession == null || !acceptedSession.equals(manifest.sessionId())) {
			CoWorldLog.warn("[sync] manifest for an unaccepted session; refusing it");
			ClientPlayNetworking.send(SyncAdmissionResult.reject(manifest.sessionId(),
				manifest.revisionId(), SyncPackets.REJECT_PROTOCOL_VIOLATION));
			return;
		}
		if (attempt != null) {
			CoWorldLog.warn("[sync] manifest while an attempt is open; ignoring it");
			return;
		}
		Path cacheRoot = FabricLoader.getInstance().getGameDir().resolve("coworld-cache")
			.resolve(manifest.serverUuid().toString()).resolve(manifest.worldUuid().toString());
		SyncAttempt created = new SyncAttempt(generation, manifest.sessionId(), cacheRoot,
			this::newAllowance,
			value -> {
				SyncAttempt current = attempt;
				return current != null && current.generation() == value;
			},
			ClientPlayNetworking::send,
			writeExecutor,
			task -> Minecraft.getInstance().execute(task));
		attempt = created;
		created.open(manifest);
	}

	private void onPart(SyncFilePart part) {
		SyncAttempt current = attempt;
		if (current == null) {
			CoWorldLog.warn("[sync] part without an open attempt");
			return;
		}
		current.part(part);
	}

	/** Uses the declaration frozen when the connection was accepted, never a later disk reading. */
	private SyncAllowance newAllowance() {
		Path allCaches = FabricLoader.getInstance().getGameDir().resolve("coworld-cache");
		long declared = acceptedAllowance;
		try {
			long usable = CacheUsage.usableBytes(allCaches);
			long capacity = Math.min(declared, usable);
			return new SyncAllowance(capacity, Math.min(capacity,
				CacheUsage.committedBytes(allCaches)));
		} catch (IOException exception) {
			CoWorldLog.warn("[sync] cache usage unavailable, refusing the offer detail={}",
				exception.getMessage());
			throw new IllegalStateException("cache usage unavailable", exception);
		}
	}

	private void retire() {
		SyncAttempt current = attempt;
		attempt = null;
		if (current != null) {
			current.close();
		}
	}
}
