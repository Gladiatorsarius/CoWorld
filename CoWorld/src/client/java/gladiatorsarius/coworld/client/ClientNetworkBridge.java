package gladiatorsarius.coworld.client;

import net.fabricmc.loader.api.FabricLoader;
import gladiatorsarius.coworld.common.CoWorldCommon;
import gladiatorsarius.coworld.client.deltasync.RelayedCycleApplier;
import gladiatorsarius.coworld.client.deltasync.RelayedSlotReconciliation;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets;
import gladiatorsarius.coworld.common.protocol.SyncPackets;
import gladiatorsarius.coworld.common.protocol.GroupPackets;
import gladiatorsarius.coworld.common.protocol.GroupRelay;
import gladiatorsarius.coworld.common.protocol.InputPackets;
import gladiatorsarius.coworld.common.protocol.InputRelay;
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
import gladiatorsarius.coworld.client.cache.CacheDirectoryManager;
import gladiatorsarius.coworld.client.config.ClientSettings;
import gladiatorsarius.coworld.client.handshake.HelloSender;
import gladiatorsarius.coworld.client.handshake.SimulationDistanceSender;
import gladiatorsarius.coworld.client.sync.ClientSyncBridge;
import gladiatorsarius.coworld.client.subserver.IntakeCredit;
import gladiatorsarius.coworld.client.subserver.SnapshotHold;
import gladiatorsarius.coworld.client.subserver.SubServerHandoverRelay;
import java.io.IOException;
import gladiatorsarius.coworld.common.sync.ClientTransferStatus;
import gladiatorsarius.coworld.common.sync.SyncFailure;
import gladiatorsarius.coworld.common.sync.SyncIdentity;
import gladiatorsarius.coworld.common.sync.WorldBootstrapGeneration;
import gladiatorsarius.coworld.common.sync.WorldBootstrapInstall;
import gladiatorsarius.coworld.common.sync.WorldBootstrapStaging;
import gladiatorsarius.coworld.common.sync.WorldHave;
import gladiatorsarius.coworld.common.sync.WorldTransferClient;
import gladiatorsarius.coworld.common.sync.WorldLaunchGate;
import gladiatorsarius.coworld.common.sync.WorldManifest;
import gladiatorsarius.coworld.common.sync.WorldManifestWire;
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
import gladiatorsarius.coworld.client.subserver.CleanShutdown;
import gladiatorsarius.coworld.client.subserver.CleanShutdownGate;
import gladiatorsarius.coworld.client.subserver.ClientSubServerLane;
import gladiatorsarius.coworld.client.subserver.ClientSubServerHost;
import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.protocol.HandoverShadowPackets;
import gladiatorsarius.coworld.client.log.CoWorldLog;
import gladiatorsarius.coworld.common.cyclesync.CycleRelay;
import gladiatorsarius.coworld.common.protocol.CyclePackets;
import gladiatorsarius.coworld.common.protocol.PartAssemblies;
import gladiatorsarius.coworld.common.protocol.SnapshotPackets;
import gladiatorsarius.coworld.common.protocol.SnapshotParts;
import gladiatorsarius.coworld.common.protocol.SnapshotRelay;
import gladiatorsarius.coworld.common.config.CoWorldDefaults;
import gladiatorsarius.coworld.common.hash.SnapshotAdapter;
import gladiatorsarius.coworld.common.hash.CanonicalChunkHasher;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles;
import gladiatorsarius.coworld.common.protocol.RejoinPackets;
import gladiatorsarius.coworld.client.rejoin.CachedChunkAnswers;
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
	private final RelayedCycleApplier relayed = new RelayedCycleApplier();

	private final SnapshotParts.Assembler snapshotAssemblies =
		new SnapshotParts.Assembler(SNAPSHOT_ASSEMBLY_IDLE_NANOS, System::nanoTime);

	/**
	 * The protocol version this session was accepted at. The world transfer is offered from {@link ProtocolVersion#V3}
	 * on, so this is what tells a launch waiting for a world apart from one no world is coming for.
	 */
	private volatile int serverProtocolVersion;

	/** Names one relayed set, so the child can tell one snapshot's parts from another's. */
	private final java.util.concurrent.atomic.AtomicLong relaySnapshotIds =
		new java.util.concurrent.atomic.AtomicLong();
	/**
	 * Snapshots held while the child's intake is full: bounded by chunk count, with a newer snapshot replacing an
	 * older one for its own chunk, so nothing is dropped that was not superseded.
	 */
	private final SnapshotHold snapshotHold = new SnapshotHold(SNAPSHOT_HOLD_CAPACITY);
	/**
	 * Snapshot frames this client has put on the link to the child now running. The child counts the frames it has
	 * read and the difference is what is still unread in the pipe; {@link IntakeCredit} is the only place that number
	 * is turned into a permission to send.
	 */
	private final java.util.concurrent.atomic.AtomicLong framesSent =
		new java.util.concurrent.atomic.AtomicLong();
	/** How many chunks' worth of snapshots this client holds while the child's intake has no room. */
	private static final int SNAPSHOT_HOLD_CAPACITY = 256;
	/**
	 * How long a handback waits for the digests asked for on the way out, in client ticks.
	 *
	 * <p>The bound has to cover the child's own arithmetic, or it stops a child that was answering as fast as it could:
	 * the area is up to {@code ChildChunkHashes.MAX_HELD} chunks, the child starts {@code LOADS_PER_TICK} of them per
	 * tick and captures no more than that in the same tick, so a full question is about 128 ticks of loading and
	 * another 128 of capturing before the reply can go out. Five seconds covered neither: in run 53006413025 seventeen
	 * handbacks went without an answer and two got one. Fifteen seconds is that arithmetic with room to spare, and it is
	 * still short enough that a child which is never going to answer costs one stopped session fifteen seconds.
	 */
	private static final int HAND_BACK_ANSWER_TICKS = RejoinPackets.ANSWER_WAIT_TICKS;
	/** Whether the handback is waiting for that answer, and how many ticks it has waited. */
	private boolean handBackAfterAnswer;
	private int handBackWaitTicks;
	/**
	 * Whether the ask that this handback would wait on reached the child at all. A question that never left is not
	 * owed an answer, so the handback goes at once and says why rather than reporting an answer it did not get.
	 */
	private boolean handBackAskedNothing;
	/**
	 * Whether this session has already put the question it wants answered on the way out.
	 *
	 * <p>The leave is where it belongs, and the disconnect is the fallback for a connection that never leaves cleanly.
	 * Asking twice would throw away the first answer, so the second ask is only a repeat of the same question.
	 */
	private boolean wayOutAsked;
	/**
	 * The area this session asked its child about, kept so the question can be put again on the way out.
	 *
	 * <p>The connection is already going when the handback runs, so the player it would read a position from may be
	 * gone: the area the session itself asked about is the one a rejoin declares, and it is the same place.
	 */
	private ActiveCacheArea lastAskedArea;

	/**
	 * The digests this client may declare on a rejoin, for this connection only. A rejoin starts a new child whose
	 * world this client has not seen, so nothing from the last connection can be declared until that child names the
	 * chunk again.
	 */
	private final CachedChunkDigests digests = new CachedChunkDigests();

	/**
	 * What the real server answered about the chunks this connection declared. A declaration the server settles is the
	 * only proof a cached chunk was reused instead of sent again, and a replaced one must stop being declarable.
	 */
	private final CachedChunkAnswers chunkAnswers = new CachedChunkAnswers(digests);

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
			if (payload instanceof HandoverPackets.Ready ready) {
				// The readiness is the destination's answer that earns the source's stop, and the chain that follows it
				// is silent until the real server acts: one line here separates a readiness that never left this
				// client from one the coordinator refused.
				try {
					ClientPlayNetworking.send(payload);
					CoWorldLog.info("[subserver] readiness forwarded attempt={}", ready.attemptId());
				} catch (RuntimeException refused) {
					CoWorldLog.info("[subserver] readiness not sent attempt={} reason={}", ready.attemptId(),
						refused.getMessage());
				}
				return;
			}
			ClientPlayNetworking.send(payload);
		}));
	/** How long a leave waits for the real server to say this session owns nothing, before closing anyway. */
	private static final int CLEAN_SHUTDOWN_TIMEOUT_TICKS = 100;
	private final SimulationDistanceSender distanceUpdates = new SimulationDistanceSender();
	/** The child lane, built once this client first accepts a revision and the cache root is known. */
	private volatile ClientSubServerLane subServers;
	/** The play listener of the connection this bridge serves, so an event for an older one is not taken for it. */
	private volatile ClientPacketListener playListener;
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
	/** The child attestation sequence for this session, so a report can never be replayed or reordered. */
	private long childStateSequence;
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
	/** How long a deferred launch waits for the world without progress before it is refused. */
	private static final int WORLD_TRANSFER_DEADLINE_TICKS = 20 * 120;
	/** How many ticks apart a transfer that is still owed parts asks the server for them again. */
	private static final int WORLD_TRANSFER_RETRY_TICKS = 20;
	/** The directory under the cache root the received world parts are staged in. */
	private static final String WORLD_TRANSFER_STORE = "world-transfer";
	/**
	 * Ticks without a written world part. The client thread counts it and the part writer clears it, so it is atomic: a
	 * clear that raced an increment must not be lost, or the launch deadline would restart behind the transfer.
	 */
	private final java.util.concurrent.atomic.AtomicInteger worldStallTicks =
		new java.util.concurrent.atomic.AtomicInteger();
	/**
	 * Writes the received world parts in the order they arrived, on a worker of its own: the client thread cannot wait
	 * for a part's disk write, and the shared sync worker is busy with the have-list's hashing.
	 */
	private final WorldPartWriter worldParts = new WorldPartWriter(partWorker(), () -> worldStallTicks.set(0));

	public ClientNetworkBridge(ClientSyncBridge syncBridge) {
		this.syncBridge = syncBridge;
		// The child attests itself: the first intake room it reports is the first proof it is ticking, and the real
		// server only offers a unit to a session whose child it has been told is running.
		handovers.onChildTicking(this::attestChildRunning);
	}

	/**
	 * Whether a close has anything to coordinate: a child is up to hand back, the session is known, and the channel can
	 * still carry the request. Anything else keeps today's path.
	 */
	private boolean canHandBack() {
		return subServers != null && sessionId != null && ClientPlayNetworking.canSend(CoWorldPackets.Leaving.TYPE);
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
		ClientSettings settings = ClientSettings.load(FabricLoader.getInstance().getConfigDir(), simulationDistance);
		if (SnapshotAdapter.load().isEmpty()) {
			settings = new ClientSettings(false, 0, simulationDistance, CoWorldDefaults.SUBSERVER_DEFAULT_HEAP_MB);
		}
		childHeapMb = settings.subserverMaxHeapMb();
		ClientSyncBridge.JoinOutcome outcome = syncBridge.bind(listener, sender,
			() -> client.getConnection() == listener && listener.getConnection().getPacketListener() == listener
				&& listener.getConnection().isConnected(),
			sender::sendPacket, client::execute, settings.diskAllowance(), address);
		if (outcome != ClientSyncBridge.JoinOutcome.BOUND) {
			if (address == null) {
				CoWorldLog.debug("[handshake] hello not sent reason={}", outcome);
			} else {
				CoWorldLog.info("[handshake] hello not sent address={} reason={}", address, outcome);
			}
			return;
		}
		CacheDeclaration cached = syncBridge.declaredCache(address);
		// A join that declares a cache the server accepts publishes no revision, because there is nothing to transfer:
		// the client already holds it. Saying so here is what makes that path readable, and it is the line a client
		// game test waits for when it joins a second time.
		if (cached != null) {
			CoWorldLog.debug("[cache] declared revision={} entries={}", cached.worldUuid(), cached.manifest().size());
		}
		distanceUpdates.hello(settings.simulationDistance());
		syncBridge.sendJoinPayload(listener, new HelloSender(CoWorldCommon.releaseVersion(),
			ProtocolVersion.V1_SCHEMA_ID, ProtocolVersion.V1_SCHEMA_VERSION).build(settings, cached));
	}

	/**
	 * Declare what this client can still restore, once the server accepted the session: the active cache area of
	 * docs/rejoin.md, bounded messages, and nothing for a chunk whose copy is not the child's.
	 */
	private int declareCachedChunks(Accept accept) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || client.level == null) return 0;
		int simulation = client.options.simulationDistance().get();
		// The client's render distance is the view area it keeps chunks for.
		int view = client.options.renderDistance().get();
		var area = ActiveCacheArea.around(client.level.dimension().identifier(), client.player.getX(),
			client.player.getZ(), simulation, accept.requestedRadius(), view, view);
		int declared = CachedChunkDeclaration.declare(digests, area, accept.sessionId(),
			RejoinPackets.MAX_CHUNKS, hashes -> {
				// Remembered before it goes out, so an answer that never comes is a chunk this client knows it declared
				// rather than one it has to infer.
				chunkAnswers.declared(hashes);
				ClientPlayNetworking.send(hashes);
			});
		CoWorldLog.debug("[rejoin] declared cached chunks count={} radius={} view={}", declared,
			Math.max(area.baseOwnershipRadius(), area.viewRadius()), area.viewRadius());
		return declared;
	}

	/**
	 * One snapshot goes to the child: as one link frame when it fits the link's bound, and otherwise as the parts it
	 * is split into, which the child reassembles before its intake sees a snapshot. Nothing is truncated.
	 */
	private void toChildSnapshot(SnapshotPackets.Snapshot snapshot) {
		var relay = handovers;
		// A snapshot held for an earlier session is not this child's: it arrives with a session id the child has
		// already replaced, is refused as another session, and spends the room the current unit's snapshot needs.
		if (sessionId != null && !sessionId.equals(snapshot.sessionId())) {
			CoWorldLog.debug("[subserver] snapshot dropped chunk={},{} reason={}",
				snapshot.x(), snapshot.z(), "another session");
			return;
		}
		int room = relay == null ? -1 : relay.intakeRoom();
		int capacity = relay == null ? -1 : relay.intakeCapacity();
		// A snapshot this client holds because its child has not reported room looks exactly like one the server never
		// sent, and the row that proves the child takes the world it is offered cannot tell them apart from the child's
		// side alone. The room is -1 until the child reports one at its first tick tail, so the number says which.
		CoWorldLog.debug("[subserver] snapshot for the child chunk={},{} room={}", snapshot.x(), snapshot.z(), room);
		// Every snapshot goes into the hold first, so a relay never overtakes one already waiting and a snapshot
		// that cannot be held is reported instead of being sent into a refusal. A child that has not reported a
		// room yet is not assumed to have one: it reports its room at its first tick tail, before it can install
		// anything, so waiting for that number costs one report and prevents the burst that fills the intake.
		if (!snapshotHold.hold(snapshot)) {
			CoWorldLog.debug("[subserver] snapshot hold full chunk={},{}", snapshot.x(), snapshot.z());
			return;
		}
		if (!IntakeCredit.reported(capacity)) {
			return;
		}
		releaseHeldSnapshots(relay);
	}

	/**
	 * Hands the child the next batch its last room report paid for.
	 *
	 * <p>Called when a snapshot arrives and again when a room report does: a snapshot held while the child had no room
	 * has no arrival to wait for afterwards, so a client that only ever released on an arrival kept the unit being
	 * prepared in its hold for as long as the plan had nothing new to send - which is exactly when the unit is the
	 * only thing left to deliver.
	 */
		private void releaseHeldSnapshots(SubServerHandoverRelay relay) {
		if (relay == null) return;
		// The report is a level, not a budget: the frames this child has not read yet are still spending the room it
		// reported, and a client that paid a fresh capacity for every report filled a 64-slot intake with 308 frames in
		// about a second (run 53175099615, second attempt: 101 of them refused, and the unit being prepared behind them).
		// So the allowance is capacity less what is waiting and less what is unread, from counts that run for the whole
		// life of this child rather than from one report.
		int allowance = IntakeCredit.allowance(relay.intakeCapacity(), relay.intakeWaiting(),
			framesSent.get(), relay.intakeConsumed(), snapshotHold.holdsPreferred());
		if (allowance < 1) return;
		for (var held : snapshotHold.take(allowance)) {
			// The check above ran when the snapshot arrived; a snapshot that waited in the hold can outlive the session
			// it arrived for, and the child refuses it as another session after the accept.
			if (sessionId != null && !sessionId.equals(held.sessionId())) {
				CoWorldLog.debug("[subserver] held snapshot dropped chunk={},{} reason={}",
					held.x(), held.z(), "another session");
				continue;
			}
			relaySnapshot(held);
		}
	}

	/** One snapshot down the link, framed in as many parts as its bytes need. */
	private void relaySnapshot(SnapshotPackets.Snapshot snapshot) {
		try {
			for (byte[] frame : SnapshotRelay.frames(snapshot, relaySnapshotIds.incrementAndGet())) {
				// Only a frame that left counts against the child's intake: one that found no child was never read,
				// and the counters are reset for the child that comes next anyway.
				if (toChild(frame)) {
					framesSent.incrementAndGet();
				}
			}
		} catch (RuntimeException unframable) {
			CoWorldLog.debug("[subserver] snapshot to the child failed reason={}", unframable.getMessage());
		}
	}

	/** One frame goes to the child, or nowhere when this client runs none; a failed write is a dropped frame. */
	private boolean toChild(byte[] frame) {
		SubServerHandoverRelay.Link link = childLink;
		if (link == null) {
			CoWorldLog.debug("[subserver] no child to send a frame to");
			return false;
		}
		try {
			link.send(frame);
			return true;
		} catch (java.io.IOException | RuntimeException exception) {
			CoWorldLog.debug("[subserver] frame to the child failed reason={}", exception.getMessage());
			return false;
		}
	}

	/**
	 * Tells the real server whether this client's child runs. A claim is only ranked for a session whose child is up,
	 * and the server cannot see the child, so this attestation is what makes the session a claim destination.
	 */
	/**
	 * Attests this client's child as running, and answers whether the real server can be told: a channel that cannot
	 * carry the state answers false, and the child's next room report asks again.
	 */
	private boolean attestChildRunning() {
		if (!ClientPlayNetworking.canSend(CoWorldPackets.SubServerState.TYPE)) {
			return false;
		}
		sendChildState(true);
		return true;
	}

	private void sendChildState(boolean running) {
		var session = sessionId;
		if (session == null) {
			return;
		}
		long sequence;
		synchronized (this) {
			sequence = ++childStateSequence;
		}
		byte state = running ? CoWorldPackets.SubServerState.RUNNING : CoWorldPackets.SubServerState.STOPPED;
		Minecraft.getInstance().execute(() -> {
			if (!ClientPlayNetworking.canSend(CoWorldPackets.SubServerState.TYPE)) {
				return;
			}
			try {
				ClientPlayNetworking.send(new CoWorldPackets.SubServerState(session, sequence, state));
			} catch (RuntimeException refused) {
				CoWorldLog.debug("[subserver] child state not sent reason={}", refused.getMessage());
			}
		});
	}

	/**
	 * Hands the child back and forgets it, so a frame that arrives after this finds no child instead of a dead link.
	 * Runs on the hand-back thread, never on the client thread.
	 */
	private void handBackChild() {
		var lane = subServers;
		subServers = null;
		childLink = null;
		// The room the handed-back child reported would otherwise keep draining this client's snapshot hold into the
		// link that just went away, one framed and dropped snapshot at a time.
		handovers.forgetIntakeRoom();
		// The frame counts belong to the child that is gone. The next child counts its own from zero, so a count left
		// here would read as frames the new child never read and hold its first snapshots for good.
		framesSent.set(0L);
		if (lane == null) return;
		sendChildState(false);
		lane.handBack();
		CoWorldLog.debug("[subserver] child handed back on disconnect");
	}

	/** The loopback link to this client's child, installed by the lane that launches it. */
	public void childLink(SubServerHandoverRelay.Link link) {
		this.childLink = link;
		// A link is not a running child. The real server counts a session as an offer destination on this
		// attestation, and attesting here offered units to a child that had not loaded its world yet: run 53339990087
		// offered four units at 18:37:54 to a child whose first tick was 18:38:01, and the client's own wait expired
		// while it booted. The child attests itself by reporting an intake room, which it can only do once it ticks
		// (see SubServerHandoverRelay.onChildTicking), so the link going away is the only thing said here.
		if (link == null) {
			sendChildState(false);
			return;
		}
		// A new link is a new child, and its intake counts start at zero: see the note in handBackChild.
		framesSent.set(0L);
		handovers.forgetIntakeRoom();
		// The child is the only place the cached chunks still exist after a restart, so the questions go out as soon
		// as there is somewhere to send them - but only when it runs a copy of this world. A child on a world it
		// generated holds terrain the real server never had, and a digest of that must never be declared.
		if (!worldStaged) {
			// A generated world is not this client's world, so an answer about the session before it says nothing
			// about what this child holds: the digests are dropped rather than declared against terrain that changed.
			digests.clear();
			CoWorldLog.debug("[rejoin] no cached chunks asked for reason=child runs a generated world");
			return;
		}
		Minecraft.getInstance().execute(this::declareOrAskForCachedChunks);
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
		lastAskedArea = area;
		int sent = hashQuestions.ask(area, HashRelay.MAX_CHUNKS,
			request -> toChild(HandoverRelay.frame(request)));
		CoWorldLog.debug("[rejoin] asked child for cached chunks messages={} radius={}", sent, area.viewRadius());
		if (sent == 0) {
			// Nothing left, so nothing is owed: the child cannot answer a question it never received, and the handback
			// must not wait out its window for a reply that was never asked for. The rejoin declares what the previous
			// session answered, which is what it has.
			handBackAskedNothing = true;
			CoWorldLog.debug("[rejoin] cached chunks asked for nothing reason=no route");
		}
	}

	/**
	 * Declares what the session before this one answered, or asks the child when it answered nothing.
	 *
	 * <p>The child can only answer once it has loaded the area it is asked about, and that takes tens of seconds -
	 * longer than the real server takes to send that area. A question asked here is therefore answered after the sends
	 * it was meant to spare, every declared chunk comes back as a REPLACEMENT, and the reuse the rejoin exists to
	 * prove is a race (run 52966451280: 1 of 16 reused; run 52994400708: 6 of 28). The session before this one is
	 * where the answer belongs: it asks on the way out, this join stages that same world, and the declaration is in
	 * hand before the first send.
	 */
	private void declareOrAskForCachedChunks() {
		Accept accept = accepted;
		if (accept != null && declareCachedChunks(accept) > 0) return;
		askChildForCachedChunks();
	}

	/**
	 * Asks the child which chunks it holds before it is handed back, so the next join can declare them.
	 *
	 * <p>The leave is the moment to put it: the connection is still whole, the child has not started the session's
	 * ending, and nothing has claimed the chunks it is about to be asked for. The disconnect asks too, for a connection
	 * that never leaves cleanly, and the second call is a repeat rather than a new question. What the child answers is
	 * kept past the disconnect, because the world it was read from is the world the next session stages.
	 *
	 * @return whether an answer is outstanding, which the handback waits for rather than racing
	 */
	private boolean askOnTheWayOut() {
		if (wayOutAsked) return hashQuestions.pending();
		// Every ask decides this question afresh: whether it reached the child at all.
		handBackAskedNothing = false;
		if (accepted == null) return false;
		if (childLink == null) {
			// A session that should have a child and has none has nothing to ask and nothing to wait for. The digests the
			// join asked for are kept: the child that answered them is gone, the world they were read from is the one this
			// session staged, and the real server checks every declared hash before it trusts one.
			wayOutAsked = true;
			handBackAskedNothing = true;
			CoWorldLog.debug("[rejoin] cached chunks asked for nothing reason=no route");
			return false;
		}
		ActiveCacheArea area = areaNow();
		if (area == null) return false;
		wayOutAsked = true;
		// Nothing from an earlier answer survives into the next session unless this one names it: the world was
		// written again on the way out, and this answer is what says what it still holds.
		digests.clear();
		hashQuestions.clear();
		lastAskedArea = area;
		int sent = hashQuestions.ask(area, HashRelay.MAX_CHUNKS, request -> toChild(HandoverRelay.frame(request)));
		CoWorldLog.debug("[rejoin] asked child for cached chunks messages={} radius={}", sent, area.viewRadius());
		if (sent == 0) {
			// Nothing reached the child, so nothing is owed: the handback goes at once and says why instead of waiting
			// out a window for an answer to a question the child never received.
			handBackAskedNothing = true;
			CoWorldLog.debug("[rejoin] cached chunks asked for nothing reason=no route");
		}
		return hashQuestions.pending();
	}

	/**
	 * The area this session keeps chunks for: read from the player while there is one, and otherwise the area this
	 * session asked its child about. Empty when neither is known, which is a session that never got into the world.
	 */
	private ActiveCacheArea areaNow() {
		Accept accept = accepted;
		Minecraft client = Minecraft.getInstance();
		if (accept == null) return lastAskedArea;
		if (client.player == null || client.level == null) return lastAskedArea;
		int simulation = client.options.simulationDistance().get();
		int view = client.options.renderDistance().get();
		return ActiveCacheArea.around(client.level.dimension().identifier(), client.player.getX(),
			client.player.getZ(), simulation, accept.requestedRadius(), view, view);
	}

	/** Lets the handback go once the answer asked for on the way out is in, or once it has waited long enough. */
	private void tickHandBackAnswer() {
		if (!handBackAfterAnswer) return;
		boolean answered = !hashQuestions.pending();
		if (!answered && ++handBackWaitTicks < HAND_BACK_ANSWER_TICKS) return;
		handBackAfterAnswer = false;
		hashQuestions.clear();
		reportHandBack(answered, handBackWaitTicks);
		handBacks.onDisconnect();
	}

	/**
	 * The handback goes now, without a wait. It says why when nothing was asked: a question that never left is not an
	 * answer that came back, and the line has to name the difference.
	 */
	private void handBackNow() {
		reportHandBack(false, 0);
		handBacks.onDisconnect();
	}

	/** One line for the handback's decision, so a no-route handback is never silent. */
	private void reportHandBack(boolean answered, int waited) {
		if (handBackAskedNothing) {
			handBackAskedNothing = false;
			CoWorldLog.debug("[rejoin] handback went without asking the child reason=no route waited={}", waited);
		} else {
			CoWorldLog.debug("[rejoin] handback went with the answer in hand answered={} waited={}", answered, waited);
		}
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
		if (transfer != null && transfer.status() != ClientWorldTransfer.Status.NONE) {
			// The world came from the real server, so it is installed rather than copied from this client's own save:
			// the install verifies every entry against the manifest and writes the level directory once every entry is
			// in place. The gate launches on an installed world as well as on a complete transfer, so an installed one
			// must not fall through to this client's own save here: that would start the child on another world.
			Path level = SubServerRuntime.levelDirectory(plan.workingDirectory(), manifest.worldUuid());
			if (!transfer.installInto(level)) {
				throw new IOException(transfer.reason() == null ? "world transfer install failed" : transfer.reason());
			}
			worldStaged = true;
			// The install either completes the level directory the client already had or, when that directory held
			// nothing of this revision, replaces it with the whole world.
			CoWorldLog.debug("[subserver] world transfer installed into the child level directory replaced={}",
				transfer.replacedLevelDirectory());
			return;
		}
		MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
		if (server == null) {
			// A dedicated join: the child generates its own world and nothing of it is synced world data.
			CoWorldLog.debug("[subserver] no integrated save to stage; the child generates its own world");
			return;
		}
		try {
			// An integrated server can hand back a relative save path, and a root selection is only meaningful
			// absolute: every staged path is resolved against it.
			WorldRoots roots = WorldRoots.forSave(
				server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize());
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
		WorldManifest captured;
		try {
			transfer.onManifest(manifest);
			captured = WorldManifestWire.fromWire(manifest);
		} catch (IOException | SyncFailure | RuntimeException unusable) {
			transfer.refuse(unusable.getMessage());
			CoWorldLog.warn("[sync] world transfer refused reason={}", unusable.getMessage());
			return;
		}
		Path level = worldLevelDirectory(manifest.worldUuid());
		// The answer hashes every file the level directory already holds, which on a world of several gigabytes is
		// not work for the client thread: it runs on the sync worker and the packet is sent from the client thread.
		if (syncBridge.submitOffThread(() -> {
			WorldHave held;
			try {
				held = WorldTransferClient.of(captured, level);
			} catch (RuntimeException unreadable) {
				Minecraft.getInstance().execute(() -> refuseWorldTransfer(transfer, unreadable.getMessage()));
				return;
			}
			Minecraft.getInstance().execute(() -> answerWorldHave(sender, transfer, manifest, held));
		})) {
			return;
		}
		// The worker is saturated, so the answer is worked out here rather than leaving the transfer unanswered.
		answerWorldHave(sender, transfer, manifest, transfer.haveList(level));
	}

	/** Answer the offered manifest with what this client already holds, which is also what it will not wait for. */
	private void answerWorldHave(PacketSender sender, ClientWorldTransfer transfer,
								 SyncPackets.WorldManifest manifest, WorldHave held) {
		SyncPackets.WorldManifest offered = transfer.manifest();
		if (offered == null || !java.util.Arrays.equals(offered.revisionId(), manifest.revisionId())) {
			// Another manifest replaced this one while the answer was being worked out; that one answers for itself.
			return;
		}
		transfer.reuse(held);
		try {
			sender.sendPacket(new SyncPackets.SyncWorldHave(manifest.sessionId(), manifest.revisionId(),
				held.entryIndexes(), held.heldBytes()));
			CoWorldLog.debug("[sync] world manifest offered revision={} held={} of {}",
				hex(manifest.revisionId()), held.count(), manifest.manifest().size());
		} catch (RuntimeException unsendable) {
			refuseWorldTransfer(transfer, unsendable.getMessage());
		}
	}

	private static void refuseWorldTransfer(ClientWorldTransfer transfer, String reason) {
		transfer.refuse(reason);
		CoWorldLog.warn("[sync] world transfer refused reason={}", reason);
	}

	/** One part of the offered world, written at its offset; the install waits until every entry is here. */
	private void onWorldPart(SyncPackets.SyncWorldPart part) {
		ClientWorldTransfer transfer = worldTransfer;
		if (transfer == null) return;
		// A part is written at its offset in the staging directory, which on a world of several gigabytes is not work
		// for the client thread, and the parts have to keep the order they arrived in. The writer does both: it
		// applies them in that order on a worker of its own, never on the thread that received them.
		worldParts.submit(transfer, part);
	}

	/** The worker the received world parts are written on, one part at a time and in the order they arrived. */
	private static java.util.concurrent.Executor partWorker() {
		return java.util.concurrent.Executors.newSingleThreadExecutor(task -> {
			Thread thread = new Thread(task, "coworld-world-parts");
			thread.setDaemon(true);
			return thread;
		});
	}

	/**
	 * Start the child the moment its world is settled, and not before: a transfer still receiving holds it, a refused
	 * transfer stops it, and a client that was offered no manifest launches on its own save as it always did.
	 *
	 * <p>The deadline counts ticks without progress rather than ticks since the launch, so a slow transfer keeps its
	 * launch and one that stopped is refused, and while the launch waits the client asks again for what it is still
	 * owed. One answer carries only so many parts, so without that question a large world would never finish.
	 */
	private void tickPendingLaunch() {
		SyncManifest pending = pendingChildLaunch;
		if (pending == null) return;
		ClientWorldTransfer transfer = worldTransfer;
		var status = transfer == null ? ClientTransferStatus.NONE : transfer.gateStatus();
		boolean complete = transfer != null && transfer.complete();
		// A session the server offers its world to is one accepted at the version that carries the world transfer.
		// Until that manifest arrives this client has no transfer status at all, and launching now would start the
		// child on a world the server is about to replace.
		boolean worldExpected = serverProtocolVersion >= ProtocolVersion.V3;
		var decision = WorldLaunchGate.decide(status, worldExpected, complete, worldStallTicks.get(),
			WORLD_TRANSFER_DEADLINE_TICKS);
		if (decision == WorldLaunchGate.Decision.WAIT) {
			int stalled = worldStallTicks.incrementAndGet();
			// Asking for more while the writer still holds parts would only queue them behind each other: the writer
			// says when it holds as much as it should before the transfer asks the server for another answer.
			if (transfer != null && !worldParts.saturated()
				&& WorldLaunchGate.shouldAskAgain(complete, stalled, WORLD_TRANSFER_RETRY_TICKS)) {
				askForTheRest(transfer);
			}
			return;
		}
		pendingChildLaunch = null;
		int waited = worldStallTicks.getAndSet(0);
		if (decision == WorldLaunchGate.Decision.REFUSE) {
			String reason = WorldLaunchGate.reason(status, transfer == null ? null : transfer.reason());
			// A launch that ran out of time will not install this transfer, so its staged bytes are not left on disk:
			// refusing it discards them, and a part still queued for it is then ignored instead of written.
			if (transfer != null) transfer.refuse(reason);
			CoWorldLog.warn("[subserver] child launch refused reason={} waited_ticks={}", reason, waited);
			return;
		}
		startChild(pending);
	}

	/**
	 * Ask the server again for the entries this client is still owed. The answer names what is here now, so a repeated
	 * question resumes the transfer instead of restarting it.
	 */
	private void askForTheRest(ClientWorldTransfer transfer) {
		SyncPackets.WorldManifest manifest = transfer == null ? null : transfer.manifest();
		if (manifest == null) return;
		WorldHave have = transfer.haveNow();
		try {
			ClientPlayNetworking.send(new SyncPackets.SyncWorldHave(manifest.sessionId(), manifest.revisionId(),
				have.entryIndexes(), have.heldBytes()));
			CoWorldLog.debug("[sync] world transfer asked again revision={} held={} of {}",
				hex(manifest.revisionId()), have.count(), manifest.manifest().size());
		} catch (RuntimeException unsendable) {
			CoWorldLog.debug("[sync] world transfer ask failed reason={}", unsendable.getMessage());
		}
	}

	private static String hex(byte[] bytes) {
		if (bytes == null) return "none";
		StringBuilder text = new StringBuilder(8);
		for (int i = 0; i < Math.min(4, bytes.length); i++) {
			text.append(String.format("%02x", bytes[i]));
		}
		return text.toString();
	}

	/**
	 * Starts this client's child for the revision the server just accepted. The plan comes from the accepted
	 * manifest, so the child runs exactly what this client holds; a failure here leaves the client playing
	 * without a child rather than taking the session down.
	 */
	private void startChild(SyncManifest manifest) {
		// Named at info so a client that never got here, and one that got here and could not stage its world, are
		// told apart from the log alone: the two world-bootstrap outcomes below are the only lines that follow.
		CoWorldLog.info("[subserver] child start requested world={}", manifest.worldUuid());
		try {
			var lane = subServers;
			if (lane == null) {
				var runtime = new SubServerRuntime();
				var host = new ClientSubServerHost(
					plan -> new SubServerProcess(plan, SubServerLauncher.INSTANCE,
						// The process hands every line over already carrying the sub-server tag, so the pump must not
						// add it again: a doubled tag is a line no reader can match by prefix, which is how the child's
						// exit line became invisible to the hand-back test while the child had already exited.
						line -> CoWorldLog.debug("{}", line),
						// The child is a whole Minecraft server: loading the mod set and reaching its starting hook is
						// tens of seconds on a cold container, and the parent is booting its own client beside it. A
						// thirty second budget reported "did not announce its link port" for a child that was simply
						// still starting, which is a timeout dressed up as a broken link.
						// The stop grace covers the child's own last act: it saves its world before it halts, and a
						// rejoin reads that world. Five seconds cut that save off (run 52848407391: the first
						// session's chunks never reached the disk), so the parent waits longer than the child's own
						// save budget of fifteen seconds before it kills anything.
						new SubServerProcess.Limits(180_000, 20_000), ClientNetworkBridge::await),
					SubServerTransport::connect,
					// The host's log only ever carries lines that already start with SubServerProcess.TAG, so the tag
					// is not added again here: doing that wrote "[subserver] [subserver] link established port=..." in
					// game while the docs and the unit tests name these lines once, and a game test that waits for one
					// of them by prefix never matched. The child's own output pump above still adds the tag, because
					// the child's lines are raw server output and carry none.
					line -> CoWorldLog.debug("{}", line), 5_000);
				lane = new ClientSubServerLane(host, this::childLink,
					(accepted, cacheRoot, heap) -> {
						try {
							// The revision is published inside this server and world's own cache, not in the root that
							// holds every world. Handing the root to the launcher made it verify a path that cannot
							// exist and refuse every launch with "execution revision is not published in the cache".
							return runtime.prepare(
								CacheDirectoryManager.directory(cacheRoot, accepted.serverUuid(), accepted.worldUuid()),
								accepted, heap, () -> false, serverSettings);
						} catch (SyncFailure failure) {
							throw new IOException(failure.getMessage(), failure);
						}
					},
					syncBridge.cacheRoot(), childHeapMb, this::stageWorldBootstrap);
				if (sessionId != null) {
					host.session(sessionId);
				}
				// Every frame the child sends that is not a reported failure, a completed cycle or a group's install
				// answer lands on the one frame handler below, and the handover relay is the one place that knows what to
				// do with them: the child's intake room stays with this client, its cached-chunk answer becomes a
				// declaration, and the rest of its messages go to the real server. Without that wire the host drops them
				// all, so the child reports an intake room nobody reads and never receives a snapshot this client holds
				// for it. The host keeps one handler, so there is exactly one registration: a second one replaces the
				// first and silently drops whatever it handled.
				host.onFailure(reason -> Minecraft.getInstance().execute(
					() -> ClientPlayNetworking.send(new CoWorldPackets.SubServerFailed(reason))));
				host.onGroupInstalled(frame -> {
					GroupPackets.GroupInstalled answer;
					try {
						answer = GroupRelay.installedPayload(frame);
					} catch (RuntimeException undecodable) {
						CoWorldLog.debug("[entity] child install answer dropped reason={}", undecodable.getMessage());
						return;
					}
					Minecraft.getInstance().execute(() -> ClientPlayNetworking.send(answer));
				});
				// A hand-back state the child sends back for the real server: the snapshot travels up as the payload the
				// real server's gate reads, and every other handover step the child sends goes up as itself.
				host.onFrame(frame -> {
					if (SnapshotRelay.isStatePartFrame(frame)) {
						// A hand-back state too large for one link frame arrives as the parts the real server's gate
						// assembles, and each one goes up as that same part payload.
						SnapshotPackets.SnapshotPart part;
						try {
							part = SnapshotRelay.statePartPayload(frame);
						} catch (RuntimeException undecodable) {
							CoWorldLog.debug("[handover] child hand-back state dropped reason={}",
								undecodable.getMessage());
							return;
						}
						Minecraft.getInstance().execute(() -> ClientPlayNetworking.send(part));
						return;
					}
					if (SnapshotRelay.isSnapshotFrame(frame)) {
						SnapshotPackets.Snapshot snapshot;
						try {
							snapshot = SnapshotRelay.payload(frame);
						} catch (RuntimeException undecodable) {
							CoWorldLog.debug("[handover] child hand-back state dropped reason={}",
								undecodable.getMessage());
							return;
						}
						Minecraft.getInstance().execute(() -> ClientPlayNetworking.send(snapshot));
						return;
					}
					if (!HandoverRelay.isHandoverFrame(frame)) {
						// The link carries other traffic too - an input watermark or a player position every tick - and
						// it has its own readers. It is dropped silently rather than logged: a line here would be one
						// per tick, and it would say nothing a reader could act on.
						return;
					}
					var relay = handovers;
					long before = relay.intakeRoomReports();
					handovers.fromChild(frame);
					// A room report is the child saying it can take a batch now, and the snapshots waiting for it have
					// no arrival of their own to be released on: without this a hold that filled while the child had
					// no room keeps the unit's snapshot until something unrelated is sent.
					if (relay.intakeRoomReports() != before) {
						Minecraft.getInstance().execute(() -> releaseHeldSnapshots(relay));
					}
				});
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
				CoWorldLog.info("[subserver] child lane ready");
			}
			CoWorldLog.info("[subserver] child start calling the lane");
			lane.start(manifest, modState);
			// A started process is not a ticking child either: the first intake room report attests that, and it is
			// the only attestation of a running child this client sends.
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

	/**
	 * The same results go down to this client's child when one is running. A child preparing a unit has to carry the
	 * source's changes itself before it can attest the state a stop asks for, and the real server has no route to it:
	 * this connection is the only one both ends can reach. A cycle too large for one link frame is dropped here, which
	 * costs the child that heartbeat rather than sending half of it.
	 */
	private void relayToChild(CyclePackets.Cycle cycle) {
		try {
			handovers.toChildFrame(CycleRelay.frame(cycle));
		} catch (IllegalArgumentException refused) {
			CoWorldLog.debug("[handover] relay to the child failed reason={}", refused.getMessage());
		}
	}

	/**
	 * One relayed cycle from the real server, applied to this client's level copy. A chunk this client does not hold
	 * loaded, a slot that no longer holds the state the record names, and a version this client already applied are
	 * each dropped rather than forced; the level write is the only effect, so a relayed result never becomes a
	 * simulated or owned chunk here.
	 */
	private void applyRelayed(CyclePackets.Cycle cycle, net.minecraft.client.Minecraft client) {
		// A relayed result changed this client's copy of those chunks, so no digest for them survives.
		noteChanges(cycle);
		var applied = relayed.apply(cycle, (chunk, position, from, to) -> {
			var level = client.level;
			if (level == null || !level.dimension().identifier().toString().equals(chunk.dimension())) return false;
			var blocks = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BLOCK);
			var expected = from.parse(blocks);
			var next = to.parse(blocks);
			var decision = RelayedSlotReconciliation.decide(
				level.getBlockState(position), expected, next);
			// A player's own action was predicted here before the server answered, so the record may find its own
			// target already in place. That is applied, not dropped; only a slot that holds neither state is refused.
			if (decision == RelayedSlotReconciliation.Decision.ALREADY_APPLIED) {
				return true;
			}
			if (decision == RelayedSlotReconciliation.Decision.REFUSED) return false;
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
			worldStallTicks.set(0);
			pendingChildLaunch = manifest;
		}));
		ClientPlayConnectionEvents.JOIN.register((listener, sender, client) -> {
			// A close the connection before this one still held ends here, before this session is bound: that wait was
			// never this connection's, and the child it belongs to stops with the connection it was launched for.
			if (CleanShutdownGate.abandon()) handBacks.onDisconnect();
			playListener = listener;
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
			// The accepted range is wider than one version, so the answer can name a version this client did not
			// announce. A payload keyed off the agreed version would then be keyed off a version we never sent, so a
			// mismatch is a failed negotiation rather than a session.
			if (!HelloSender.answersOurHello(payload.protocolVersion())) {
				CoWorldLog.error("[handshake] accept refused version={} announced={}", payload.protocolVersion(),
					ProtocolVersion.ANNOUNCED);
				return;
			}
			CoWorldLog.info("[handshake] accepted");
			serverProtocolVersion = payload.protocolVersion();
			modState = payload.modState();
			serverSettings = payload.settings();
			PacketSender sender = context.responseSender();
			context.client().execute(() -> {
				// A new session starts its own world transfer: nothing of the previous one may be reused for it, and
				// a launch still pending from it must not start on the old world.
				pendingChildLaunch = null;
				worldStallTicks.set(0);
				// A snapshot held for the previous session is not this child's, and relaying it after the accept is
				// refused as another session, so the hold starts empty for the new one.
				snapshotHold.clear();
				var previousTransfer = worldTransfer;
				if (previousTransfer != null) previousTransfer.clear();
				worldTransfer = null;
				sessionId = payload.sessionId();
				accepted = payload;
				wayOutAsked = false;
				// The no-route verdict belongs to one handback. Left set, the next session's good handback would be
				// reported as a question that never left, and a real wait that ran out would be relabelled as legitimate.
				handBackAskedNothing = false;
				// A child already running serves the session it was launched for, and a child that is never told the
				// new one refuses every snapshot of it as another session until the unit's prepare wait expires.
				// A session accepted with no lane has no child to tell: the child a session gets is launched when the
				// server offers its world, so nothing is launched here and the line says which case this was.
				var childLane = subServers;
				if (childLane == null) {
					CoWorldLog.info("[subserver] no child to tell the session: this session launches its own");
				} else if (childLane.host().retellSession(payload.sessionId())) {
					CoWorldLog.debug("[subserver] running child told the new session");
				}
				distanceUpdates.accept(payload.sessionId());
				syncBridge.acceptFrom(sender, payload.sessionId());
				// Nothing is declared here: at this point the child has not said what it still holds, and a hash this
				// client cannot stand behind would make the server skip a send. The declaration follows its answer.
			});
		});
		ClientPlayNetworking.registerGlobalReceiver(Decline.TYPE, (payload, context) ->
			CoWorldLog.info("[handshake] declined reason={}", payload.reasonName()));
		// The real server's verdict on what this connection declared. It is the half of the rejoin exchange that says
		// whether the copy stands, and it is the only line a client-side test can hold a reuse to: a reused chunk is
		// never sent, so no snapshot arrives for it and nothing else would report it.
		ClientPlayNetworking.registerGlobalReceiver(RejoinPackets.ChunkAnswers.TYPE, (payload, context) ->
			context.client().execute(() -> {
				var summary = chunkAnswers.accept(payload.dimension(), payload.answers());
				CoWorldLog.debug("[rejoin] answers dimension={} reuse={} replacement={} missing={}",
					payload.dimension(), summary.reuse(), summary.replacement(), summary.missing());
				// What the server has not answered is not a replacement: the chunk stays where it is and is hash-checked
				// when the player approaches it (docs/rejoin.md). Reported with every answer so the residue is readable
				// without waiting for a chunk that may never be sent.
				CoWorldLog.debug("[rejoin] declaration kept lazy dimension={} chunks={}",
					payload.dimension(), chunkAnswers.keptLazy(payload.dimension()));
			}));
		ClientPlayNetworking.registerGlobalReceiver(CyclePackets.Cycle.TYPE, (payload, context) ->
			context.client().execute(() -> {
				applyRelayed(payload, context.client());
				relayToChild(payload);
			}));
		// A forwarded action is for the child, never for this client: it is relayed into the link the child reads, and
		// the child routes it to the lane for the chunk its own ownership gave it.
		ClientPlayNetworking.registerGlobalReceiver(
			InputPackets.Delivery.TYPE,
			(payload, context) -> toChild(InputRelay.deliveryFrame(payload)));
		ClientPlayNetworking.registerGlobalReceiver(SnapshotPackets.Snapshot.TYPE, (payload, context) -> {
			// Hash the canonical bytes here, on the connection's thread and before anything can change this chunk's
			// copy: the digest then describes exactly the snapshot the child is about to receive. It is not
			// declarable until the child reports holding the chunk. The comparison digest is the one a declaration
			// carries, because the canonical's level-global sub-tick counter is not content of this chunk.
			digests.received(payload.dimension(), new ChunkPos(payload.x(), payload.z()),
				CanonicalChunkHasher.comparison(payload.canonical()));
			toChildSnapshot(payload);
		});
		ClientPlayNetworking.registerGlobalReceiver(SnapshotPackets.SnapshotPart.TYPE, (payload, context) -> {
			// A part names the session it belongs to, and this client serves exactly one: anything else is not ours.
			if (!SnapshotParts.belongsToSession(sessionId, payload)) {
				CoWorldLog.debug("[subserver] snapshot part for another session refused");
				return;
			}
			// A set is relayed only once it is complete. A snapshot too large for one link frame goes out as that
			// kind's parts, and the child reassembles them before its intake sees one snapshot.
			PartAssemblies.Result result = snapshotAssemblies.accept(payload);
			switch (result.outcome()) {
				case COMPLETE -> toChildSnapshot(result.snapshot());
				case REFUSED -> CoWorldLog.debug("[subserver] snapshot part refused reason={}", result.reason());
				case PART -> {
				}
			}
		});
		// An entity group is for the child, never for this client: it is relayed into the link the child reads, the
		// same way a snapshot is, because the child is the owner that installs the group.
		ClientPlayNetworking.registerGlobalReceiver(
			GroupPackets.EntityGroupState.TYPE,
			(payload, context) -> toChild(GroupRelay.frame(payload)));
		ClientPlayNetworking.registerGlobalReceiver(HandoverPackets.Offer.TYPE, (payload, context) -> {
			// The child can install nothing until this unit is prepared, so its snapshots go out before the view
			// square the hold is already carrying.
			snapshotHold.prefer(payload.unit().dimension(), payload.unit().chunks());
			handovers.toChild(payload);
		});
		ClientPlayNetworking.registerGlobalReceiver(HandoverPackets.Stop.TYPE, (payload, context) -> {
			snapshotHold.clearPreferred();
			handovers.toChild(payload);
		});
		// The destination's own step: the coordinator sends the marker to the destination, and a child destination
		// reaches it only through this client.
		ClientPlayNetworking.registerGlobalReceiver(HandoverPackets.FinalMarker.TYPE,
			(payload, context) -> handovers.toChild(payload));
		ClientPlayNetworking.registerGlobalReceiver(HandoverPackets.Commit.TYPE, (payload, context) -> {
			snapshotHold.clearPreferred();
			handovers.toChild(payload);
		});
		ClientPlayNetworking.registerGlobalReceiver(HandoverPackets.Abort.TYPE, (payload, context) -> {
			snapshotHold.clearPreferred();
			handovers.toChild(payload);
		});
		ClientPlayNetworking.registerGlobalReceiver(SyncPackets.WorldManifest.TYPE, (payload, context) -> {
			PacketSender sender = context.responseSender();
			context.client().execute(() -> onWorldManifest(sender, payload));
		});
		ClientPlayNetworking.registerGlobalReceiver(SyncPackets.SyncWorldPart.TYPE, (payload, context) ->
			context.client().execute(() -> onWorldPart(payload)));
		// The optional shadow verification's question is for the child that holds the unit: the client relays it down
		// the same link, and the answer comes back up through this same relay.
		ClientPlayNetworking.registerGlobalReceiver(HandoverShadowPackets.ShadowHashRequest.TYPE,
			(payload, context) -> handovers.toChild(payload));
		ClientPlayNetworking.registerGlobalReceiver(
			gladiatorsarius.coworld.common.protocol.ConsolidationPackets.PrepareRequest.TYPE,
			(payload, context) -> handovers.toChild(payload));
		// A player's state going down to the child that has to simulate them crosses this client like any other
		// handover message: the real server reaches the connection, the child is only reachable over its link.
		ClientPlayNetworking.registerGlobalReceiver(
			gladiatorsarius.coworld.common.protocol.PlayerStatePackets.Transfer.TYPE,
			(payload, context) -> handovers.toChild(payload));
		// The word that the child no longer simulates that player crosses the same way.
		ClientPlayNetworking.registerGlobalReceiver(
			gladiatorsarius.coworld.common.protocol.PlayerRelease.TYPE,
			(payload, context) -> handovers.toChild(payload));
		// The real server's return for this session is done: the connection close the leave held runs now.
		ClientPlayNetworking.registerGlobalReceiver(CoWorldPackets.Left.TYPE, (payload, context) ->
			context.client().execute(() -> {
				// Info: the client gametest that proves a held leave resumes reads this line.
				CoWorldLog.info("[disconnect] left received");
				CleanShutdownGate.replied();
			}));
		CleanShutdownGate.install(new CleanShutdownGate(new CleanShutdown(CLEAN_SHUTDOWN_TIMEOUT_TICKS),
			this::canHandBack, () -> {
				// The question about the cached chunks goes here, before the leave starts the session's own ending: a
				// child that is already handing a unit back has those chunks claimed by that handback, and a question
				// asked then waits for chunks the handback is holding. Run 53017130229 is that - fifteen handbacks
				// went without an answer and four got one, all with the bound already raised to the child's arithmetic.
				askOnTheWayOut();
				ClientPlayNetworking.send(new CoWorldPackets.Leaving());
			}));
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			// A held close runs on its own once the wait is over, so a leave can never hang.
			CleanShutdownGate.tick();
			distanceUpdates.poll(client.options.simulationDistance().get())
				.ifPresent(ClientPlayNetworking::send);
			tickPendingLaunch();
			tickHandBackAnswer();
		});
		ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> {
			// An event for a connection this bridge no longer serves is not this session's. A leave that held its close
			// through a rejoin ends after the new connection is bound, and clearing here would take the new session's
			// state and hand back its child.
			if (listener != playListener) return;
			playListener = null;
			distanceUpdates.disconnect();
			snapshotAssemblies.clear();
			// Clean shutdown (docs/disconnect.md): the child stops with the connection, not with the game process.
			// The chunks it holds are what a rejoin may declare, and the question has to be put before it stops, so
			// the handback waits for that answer (bounded) instead of racing it.
			if (askOnTheWayOut()) {
				handBackAfterAnswer = true;
				handBackWaitTicks = 0;
			} else {
				handBackNow();
			}
			// The digests the answer on the way out names are kept: the next connection stages the world they were
			// read from and declares them before the real server sends anything. A launch that runs a generated world
			// instead drops them, and a chunk this answer does not name is simply not declared.
			// A pending launch must not start on a connection that is gone, and the next session starts its own
			// transfer: nothing of this one may be reused for it.
			pendingChildLaunch = null;
			worldStallTicks.set(0);
			var transfer = worldTransfer;
			if (transfer != null) transfer.clear();
			worldTransfer = null;
			accepted = null;
		});
	}
}
