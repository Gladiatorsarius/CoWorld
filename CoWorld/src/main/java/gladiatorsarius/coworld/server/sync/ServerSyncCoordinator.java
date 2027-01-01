package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.common.CoWorldCommon;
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
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;

import gladiatorsarius.coworld.common.config.CoWorldDefaults;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets.CacheDeclaration;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets.ManifestEntry;
import gladiatorsarius.coworld.common.hash.ChunkSnapshotCapture;
import gladiatorsarius.coworld.common.protocol.ProtocolVersion;
import gladiatorsarius.coworld.common.protocol.SnapshotPackets;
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
		/** Admitted from a cache this server confirmed, so there is nothing to send and nothing to wait for. */
		private volatile boolean cacheAdmitted;
		private final SyncSendLedger ledger = new SyncSendLedger();
		private boolean manifestSent;
		private boolean needsTransfer;
		private long lastProgress = System.nanoTime();
		private int manifestBytes;
		private Future<?> manifestTask;
		private volatile boolean producerDone;
		private Future<?> readTask;
		/**
		 * The file set this session's manifest was built from. A session admitted from cache keeps it: the client's
		 * own answer about that cache arrives after this server has already decided, and a client that cannot stand
		 * behind the revision it declared needs the transfer this is the source of.
		 */
		private FrozenExecutionSource frozen;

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
	 * Whether this session has everything a claim needs: the admission is past sending, the manifest producer
	 * is done, no read is in flight and nothing is left in the outbound queue. The unit is accepted because a
	 * caught-up session is caught up for every unit it holds; a per-unit answer would need a delta floor per
	 * unit, which this lane does not keep.
	 */
	@Override
	public boolean caughtUp(UUID sessionId, TransferUnit unit) {
		Session session = sessionById(sessionId);
		if (session == null || session.closed) {
			return false;
		}
		return readyForClaim(session.cacheAdmitted, session.admission, session.producerDone,
			session.reading.get(), session.outbound.isEmpty());
	}

	/**
	 * Whether a session holds everything a claim needs. A session admitted from cache never sent a manifest and
	 * has no admission to be ADMITTED, but its files are in place and nothing is in flight, which is the same
	 * state a finished transfer ends in.
	 */
	static boolean readyForClaim(boolean cacheAdmitted, SyncAdmission admission, boolean producerDone,
								 boolean reading, boolean outboundEmpty) {
		if (cacheAdmitted) {
			return true;
		}
		return admission != null && admission.phase() == SyncAdmission.Phase.ADMITTED
			&& producerDone && !reading && outboundEmpty;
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
		close(sessions.put(player, session));
		bindSession(session);
		snapshotSessions.put(player, new SnapshotSession(sessionId,
			new TokenBucket(syncSpeedLimit, System::nanoTime), syncSpeedLimit));
		try {
			session.manifestTask = manifestExecutor.submit(
				() -> prepare(session, server, player, sessionId));
		} catch (RejectedExecutionException exception) {
			CoWorldLog.warn("[sync] manifest queue is full player={}",
				player.getGameProfile().name());
			close(session);
			sessions.remove(player);
		}
	}

	private void prepare(Session session, MinecraftServer server, ServerPlayer player, UUID sessionId) {
		SelectedRoots roots;
		SyncIdentity identity;
		try {
			// The records this admission reads, before and after it reads them: a world that is given a second identity
			// in one server process is either a directory that was recreated (its record and marker both absent, and
			// its level file written after the session that used it) or a record that did not survive its own write.
			// The two want opposite fixes, and nothing else in the log tells them apart.
			Path worldSave = server.getWorldPath(LevelResource.ROOT);
			String recordsBefore = IdentityStore.describe(worldSave);
			// One identity per process and save: the manifest a client is given is built from this same one, so the
			// world it is handed cannot be refused as another world when it rejoins.
			identity = IdentityStore.shared(server.getServerDirectory(), worldSave);
			CoWorldLog.debug("[sync] identity records save={} before={} after={}", worldSave, recordsBefore,
				IdentityStore.describe(worldSave));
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
		// The identity this session is admitted under, with the save it was read from: a rejoin whose declared world is
		// refused as another world can only be told apart from a client holding the wrong one by naming both sides.
		CoWorldLog.debug("[sync] identity server={} world={} save={}", identity.serverId(), identity.worldId(),
			server.getWorldPath(LevelResource.ROOT));
		if (session.maxPart == 0) {
			session.failureReason = SyncPackets.REJECT_UNSUPPORTED;
			return;
		}
		buildManifest(session, player, roots, identity, sessionId);
	}

	private void buildManifest(Session session, ServerPlayer player, SelectedRoots roots,
							   SyncIdentity identity, UUID sessionId) {
		try {
			String release = CoWorldCommon.releaseVersion();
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
			// Captured before the reuse decision: a session that is admitted from cache may still have to send this
			// manifest's files, and the client's answer about its cache is the message that decides it.
			FrozenExecutionSource frozen = FrozenExecutionSource.capture(roots, manifest);
			session.frozen = frozen;
			if (reused(session, player, identity, release, minecraft, manifest)) {
				return;
			}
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
	 * Accepts a declared revision this server would otherwise send, and ends the session without a
	 * manifest. The client wrote that record only after verifying its files, re-checks each declared
	 * file at the join, and the launch path hashes the revision again before any byte runs.
	 */
	private boolean reused(Session session, ServerPlayer player, SyncIdentity identity, String release,
						   String minecraft, SyncManifest manifest) {
		if (session.declared == null) return false;
		CacheCompatibilityValidator.Decision decision = reuseDecision(session.declared, identity, release,
			minecraft, manifest);
		if (!decision.reusable()) {
			CoWorldLog.debug("[sync] declared cache not reusable player={} reason={}",
				player.getGameProfile().name(), decision.reason());
			// A rejection names the two identities it compared: a world id this server no longer holds and one it
			// wrongly reports look the same in a cache that will not be reused, and the difference decides whether the
			// client cached the wrong world or this server is running under a second one.
			CoWorldLog.debug("[sync] declared cache identity declared={} own={}",
				session.declared.worldUuid(), identity.worldId());
			return false;
		}
		// The session stays registered: it has nothing to send, but it is what a claim, a relay charge and a
		// snapshot send look up, and a player whose files were already in place still has to be able to receive
		// both. Closing it here would make every rejoin and every warm cache permanently ineligible.
		session.cacheAdmitted = true;
		// The session is still owed its manifest. The client's launch hangs off the admission it completes, so a
		// session that ended here with no message left the client waiting for a manifest that never came: no record,
		// no accepted revision, and no child started, while this server went on snapshotting for a unit nobody could
		// install. The manifest it would have sent is the answer, and every entry is already held, so the client's
		// own admission completes at once with nothing to read.
		session.manifest = manifest;
		CoWorldLog.info("[sync] execution files admitted from cache player={}", player.getGameProfile().name());
		return true;
	}

	/**
	 * Whether this session is still owed its manifest. A session whose cache was reused is owed one like any other:
	 * the client publishes a revision only from an admission it completed, and the child's launch hangs off that
	 * publish, so reuse shortens the transfer to nothing but never the answer.
	 */
	static boolean owedManifest(boolean cacheAdmitted, boolean manifestSent) {
		return !manifestSent;
	}

	/**
	 * Whether this session has nothing left for the tick. Only a reused cache that has already been answered is
	 * finished here: every other session still has work after its manifest - a transfer its parts, a reused cache
	 * that was just offered its manifest the admission the client completes on its own.
	 */
	static boolean finishedForThisTick(boolean cacheAdmitted, boolean manifestSent) {
		return cacheAdmitted && !owedManifest(cacheAdmitted, manifestSent);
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

	public void tick() {
		sessions.forEach((player, session) -> {
			if (finishedForThisTick(session.cacheAdmitted, session.manifestSent)) {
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
			SyncManifest manifest = session.manifest;
			if (manifest == null) {
				return;
			}
			if (!session.manifestSent) {
				if (!session.bucket.tryTake(session.manifestBytes)) {
					return;
				}
				ServerPlayNetworking.send(player, manifest);
				// A reused cache has nothing to transfer, so there is no admission to begin: the manifest it was
				// answered with is the whole answer, and the client's own admission completes against the files it
				// already holds.
				if (!session.cacheAdmitted) {
					try {
						session.admission.begin(manifest);
					} catch (SyncFailure failure) {
						abort(player, session, failure.reason());
						return;
					}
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
	 * Charge one relayed message to the session's transfer budget. A relay is bulk data the session did not ask for
	 * in a sync file, so it pays the same bucket as that session's sync traffic; a session with no live attempt has no
	 * budget to charge and is refused rather than sent to for free.
	 */
	public boolean chargeRelay(ServerPlayer player, int bytes) {
		var session = sessions.get(player);
		return session != null && session.bucket.tryTake(bytes);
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
		if (session == null) {
			return;
		}
		if (session.cacheAdmitted) {
			// This server accepted the declaration the client carried in its Hello, and the client has now said it
			// cannot stand behind that revision: a revision whose files are gone from its game directory, or one it
			// published for another world. The declaration was a claim about what the client holds; this is the
			// answer, and a session that ignored it waited for a transfer nobody had started (runs 52841229692 and
			// 52846043586: no attempt progress, and the server treating the session as finished).
			if (status.cached()) return;
			if (!matchesOffer(session, status.sessionId(), status.revisionId()) || session.frozen == null) {
				abort(player, session, SyncPackets.REJECT_PROTOCOL_VIOLATION);
				return;
			}
			SyncManifest manifest = session.manifest;
			session.cacheAdmitted = false;
			session.needsTransfer = true;
			session.lastProgress = System.nanoTime();
			try {
				session.admission = new SyncAdmission(status.sessionId(), session.frozen, session.maxPart);
				session.admission.begin(manifest);
			} catch (SyncFailure failure) {
				abort(player, session, failure.reason());
				return;
			}
			CoWorldLog.info("[sync] declared cache disowned client-side player={}",
				player.getGameProfile().name());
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
		// The client already holds this revision, so the transfer is over before it started. The session stays
		// registered as cache-admitted - it is what a claim, a relay charge and a snapshot send look up - while the
		// live admission is aborted, which is what closes the frozen temp copy it had already made.
		abandonAdmission(session);
		session.cacheAdmitted = true;
		CoWorldLog.info("[sync] execution files admitted from cache player={}", player.getGameProfile().name());
	}

	/**
	 * Ends the transfer a cache hit makes pointless without closing the session that stays registered: the admission
	 * is aborted, which closes its frozen temp copy, and the work it queued is dropped. Nothing of it is read again,
	 * because every message it could still send is ignored for a session that is already cache-admitted.
	 */
	private static void abandonAdmission(Session session) {
		if (session.readTask != null) {
			session.readTask.cancel(true);
			session.readTask = null;
		}
		session.outbound.clear();
		SyncAdmission admission = session.admission;
		session.admission = null;
		if (admission != null) {
			admission.abort();
		}
	}

	private static boolean matchesOffer(Session session, UUID sessionId, byte[] revisionId) {
		return session.manifestSent && session.manifest.sessionId().equals(sessionId)
			&& Arrays.equals(session.manifest.revisionId(), revisionId);
	}

	public void onResult(ServerPlayer player, SyncAdmissionResult result) {
		Session session = sessions.get(player);
		if (session == null || session.cacheAdmitted) {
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
			CoWorldLog.info("[sync] execution files admitted player={}", player.getGameProfile().name());
		} else {
			CoWorldLog.warn("[sync] admission declined player={} reason={}",
				player.getGameProfile().name(), result.reasonName());
			close(session);
		}
		sessions.remove(player);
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

	/**
	 * Whether this player still has snapshot parts in flight. A second snapshot would replace the unfinished set, and
	 * the receiver holds one assembly per session, so the plan keeps this session's place instead.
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
		if (session == null || session.cacheAdmitted) return false;
		var admission = session.admission;
		return admission == null || admission.phase() != SyncAdmission.Phase.ADMITTED;
	}

	/** The admission phase this session is in, for the claim round's own line. */
	public String phaseOf(UUID sessionId) {
		Session session = sessionById(sessionId);
		if (session == null) return "none";
		// Both ways an admission finishes read as ended: the server verified a cache and sent nothing, or a transfer
		// it sent reached ADMITTED. A session with no admission yet is still preparing one.
		if (session.cacheAdmitted) return "ended";
		var admission = session.admission;
		if (admission == null) return "preparing";
		return admission.phase() == SyncAdmission.Phase.ADMITTED ? "ended"
			: admission.phase().name().toLowerCase(java.util.Locale.ROOT);
	}

	/** The admission a test drives to its end: nothing left to send, and the producer finished with it. */
	void admit(Session session) {
		session.cacheAdmitted = true;
		session.producerDone = true;
		session.lastProgress = System.nanoTime();
	}

	/** The session bound under this id, or null once it has closed. */
	Session sessionById(UUID sessionId) {
		return sessionsById.get(sessionId);
	}

	private void abort(ServerPlayer player, Session session, int reason) {
		CoWorldLog.warn("[sync] admission aborted player={} reason={}",
			player.getGameProfile().name(), reason);
		close(session);
		sessions.remove(player);
	}

	private static SyncManifest manifest(UUID sessionId, SyncIdentity identity, String release, String minecraft,
										 SyncPackets.RuntimeArtifact artifact,
										 List<ManifestEntry> entries) {
		// The two format numbers are the ones the snapshot root and the cache directory carry, not the schema version:
		// a canonical-bytes change moves them and leaves the mapping's identity alone.
		return new SyncManifest(sessionId, identity.serverId(), identity.worldId(), release, minecraft,
			ProtocolVersion.CACHE_FORMAT_VERSION, ChunkSnapshotCapture.HASH_FORMAT,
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
