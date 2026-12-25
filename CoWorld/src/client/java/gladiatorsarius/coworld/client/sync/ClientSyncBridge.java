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
import gladiatorsarius.coworld.common.sync.SyncAdmission;
import gladiatorsarius.coworld.common.sync.SyncAllowance;
import gladiatorsarius.coworld.common.sync.SyncAttempt;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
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
	private long lastProgress;

	public void register() {
		ClientTickEvents.END_CLIENT_TICK.register(client -> expireIdle());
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
		lastProgress = System.nanoTime();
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
		long declaration = acceptedAllowance;
		SyncAttempt created = new SyncAttempt(generation, manifest.sessionId(), cacheRoot,
			() -> newAllowance(cacheRoot, declaration),
			value -> {
				SyncAttempt current = attempt;
				return current != null && current.generation() == value;
			},
			ClientPlayNetworking::send,
			ClientPlayNetworking::send,
			writeExecutor,
			task -> Minecraft.getInstance().execute(task));
		lastProgress = System.nanoTime();
		attempt = created;
		created.open(manifest);
	}

	private void onPart(SyncFilePart part) {
		SyncAttempt current = attempt;
		if (current == null) {
			CoWorldLog.warn("[sync] part without an open attempt");
			return;
		}
		if (current.sessionId().equals(part.sessionId()) && !current.isTerminal()) {
			lastProgress = System.nanoTime();
		}
		current.part(part);
	}

	/** Uses the declaration frozen when the connection was accepted, never a later disk reading. */
	private void expireIdle() {
		SyncAttempt current = attempt;
		if (acceptedSession != null && (current == null || !current.isTerminal())
			&& System.nanoTime() - lastProgress >= SyncAdmission.IDLE_TIMEOUT_NANOS) {
			disconnect();
		}
	}

	private SyncAllowance newAllowance(Path cacheRoot, long declared) {
		Path allCaches = FabricLoader.getInstance().getGameDir().resolve("coworld-cache");
		try {
			long usable = CacheUsage.usableBytes(cacheRoot);
			long committed = CacheUsage.committedBytes(allCaches);
			long remaining = declared - Math.min(declared, committed);
			return new SyncAllowance(Math.min(remaining, usable));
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
