package gladiatorsarius.coworld.client;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets;
import gladiatorsarius.coworld.common.protocol.SyncPackets;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets.Accept;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets.CacheDeclaration;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets.Decline;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketSender;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.ServerData;
import gladiatorsarius.coworld.common.protocol.ProtocolVersion;
import gladiatorsarius.coworld.client.config.ClientSettings;
import gladiatorsarius.coworld.client.handshake.HelloSender;
import gladiatorsarius.coworld.client.handshake.SimulationDistanceSender;
import gladiatorsarius.coworld.client.sync.ClientSyncBridge;
import gladiatorsarius.coworld.client.subserver.SubServerHandoverRelay;
import java.io.IOException;
import gladiatorsarius.coworld.common.sync.SyncFailure;
import gladiatorsarius.coworld.common.sync.SyncIdentity;
import gladiatorsarius.coworld.common.sync.WorldBootstrapGeneration;
import gladiatorsarius.coworld.common.sync.WorldBootstrapInstall;
import gladiatorsarius.coworld.common.sync.WorldBootstrapStaging;
import gladiatorsarius.coworld.common.sync.WorldRoots;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import java.nio.file.Files;
import java.nio.file.Path;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncManifest;
import gladiatorsarius.coworld.client.subserver.SubServerTransport;
import gladiatorsarius.coworld.client.subserver.SubServerRuntime;
import gladiatorsarius.coworld.client.subserver.SubServerProcess;
import gladiatorsarius.coworld.client.subserver.SubServerLauncher;
import gladiatorsarius.coworld.client.subserver.ClientHandBacks;
import gladiatorsarius.coworld.client.subserver.ClientSubServerLane;
import gladiatorsarius.coworld.client.subserver.ClientSubServerHost;
import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.client.log.CoWorldLog;
import gladiatorsarius.coworld.common.cyclesync.CycleRelay;
import gladiatorsarius.coworld.common.protocol.CyclePackets;
import gladiatorsarius.coworld.common.protocol.SnapshotPackets;
import gladiatorsarius.coworld.common.protocol.SnapshotParts;
import gladiatorsarius.coworld.common.protocol.SnapshotRelay;
import gladiatorsarius.coworld.common.config.CoWorldDefaults;
import gladiatorsarius.coworld.common.hash.SnapshotAdapter;
import gladiatorsarius.coworld.common.hash.CanonicalChunkHasher;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles;
import gladiatorsarius.coworld.common.protocol.RejoinPackets;
import gladiatorsarius.coworld.client.rejoin.CachedChunkDeclaration;
import gladiatorsarius.coworld.client.rejoin.ChildHashQuestions;
import gladiatorsarius.coworld.common.handover.HandoverRelay;
import gladiatorsarius.coworld.common.handover.HashRelay;
import gladiatorsarius.coworld.client.rejoin.CachedChunkDigests;
import gladiatorsarius.coworld.server.rejoin.ActiveCacheArea;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.resources.Identifier;

public final class ClientNetworkBridge {
	/** Where the staged world copy lives inside the child's working directory. */
	static final String WORLD_BOOTSTRAP_STORE = "world-bootstrap";
	/** The allowance for one world bootstrap copy, until the disk accounting includes it. */
	static final long WORLD_BOOTSTRAP_ALLOWANCE = 512L * 1024 * 1024;

	private final ClientSyncBridge syncBridge;
	/**
	 * How long a partly received snapshot may wait for its remaining parts. A part travels one per tick, so even the
	 * largest snapshot completes well inside this; a set that does not is dropped rather than kept forever.
	 */
	private static final long SNAPSHOT_ASSEMBLY_IDLE_NANOS = 60_000_000_000L;

	/** Other owners' relayed results, applied to this client's own copy of the chunks it does not simulate. */
	private final gladiatorsarius.coworld.client.deltasync.RelayedCycleApplier relayed =
		new gladiatorsarius.coworld.client.deltasync.RelayedCycleApplier();

