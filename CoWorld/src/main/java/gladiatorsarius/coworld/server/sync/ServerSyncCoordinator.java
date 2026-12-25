package gladiatorsarius.coworld.server.sync;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.Queue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;

import gladiatorsarius.coworld.common.config.CoWorldDefaults;
import gladiatorsarius.coworld.common.protocol.ProtocolVersion;
import gladiatorsarius.coworld.common.protocol.SyncPackets;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncAdmissionResult;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncFilePart;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncManifest;
import gladiatorsarius.coworld.common.sync.ExecutionRoot;
import gladiatorsarius.coworld.common.sync.ExecutionSnapshot;
import gladiatorsarius.coworld.common.sync.ExecutionSource;
import gladiatorsarius.coworld.common.sync.IdentityStore;
import gladiatorsarius.coworld.common.sync.ManifestBuilder;
import gladiatorsarius.coworld.common.sync.SelectedRoots;
import gladiatorsarius.coworld.common.sync.SyncAdmission;
import gladiatorsarius.coworld.common.sync.SyncFailure;
import gladiatorsarius.coworld.common.sync.SyncIdentity;
import gladiatorsarius.coworld.common.sync.TokenBucket;
import gladiatorsarius.coworld.server.log.CoWorldLog;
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
public final class ServerSyncCoordinator {
	private static final int PARTS_PER_TICK = 4;
	private static final String RUNTIME_MOD_ID = "minecraft";

	private static final int OUTBOUND_LOW_WATER = 8;
	private static final int OUTBOUND_HIGH_WATER = 64;

	private final Map<ServerPlayer, Session> sessions = new ConcurrentHashMap<>();
	private final ExecutorService manifestExecutor = daemonExecutor("coworld-sync-manifest");
	private final ExecutorService readExecutor = daemonExecutor("coworld-sync-read");

	private static ExecutorService daemonExecutor(String name) {
		return Executors.newSingleThreadExecutor(task -> {
			Thread thread = new Thread(task, name);
			thread.setDaemon(true);
			return thread;
		});
	}

	private static final class Session {
		private final SyncAdmission admission;
		private final Queue<SyncFilePart> outbound = new ConcurrentLinkedQueue<>();
		private final AtomicBoolean reading = new AtomicBoolean();
		private volatile SyncManifest manifest;
		private volatile int failureReason;
		private volatile boolean closed;
		private volatile SyncAdmissionResult pendingResult;
		private boolean manifestSent;
		private boolean lastPartSent;
		private volatile boolean producerDone;
		private Future<?> readTask;

		private Session(SyncAdmission admission) {
			this.admission = admission;
		}
	}

	public void start(MinecraftServer server, ServerPlayer player, UUID sessionId, long syncSpeedLimit) {
		SelectedRoots roots;
		SyncIdentity identity;
		try {
			identity = new IdentityStore(server.getServerDirectory(),
				server.getWorldPath(LevelResource.ROOT)).loadOrCreate();
			roots = selectedRoots(server);
		} catch (SyncFailure failure) {
			CoWorldLog.warn("[sync] admission unavailable player={} reason={}",
				player.getGameProfile().name(), failure.getMessage());
			return;
		} catch (IOException exception) {
			CoWorldLog.warn("[sync] admission unavailable player={} reason={}",
				player.getGameProfile().name(), exception.getMessage());
			return;
		}
		Session session = new Session(new SyncAdmission(sessionId, new ExecutionSource(roots),
			new TokenBucket(syncSpeedLimit, System::nanoTime)));
		close(sessions.put(player, session));
		manifestExecutor.execute(() -> buildManifest(session, roots, identity, sessionId));
	}

	private void buildManifest(Session session, SelectedRoots roots, SyncIdentity identity, UUID sessionId) {
		try {
			ExecutionSnapshot snapshot = new ManifestBuilder().build(roots);
			session.manifest = new SyncManifest(sessionId, identity.serverId(), identity.worldId(),
				CoWorldDefaults.releaseVersion(), minecraftVersion(),
				ProtocolVersion.V1_SCHEMA_VERSION, ProtocolVersion.V1_SCHEMA_VERSION,
				ProtocolVersion.V1_SCHEMA_ID, ProtocolVersion.V1_SCHEMA_VERSION,
				snapshot.artifact(), snapshot.manifest());
		} catch (SyncFailure failure) {
			session.failureReason = failure.reason();
		} catch (IOException exception) {
			session.failureReason = SyncPackets.REJECT_WRITE_FAILURE;
		}
	}

