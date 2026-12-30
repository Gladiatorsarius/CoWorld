package gladiatorsarius.coworld.server.sync;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.SessionReadiness;
import java.util.Map;
import java.util.UUID;
import java.util.Queue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;

import gladiatorsarius.coworld.common.config.CoWorldDefaults;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets.CacheDeclaration;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets.ManifestEntry;
import gladiatorsarius.coworld.common.protocol.ProtocolVersion;
import gladiatorsarius.coworld.common.protocol.SnapshotPackets;
import gladiatorsarius.coworld.common.protocol.SnapshotParts;
import gladiatorsarius.coworld.common.protocol.SyncPackets;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncAdmissionResult;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncCacheStatus;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncFilePart;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncManifest;
import gladiatorsarius.coworld.common.sync.ExecutionRoot;
import gladiatorsarius.coworld.common.sync.ExecutionSnapshot;
import gladiatorsarius.coworld.common.sync.FrozenExecutionSource;
import gladiatorsarius.coworld.common.sync.IdentityStore;
import gladiatorsarius.coworld.common.sync.ManifestBuilder;
import gladiatorsarius.coworld.common.sync.ManifestHashCache;
import gladiatorsarius.coworld.common.sync.RuntimeArtifactSelection;
import gladiatorsarius.coworld.common.sync.SelectedRoots;
import gladiatorsarius.coworld.common.sync.SyncAdmission;
import gladiatorsarius.coworld.common.sync.SyncFailure;
import gladiatorsarius.coworld.common.sync.SyncIdentity;
import gladiatorsarius.coworld.common.sync.TokenBucket;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import gladiatorsarius.coworld.server.rejoin.CacheCompatibilityValidator;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Drives execution-file admission for accepted sessions. It sends only the manifest and its
 * verified bytes; it never boots a sub-server, transfers world or player data, or grants ownership.
 */
public final class ServerSyncCoordinator implements SessionReadiness {
	private static final int PARTS_PER_TICK = 4;
	private static final String RUNTIME_MOD_ID = "minecraft";

	private static final int OUTBOUND_LOW_WATER = 8;
	private static final int OUTBOUND_HIGH_WATER = 64;

	private final Map<ServerPlayer, Session> sessions = new ConcurrentHashMap<>();
	private final SessionIndex<Session> sessionsById = new SessionIndex<>();
	/** The players a chunk snapshot may be queued for, kept past file admission: snapshots outlive it. */
	private final Map<ServerPlayer, SnapshotSession> snapshotSessions = new ConcurrentHashMap<>();
	private final ExecutorService manifestExecutor = boundedExecutor("coworld-sync-manifest", 16);
	/** Digests of this installation's execution files, reused while their size and modification time are unchanged. */
	private final ManifestHashCache manifestHashes = new ManifestHashCache();
	private final ExecutorService readExecutor = boundedExecutor("coworld-sync-read", 64);