	private final SnapshotParts.Assembler snapshotAssemblies =
		new SnapshotParts.Assembler(SNAPSHOT_ASSEMBLY_IDLE_NANOS, System::nanoTime);

	/**
	 * The digests this client may declare on a rejoin, for this connection only. A rejoin starts a new child whose
	 * world this client has not seen, so nothing from the last connection can be declared until that child names the
	 * chunk again.
	 */
	private final CachedChunkDigests digests = new CachedChunkDigests();

	/**
	 * The questions this client has asked its own child about the chunks it cached. A chunk is only declared once the
	 * child has said it can still produce it, so these come first and the declaration follows the last answer.
	 */
	private final ChildHashQuestions hashQuestions = new ChildHashQuestions();
	/** The session the server accepted, kept so an answer that arrives later can still be declared. */
	private volatile Accept accepted;

	/**
	 * Handover messages cross this client in one hop: the real server reaches the connection, and the child is
	 * reachable only over its loopback link. The link is installed by whichever lane launches the child, so
	 * before that every message is dropped instead of queued.
	 */
	private volatile SubServerHandoverRelay.Link childLink;
	private final SubServerHandoverRelay handovers = new SubServerHandoverRelay(
		frame -> {
			SubServerHandoverRelay.Link link = childLink;
			if (link == null) throw new java.io.IOException("no child running");
			link.send(frame);
		},
		payload -> Minecraft.getInstance().execute(() -> {
			// The child's answer about the chunks it holds is for this client alone: it becomes the digests that may be
			// declared, and the real server never sees it.
			if (payload instanceof HashRelay.Reply reply) {
				acceptChildAnswer(reply);
				return;
			}
			ClientPlayNetworking.send(payload);
		}));
	private final SimulationDistanceSender distanceUpdates = new SimulationDistanceSender();
	/** The child lane, built once this client first accepts a revision and the cache root is known. */
	private volatile ClientSubServerLane subServers;
	/**
	 * Hands this client's child back when the connection to the real server ends. The stop is dispatched to its own
	 * thread: the disconnect event runs on the client thread, and stopping a process there would freeze the client.
	 */
	private final ClientHandBacks handBacks = new ClientHandBacks(this::handBackChild, task -> {
		var thread = new Thread(task, "coworld-subserver-hand-back");
		thread.setDaemon(true);
		thread.start();
	});
	private volatile int childHeapMb = CoWorldDefaults.SUBSERVER_DEFAULT_HEAP_MB;
	/** The verdict the last accept carried; unverified until a server sends one. */
	private volatile CoWorldPackets.ModStateVerdict modState = CoWorldPackets.ModStateVerdict.UNVERIFIED;
	/** The real server's gameplay settings the last accept carried; a child inherits them into its own properties. */
	private volatile java.util.Map<String, String> serverSettings = java.util.Map.of();
	/** The session the real server accepted for this connection; the child is told it at launch. */
	private volatile java.util.UUID sessionId;
	/**
	 * Whether this client staged its own save into the child. Only then is a chunk the child holds a chunk of the real
	 * world: a child that generated its own world holds terrain the real server never had, so nothing it reports may
	 * be declared as cached.
	 */
	private volatile boolean worldStaged;
	/**
	 * The world the server offered this session, and the parts of it that arrived. The child's launch waits for it:
	 * a launch on a world the server never gave this client would tick terrain the real server does not have.
	 */
	private volatile ClientWorldTransfer worldTransfer;
	/** The revision the execution files were accepted at, held back until the world transfer resolves. */
	private volatile gladiatorsarius.coworld.common.protocol.SyncPackets.SyncManifest pendingChildLaunch;
	/** How long a deferred launch waits for the world before it is refused. */
	private static final int WORLD_TRANSFER_DEADLINE_TICKS = 20 * 120;
	/** The directory under the cache root the received world parts are staged in. */
	private static final String WORLD_TRANSFER_STORE = "world-transfer";
	private int pendingLaunchTicks;