	public void tick() {
		sessions.forEach((player, session) -> {
			if (session.failureReason != 0) {
				abort(player, session, session.failureReason);
				return;
			}
			SyncManifest manifest = session.manifest;
			if (manifest == null) {
				return;
			}
			if (!session.manifestSent) {
				ServerPlayNetworking.send(player, manifest);
				try {
					session.admission.begin(manifest);
				} catch (SyncFailure failure) {
					abort(player, session, failure.reason());
					return;
				}
				session.manifestSent = true;
			}
			for (int i = 0; i < PARTS_PER_TICK; i++) {
				SyncFilePart part = session.outbound.poll();
				if (part == null) {
					break;
				}
				ServerPlayNetworking.send(player, part);
				if (session.manifest != null
					&& part.entryIndex() == session.manifest.manifest().size()) {
					session.lastPartSent = true;
				}
			}
			if (session.pendingResult != null && session.lastPartSent) {
				SyncAdmissionResult pending = session.pendingResult;
				session.pendingResult = null;
				applyResult(player, session, pending);
			}
			if (session.outbound.size() < OUTBOUND_LOW_WATER && !session.producerDone
				&& session.admission.phase() == SyncAdmission.Phase.SENDING) {
				fillOutbound(session);
			}
		});
	}

	/**
	 * Reads and hashes the next parts on a background thread, so the server tick only hands already
	 * prepared bytes to the connection. Reading stops as soon as the session closes.
	 */
	private void fillOutbound(Session session) {
		if (session.closed || !session.reading.compareAndSet(false, true)) {
			return;
		}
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

	public void onResult(ServerPlayer player, SyncAdmissionResult result) {
		Session session = sessions.get(player);
		if (session == null) {
			return;
		}
		if (!session.lastPartSent) {
			session.pendingResult = result;
			return;
		}
		applyResult(player, session, result);
	}

	/** Applies a result only after the tick actually handed the final part to the connection. */
	private void applyResult(ServerPlayer player, Session session, SyncAdmissionResult result) {
		try {
			session.admission.onResult(result);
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
	}

	public void stop() {
		sessions.values().forEach(ServerSyncCoordinator::close);
		sessions.clear();
		manifestExecutor.shutdownNow();
		readExecutor.shutdownNow();
	}

	private static void close(Session session) {
		if (session == null) {
			return;
		}
		session.closed = true;
		if (session.readTask != null) {
			session.readTask.cancel(true);
		}
		session.outbound.clear();
		session.admission.abort();
	}

	private void abort(ServerPlayer player, Session session, int reason) {
		CoWorldLog.warn("[sync] admission aborted player={} reason={}",
			player.getGameProfile().name(), reason);
		close(session);
		sessions.remove(player);
	}

	private static SelectedRoots selectedRoots(MinecraftServer server) throws SyncFailure {
		Path install = server.getServerDirectory();
		List<ExecutionRoot> roots = List.of(
			new ExecutionRoot(ExecutionRoot.MODS, install.resolve("mods")),
			new ExecutionRoot(ExecutionRoot.CONFIG, install.resolve("config")),
			new ExecutionRoot(ExecutionRoot.VERSIONS, install.resolve("versions")),
			new ExecutionRoot(ExecutionRoot.LIBRARIES, install.resolve("libraries")));
		for (ExecutionRoot root : roots) {
			if (!Files.isDirectory(root.base())) {
				throw SyncFailure.unsupported("selected root is missing: " + root.base());
			}
		}
		return new SelectedRoots(roots, runtimeArtifact());
	}

	private static Path runtimeArtifact() throws SyncFailure {
		ModContainer minecraft = FabricLoader.getInstance().getModContainer(RUNTIME_MOD_ID)
			.orElseThrow(() -> new IllegalStateException("minecraft mod container is unavailable"));
		return minecraft.getOrigin().getPaths().stream()
			.filter(Files::isRegularFile)
			.findFirst()
			.orElseThrow(() -> new IllegalStateException("selected server artifact is unavailable"));
	}

	private static String minecraftVersion() {
		return FabricLoader.getInstance().getModContainer(RUNTIME_MOD_ID)
			.map(container -> container.getMetadata().getVersion().getFriendlyString())
			.orElseThrow(() -> new IllegalStateException("minecraft mod container is unavailable"));
	}
}
