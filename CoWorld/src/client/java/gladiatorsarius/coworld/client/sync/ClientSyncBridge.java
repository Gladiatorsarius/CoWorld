package gladiatorsarius.coworld.client.sync;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.HexFormat;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

import gladiatorsarius.coworld.client.cache.CacheDirectoryManager;
import gladiatorsarius.coworld.client.cache.CacheEvictor;
import gladiatorsarius.coworld.client.cache.CacheMetadata;
import gladiatorsarius.coworld.client.cache.ManifestValidator;
import gladiatorsarius.coworld.client.log.CoWorldLog;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets.CacheDeclaration;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets.Hello;
import gladiatorsarius.coworld.common.protocol.SyncPackets;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncAdmissionResult;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncFilePart;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncManifest;
import gladiatorsarius.coworld.common.sync.CachePins;
import gladiatorsarius.coworld.common.sync.CacheUsage;
import gladiatorsarius.coworld.common.sync.CacheUseIndex;
import gladiatorsarius.coworld.common.sync.ExecutionFileInspection;
import gladiatorsarius.coworld.common.sync.SyncAdmission;
import gladiatorsarius.coworld.common.sync.SyncAllowance;
import gladiatorsarius.coworld.common.sync.SyncAttempt;
import gladiatorsarius.coworld.common.sync.SyncFailure;
import gladiatorsarius.coworld.common.sync.SyncIdentity;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketSender;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Binds file admission and its replies to the play listener and addon that received the offer. */
public final class ClientSyncBridge {
	private static final int PENDING_PARTS = 256;

	/** What one offer costs and which cache directory it belongs to. */
	record Offer(byte[] revisionId, long storedBytes, UUID serverId, UUID worldId) {
	}

	// The liveness probe reads Minecraft's client-thread state. Netty retirement uses identity only.
	private record Play(Object listener, Object sender, BooleanSupplier live,
						Consumer<CustomPacketPayload> send, Executor clientExecutor, long allowance,
						String address) { }

	private static final class Retention {
		private volatile boolean active = true;

		boolean isActive() { return active; }
		void retire() { active = false; }
	}

	private final ExecutionFileInspection inspection = new ExecutionFileInspection();
	private final SyncAttempt.WriteQueue writes;
	private final Supplier<Path> caches;
	private volatile Consumer<SyncManifest> acceptedRevision = manifest -> {
	};
	/** How often a transfer that is receiving parts writes how far it has got. */
	private static final long PARTS_HEARTBEAT_NANOS = 5_000_000_000L;

	private final LongSupplier clock;
	// The monitor serializes listener retirement (which can run on Netty) and attempt installation.
	private Object pendingListener;
	private Play play;
	private SyncAttempt attempt;
	private Retention retention;
	private UUID acceptedSession;
	private long generation;
	private long lastProgress;
	/** How many parts of the current offer have arrived, and when that count was last written. */
	private int partsReceived;
	private long lastPartsHeartbeat;
	private CachePins.Pin sessionPin;

	public ClientSyncBridge() {
		this(new SyncAttempt.WriteQueue(Executors.newSingleThreadExecutor(task -> {
			Thread thread = new Thread(task, "coworld-sync-io");
			thread.setDaemon(true);
			return thread;
		}), PENDING_PARTS), () -> CacheDirectoryManager.rootFor(FabricLoader.getInstance().getGameDir()),
			System::nanoTime);
	}

	ClientSyncBridge(SyncAttempt.WriteQueue writes, Supplier<Path> caches, LongSupplier clock) {
		this.writes = writes;
		this.caches = caches;
		this.clock = clock;
	}