	public ClientNetworkBridge(ClientSyncBridge syncBridge) {
		this.syncBridge = syncBridge;
	}

	/** The address this join used. Singleplayer has none, so there is no cache to declare. */
	private static String serverAddress(Minecraft client) {
		ServerData server = client.getCurrentServer();
		return server == null ? null : server.ip;
	}

	/** Sends Hello once the play listener is bound; reports why it did not when the join is multiplayer. */
	private void startHandshake(ClientPacketListener listener, PacketSender sender, Minecraft client,
								String address) {
		int simulationDistance = client.options.simulationDistance().get();
		ClientSettings settings = ClientSettings.load(simulationDistance);
		if (SnapshotAdapter.load().isEmpty()) {
			settings = new ClientSettings(false, 0, simulationDistance, CoWorldDefaults.SUBSERVER_DEFAULT_HEAP_MB);
		}
		childHeapMb = settings.subserverMaxHeapMb();
		ClientSyncBridge.JoinOutcome outcome = syncBridge.join(listener, sender, client,
			settings.diskAllowance(), address);
		if (outcome != ClientSyncBridge.JoinOutcome.BOUND) {
			if (address == null) {
				CoWorldLog.debug("[handshake] hello not sent reason={}", outcome);
			} else {
				CoWorldLog.info("[handshake] hello not sent address={} reason={}", address, outcome);
			}
			return;
		}
		CacheDeclaration cached = syncBridge.declaredCache(address);
		distanceUpdates.hello(settings.simulationDistance());
		syncBridge.sendHello(listener, new HelloSender(CoWorldDefaults.releaseVersion(),
			ProtocolVersion.V1_SCHEMA_ID, ProtocolVersion.V1_SCHEMA_VERSION).build(settings, cached));
	}