	private static ExecutorService boundedExecutor(String name, int queued) {
		return new ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS,
			new ArrayBlockingQueue<>(queued), task -> {
				Thread thread = new Thread(task, name);
				thread.setDaemon(true);
				return thread;
			}, new ThreadPoolExecutor.AbortPolicy());
	}

	/**
	 * A session bound to nothing yet, so the index's lifecycle can be exercised without a server: what it guarantees
	 * is that a session is findable by its id from the moment it starts until it closes, and nothing else.
	 */
	static Session detachedSession(UUID sessionId, long limit, int maxPart) {
		Session session = new Session(new TokenBucket(limit, System::nanoTime), limit, maxPart);
		session.sessionId = sessionId;
		return session;
	}

	/**
	 * The session-id lookup a claim makes, without walking every live session.
	 *
	 * <p>A claim asks this once per candidate per unit, so the answer has to be a map get rather than a scan of every
	 * player's session. Removal names the instance it removes: a session that is closing must never drop the session
	 * that took over its id, which is exactly what a plain {@code remove(id)} would do on a rejoin that reuses one.
	 */
	static final class SessionIndex<T> {
		private final Map<UUID, T> byId = new ConcurrentHashMap<>();

		void bind(UUID sessionId, T session) {
			byId.put(sessionId, session);
		}

		void unbind(UUID sessionId, T session) {
			byId.remove(sessionId, session);
		}

		T get(UUID sessionId) {
			return sessionId == null ? null : byId.get(sessionId);
		}

		void clear() {
			byId.clear();
		}
	}

	static final class Session {
		private UUID sessionId;
		private volatile SyncAdmission admission;
		private final int maxPart;
		private final TokenBucket bucket;
		private final Queue<SyncFilePart> outbound = new ConcurrentLinkedQueue<>();
		private final AtomicBoolean reading = new AtomicBoolean();
		private volatile SyncManifest manifest;
		private CacheDeclaration declared;
		private volatile int failureReason;
		private volatile boolean closed;
		private final SyncSendLedger ledger = new SyncSendLedger();
		private boolean manifestSent;
		/** Written by the network thread when the client's cache status arrives, read by the tick thread. */
		private volatile boolean needsTransfer;
		/** Written by both threads: the tick loop and every received packet refresh it. */
		private volatile long lastProgress = System.nanoTime();
		/**
		 * When this session last wrote its state line. A transfer that stops between the manifest and the first file
		 * part leaves no trace otherwise: no part is logged, and the idle check is 120 s away, so a red client test
		 * shows a silent server for minutes. One line every few seconds names which half is stuck.
		 */
		private long lastHeartbeat = System.nanoTime();
		private int manifestBytes;
		private Future<?> manifestTask;
		private volatile boolean producerDone;
		private Future<?> readTask;
		/**
		 * Whether this admission ended with the session's execution files in place: a transfer this server sent, or a
		 * cache the client declared and this server verified. An ended admission keeps its binding, because a claim
		 * asks this session whether it is caught up long after the last part went out. Closing it here instead would
		 * answer every claim with "not ready", and no unit would ever be offered to the session it admitted.
		 */
		private volatile boolean admissionEnded;

		private final long limit;

		private Session(TokenBucket bucket, long limit, int maxPart) {
			this.bucket = bucket;
			this.limit = limit;
			this.maxPart = maxPart;
		}
	}

	/**
	 * One player's queued chunk snapshot and the limit it pays.
	 *
	 * <p>It is separate from the admission {@link Session} because file admission ends: that session is dropped once
	 * the execution files are admitted, while the chunks around the player still have to arrive. The bucket is the
	 * per-second limit the handshake accepted, so a snapshot is paced like any other traffic.
	 */
	private static final class SnapshotSession {
		private final UUID sessionId;
		private final TokenBucket bucket;
		private final long limit;
		private final SessionSnapshotParts parts = new SessionSnapshotParts();

		private SnapshotSession(UUID sessionId, TokenBucket bucket, long limit) {
			this.sessionId = sessionId;
			this.bucket = bucket;
			this.limit = limit;
		}
	}

	/**
	 * Whether this session has everything a claim needs: the admission ended - from a transfer this server sent, or
	 * from a cache it verified - the manifest producer is done, no read is in flight and nothing is left in the
	 * outbound queue. The unit is accepted because a caught-up session is caught up for every unit it holds; a
	 * per-unit answer would need a delta floor per unit, which this lane does not keep.
	 */
	/**
	 * Whether this session's execution files are admitted, whatever its catch-up has done so far.
	 *
	 * <p>This is the answer that lets a round offer a unit to a session that has not finished its transfer: the
	 * offer is what the destination needs in order to install that unit's chunks at all, so requiring the
	 * catch-up first would require the thing the offer produces.
	 */
	@Override
	public boolean admitted(UUID sessionId) {
		Session session = sessionById(sessionId);
		if (session == null || session.closed) {
			return false;
		}
		var admission = session.admission;
		return session.admissionEnded || (admission != null && admission.phase() == SyncAdmission.Phase.ADMITTED);
	}

	@Override
	public boolean caughtUp(UUID sessionId, TransferUnit unit) {
		Session session = sessionById(sessionId);
		if (session == null || session.closed) {
			return false;
		}
		var admission = session.admission;
		return (session.admissionEnded || (admission != null && admission.phase() == SyncAdmission.Phase.ADMITTED))
			&& session.producerDone && !session.reading.get() && session.outbound.isEmpty();
	}

	/**
	 * Registers the session and does every filesystem read and identity write on the manifest
	 * executor, so accepting a connection never blocks the server thread on disk or fsync.
	 */
	public void start(MinecraftServer server, ServerPlayer player, UUID sessionId, long syncSpeedLimit) {
		start(server, player, sessionId, syncSpeedLimit, null);
	}

	/**
	 * Starts one admission. {@code declared} is the cache the client reported in Hello, or null; it
	 * is only ever compared, never trusted, and a mismatch costs the ordinary manifest and transfer.
	 */
	public void start(MinecraftServer server, ServerPlayer player, UUID sessionId, long syncSpeedLimit,
					  CacheDeclaration declared) {
		Session session = new Session(new TokenBucket(syncSpeedLimit, System::nanoTime),
			syncSpeedLimit, SyncSendLedger.maxPartBytes(syncSpeedLimit));
		session.declared = declared;
		session.sessionId = sessionId;
		CoWorldLog.info("[sync] admission started player={} session={} limit={} declared={}",
			player.getGameProfile().name(), sessionId, syncSpeedLimit, declared != null);
		close(sessions.put(player, session));
		bindSession(session);
		snapshotSessions.put(player, new SnapshotSession(sessionId,
			new TokenBucket(syncSpeedLimit, System::nanoTime), syncSpeedLimit));
		try {
			session.manifestTask = manifestExecutor.submit(
				() -> buildManifestSafely(session, server, player, sessionId));
		} catch (RejectedExecutionException exception) {
			CoWorldLog.warn("[sync] manifest queue is full player={}",
				player.getGameProfile().name());
			close(session);
			sessions.remove(player);
		}
	}

	/**
	 * Runs one admission's manifest build. A task submitted to an executor keeps its exception in the Future and the
	 * session waits for a manifest that will never come, so everything the build can throw is caught here, the
	 * session is failed and the reason is logged.
	 */
	private void buildManifestSafely(Session session, MinecraftServer server, ServerPlayer player, UUID sessionId) {
		try {
			prepare(session, server, player, sessionId);
			CoWorldLog.info("[sync] manifest built player={} session={} bytes={}",
				player.getGameProfile().name(), sessionId, session.manifestBytes);
		} catch (RuntimeException | Error failure) {
			session.failureReason = SyncPackets.REJECT_UNSUPPORTED;
			CoWorldLog.warn("[sync] manifest build failed player={} error={}",
				player.getGameProfile().name(), failure.toString());
		}
	}

	private void prepare(Session session, MinecraftServer server, ServerPlayer player, UUID sessionId) {
		CoWorldLog.info("[sync] manifest building player={} session={}",
			player.getGameProfile().name(), sessionId);
		SelectedRoots roots;
		SyncIdentity identity;
		try {
			identity = new IdentityStore(server.getServerDirectory(),
				server.getWorldPath(LevelResource.ROOT)).loadOrCreate();
			roots = selectedRoots(server);
		} catch (IllegalArgumentException | SecurityException exception) {
			CoWorldLog.warn("[sync] admission unavailable player={} reason={}",
				player.getGameProfile().name(), exception.getMessage());
			session.failureReason = SyncPackets.REJECT_UNSUPPORTED;
			return;
		} catch (SyncFailure failure) {
			CoWorldLog.warn("[sync] admission unavailable player={} reason={}",
				player.getGameProfile().name(), failure.getMessage());
			session.failureReason = failure.reason();
			return;
		} catch (IOException exception) {
			CoWorldLog.warn("[sync] admission unavailable player={} reason={}",
				player.getGameProfile().name(), exception.getMessage());
			session.failureReason = SyncPackets.REJECT_WRITE_FAILURE;
			return;
		}
		if (session.closed) {
			return;
		}
		if (session.maxPart == 0) {
			session.failureReason = SyncPackets.REJECT_UNSUPPORTED;
			return;
		}
		buildManifest(session, player, roots, identity, sessionId);
	}

	private void buildManifest(Session session, ServerPlayer player, SelectedRoots roots,
							   SyncIdentity identity, UUID sessionId) {
		try {
			String release = CoWorldDefaults.releaseVersion();
			String minecraft = minecraftVersion();
			SyncPackets.RuntimeArtifact headerArtifact = new SyncPackets.RuntimeArtifact(
				roots.runtimeArtifact().getFileName().toString(), 1L, new byte[SyncPackets.HASH_BYTES]);
			int ceiling = (int) (session.limit > 0
				? Math.min(session.limit, SyncPackets.SYNC_MANIFEST_LIMIT) : SyncPackets.SYNC_MANIFEST_LIMIT);
			int headerBytes = encodedSize(manifest(sessionId, identity, release, minecraft, headerArtifact, List.of()));
			if (headerBytes > ceiling) {
				session.failureReason = SyncPackets.REJECT_UNSUPPORTED;
				return;
			}
			ExecutionSnapshot snapshot = new ManifestBuilder(manifestHashes).build(roots, ceiling - headerBytes);
			SyncManifest manifest = manifest(sessionId, identity, release, minecraft,
				snapshot.artifact(), snapshot.manifest());
			session.manifestBytes = encodedSize(manifest);
			if (session.manifestBytes > ceiling) {
				session.failureReason = SyncPackets.REJECT_UNSUPPORTED;
				return;
			}
			// A revision the client declared and this server would send needs no file to travel, and the manifest is
			// still sent for it: the client's cache-status answer is what ends the admission on both sides. Admitting
			// here instead left the client waiting for a manifest that never came, so its revision was never
			// published and no child was ever started from it on a join after the first.
			reusable(session, player, identity, release, minecraft, manifest);
			FrozenExecutionSource frozen = FrozenExecutionSource.capture(roots, manifest);
			session.admission = new SyncAdmission(sessionId, frozen, session.maxPart);
			if (session.closed) {
				session.admission.abort();
				return;
			}
			session.ledger.totalLength(snapshot.totalStoredBytes());
			session.manifest = manifest;
		} catch (SyncFailure failure) {
			session.failureReason = failure.reason();
		} catch (IOException exception) {
			session.failureReason = SyncPackets.REJECT_WRITE_FAILURE;
		} catch (IllegalArgumentException | ArithmeticException exception) {
			session.failureReason = SyncPackets.REJECT_UNSUPPORTED;
		}
	}

	/**
	 * Whether the revision this server just built is the one the client declared in Hello, which is the case where no
	 * file has to travel. The decision is named in the log and nothing else depends on it: the manifest goes out
	 * either way, and the admission ends on the client's own cache-status answer. The client wrote that record only
	 * after verifying its files, re-checks each declared file at the join, and the launch path hashes the revision
	 * again before any byte runs.
	 */
	private boolean reusable(Session session, ServerPlayer player, SyncIdentity identity, String release,
							 String minecraft, SyncManifest manifest) {
		if (session.declared == null) return false;
		CacheCompatibilityValidator.Decision decision = reuseDecision(session.declared, identity, release,
			minecraft, manifest);
		if (!decision.reusable()) {
			CoWorldLog.debug("[sync] declared cache not reusable player={} reason={}",
				player.getGameProfile().name(), decision.reason());
			return false;
		}
		CoWorldLog.debug("[sync] declared cache reusable player={}", player.getGameProfile().name());
		return true;
	}

	/** Whether a client's declared revision is exactly the one this server just built. */
	static CacheCompatibilityValidator.Decision reuseDecision(CacheDeclaration declared, SyncIdentity identity,
															 String release, String minecraft,
															 SyncManifest manifest) {
		return CacheCompatibilityValidator.decide(declared,
			new CacheCompatibilityValidator.Expectation(identity, release, minecraft,
				manifest.cacheFormatVersion(), manifest.hashFormatVersion(),
				manifest.schemaId(), manifest.schemaVersion()),
			manifest.manifest());
	}

	/** How often a live session writes its own state, so a stall is visible while it happens. */
	static final long HEARTBEAT_NANOS = 5_000_000_000L;

	/** How long a session may sit without a manifest before the admission is abandoned. */
	static final long MANIFEST_DEADLINE_NANOS = 60_000_000_000L;

	public void tick() {
		sessions.forEach((player, session) -> {
			// An ended admission has nothing left to send, age or retry. Its readiness is the claim's question, so the
			// idle check below must not abort a session that is kept only for that answer.
			if (session.admissionEnded) {
				return;
			}
			if (session.manifest == null && !session.closed
				&& System.nanoTime() - session.lastProgress >= MANIFEST_DEADLINE_NANOS) {
				CoWorldLog.warn("[sync] manifest deadline passed player={} session={}",
					player.getGameProfile().name(), session.sessionId);
				abort(player, session, SyncPackets.REJECT_UNSUPPORTED);
				return;
			}
			if (session.failureReason != 0) {
				abort(player, session, session.failureReason);
				return;
			}
			if (System.nanoTime() - session.lastProgress >= SyncAdmission.IDLE_TIMEOUT_NANOS) {
				abort(player, session, SyncPackets.REJECT_WRITE_FAILURE);
				return;
			}
			if (System.nanoTime() - session.lastHeartbeat >= HEARTBEAT_NANOS) {
				session.lastHeartbeat = System.nanoTime();
				// Read once: the admission is created on the manifest thread and is null until then.
				SyncAdmission admission = session.admission;
				CoWorldLog.info("[sync] session heartbeat player={} manifestSent={} needsTransfer={} phase={}"
						+ " outbound={} producerDone={} reading={} idleMs={}",
					player.getGameProfile().name(), session.manifestSent, session.needsTransfer,
					admission == null ? "none" : admission.phase().name(), session.outbound.size(),
					session.producerDone, session.reading.get(),
					TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - session.lastProgress));
			}
			SyncManifest manifest = session.manifest;
			if (manifest == null) {
				return;
			}
			if (!session.manifestSent) {
				if (!session.bucket.tryTake(session.manifestBytes)) {
					return;
				}
				ServerPlayNetworking.send(player, manifest);
				CoWorldLog.info("[sync] manifest sent player={} session={} bytes={}",
					player.getGameProfile().name(), session.sessionId, session.manifestBytes);
				try {
					session.admission.begin(manifest);
				} catch (SyncFailure failure) {
					abort(player, session, failure.reason());
					return;
				}
				session.manifestSent = true;
				session.lastProgress = System.nanoTime();
			}
			if (!session.needsTransfer) {
				return;
			}
			for (int i = 0; i < PARTS_PER_TICK; i++) {
				SyncFilePart part = session.outbound.peek();
				if (part == null) {
					break;
				}
				if (!session.bucket.tryTake(SyncPackets.PART_HEADER_BYTES + part.length())) {
					break;
				}
				session.outbound.poll();
				ServerPlayNetworking.send(player, part);
				session.ledger.sent(part);
				session.lastProgress = System.nanoTime();
			}
			if (session.outbound.size() < OUTBOUND_LOW_WATER && !session.producerDone
				&& session.admission.phase() == SyncAdmission.Phase.SENDING) {
				fillOutbound(session);
			}
		});
		snapshotSessions.forEach(this::sendSnapshotParts);
	}

	/**
	 * Queue a snapshot for this player's session, to be sent in parts that each pay the session's limit.
	 *
	 * <p>The queue holds one snapshot per session, so a newer snapshot replaces one that has not finished. A session
	 * whose limit cannot pay for one part refuses the snapshot outright: sending it would starve the queue forever
	 * without ever failing, and that is a configuration error, not a slow connection.
	 *
	 * @return true when the snapshot was queued
	 */
	/**
	 * Charge one relayed message to the session's transfer budget. A relay is bulk data the session did not ask for
	 * in a sync file, so it pays the same bucket as that session's sync traffic; a session with no live attempt has no
	 * budget to charge and is refused rather than sent to for free.
	 */
	public boolean chargeRelay(ServerPlayer player, int bytes) {
		var session = sessions.get(player);
		return session != null && session.bucket.tryTake(bytes);
	}

	/**
	 * Whether this player's session still has snapshot parts waiting to be sent, so a snapshot queued now would replace
	 * a set that has not finished. The receiver holds one assembly per session, so a replaced set is lost in full.
	 */
	public boolean snapshotBusy(ServerPlayer player) {
		SnapshotSession session = snapshotSessions.get(player);
		return session != null && session.parts.pending(session.sessionId);
	}

	/**
	 * Whether this player's execution files are still being admitted.
	 *
	 * <p>The child is started from the revision the client published, so until admission ends there is nothing on the
	 * client to install a chunk into: a capture taken now would sit in a queue that only the admission nobody is
	 * waiting for could drain, which is what grew the heap until the server died.
	 */
	public boolean admissionPending(ServerPlayer player) {
		return admissionPending(sessions.get(player));
	}

	/** Whether this session's execution files are still being admitted, which is what a capture waits for. */
	boolean admissionPending(Session session) {
		return session != null && !session.admissionEnded;
	}

	public boolean sendSnapshot(ServerPlayer player, SnapshotPackets.Snapshot snapshot) {
		SnapshotSession session = snapshotSessions.get(player);
		if (session == null) {
			return false;
		}
		boolean queued = session.parts.enqueue(session.sessionId, snapshot, session.limit);
		if (!queued) {
			CoWorldLog.warn("[sync] snapshot refused: the session limit cannot pay for one part");
		}
		return queued;
	}

	/**
	 * Sends the parts this session's bucket pays for, in order, and pays the session's limit for each one first.
	 *
	 * <p>The bucket is the pacing: a 16 MiB snapshot is spread over the ticks the session's limit needs instead of
	 * arriving as one unbudgeted send, and a part the bucket cannot pay for waits for the next tick. The session's
	 * progress timer still moves with every file part, so a slow snapshot is not mistaken for a stalled session.
	 */
	private void sendSnapshotParts(ServerPlayer player, SnapshotSession session) {
		session.parts.drain(session.sessionId, session.bucket, part -> ServerPlayNetworking.send(player, part));
	}

	/**
	 * Reads and hashes the next parts on a background thread, so the server tick only hands already
	 * prepared bytes to the connection. Reading stops as soon as the session closes.
	 */
	private void fillOutbound(Session session) {
		if (session.closed || !session.reading.compareAndSet(false, true)) {
			return;
		}
		try {
			startRead(session);
		} catch (RejectedExecutionException exception) {
			session.reading.set(false);
			CoWorldLog.warn("[sync] read queue saturated; declining the session");
			session.failureReason = SyncPackets.REJECT_WRITE_FAILURE;
		}
	}

	private void startRead(Session session) {
		session.readTask = readExecutor.submit(() -> {
			try {
				while (!session.closed && session.outbound.size() < OUTBOUND_HIGH_WATER) {
					SyncFilePart part = session.admission.nextPart();
					if (part == null) {
						session.producerDone = true;
						return;
					}
					if (session.closed) {
						return;
					}
					session.outbound.add(part);
				}
			} catch (SyncFailure failure) {
				session.failureReason = failure.reason();
			} catch (IOException exception) {
				session.failureReason = SyncPackets.REJECT_WRITE_FAILURE;
			} finally {
				session.reading.set(false);
			}
		});
	}

	public void onCacheStatus(ServerPlayer player, SyncCacheStatus status) {
		Session session = sessions.get(player);
		// Logged before the session lookup, so a status that arrives for a player this coordinator holds no session for
		// is visible: that is exactly what a session keyed by a replaced player looks like from here.
		CoWorldLog.info("[sync] cache status received player={} cached={} session={}",
			player.getGameProfile().name(), status.cached(), session != null);
		if (session == null) {
			return;
		}
		if (!matchesOffer(session, status.sessionId(), status.revisionId()) || session.needsTransfer) {
			abort(player, session, SyncPackets.REJECT_PROTOCOL_VIOLATION);
			return;
		}
		if (!status.cached()) {
			session.needsTransfer = true;
			session.lastProgress = System.nanoTime();
			return;
		}
		admit(session);
		CoWorldLog.info("[sync] execution files admitted from cache player={}", player.getGameProfile().name());
	}

	private static boolean matchesOffer(Session session, UUID sessionId, byte[] revisionId) {
		return session.manifestSent && session.manifest.sessionId().equals(sessionId)
			&& Arrays.equals(session.manifest.revisionId(), revisionId);
	}

	public void onResult(ServerPlayer player, SyncAdmissionResult result) {
		Session session = sessions.get(player);
		if (session == null) {
			return;
		}
		if (!matchesOffer(session, result.sessionId(), result.revisionId())) {
			abort(player, session, SyncPackets.REJECT_PROTOCOL_VIOLATION);
			return;
		}
		if (session.ledger.decide(result) == SyncSendLedger.Decision.ABORT_PROTOCOL_VIOLATION) {
			CoWorldLog.warn("[sync] client accepted before the last part went out player={}",
				player.getGameProfile().name());
			abort(player, session, SyncPackets.REJECT_PROTOCOL_VIOLATION);
			return;
		}
		applyResult(player, session, result);
	}

	/** Applies a result only after the tick actually handed the final part to the connection. */
	private void applyResult(ServerPlayer player, Session session, SyncAdmissionResult result) {
		SyncAdmission admission = session.admission;
		if (admission == null) {
			CoWorldLog.warn("[sync] result before the session prepared player={}",
				player.getGameProfile().name());
			close(session);
			sessions.remove(player);
			return;
		}
		try {
			admission.onResult(result);
		} catch (SyncFailure failure) {
			abort(player, session, failure.reason());
			return;
		}
		if (result.accepted()) {
			admit(session);
			CoWorldLog.info("[sync] execution files admitted player={}", player.getGameProfile().name());
		} else {
			CoWorldLog.warn("[sync] admission declined player={} reason={}",
				player.getGameProfile().name(), result.reasonName());
			close(session);
			sessions.remove(player, session);
		}
	}

	public void disconnect(ServerPlayer player) {
		Session session = sessions.remove(player);
		close(session);
		snapshotSessions.remove(player);
	}

	public void stop() {
		sessions.values().forEach(this::close);
		sessions.clear();
		sessionsById.clear();
		snapshotSessions.clear();
		manifestExecutor.shutdownNow();
		readExecutor.shutdownNow();
	}

	/**
	 * Ends one admission with the session's execution files in place. Both ways an admission can end - a transfer
	 * this server sent, and a cache the client declared and this server verified - land here, so they cannot answer a
	 * claim's readiness question differently. The session keeps its binding and its place in the player's map: a claim
	 * reads readiness from it for as long as the session lives, and a relay is still charged to its budget.
	 */
	void admit(Session session) {
		session.admissionEnded = true;
		session.producerDone = true;
		session.lastProgress = System.nanoTime();
	}

	void close(Session session) {
		if (session == null) {
			return;
		}
		session.closed = true;
		unbindSession(session);
		if (session.readTask != null) {
			session.readTask.cancel(true);
		}
		if (session.manifestTask != null) {
			session.manifestTask.cancel(true);
		}
		session.outbound.clear();
		SyncAdmission admission = session.admission;
		if (admission != null) {
			admission.abort();
		}
	}

	/**
	 * Binds a session under its id. Every session a claim may find is bound here and nowhere else, so the bind and the
	 * unbind below are the whole of the index's lifecycle.
	 */
	void bindSession(Session session) {
		sessionsById.bind(session.sessionId, session);
	}

	/** Unbinds a session, naming the instance so a session that closed cannot drop the one that took its id. */
	void unbindSession(Session session) {
		if (session.sessionId == null) {
			return;
		}
		sessionsById.unbind(session.sessionId, session);
	}

	/** The session bound under this id, or null once it has closed. */
	Session sessionById(UUID sessionId) {
		return sessionsById.get(sessionId);
	}

	/**
	 * Where one session's admission stands, in one word, for a caller that has to say why nothing was offered for
	 * it. A session the index does not hold is {@code none}, one whose admission ended is {@code ended}, one whose
	 * manifest is still being built is {@code preparing}, and the rest answer the admission's own phase.
	 */
	public String phaseOf(UUID sessionId) {
		Session session = sessionById(sessionId);
		if (session == null) {
			return "none";
		}
		if (session.admissionEnded) {
			return "ended";
		}
		var admission = session.admission;
		return admission == null ? "preparing" : admission.phase().name().toLowerCase(java.util.Locale.ROOT);
	}

	private void abort(ServerPlayer player, Session session, int reason) {
		CoWorldLog.warn("[sync] admission aborted player={} reason={}",
			player.getGameProfile().name(), reason);
		tellClientOfRejection(player, session, reason);
		close(session);
		sessions.remove(player);
		// An aborted admission will never be followed by a child, so the queue it was filling goes with it.
		SnapshotSession snapshots = snapshotSessions.remove(player);
		if (snapshots != null) {
			snapshots.parts.drop(session.sessionId);
		}
	}

	/**
	 * Tells the client why its admission ended. A client that is only disconnected waits for a manifest it will
	 * never see; the rejection is what turns that wait into a stated reason. The send is wrapped because a connection
	 * that is already gone must not take the tick down with it.
	 */
	private void tellClientOfRejection(ServerPlayer player, Session session, int reason) {
		if (session.sessionId == null) {
			return;
		}
		int stated = Math.clamp(reason, SyncPackets.REJECT_HASH_MISMATCH, SyncPackets.REJECT_REVISION_CHANGED);
		byte[] revision = new byte[SyncPackets.HASH_BYTES];
		try {
			ServerPlayNetworking.send(player,
				SyncPackets.SyncAdmissionResult.reject(session.sessionId, revision, stated));
		} catch (RuntimeException failure) {
			CoWorldLog.warn("[sync] rejection not sent player={} reason={}",
				player.getGameProfile().name(), stated);
		}
	}

	private static SyncManifest manifest(UUID sessionId, SyncIdentity identity, String release, String minecraft,
										 SyncPackets.RuntimeArtifact artifact,
										 List<ManifestEntry> entries) {
		return new SyncManifest(sessionId, identity.serverId(), identity.worldId(), release, minecraft,
			ProtocolVersion.V1_SCHEMA_VERSION, ProtocolVersion.V1_SCHEMA_VERSION,
			ProtocolVersion.V1_SCHEMA_ID, ProtocolVersion.V1_SCHEMA_VERSION, artifact, entries);
	}

	private static int encodedSize(SyncManifest manifest) {
		net.minecraft.network.FriendlyByteBuf buf = new net.minecraft.network.FriendlyByteBuf(
			io.netty.buffer.Unpooled.buffer());
		try {
			SyncManifest.CODEC.encode(buf, manifest);
			return buf.readableBytes();
		} finally {
			buf.release();
		}
	}

	public static SelectedRoots selectedRoots(MinecraftServer server) throws SyncFailure {
		return new SelectedRoots(executionRoots(server.getServerDirectory()), runtimeArtifact());
	}

	/**
	 * One execution root on its own, for a caller that reads exactly one of them. The redstone rule registry and the
	 * mod-state evidence read the mods root and nothing else, and they must not be refused because a directory they
	 * never open is missing: a dedicated server install has no launcher-side versions directory, and gating the rule
	 * registry on it left every claim round without a seed, so nothing was ever offloaded.
	 */
	public static ExecutionRoot executionRoot(MinecraftServer server, int kind) throws SyncFailure {
		return executionRoot(server.getServerDirectory(), kind);
	}

	/** The same for a server directory, which is what a test can supply. */
	static ExecutionRoot executionRoot(Path serverDirectory, int kind) throws SyncFailure {
		java.util.Objects.requireNonNull(serverDirectory, "serverDirectory");
		Path install = serverDirectory.toAbsolutePath().normalize();
		Path base = switch (kind) {
			case ExecutionRoot.MODS -> install.resolve("mods");
			case ExecutionRoot.CONFIG -> install.resolve("config");
			case ExecutionRoot.VERSIONS -> install.resolve("versions");
			case ExecutionRoot.LIBRARIES -> install.resolve("libraries");
			default -> throw SyncFailure.unsupported("unknown execution root kind: " + kind);
		};
		if (!Files.isDirectory(base)) {
			throw SyncFailure.unsupported("selected root is missing: " + base);
		}
		return new ExecutionRoot(kind, base);
	}

	/**
	 * The execution roots this installation actually has, in manifest order.
	 *
	 * <p>{@code docs/sync.md} scopes the transfer to the roots the installation has, not to four names it must carry:
	 * a dedicated server has no launcher-side {@code versions} directory, and an installation that vendors its
	 * libraries has no {@code libraries} directory either, so a root that is not there contributes no entries instead
	 * of refusing every session. {@code mods} is the one root whose absence is fatal - the mod-state rule already
	 * treats a server whose mods root cannot be read as having no evidence, and no evidence vetoes the child launch.
	 */
	static List<ExecutionRoot> executionRoots(Path serverDirectory) throws SyncFailure {
		Path install = serverDirectory.toAbsolutePath().normalize();
		List<ExecutionRoot> roots = new java.util.ArrayList<>(4);
		for (int kind : new int[]{ExecutionRoot.MODS, ExecutionRoot.CONFIG, ExecutionRoot.VERSIONS,
				ExecutionRoot.LIBRARIES}) {
			Path base = install.resolve(ExecutionRoot.name(kind));
			if (Files.isDirectory(base)) {
				roots.add(new ExecutionRoot(kind, base));
			}
		}
		if (roots.isEmpty() || roots.getFirst().rootKind() != ExecutionRoot.MODS) {
			throw SyncFailure.unsupported("the installation has no mods root: " + install.resolve("mods"));
		}
		return List.copyOf(roots);
	}

	/**
	 * The selected roots this server directory does not have, by name, in the order the manifest reads them. A server
	 * that is missing one cannot build a manifest, so no client is admitted and nothing is ever offloaded; the caller
	 * says which ones, because the alternative is a server that looks ready and silently does nothing.
	 */
	public static java.util.List<String> missingRoots(Path serverDirectory) {
		Path install = java.util.Objects.requireNonNull(serverDirectory, "serverDirectory")
			.toAbsolutePath().normalize();
		var missing = new java.util.ArrayList<String>();
		for (var root : java.util.List.of(
			java.util.Map.entry(ExecutionRoot.MODS, "mods"),
			java.util.Map.entry(ExecutionRoot.CONFIG, "config"),
			java.util.Map.entry(ExecutionRoot.VERSIONS, "versions"),
			java.util.Map.entry(ExecutionRoot.LIBRARIES, "libraries"))) {
			if (!Files.isDirectory(install.resolve(root.getValue()))) missing.add(root.getValue());
		}
		return java.util.List.copyOf(missing);
	}

	/**
	 * The runtime artifact is proven by the jar's own version metadata and dedicated entry point.
	 * An ambiguous or missing match declines admission instead of guessing.
	 */
	private static Path runtimeArtifact() throws SyncFailure {
		ModContainer minecraft = FabricLoader.getInstance().getModContainer(RUNTIME_MOD_ID)
			.orElseThrow(() -> SyncFailure.unsupported("minecraft mod container is unavailable"));
		String version = minecraft.getMetadata().getVersion().getFriendlyString();
		return RuntimeArtifactSelection.select(minecraft.getOrigin().getPaths(), version);
	}

	public static String minecraftVersion() throws SyncFailure {
		return FabricLoader.getInstance().getModContainer(RUNTIME_MOD_ID)
			.map(container -> container.getMetadata().getVersion().getFriendlyString())
			.orElseThrow(() -> SyncFailure.unsupported("minecraft mod container is unavailable"));
	}
}