	public void register() {
		ClientTickEvents.END_CLIENT_TICK.register(client -> tick());
		ClientPlayConnectionEvents.INIT.register((listener, client) -> initialize(listener));
		ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> disconnect(listener));
		ClientPlayNetworking.registerGlobalReceiver(SyncManifest.TYPE, (payload, context) -> {
			PacketSender sender = context.responseSender();
			context.client().execute(() -> onManifest(sender, payload));
		});
		ClientPlayNetworking.registerGlobalReceiver(SyncFilePart.TYPE, (payload, context) -> {
			PacketSender sender = context.responseSender();
			context.client().execute(() -> onPart(sender, payload));
		});
		ClientPlayNetworking.registerGlobalReceiver(SyncAdmissionResult.TYPE, (payload, context) ->
			context.client().execute(() -> onAdmissionRejected(payload)));
	}

	/**
	 * A server that ended the admission says why. Without this the client only sees a connection that stopped
	 * sending, which is indistinguishable from a slow manifest.
	 */
	void onAdmissionRejected(SyncAdmissionResult result) {
		if (result.accepted()) {
			return;
		}
		CoWorldLog.warn("[sync] admission rejected reason={}", result.reason());
	}

	/** Fabric INIT precedes JOIN on this exact listener; a pre-JOIN disconnect cancels it. */
	synchronized void initialize(Object listener) {
		pendingListener = listener;
	}

	/** Why a join did or did not bind the play listener. Reported so a missing Hello is never silent. */
	public enum JoinOutcome {
		BOUND,
		/** No INIT for this listener: the join did not pair with the play connection. */
		NOT_PAIRED,
		/** The listener is no longer this client's live play connection. */
		NOT_LIVE
	}

	public JoinOutcome join(ClientPacketListener listener, PacketSender sender, Minecraft client,
							long declaredAllowance, String address) {
		return bind(listener, sender, () -> client.getConnection() == listener
			&& listener.getConnection().getPacketListener() == listener
			&& listener.getConnection().isConnected(), sender::sendPacket, client::execute, declaredAllowance,
			address);
	}

	synchronized JoinOutcome bind(Object listener, Object sender, BooleanSupplier live,
								  Consumer<CustomPacketPayload> send, Executor clientExecutor,
								  long declaredAllowance, String address) {
		if (pendingListener != listener) return JoinOutcome.NOT_PAIRED;
		pendingListener = null;
		if (!live.getAsBoolean()) return JoinOutcome.NOT_LIVE;
		clearSession();
		play = new Play(listener, sender, live, send, clientExecutor, Math.max(0, declaredAllowance),
			address);
		return JoinOutcome.BOUND;
	}

	/** The JOIN identity is checked again just before Hello is sent. */
	public void sendHello(ClientPacketListener listener, Hello hello) {
		sendJoinPayload(listener, hello);
	}

	void sendJoinPayload(Object listener, CustomPacketPayload hello) {
		Play current;
		synchronized (this) {
			current = play;
			if (current == null || current.listener() != listener || !current.live().getAsBoolean()) {
				CoWorldLog.info("[handshake] hello dropped reason=play connection replaced");
				return;
			}
		}
		current.send().accept(hello);
	}

	/** Called with the manifest of a revision the server accepted, once this client holds it. */
	public void onAcceptedRevision(Consumer<SyncManifest> listener) {
		this.acceptedRevision = java.util.Objects.requireNonNull(listener, "listener");
	}

	/** The cache root this client stages revisions in. */
	public Path cacheRoot() {
		return caches.get();
	}

	/** Binds the accepted session to the exact Fabric addon that received Accept. */
	public void accept(PacketSender sender, UUID sessionId) {
		acceptFrom(sender, sessionId);
	}

	synchronized void acceptFrom(Object sender, UUID sessionId) {
		if (activeSender(sender) == null) return;
		if (sessionId != null && sessionId.equals(acceptedSession)) {
			CoWorldLog.warn("[sync] repeated Accept for the same session; keeping the current attempt");
			return;
		}
		clearSession();
		acceptedSession = sessionId;
		lastProgress = clock.getAsLong();
	}

	/** Retire immediately, independent of client tasks that Minecraft may drop. */
	synchronized void disconnect(Object listener) {
		if (pendingListener == listener) pendingListener = null;
		if (play != null && play.listener() == listener) {
			clearSession();
			play = null;
		}
	}

	void onManifest(Object sender, SyncManifest manifest) {
		CoWorldLog.info("[sync] manifest received session={}", manifest.sessionId());
		SyncAttempt created = null;
		Play current;
		long offeredGeneration;
		synchronized (this) {
			current = activeSender(sender);
			if (current == null) {
				CoWorldLog.warn("[sync] manifest dropped reason=no live sender");
				return;
			}
			offeredGeneration = generation;
			if (acceptedSession == null || !acceptedSession.equals(manifest.sessionId())) {
				CoWorldLog.warn("[sync] manifest for an unaccepted session; refusing it");
			} else if (attempt != null) {
				CoWorldLog.warn("[sync] manifest while an attempt is open; ignoring it");
				return;
			} else {
				Path allCaches = caches.get();
				Path cacheRoot = CacheDirectoryManager.directory(allCaches,
					manifest.serverUuid(), manifest.worldUuid());
				Offer offer = new Offer(manifest.revisionId(), storedBytes(manifest),
					manifest.serverUuid(), manifest.worldUuid());
				releaseSessionPin();
				sessionPin = CachePins.SHARED.acquire(cacheRoot);
				created = new SyncAttempt(offeredGeneration, manifest.sessionId(), cacheRoot,
					() -> newAllowance(allCaches, cacheRoot, current.allowance(), offer),
					value -> isCurrent(current, value),
					result -> accepted(current, offeredGeneration, result, manifest),
					status -> {
						sendCurrent(current, offeredGeneration, status);
						if (status.cached()) {
							// A revision this client already holds ends here: the server admits on this answer, and
							// neither a part nor a result follows it, because the attempt is terminal the moment it
							// found the cache complete. Without the publish below the join sat on a revision it had
							// already verified: no record, no accepted listener, and no child started from it.
							published(current, offeredGeneration, manifest);
						}
					},
					writes, current.clientExecutor());
				lastProgress = clock.getAsLong();
				partsReceived = 0;
				lastPartsHeartbeat = clock.getAsLong();
				attempt = created;
				retention = new Retention();
			}
		}
		if (created != null) {
			created.open(manifest);
			CoWorldLog.info("[sync] attempt opened session={} entries={}",
				manifest.sessionId(), manifest.manifest().size());
		} else {
			sendCurrent(current, offeredGeneration, SyncAdmissionResult.reject(manifest.sessionId(),
				manifest.revisionId(), SyncPackets.REJECT_PROTOCOL_VIOLATION));
		}
	}

	void onPart(Object sender, SyncFilePart part) {
		SyncAttempt current;
		synchronized (this) {
			if (activeSender(sender) == null) return;
			current = attempt;
			if (current == null) {
				CoWorldLog.warn("[sync] part without an open attempt");
				return;
			}
			if (current.sessionId().equals(part.sessionId()) && !current.isTerminal()) {
				lastProgress = clock.getAsLong();
				partsReceived++;
				long now = clock.getAsLong();
				if (now - lastPartsHeartbeat >= PARTS_HEARTBEAT_NANOS) {
					lastPartsHeartbeat = now;
					CoWorldLog.info("[sync] attempt progress session={} parts={}", current.sessionId(), partsReceived);
				}
			}
		}
		current.part(part);
	}

	/** Client-thread inspection of the current attempt, with no runtime or ownership decision. */
	void inspectExecutionFiles(Consumer<Optional<ExecutionFileInspection.Details>> completion) {
		Play selectedPlay;
		SyncAttempt selectedAttempt;
		Retention selectedRetention;
		synchronized (this) {
			selectedPlay = play;
			selectedAttempt = attempt;
			selectedRetention = retention;
		}
		if (selectedAttempt == null) {
			completion.accept(Optional.empty());
			return;
		}
		inspection.inspect(selectedAttempt, selectedRetention::isActive,
			() -> isCurrent(selectedPlay, selectedAttempt.generation()), completion);
	}

	/** Also observes play-to-config listener replacement, which need not fire a play DISCONNECT. */
	synchronized void tick() {
		if (play == null) return;
		if (!play.live().getAsBoolean()) {
			clearSession();
			play = null;
		} else if (acceptedSession != null && (attempt == null || !attempt.isTerminal())
			&& clock.getAsLong() - lastProgress >= SyncAdmission.IDLE_TIMEOUT_NANOS) {
			clearSession();
		}
	}

	private Play activeSender(Object sender) {
		return play != null && play.sender() == sender && play.live().getAsBoolean() ? play : null;
	}

	private synchronized boolean isCurrent(Play expected, long value) {
		return play == expected && generation == value && expected.live().getAsBoolean();
	}

	private void sendCurrent(Play expected, long value, CustomPacketPayload payload) {
		if (!isCurrent(expected, value)) {
			// The attempt this payload belongs to is no longer the live one: the packet is dropped, and until now it
			// was dropped without a word, which looks exactly like a packet the server never answered.
			CoWorldLog.warn("[sync] payload dropped reason=not current id={}", payload.type().id());
			return;
		}
		// Sent through the API's own sender instead of the handler captured at join. A client that hands off from one
		// connection to another leaves that captured handler on the earlier connection, and a payload written through
		// it is lost with no error on either side - which is what a second join in one client process looks like.
		// Both identities are still named, so a send that goes out while the client has already moved on is visible.
		Object handler = expected.sender();
		Minecraft client = Minecraft.getInstance();
		Object live = client == null ? null : client.getConnection();
		if (live == null) {
			// No client at all is the unit-test shape: the API's sender dereferences the client it is meant to run
			// inside, so the captured sender is what drives this path there. A real client always has a connection.
			expected.send().accept(payload);
		} else {
			ClientPlayNetworking.send(payload);
		}
		CoWorldLog.info("[sync] payload sent id={} via=live-connection handler={}#{} live={}#{}",
			payload.type().id(), handler == null ? "none" : handler.getClass().getSimpleName(),
			handler == null ? 0 : System.identityHashCode(handler),
			live == null ? "none" : live.getClass().getSimpleName(),
			live == null ? 0 : System.identityHashCode(live));
	}

	/**
	 * The shared ledger counts the bytes already stored, so a replacement or an eviction credit is
	 * accepted, and its capacity keeps the same headroom under the declared allowance as before.
	 */
	SyncAllowance newAllowance(Path allCaches, Path cacheRoot, long declared, Offer offer) {
		makeRoom(allCaches, declared, offer);
		try {
			return ledger(allCaches, cacheRoot, declared);
		} catch (IOException exception) {
			CoWorldLog.warn("[sync] cache usage unavailable, refusing the offer detail={}",
				exception.getMessage());
			throw new IllegalStateException("cache usage unavailable", exception);
		}
	}

	/** The one allowance shape: the stored bytes plus the headroom under the declared allowance. */
	private static SyncAllowance ledger(Path allCaches, Path cacheRoot, long declared) throws IOException {
		long usable = CacheUsage.usableBytes(cacheRoot);
		long committed = CacheUsage.committedBytes(allCaches);
		long headroom = Math.min(declared - Math.min(declared, committed), usable);
		return new SyncAllowance(committed + headroom, committed);
	}

	/** Sends the single result, then records the revision the client now holds for the next join. */
	private void accepted(Play expected, long value, SyncAdmissionResult result, SyncManifest manifest) {
		// The client's own verdict, beside the server's "execution files admitted": a client that sent an accepted
		// result without firing its own listener is a different fault from one that never answered at all.
		CoWorldLog.info("[sync] admission answered client-side accepted={} reason={}",
			result.accepted(), result.accepted() ? "none" : result.reasonName());
		sendCurrent(expected, value, result);
		if (result.accepted()) {
			published(expected, value, manifest);
		}
	}

	/**
	 * Publishes a revision this client holds: the listener that starts the child from it, and the record the next join
	 * declares. Both ways an admission can end land here - a transfer this client completed, and a cache it already
	 * had - so a cached join starts its child exactly like a transferred one does.
	 */
	private void published(Play expected, long value, SyncManifest manifest) {
		if (!isCurrent(expected, value)) {
			return;
		}
		acceptedRevision.accept(manifest);
		if (expected.address() != null && !writes.submit(() -> record(manifest, expected.address(),
				expected.allowance()))) {
			// A publish whose record never runs leaves the next join with nothing to declare, which reads exactly like a
			// cache that was never written: named here rather than left to the next join to explain.
			CoWorldLog.warn("[cache] record not queued revision={} reason=the write queue refused it",
				HexFormat.of().formatHex(manifest.revisionId()));
		}
	}

	/**
	 * Persists what the client holds after an accepted revision. The record is the client's own
	 * claim for the next join, so it is written only here, once the bytes are published and verified.
	 *
	 * <p>A directory that already records exactly this revision for this address is left alone: the
	 * bytes are the same bytes, and rewriting the record would claim a fresh publish for content
	 * nothing re-verified. A different address is still written, because the address is the key that
	 * finds the record on the next join.
	 */
	void record(SyncManifest manifest, String address, long declared) {
		try {
			Path allCaches = caches.get();
			Path world = CacheDirectoryManager.directory(allCaches, manifest.serverUuid(),
				manifest.worldUuid());
			CacheMetadata metadata = new CacheMetadata(address,
				new SyncIdentity(manifest.serverUuid(), manifest.worldUuid()), manifest.coworldVersion(),
				manifest.minecraftVersion(), manifest.cacheFormatVersion(), manifest.hashFormatVersion(),
				manifest.schemaId(), manifest.schemaVersion(), manifest.revisionId(),
				manifest.runtimeArtifact(), manifest.manifest());
			if (ManifestValidator.read(world).map(metadata::equals).orElse(false)) {
				// The record already names this revision for this address, so there is nothing to write - but a publish
				// that leaves no line at all is indistinguishable from one that never happened, which is how a chain
				// waited out its sync budget for a revision it had already published.
				CoWorldLog.debug("[cache] record already names revision={}",
					HexFormat.of().formatHex(manifest.revisionId()));
				return;
			}
			ManifestValidator.record(world, metadata, ledger(allCaches, world, declared));
			CoWorldLog.debug("[cache] recorded revision={} entries={}",
				HexFormat.of().formatHex(manifest.revisionId()), manifest.manifest().size());
		} catch (IOException | SyncFailure | RuntimeException exception) {
			CoWorldLog.warn("[cache] metadata write failed detail={}", exception.getMessage());
		}
	}

	/**
	 * The cache this client can declare for an address, or null. The record is checked against the
	 * files it describes first: a record that no longer matches its directory is not declared, and
	 * the join then costs a full sync rather than a claim the server would have to catch.
	 */
	public CacheDeclaration declaredCache(String address) {
		if (address == null) return null;
		try {
			Path allCaches = caches.get();
			Optional<CacheMetadata> found = ManifestValidator.find(allCaches, address);
			if (found.isEmpty()) return null;
			CacheMetadata metadata = found.get();
			Path world = CacheDirectoryManager.directory(allCaches, metadata.identity().serverId(),
				metadata.identity().worldId());
			ManifestValidator.Verdict verdict = ManifestValidator.validate(world, metadata);
			if (!verdict.intact()) {
				CoWorldLog.debug("[cache] cached revision not declared reason={}", verdict.reason());
				return null;
			}
			return metadata.declaration();
		} catch (IOException | RuntimeException exception) {
			CoWorldLog.warn("[cache] declared cache unavailable detail={}", exception.getMessage());
			return null;
		}
	}

	/**
	 * Frees cache room for the offered revision before its allowance is computed. Best effort: a
	 * cache that cannot be ranked or evicted leaves admission exactly as it was, because a full
	 * allowance is the caller's failure to report, not this one.
	 */
	void makeRoom(Path allCaches, long declared, Offer offer) {
		try {
			CacheEvictor evictor = openEvictor(allCaches, declared);
			// The directory is in use from this offer on, so it ranks newest before anything is evicted.
			evictor.recordUse(new SyncIdentity(offer.serverId(), offer.worldId()));
			CacheEvictor.Result result = evictor.makeRoom(offer.storedBytes(),
				Set.of(HexFormat.of().formatHex(offer.revisionId())));
			if (result.reclaimedBytes() > 0) {
				CoWorldLog.debug("[cache] evicted bytes={} directories={} credited={}",
					result.reclaimedBytes(), result.removedDirectories(), result.creditedBytes());
			}
		} catch (IOException | SyncFailure | RuntimeException exception) {
			CoWorldLog.warn("[cache] eviction unavailable detail={}", exception.getMessage());
		}
	}

	/**
	 * Runs one filesystem task on the sync worker, so a caller that has to read a directory does not read it on the
	 * client thread. False when the worker already holds as much as it takes.
	 */
	public boolean submitOffThread(Runnable task) {
		java.util.Objects.requireNonNull(task, "task");
		return writes.submit(task);
	}

	/** The worker over the cache root, set up on first use. */
	private static CacheEvictor openEvictor(Path allCaches, long declared) throws IOException, SyncFailure {
		try {
			return CacheEvictor.open(allCaches, declared, CachePins.SHARED);
		} catch (IOException unusable) {
			// A root without an index is a first setup; a root with one needs repair, not a reset.
			if (Files.exists(allCaches.resolve(CacheUseIndex.FILE), LinkOption.NOFOLLOW_LINKS)) {
				throw unusable;
			}
		}
		Files.createDirectories(allCaches);
		return CacheEvictor.create(allCaches, declared, CachePins.SHARED);
	}

	/** Every stored byte the offered revision would take, counted the way the allowance counts it. */
	static long storedBytes(SyncManifest manifest) {
		long total = manifest.runtimeArtifact().storedLength();
		for (var entry : manifest.manifest()) {
			total = Math.addExact(total, entry.storedLength());
		}
		return total;
	}

	private void releaseSessionPin() {
		if (sessionPin != null) {
			sessionPin.close();
			sessionPin = null;
		}
	}

	private void clearSession() {
		if (attempt != null) {
			retention.retire();
			attempt.close();
		}
		attempt = null;
		retention = null;
		generation++;
		acceptedSession = null;
		releaseSessionPin();
	}
}