	/**
	 * Declare what this client can still restore, once the server accepted the session: the active cache area of
	 * docs/rejoin.md, bounded messages, and nothing for a chunk whose copy is not the child's.
	 */
	private void declareCachedChunks(Accept accept) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || client.level == null) return;
		int simulation = client.options.simulationDistance().get();
		// The client's render distance is the view area it keeps chunks for.
		int view = client.options.renderDistance().get();
		var area = ActiveCacheArea.around(client.level.dimension().identifier(), client.player.getX(),
			client.player.getZ(), simulation, accept.requestedRadius(), view, view);
		int declared = CachedChunkDeclaration.declare(digests, area, accept.sessionId(),
			RejoinPackets.MAX_CHUNKS, ClientPlayNetworking::send);
		CoWorldLog.debug("[rejoin] declared cached chunks count={} radius={} view={}", declared,
			Math.max(area.baseOwnershipRadius(), area.viewRadius()), area.viewRadius());
	}

	/** One frame goes to the child, or nowhere when this client runs none; a failed write is a dropped frame. */
	private void toChild(byte[] frame) {
		SubServerHandoverRelay.Link link = childLink;
		if (link == null) {
			CoWorldLog.debug("[subserver] no child to send a snapshot to");
			return;
		}
		try {
			link.send(frame);
		} catch (java.io.IOException | RuntimeException exception) {
			CoWorldLog.debug("[subserver] snapshot to the child failed reason={}", exception.getMessage());
		}
	}

	/**
	 * Hands the child back and forgets it, so a frame that arrives after this finds no child instead of a dead link.
	 * Runs on the hand-back thread, never on the client thread.
	 */
	private void handBackChild() {
		var lane = subServers;
		subServers = null;
		childLink = null;
		if (lane == null) return;
		lane.handBack();
		CoWorldLog.debug("[subserver] child handed back on disconnect");
	}

	/** The loopback link to this client's child, installed by the lane that launches it. */
	public void childLink(SubServerHandoverRelay.Link link) {
		this.childLink = link;
		// The child is the only place the cached chunks still exist after a restart, so the questions go out as soon
		// as there is somewhere to send them - but only when it runs a copy of this world. A child on a world it
		// generated holds terrain the real server never had, and a digest of that must never be declared.
		if (!worldStaged) {
			CoWorldLog.debug("[rejoin] no cached chunks asked for reason=child runs a generated world");
			return;
		}
		Minecraft.getInstance().execute(this::askChildForCachedChunks);
	}

	/**
	 * Ask the child which of the chunks in this client's active area it can still produce. Nothing is declared on the
	 * strength of what the client merely remembers holding.
	 */
	private void askChildForCachedChunks() {
		Accept accept = accepted;
		Minecraft client = Minecraft.getInstance();
		if (accept == null || client.player == null || client.level == null || childLink == null) return;
		int simulation = client.options.simulationDistance().get();
		int view = client.options.renderDistance().get();
		var area = ActiveCacheArea.around(client.level.dimension().identifier(), client.player.getX(),
			client.player.getZ(), simulation, accept.requestedRadius(), view, view);
		int sent = hashQuestions.ask(area, HashRelay.MAX_CHUNKS,
			request -> toChild(HandoverRelay.frame(request)));
		CoWorldLog.debug("[rejoin] asked child for cached chunks messages={} radius={}", sent, area.viewRadius());
	}

	/** One dimension's answer from the child: what it can still produce may be declared, once all of it is in. */
	private void acceptChildAnswer(HashRelay.Reply reply) {
		for (HashRelay.Held held : reply.chunks()) {
			var position = new ChunkPos(held.x(), held.z());
			digests.received(reply.dimension(), position, held.digest());
			// The child is saying it holds this chunk, which is what makes the digest declarable at all.
			digests.installed(reply.dimension(), position);
		}
		CoWorldLog.debug("[rejoin] child answered cached chunks dimension={} chunks={}", reply.dimension(),
			reply.chunks().size());
		if (hashQuestions.answered(reply).isEmpty()) return;
		Accept accept = accepted;
		if (accept != null) declareCachedChunks(accept);
	}

	/**
	 * The world the child runs: this client's own integrated save, copied before the process starts, when this client
	 * has one.
	 *
	 * <p>A join to a dedicated server has no integrated save to copy, and that is not a failure: the child generates a
	 * fresh world instead, which the docs forbid treating as synced data. Nothing is staged and nothing of it is ever
	 * declared as a chunk this client holds, so the launch goes ahead on the generated world. When there is a save,
	 * the copy is staged privately and installed into the level directory the plan names, all of it or none of it, so a
	 * failure there refuses the launch instead of starting a child on the wrong world.
	 */
	private void stageWorldBootstrap(SyncManifest manifest, SubServerRuntime.Plan plan) throws IOException {
		worldStaged = false;
		var transfer = worldTransfer;
		if (transfer != null && transfer.status() == ClientWorldTransfer.Status.RECEIVING && transfer.complete()) {
			// The world came from the real server, so it is installed rather than copied from this client's own save:
			// the install verifies every entry against the manifest and writes the level directory all at once.
			Path level = SubServerRuntime.levelDirectory(plan.workingDirectory(), manifest.worldUuid());
			if (!transfer.installInto(level)) {
				throw new IOException(transfer.reason() == null ? "world transfer install failed" : transfer.reason());
			}
			worldStaged = true;
			CoWorldLog.debug("[subserver] world transfer installed into the child level directory");
			return;
		}
		MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
		if (server == null) {
			// A dedicated join: the child generates its own world and nothing of it is synced world data.
			CoWorldLog.debug("[subserver] no integrated save to stage; the child generates its own world");
			return;
		}
		try {
			WorldRoots roots = WorldRoots.forSave(server.getWorldPath(LevelResource.ROOT));
			Path store = Files.createDirectories(plan.workingDirectory().resolve(WORLD_BOOTSTRAP_STORE));
			try (WorldBootstrapStaging staging = WorldBootstrapStaging.capture(roots,
				new SyncIdentity(manifest.serverUuid(), manifest.worldUuid()),
					new WorldBootstrapGeneration(roots), store, WORLD_BOOTSTRAP_ALLOWANCE)) {
				var installed = WorldBootstrapInstall.write(staging,
					SubServerRuntime.levelDirectory(plan.workingDirectory(), manifest.worldUuid()));
				CoWorldLog.debug("[subserver] world bootstrap installed entries={} bytes={}", installed.entries(),
					installed.bytes());
				worldStaged = true;
			}
		} catch (SyncFailure failure) {
			throw new IOException(failure.getMessage(), failure);
		}
	}

	/**
	 * Starts this client's child for the revision the server just accepted. The plan comes from the accepted
	 * manifest, so the child runs exactly what this client holds; a failure here leaves the client playing
	 * without a child rather than taking the session down.
	 */
	/** The staging root this client's world transfer writes into, beside the cache it already uses. */
	private ClientWorldTransfer worldTransfer() {
		ClientWorldTransfer transfer = worldTransfer;
		if (transfer == null) {
			transfer = new ClientWorldTransfer(syncBridge.cacheRoot().resolve(WORLD_TRANSFER_STORE));
			worldTransfer = transfer;
		}
		return transfer;
	}

	/** Where the child for this world will run, which is what the transfer installs into. */
	private Path worldLevelDirectory(java.util.UUID worldUuid) {
		return SubServerRuntime.levelDirectory(syncBridge.cacheRoot(), worldUuid);
	}

	/**
	 * The world the server offered: open a transfer for its revision and answer with what this client already holds, so
	 * only the rest travels.
	 */
	private void onWorldManifest(PacketSender sender, SyncPackets.WorldManifest manifest) {
		ClientWorldTransfer transfer = worldTransfer();
		try {
			transfer.onManifest(manifest);
			int[] held = transfer.haveList(worldLevelDirectory(manifest.worldUuid()));
			sender.sendPacket(new SyncPackets.SyncWorldHave(manifest.sessionId(), manifest.revisionId(), held));
			CoWorldLog.debug("[sync] world manifest offered revision={} held={} of {}",
				hex(manifest.revisionId()), held.length, manifest.manifest().size());
		} catch (IOException | SyncFailure | RuntimeException unusable) {
			transfer.refuse(unusable.getMessage());
			CoWorldLog.warn("[sync] world transfer refused reason={}", unusable.getMessage());
		}
	}

	/** One part of the offered world, written at its offset; the install waits until every entry is here. */
	private void onWorldPart(SyncPackets.SyncWorldPart part) {
		ClientWorldTransfer transfer = worldTransfer;
		if (transfer == null) return;
		try {
			if (!transfer.onPart(part)) {
				CoWorldLog.debug("[sync] world part ignored entry={} reason=not this revision", part.entryIndex());
				return;
			}
			if (transfer.complete()) {
				CoWorldLog.debug("[sync] world transfer complete revision={}", hex(transfer.manifest().revisionId()));
			}
		} catch (IOException | SyncFailure failed) {
			transfer.refuse(failed.getMessage());
			CoWorldLog.warn("[sync] world transfer refused reason={}", failed.getMessage());
		}
	}

	/**
	 * Start the child the moment its world is settled, and not before: a transfer still receiving holds it, a refused
	 * transfer stops it, and a client that was offered no manifest launches on its own save as it always did. The
	 * deadline is what stops a client waiting forever on a server that stopped sending.
	 */
	private void tickPendingLaunch() {
		SyncManifest pending = pendingChildLaunch;
		if (pending == null) return;
		ClientWorldTransfer transfer = worldTransfer;
		var status = transfer == null
			? gladiatorsarius.coworld.common.sync.ClientTransferStatus.NONE : transfer.gateStatus();
		boolean complete = transfer != null && transfer.complete();
		var decision = gladiatorsarius.coworld.common.sync.WorldLaunchGate.decide(status, complete,
			pendingLaunchTicks, WORLD_TRANSFER_DEADLINE_TICKS);
		if (decision == gladiatorsarius.coworld.common.sync.WorldLaunchGate.Decision.WAIT) {
			pendingLaunchTicks++;
			return;
		}
		pendingChildLaunch = null;
		int waited = pendingLaunchTicks;
		pendingLaunchTicks = 0;
		if (decision == gladiatorsarius.coworld.common.sync.WorldLaunchGate.Decision.REFUSE) {
			CoWorldLog.warn("[subserver] child launch refused reason={} waited_ticks={}",
				gladiatorsarius.coworld.common.sync.WorldLaunchGate.reason(status,
					transfer == null ? null : transfer.reason()), waited);
			return;
		}
		startChild(pending);
	}

	private static String hex(byte[] bytes) {
		if (bytes == null) return "none";
		StringBuilder text = new StringBuilder(8);
		for (int i = 0; i < Math.min(4, bytes.length); i++) {
			text.append(String.format("%02x", bytes[i]));
		}
		return text.toString();
	}

	private void startChild(SyncManifest manifest) {
		try {
			var lane = subServers;
			if (lane == null) {
				var runtime = new SubServerRuntime();
				var host = new ClientSubServerHost(
					plan -> new SubServerProcess(plan, SubServerLauncher.INSTANCE,
						line -> CoWorldLog.debug("[subserver] {}", line),
						new SubServerProcess.Limits(30_000, 5_000), ClientNetworkBridge::await),
					SubServerTransport::connect,
					line -> CoWorldLog.debug("[subserver] {}", line), 5_000);
				lane = new ClientSubServerLane(host, this::childLink,
					(accepted, cacheRoot, heap) -> {
						try {
							return runtime.prepare(cacheRoot, accepted, heap, () -> false, serverSettings);
						} catch (SyncFailure failure) {
							throw new IOException(failure.getMessage(), failure);
						}
					},
					syncBridge.cacheRoot(), childHeapMb, this::stageWorldBootstrap);
				if (sessionId != null) {
					host.session(sessionId);
				}
				host.onFailure(reason -> Minecraft.getInstance().execute(
					() -> ClientPlayNetworking.send(new CoWorldPackets.SubServerFailed(reason))));
				host.onCycle(frame -> {
					CyclePackets.Cycle cycle;
					try {
						cycle = CycleRelay.payload(frame);
					} catch (RuntimeException undecodable) {
						CoWorldLog.debug("[deltasync] child cycle dropped reason={}", undecodable.getMessage());
						return;
					}
					// A frontier names every chunk the child holds, which is what makes a snapshot's digest
					// declarable; a record changes that chunk's copy, which takes the digest away again.
					noteChildCycle(cycle);
					Minecraft.getInstance().execute(() -> ClientPlayNetworking.send(cycle));
				});
				subServers = lane;
			}
			lane.start(manifest, modState);
		} catch (IOException | RuntimeException exception) {
			CoWorldLog.warn("[subserver] child launch failed reason={}", exception.getMessage());
		}
	}

	/** Bounded wait for the child's start and stop, so a stuck child cannot hang the client thread. */
	private static boolean await(java.util.function.BooleanSupplier condition, long timeoutMillis) {
		long deadline = System.nanoTime() + timeoutMillis * 1_000_000L;
		while (System.nanoTime() < deadline) {
			if (condition.getAsBoolean()) {
				return true;
			}
			try {
				Thread.sleep(10);
			} catch (InterruptedException interrupted) {
				Thread.currentThread().interrupt();
				return condition.getAsBoolean();
			}
		}
		return condition.getAsBoolean();
	}

	/**
	 * One relayed cycle from the real server, applied to this client's level copy. A chunk this client does not hold
	 * loaded, a slot that no longer holds the state the record names, and a version this client already applied are
	 * each dropped rather than forced; the level write is the only effect, so a relayed result never becomes a
	 * simulated or owned chunk here.
	 */
	/**
	 * The child reported its completed cycle: every chunk its frontiers name is a chunk it holds, and every record it
	 * carries changed one. Both are read here, before the cycle is sent on, so a rejoin's declaration follows the
	 * child's own view of what it has.
	 */
	private void noteChildCycle(CyclePackets.Cycle cycle) {
		for (var frontier : cycle.frontiers().values()) {
			for (var chunk : frontier.chunks().keySet()) {
				var dimension = Identifier.tryParse(chunk.dimension());
				if (dimension == null) continue;
				digests.installed(dimension, new ChunkPos(chunk.x(), chunk.z()));
			}
		}
		noteChanges(cycle);
	}

	/** A cycle's records changed these chunks' copies, wherever it came from. */
	private void noteChanges(CyclePackets.Cycle cycle) {
		for (var target : cycle.records().keySet()) {
			if (!(target instanceof CompletedCycles.Chunk chunk)) continue;
			var dimension = Identifier.tryParse(chunk.dimension());
			if (dimension == null) continue;
			digests.changed(dimension, new ChunkPos(chunk.x(), chunk.z()));
		}
	}

	private void applyRelayed(CyclePackets.Cycle cycle, net.minecraft.client.Minecraft client) {
		// A relayed result changed this client's copy of those chunks, so no digest for them survives.
		noteChanges(cycle);
		var applied = relayed.apply(cycle, (chunk, position, from, to) -> {
			var level = client.level;
			if (level == null || !level.dimension().identifier().toString().equals(chunk.dimension())) return false;
			var blocks = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BLOCK);
			var expected = from.parse(blocks);
			var next = to.parse(blocks);
			var decision = gladiatorsarius.coworld.client.deltasync.RelayedSlotReconciliation.decide(
				level.getBlockState(position), expected, next);
			// A player's own action was predicted here before the server answered, so the record may find its own
			// target already in place. That is applied, not dropped; only a slot that holds neither state is refused.
			if (decision == gladiatorsarius.coworld.client.deltasync.RelayedSlotReconciliation.Decision.ALREADY_APPLIED) {
				return true;
			}
			if (decision == gladiatorsarius.coworld.client.deltasync.RelayedSlotReconciliation.Decision.REFUSED) return false;
			level.setBlock(position, next, net.minecraft.world.level.block.Block.UPDATE_ALL);
			return level.getBlockState(position) == next;
		});
		if (applied.dropped() > 0) {
			CoWorldLog.debug("[deltasync] relayed cycle applied={} dropped={}", applied.records(), applied.dropped());
		}
	}

	public void register() {
		syncBridge.onAcceptedRevision(manifest -> Minecraft.getInstance().execute(() -> {
			// The world transfer decides when the child may start: a transfer still receiving holds the launch, one
			// that was refused stops it, and a client that was offered no manifest launches as it always did.
			pendingLaunchTicks = 0;
			pendingChildLaunch = manifest;
		}));
		ClientPlayConnectionEvents.JOIN.register((listener, sender, client) -> {
			handBacks.onJoin();
			String address = serverAddress(client);
			try {
				startHandshake(listener, sender, client, address);
			} catch (RuntimeException failure) {
				// A throw here would otherwise leave the join silent on both sides.
				CoWorldLog.error("[handshake] hello failed address={} error={}", address,
					failure.getClass().getName());
				throw failure;
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(Accept.TYPE, (payload, context) -> {
			CoWorldLog.info("[handshake] accepted");
			modState = payload.modState();
			serverSettings = payload.settings();
			PacketSender sender = context.responseSender();
			context.client().execute(() -> {
				sessionId = payload.sessionId();
				accepted = payload;
				distanceUpdates.accept(payload.sessionId());
				syncBridge.accept(sender, payload.sessionId());
				// Nothing is declared here: at this point the child has not said what it still holds, and a hash this
				// client cannot stand behind would make the server skip a send. The declaration follows its answer.
			});
		});
		ClientPlayNetworking.registerGlobalReceiver(Decline.TYPE, (payload, context) ->
			CoWorldLog.info("[handshake] declined reason={}", payload.reasonName()));
		ClientPlayNetworking.registerGlobalReceiver(CyclePackets.Cycle.TYPE, (payload, context) ->
			context.client().execute(() -> applyRelayed(payload, context.client())));
		// A forwarded action is for the child, never for this client: it is relayed into the link the child reads, and
		// the child routes it to the lane for the chunk its own ownership gave it.
		ClientPlayNetworking.registerGlobalReceiver(
			gladiatorsarius.coworld.common.protocol.InputPackets.Delivery.TYPE,
			(payload, context) -> toChild(gladiatorsarius.coworld.common.protocol.InputRelay.deliveryFrame(payload)));
		ClientPlayNetworking.registerGlobalReceiver(SnapshotPackets.Snapshot.TYPE, (payload, context) -> {
			// Hash the canonical bytes here, on the connection's thread and before anything can change this chunk's
			// copy: the digest then describes exactly the snapshot the child is about to receive. It is not
			// declarable until the child reports holding the chunk.
			digests.received(payload.dimension(), new ChunkPos(payload.x(), payload.z()),
				CanonicalChunkHasher.hash(payload.canonical()));
			toChild(SnapshotRelay.frame(payload));
		});
		ClientPlayNetworking.registerGlobalReceiver(SnapshotPackets.SnapshotPart.TYPE, (payload, context) -> {
			// A part names the session it belongs to, and this client serves exactly one: anything else is not ours.
			if (!SnapshotParts.belongsToSession(sessionId, payload)) {
				CoWorldLog.debug("[subserver] snapshot part for another session refused");
				return;
			}
			// The child receives one snapshot, never a part stream: a set is relayed only once it is complete.
			SnapshotParts.Result result = snapshotAssemblies.accept(payload);
			switch (result.outcome()) {
				case COMPLETE -> toChild(SnapshotRelay.frame(result.snapshot()));
				case REFUSED -> CoWorldLog.debug("[subserver] snapshot part refused reason={}", result.reason());
				case PART -> {
				}
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(HandoverPackets.Offer.TYPE,
			(payload, context) -> handovers.toChild(payload));
		ClientPlayNetworking.registerGlobalReceiver(HandoverPackets.Stop.TYPE,
			(payload, context) -> handovers.toChild(payload));
		ClientPlayNetworking.registerGlobalReceiver(HandoverPackets.Commit.TYPE,
			(payload, context) -> handovers.toChild(payload));
		ClientPlayNetworking.registerGlobalReceiver(HandoverPackets.Abort.TYPE,
			(payload, context) -> handovers.toChild(payload));
		ClientPlayNetworking.registerGlobalReceiver(SyncPackets.WorldManifest.TYPE, (payload, context) -> {
			PacketSender sender = context.responseSender();
			context.client().execute(() -> onWorldManifest(sender, payload));
		});
		ClientPlayNetworking.registerGlobalReceiver(SyncPackets.SyncWorldPart.TYPE, (payload, context) ->
			context.client().execute(() -> onWorldPart(payload)));
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			distanceUpdates.poll(client.options.simulationDistance().get()).ifPresent(ClientPlayNetworking::send);
			tickPendingLaunch();
		});
		ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> {
			distanceUpdates.disconnect();
			snapshotAssemblies.clear();
			// Clean shutdown (docs/disconnect.md): the child stops with the connection, not with the game process.
			handBacks.onDisconnect();
			// The child this connection launched is the only thing that could still hold those chunks, and the next
			// connection starts another one, so nothing here may be declared again.
			digests.clear();
			hashQuestions.clear();
			// A pending launch must not start on a connection that is gone, and the next session starts its own
			// transfer: nothing of this one may be reused for it.
			pendingChildLaunch = null;
			pendingLaunchTicks = 0;
			var transfer = worldTransfer;
			if (transfer != null) transfer.clear();
			worldTransfer = null;
			accepted = null;
		});
	}
}
