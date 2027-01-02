package gladiatorsarius.coworld.server.subserver;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.UUID;

import gladiatorsarius.coworld.common.handover.HandoverRelay;
import gladiatorsarius.coworld.common.handover.HashRelay;
import gladiatorsarius.coworld.common.hash.CanonicalChunkHasher;
import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.ChunkSnapshotCapture;
import gladiatorsarius.coworld.common.hash.PublishedLightGate;
import gladiatorsarius.coworld.common.hash.SnapshotEntityRestore;
import gladiatorsarius.coworld.common.protocol.HandoverShadowPackets;
import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.protocol.PartAssemblies;
import gladiatorsarius.coworld.common.protocol.SnapshotPackets;
import gladiatorsarius.coworld.common.protocol.InputRelay;
import gladiatorsarius.coworld.common.protocol.SnapshotRelay;
import gladiatorsarius.coworld.server.entity.ServerEntityGroupSlots;
import gladiatorsarius.coworld.server.entity.EntityGroupInstall;
import gladiatorsarius.coworld.common.protocol.GroupPackets;
import net.minecraft.nbt.CompoundTag;
import gladiatorsarius.coworld.common.protocol.GroupRelay;
import gladiatorsarius.coworld.common.protocol.SubServerLink;
import gladiatorsarius.coworld.common.sync.ChunkCatchUp;
import gladiatorsarius.coworld.common.sync.ChunkCatchUpSession;
import gladiatorsarius.coworld.client.deltasync.DeltaProducer;
import gladiatorsarius.coworld.client.deltasync.HeartbeatEmitter;
import gladiatorsarius.coworld.client.deltasync.ResendHistory;
import gladiatorsarius.coworld.common.cyclesync.CycleEnvelopeCodec;
import gladiatorsarius.coworld.common.cyclesync.CycleRelay;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.common.protocol.CyclePackets;
import gladiatorsarius.coworld.common.cyclesync.UnitHistory;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.hash.PlainSlotState;
import gladiatorsarius.coworld.client.deltasync.RelayedSlotReconciliation;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.common.protocol.SubServerLink.LinkException;
import gladiatorsarius.coworld.server.config.CoWorldConfig;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.TicketType;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.entity.EntityTypeTest;
import gladiatorsarius.coworld.common.protocol.PlayerRelease;
import gladiatorsarius.coworld.common.protocol.PlayerStatePackets;
import gladiatorsarius.coworld.server.playerborder.ChildPlayerArrivals;
import gladiatorsarius.coworld.server.playerborder.ChildPlayerRelease;
import gladiatorsarius.coworld.server.playerborder.ChildPositionSender;
import gladiatorsarius.coworld.server.playerborder.ChildSidePlayer;

/**
 * The sub-server role inside the child process ({@code docs/client-server-bootstrap.md}). The same
 * jar runs as a real dedicated server here, launched by one client from its synced revision, so the
 * loader, mixins, registries and mod set are the real server's own.
 *
 * <p>It accepts exactly one loopback link from the client that launched it, rejects every vanilla
 * login (it is nobody's play server), keeps its owned chunks loaded and ticking without a player,
 * and exits with its parent: stdin EOF, or the link closing, halts it. A sub-server-only failure is
 * reported on the link so the real server can reclaim instead of waiting for the heartbeat timeout.
 */
public final class SubServerAgent {
	private static final long LINK_ACCEPT_TIMEOUT_MILLIS = 120_000;
	private static final long HANDSHAKE_TIMEOUT_MILLIS = 10_000;
	private static final long HALT_WATCHDOG_MILLIS = 30_000;
	/** How long a stop waits for the world save that leaves the next session its chunks, before halting anyway. */
	private static final long SAVE_ON_STOP_MILLIS = 15_000;
	/** Snapshots that may wait for one tail; a full intake refuses the extra rather than growing without a bound. */
	private static final int SNAPSHOT_INTAKE_CAPACITY = 64;
	/**
	 * Frames that may wait for the link before the tick stops handing them over. The tick writes nothing itself: a
	 * frame is a socket write, and a client that is busy for a moment must not stall this child's tick with it. One
	 * tail of a sixty-four chunk unit is one cycle frame, so this holds a long burst of them.
	 */
	static final int LINK_QUEUE_FRAMES = 4096;
	/** How long a stop waits for the frames it has already handed over, before it halts anyway. */
	private static final long LINK_FLUSH_MILLIS = 2_000;

	/** A unit this child was committed, queued for the next tail to start producing. */
	private record Committed(TransferUnit unit, long generation) { }

	/** Committed units whose members still have to be tracked, in the order the commits arrived. */
	private final java.util.ArrayDeque<Committed> committedUnits = new java.util.ArrayDeque<>();
	/** How long a partly received snapshot may wait for its remaining parts before it is dropped. */
	private static final long SNAPSHOT_PARTS_IDLE_NANOS = 60_000_000_000L;
	/** Entity groups that may wait for one tail, on the same rule as a snapshot: refused rather than unbounded. */
	private static final int GROUP_INTAKE_CAPACITY = 64;
	/** The bounds one member's complete state is decoded under when a relayed group is installed. */
	private static final CanonicalReader.Limits GROUP_LIMITS =
		new CanonicalReader.Limits(GroupPackets.MAX_MEMBER_BYTES, 32, 4_000_000);

	private final CoWorldConfig config;
	/** What this child owns, taken from the commits the real server sends it. */
	private final SubServerOwnership ownership = new SubServerOwnership(new SubServerOwnership.Tickets() {
		@Override
		public void retain(TransferUnit unit) {
			for (ChunkPos chunk : unit.chunks()) {
				retainChunk(unit.dimension().toString(), chunk.x(), chunk.z());
			}
		}

		@Override
		public void release(TransferUnit unit) {
			// This runs on the link reader, and what a release drops belongs to the server thread: the lane, the
			// boundary, the random partition and the driver's own track, which a tail iterates while it produces. The
			// unit is queued here and dropped at the next tail, before that tail produces.
			releases.release(unit);
		}
	});
	private final Map<String, OwnedChunkTickets> owned = new ConcurrentHashMap<>();
	/** Outside inputs for the chunks this child owns: a delivery frame in, the applied watermark back. */
	private final SubServerInputLane.WorldEdit worldEdit = new LevelBlockEdit(this::levelFor);
	/** The child's own ownership, asked for a lane: the channel asks it before a delivery and a restore asks it too. */
	private final OwnedChunkLanes lanes = new OwnedChunkLanes(ownership, worldEdit);
	private final SubServerInputChannel inputs = new SubServerInputChannel(lanes);
	/** The offers this child is preparing a unit under, which authorize an install before the commit. */
	private final SubServerOffers offers = new SubServerOffers();
	/**
	 * The chunks this child holds loaded while it prepares a unit. An install loads the chunk it anchors, but nothing
	 * kept it loaded: the child has no player, so the chunk went at the next unload and the tail a tick later found a
	 * different instance at that position and dropped it as "the chunk is not loaded or was replaced". The unit then
	 * never produced a cycle and never answered readiness (client-gametest, run 53335280439: the same snapshot of the
	 * same chunk installed and dropped ten times, and every offer of that unit abandoned at the end).
	 */
	private final PreparedChunkTickets preparations = new PreparedChunkTickets(new PreparedChunkTickets.Tickets() {
		@Override
		public void take(Identifier dimension, net.minecraft.world.level.ChunkPos position) {
			applyTicket(dimension, position, true);
		}

		@Override
		public void give(Identifier dimension, net.minecraft.world.level.ChunkPos position) {
			applyTicket(dimension, position, false);
		}
	});
	/**
	 * The destination half of those offers: the boundary each member of a unit was installed at, and the readiness
	 * that goes out once every member has one. The offer is held twice on purpose - this answers "is the state here",
	 * which {@link SubServerOffers} cannot, and it outlives the offer, because a stop retires the authorization while
	 * the installation the attempt still has to attest is the one the final marker asks for.
	 */
	private final SubServerDestination destination = new SubServerDestination();
	/** The source's results this child applies to the unit it is preparing, so its copy carries them. */
	private final SubServerCatchUp catchUp = new SubServerCatchUp();
	/** Cycles the client relayed, applied at the next paused tail: a level is written on the server thread. */
	private final Queue<CyclePackets.Cycle> catchUpQueue = new ConcurrentLinkedQueue<>();
	/** Final markers the client relayed, compared with what this child holds at the next tail. */
	private final Queue<HandoverPackets.FinalMarker> finalMarkers = new ConcurrentLinkedQueue<>();
	/** The boundary every chunk this child installed continues from. */
	private final SubServerChunkVersions versions = new SubServerChunkVersions();
	/** The stops waiting for the tail that reports them: captured at one tail, answered at the next. */
	private final SubServerStops stops = new SubServerStops();
	/** Answers one frozen stop: builds the state, sends the marker and puts the lanes back on every refusal. */
	private final SubServerStopReport stopReport =
		new SubServerStopReport(stops, this::completedBoundary, inputs, lanes, worldEdit, this::send);
	/**
	 * Aborted attempts whose lanes a stop froze, waiting for the tail that puts them back: the abort arrives on the
	 * link reader and a lane is built on the server thread. A reply this child refuses needs no queue - the refusal
	 * happens on the server thread and puts its own lanes back before it returns.
	 */
	private final Queue<SubServerStops.Pending> restoring = new ConcurrentLinkedQueue<>();
	/** Units a commit took away, waiting for the tail that drops what this child held for them. */
	private final SubServerReleases releases = new SubServerReleases();
	/**
	 * The states this child sends back when the real server is the destination: its preparation while this child keeps
	 * ticking, and the state at the tick the stop named.
	 */
	private final SubServerHandBackStates handBackStates =
		new SubServerHandBackStates(() -> ownership.session().orElse(null), this::captureHandBack, this::send);

	/** The random partitions those baselines carry, one per installed chunk. */
	private final SubServerChunkRandoms randoms = new SubServerChunkRandoms();
	/** Entity groups the client relayed, installed at the paused tail of this child's next tick. */
	private final SubServerGroupInstall groups = new SubServerGroupInstall(GROUP_INTAKE_CAPACITY);
	/** This child's own world, answering whether a chunk exists and what the digest of its content is. */
	private final ChildChunkSource chunkSource = new ChildChunkSource(this::levelFor, this::entitiesOf, randoms,
		(dimension, position) -> versions.installedAnchor(dimension, position).isPresent(),
		CanonicalReader.SNAPSHOT_LIMITS);
	/** The optional shadow verification's questions, answered at the tail that owns the boundary they name. */
	private final ShadowHashAnswers shadowAnswers = new ShadowHashAnswers(this::shadowBoundary, this::shadowDigest);
	/** What the client asked about its cached chunks, bounded and answered at a tail. */
	private final ChildChunkHashes hashes = new ChildChunkHashes(chunkSource);
	/** Questions taken on the link thread, settled on the server thread at the next tail. */
	private final Queue<HashRelay.Request> hashQuestions = new ConcurrentLinkedQueue<>();
	/** Whether this session has read the partitions the world was left with, so it reads them once. */
	private boolean chunkRandomsLoaded;
	/** The intake waiting count this child last told its client, so one frame goes out per change. */
	private int reportedIntakeWaiting = -1;
	/** The count of snapshot frames this child had read when it last told its client the room. */
	private long reportedIntakeConsumed = -1L;
	/**
	 * Every snapshot frame this child has read, whatever it then did with it.
	 *
	 * <p>The client spends its intake room against this number instead of against each report, so a frame this child
	 * refused or dropped has to be in it: credit the client is never told about never comes back, and a client out of
	 * credit stops sending for good. Counted on the link's reader thread, read on the server thread.
	 */
	private final java.util.concurrent.atomic.AtomicLong consumedSnapshots =
		new java.util.concurrent.atomic.AtomicLong();
	/** The tail the intake room was last reported at, so a lost first report is repeated instead of never sent. */
	private long reportedIntakeTick = Long.MIN_VALUE;
	/**
	 * When this child last wrote its world, by the clock rather than by the tick: a child that is still installing
	 * ticks so slowly that a tick count is not a length of time (run 52859847370: the first session reached tick 1 in
	 * nineteen seconds), and the save has to be decided by how long the world has been unsaved, not by how far the
	 * server has counted.
	 */
	private long lastSaveNanos;
	/** Whether a chunk has been installed since the last write, so the world is worth writing before its interval. */
	private boolean worldDirty;
	/** How many tails a repeated intake-room report waits for, when the number has not changed. */
	static final int INTAKE_ROOM_REPEAT_TICKS = 20;
	/**
	 * How often this child writes its world while it runs. The chunks it holds are the only copy a rejoin can reuse,
	 * and a stop is not a reliable moment to write them: the parent closes the link and then stops the process, so a
	 * save that runs on the way out can be cut short (run 52848407391: the first session's chunks were never on disk,
	 * so the rejoin's child found an empty world and answered nothing). A periodic save costs a level write of the few
	 * chunks a child holds and puts them on disk within seconds of being installed, whatever ends the session.
	 */
	static final long SAVE_INTERVAL_NANOS = 60_000_000_000L;
	/**
	 * How long an installed chunk waits to be written. A session can end seconds after its first install, so waiting
	 * for {@link #SAVE_INTERVAL_TICKS} leaves the world on disk only if the session happens to last that long; this
	 * writes it as soon as the installs have settled.
	 */
	static final long DIRTY_SAVE_NANOS = 2_000_000_000L;
	/** Snapshots the client relayed, installed at the paused tail of this child's next tick. */
	private final SubServerSnapshotInstall.Intake snapshots =
		new SubServerSnapshotInstall.Intake(ownership, offers, versions, SNAPSHOT_INTAKE_CAPACITY,
			this::reportIntakeRoomNow, this::reportSnapshotRefused);
	/** A snapshot the client relayed in link-sized parts, reassembled before the intake sees it as one snapshot. */
	private final SnapshotRelay.Assembler snapshotParts =
		new SnapshotRelay.Assembler(SNAPSHOT_PARTS_IDLE_NANOS, System::nanoTime);
	private final SubServerSnapshotInstall.Authority installAuthority =
		SubServerSnapshotInstall.ownedOrOffered(ownership, offers);
	/** One producing driver per level, built the first time a chunk of that level is installed. */
	private final Map<Identifier, SubServerCycleDriver> drivers = new HashMap<>();
	private volatile MinecraftServer server;
	private volatile Socket link;
	private volatile OutputStream linkOut;
	/** Frames the tick handed over, waiting for the writer thread to put them on the link. */
	private final java.util.concurrent.BlockingQueue<byte[]> outbound =
		new java.util.concurrent.ArrayBlockingQueue<>(LINK_QUEUE_FRAMES);
	/** Whether a frame has been refused for want of room, so that is said once per session rather than per frame. */
	private final java.util.concurrent.atomic.AtomicBoolean queueOverflowReported =
		new java.util.concurrent.atomic.AtomicBoolean();

	private SubServerAgent(CoWorldConfig config) {
		this.config = config;
	}

	/** True only inside the process a client launched, so a real server never takes this path. */
	public static boolean isSubServerRole() {
		return SubServerLink.ROLE_SUBSERVER.equals(System.getProperty(SubServerLink.ROLE_PROPERTY));
	}

	public static SubServerAgent start(CoWorldConfig config) {
		SubServerAgent agent = new SubServerAgent(config);
		agent.install();
		return agent;
	}

	/** The player this child simulates, and the position frames it publishes for them. */
	private final ChildPositionSender positionSender =
		new ChildPositionSender();
	/** Releases that arrived for this child, applied at the next tick tail on the server thread. */
	private final java.util.concurrent.ConcurrentLinkedQueue<PlayerRelease>
		releaseQueue = new java.util.concurrent.ConcurrentLinkedQueue<>();
	/** Player states that arrived for this child and become players at the next tick tail. */
	private final ChildPlayerArrivals playerArrivals =
		new ChildPlayerArrivals();

	/** Adds an owned chunk; it stays loaded and ticking without a player standing in it. */
	public void retainChunk(String dimension, int chunkX, int chunkZ) {
		owned.computeIfAbsent(dimension, key -> new OwnedChunkTickets()).retain(ChunkPos.pack(chunkX, chunkZ));
	}

	/**
	 * Drops everything this child held for one chunk of a unit that is no longer its own. Server thread only, which is
	 * why the commit that takes a unit away queues it through {@link SubServerReleases} rather than calling this from
	 * the link reader.
	 */
	public void releaseChunk(String dimension, int chunkX, int chunkZ) {
		OwnedChunkTickets tickets = owned.get(dimension);
		if (tickets != null) {
			tickets.release(ChunkPos.pack(chunkX, chunkZ));
		}
		// A chunk this child no longer owns stops being produced and stops carrying a baseline, and an install of it
		// that was still waiting for its light is no longer this child's to verify or to publish.
		var position = new ChunkPos(chunkX, chunkZ);
		// Parsed once: a unit can name a thousand chunks, and the identifier is the same for all of them.
		Identifier parsed = Identifier.parse(dimension);
		snapshots.dropPending(dimension, position);
		// The lane goes with the ownership: a lane left behind would keep applying outside inputs into a chunk another
		// owner now writes.
		inputs.forget(new ChunkHashComparer.ChunkKey(parsed, position));
		versions.drop(parsed, position);
		if (randoms.holds(parsed, position)) {
			randoms.release(parsed, position);
		}
		SubServerCycleDriver driver = drivers.get(parsed);
		if (driver != null) {
			driver.retire(position);
		}
	}

	/** Drops every chunk of a unit a commit took away, at the tail that takes it out of {@link SubServerReleases}. */
	private void releaseUnit(TransferUnit unit) {
		for (ChunkPos chunk : unit.chunks()) {
			releaseChunk(unit.dimension().toString(), chunk.x(), chunk.z());
		}
	}

	/**
	 * Reports a sub-server-only failure on the link and stops the child. The client keeps running and
	 * hands the affected ownership back, so the real server reclaims without the heartbeat timeout.
	 */
	public void reportFailure(int reason) {
		OutputStream out = linkOut;
		if (out != null) {
			try {
				// The tick thread writes cycles and install answers on this stream; one frame is a length and a
				// body, so two writers must not interleave them.
				synchronized (out) {
					SubServerLink.writeFrame(out, SubServerLink.failureFrame(reason));
				}
			} catch (IOException exception) {
				CoWorldLog.warn("[subserver] failure report could not be sent reason={}", exception.getMessage());
			}
		}
		halt("failure reported reason=" + reason);
	}

	private void install() {
		CoWorldLog.debug("[subserver] role started radius_cap={}", config.maxOwnershipRadius());
		byte[] token = readToken();
		if (token == null) {
			fatal("launch token is missing or unreadable");
			return;
		}
		ServerSocket listener = bind();
		if (listener == null) {
			fatal("loopback link socket could not be bound");
			return;
		}
		announce(listener.getLocalPort());
		acceptLink(listener, token);
		rejectPlayers();
		applyOwnedChunks();
		applySnapshots();
		applyInputs();
		publishPlayerPosition();
		lifeline(System.in, () -> halt("parent closed stdin"));
	}

	private byte[] readToken() {
		String configured = System.getProperty(SubServerLink.TOKEN_FILE_PROPERTY);
		if (configured == null || configured.isBlank()) {
			return null;
		}
		Path file = Path.of(configured);
		try {
			byte[] token = SubServerLink.tokenFromText(Files.readString(file, StandardCharsets.UTF_8));
			Files.deleteIfExists(file);
			return token;
		} catch (IOException exception) {
			return null;
		}
	}

	private ServerSocket bind() {
		try {
			ServerSocket listener = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
			listener.setSoTimeout((int) LINK_ACCEPT_TIMEOUT_MILLIS);
			return listener;
		} catch (IOException exception) {
			CoWorldLog.warn("[subserver] loopback bind failed: {}", exception.getMessage());
			return null;
		}
	}

	private void announce(int port) {
		System.out.println(SubServerLink.announcement(port));
		System.out.flush();
		CoWorldLog.debug("[subserver] link listening port={}", port);
	}

	private void acceptLink(ServerSocket listener, byte[] token) {
		Thread thread = new Thread(() -> acceptOn(listener, token), "coworld-subserver-link");
		thread.setDaemon(true);
		thread.start();
	}

	private void acceptOn(ServerSocket listener, byte[] token) {
		try (ServerSocket socket = listener) {
			Socket accepted = awaitLink(socket, token, LINK_ACCEPT_TIMEOUT_MILLIS, HANDSHAKE_TIMEOUT_MILLIS);
			if (accepted == null) {
				fatal("no client connected to the sub-server link");
				return;
			}
			link = accepted;
			linkOut = accepted.getOutputStream();
			startWriter();
			CoWorldLog.info("[subserver] link accepted");
			readLink(accepted);
		} catch (IOException exception) {
			halt("link listener ended: " + exception.getMessage());
		}
	}

	/**
	 * Accepts until the launch's link arrives, within one total deadline. A stray local connection is
	 * dropped rather than fatal: a refused, silent or immediately closing peer costs only its own
	 * handshake timeout. Enough strays can still consume the accept budget and end the launch, so the
	 * property is that no single stray fails it, not that the child can never be held open.
	 */
	static Socket awaitLink(ServerSocket listener, byte[] token, long acceptTimeoutMillis,
							long handshakeTimeoutMillis) throws IOException {
		long deadline = System.nanoTime() + acceptTimeoutMillis * 1_000_000L;
		while (true) {
			int remaining = remainingMillis(deadline, System.nanoTime());
			if (remaining <= 0) {
				return null;
			}
			listener.setSoTimeout(remaining);
			Socket accepted;
			try {
				accepted = listener.accept();
			} catch (SocketTimeoutException expired) {
				return null;
			}
			accepted.setTcpNoDelay(true);
			accepted.setSoTimeout((int) Math.max(1, handshakeTimeoutMillis));
			try {
				SubServerLink.serveHandshake(accepted.getInputStream(), accepted.getOutputStream(), token);
				// The handshake timeout is not the link's timeout: an idle link must stay open.
				accepted.setSoTimeout(0);
				return accepted;
			} catch (LinkException exception) {
				CoWorldLog.warn("[subserver] link refused reason={}", exception.reason());
				closeQuietly(accepted);
			} catch (IOException broken) {
				// A peer that closes mid-handshake is a stray, not a reason to stop serving the client.
				CoWorldLog.warn("[subserver] link refused reason=connection ended");
				closeQuietly(accepted);
			}
		}
	}

	/** Milliseconds left before a monotonic deadline, never negative. */
	static int remainingMillis(long deadlineNanos, long nowNanos) {
		long remaining = deadlineNanos - nowNanos;
		if (remaining <= 0) {
			return 0;
		}
		return (int) Math.min(Integer.MAX_VALUE, (remaining + 999_999L) / 1_000_000L);
	}

	private void readLink(Socket accepted) {
		try {
			InputStream in = accepted.getInputStream();
			byte[] frame;
			while ((frame = SubServerLink.readFrame(in)) != null) {
				receive(frame);
			}
			halt("client closed the link");
		} catch (LinkException exception) {
			reportFailure(SubServerLink.REFUSE_MALFORMED);
		} catch (IOException exception) {
			halt("link ended: " + exception.getMessage());
		}
	}


	/**
	 * One frame the client relayed. A handover step is applied to what this child owns; a frame that does not decode
	 * as a handover message is dropped with a line rather than taking the link down, because the child cannot tell a
	 * damaged frame from one it does not know yet.
	 */
	/**
	 * The frame that answers a handover abort, or {@code null} when this child was not the attempt's source.
	 *
	 * <p>Only a held stop makes this child the source: the real server sends the stop to the source alone, so an attempt
	 * whose stop this child no longer holds is one it was only the destination of, and that half consumes the abort.
	 * An answer from the destination is refused by the real server's ledger - the reporter is not the attempt's source -
	 * and would blame this role on every retry of an abort it never owed.
	 */
	static HandoverPackets.AbortApplied abortAnswer(long attemptId, boolean heldStop) {
		return heldStop ? new HandoverPackets.AbortApplied(attemptId) : null;
	}

	private void receive(byte[] frame) {
		if (InputRelay.isDeliveryFrame(frame)) {
			receiveInput(frame);
			return;
		}
		if (SnapshotRelay.isPartFrame(frame)) {
			receiveSnapshotPart(frame);
			return;
		}
		if (SnapshotRelay.isSnapshotFrame(frame)) {
			receiveSnapshot(frame);
			return;
		}
		if (GroupRelay.isGroupFrame(frame)) {
			receiveGroup(frame);
			return;
		}
		if (CycleRelay.isCycleFrame(frame)) {
			// The source's completed cycle, relayed by the client: the records land on this child's copy at the next
			// paused tail, never here on the link's reader thread.
			receiveCatchUp(frame);
			return;
		}
		var accepted = SubServerLink.sessionOf(frame);
		if (accepted != null) {
			ownership.session(accepted);
			CoWorldLog.debug("[subserver] session accepted session={}", accepted);
			return;
		}
		CustomPacketPayload payload;
		try {
			payload = HandoverRelay.payload(frame);
		} catch (RuntimeException undecodable) {
			CoWorldLog.debug("[subserver] frame dropped bytes={} reason={}", frame.length, undecodable.getMessage());
			return;
		}
		switch (payload) {
			case HandoverPackets.Offer offer -> {
				boolean held = offers.offer(offer, ownership.session().orElse(null));
				// An offer whose destination is the real server means this child has to send its state back, at the
				// next tail: the link reader may not touch a level.
				boolean preparing = handBackStates.offered(offer);
				// The destination half holds the same offer: one decides whether a member may be installed, the other
				// whether the unit is here and can be attested.
				destination.offer(offer, ownership.session().orElse(null));
				CoWorldLog.debug("[subserver] offer attempt={} held={} preparing_state={}", offer.attemptId(), held,
					preparing);
				// A consolidation attempt is only answerable by a source that holds it, and nothing else tells the real
				// server that this one does. The answer is small and carries no state.
				send(HandoverRelay.frame(new gladiatorsarius.coworld.common.protocol.ConsolidationPackets.Attempt(
					offer.attemptId(), held)));
			}
			case HandoverPackets.Stop stop -> {
				// Admit first: a stop the book refuses for room must leave ownership and the offers exactly as they
				// were, or the child would hold an attempt it never answers while still owning the unit.
				var admission = stops.stop(stop.attemptId(), stop.unit());
				if (admission == SubServerStops.Admission.FULL) {
					CoWorldLog.warn("[subserver] stop dropped attempt={} reason=book full", stop.attemptId());
					return;
				}
				if (!ownership.stopped(stop.attemptId(), stop.unit())) {
					// The attempt is not this child's, or it already names another unit: a stop for it is not one this
					// child can answer, and capturing it would report a unit nobody offered.
					CoWorldLog.warn("[subserver] stop dropped attempt={} reason=not this child's attempt",
						stop.attemptId());
					if (admission == SubServerStops.Admission.NEW) {
						// Admitted here and refused there. The tick thread may already have captured it, and a captured
						// Pending's members belong to that thread, so this one does not read them: the entry is handed
						// to the tail unconditionally, exactly as the abort handler does, and the tail restores what the
						// freeze took - nothing at all, when it never got that far.
						var captured = stops.abort(stop.attemptId());
						if (captured != null) restoring.add(captured);
					}
					return;
				}
				// A stop ends the attempt on the source side; a release here is a no-op unless the unit was also
				// preparing chunks under this attempt, and every retire path releasing is what keeps one from being missed.
				deferRelease(stop.attemptId());
				offers.retire(stop.attemptId());
				// The unit is handed back, so nothing installed under it is still this child's to verify.
				for (var chunk : stop.unit().chunks()) {
					snapshots.dropPending(stop.unit().dimension().toString(), chunk);
				}
				// The reply is built and sent at a tick tail, never here: this is the link reader's thread, and the
				// boundaries belong to the server thread.
				if (admission == SubServerStops.Admission.DUPLICATE) {
					// A retransmitted stop names the same attempt and the same unit: the capture already in hand is
					// the one to answer, because a second capture would select a second stop tick.
					CoWorldLog.debug("[subserver] stop repeated attempt={}", stop.attemptId());
				}
				CoWorldLog.debug("[subserver] stop attempt={} unit={}", stop.attemptId(), stop.unit());
			}
			case HandoverPackets.FinalMarker marker -> {
				// Queued, not acted on here: the comparison reads what this child has applied, which only the tail
				// writes, and the answer is built from that same state.
				finalMarkers.add(marker);
				CoWorldLog.debug("[subserver] final marker attempt={}", marker.attemptId());
			}
			case HandoverPackets.Commit commit -> {
				// The unit comes from the offer when this child prepared the unit under one: the stop names it only
				// for the source, and a destination child never sees a stop.
				var committed = offers.offered(commit.attemptId()).orElse(null);
				ownership.committed(commit.attemptId(), committed, commit.owner(), commit.generation());
				// A committed unit is a simulation this child runs. A member whose track was dropped while the unit
				// was only being prepared - its authority expired with the attempt - has to start producing again at
				// the anchor its install named, or the child owns the unit and never simulates it. The levels are only
				// touched at a tail, so the work is queued for the next one.
				if (committed != null) committedUnits.add(new Committed(committed, commit.generation()));
				// The unit is owned from here, and the forced ticket an owned chunk gets takes over the hold - but only
				// from the end of this tick, so the hold is given back at the next tail rather than now.
				deferRelease(commit.attemptId());
				offers.retire(commit.attemptId());
				destination.forget(commit.attemptId());
				stops.commit(commit.attemptId());
				handBackStates.forget(commit.attemptId());
				CoWorldLog.debug("[subserver] commit attempt={} generation={} owned={}",
					commit.attemptId(), commit.generation(), ownership.units().size());
			}
			case PlayerStatePackets.Transfer transfer -> {
				// A player state arrived: it becomes this child's player at the next tail, never on this thread.
				playerArrivals.arrived(transfer);
				CoWorldLog.debug("[subserver] player state arrived player={} tick={}", transfer.playerId(),
					transfer.completedTick());
			}
			case PlayerRelease release -> {
				// Queued, not acted on here: this runs on the link's reader thread, and taking a player out of a level
				// is not something that thread may do. The tick tail applies it.
				releaseQueue.add(release);
				CoWorldLog.debug("[subserver] release arrived player={}", release.playerId());
			}
			case HashRelay.Request request -> {
				// The level is only touched at a tail, so a question waits for the next one rather than reading here.
				hashQuestions.add(request);
			}
			case HandoverShadowPackets.ShadowRecovery recovery -> {
				// The real server installed the state it held at the compared boundary and revoked this child's
				// generation for the unit. The unit is dropped the way a commit naming the real server drops it, so
				// nothing here publishes a result for chunks the real server simulates again.
				boolean dropped = ownership.revoked(recovery.unit(), recovery.revokedGeneration());
				// The revocation ends the attempt as surely as an abort does, so the tickets its chunks were held with
				// go back here; left in, they stay on for the rest of this child's life.
				deferRelease(recovery.attemptId());
				offers.retire(recovery.attemptId());
				stops.commit(recovery.attemptId());
				handBackStates.forget(recovery.attemptId());
				CoWorldLog.debug("[subserver] shadow recovery attempt={} unit={} revoked={} dropped={}",
					recovery.attemptId(), recovery.unit(), recovery.revokedGeneration(), dropped);
			}
			case HandoverShadowPackets.ShadowHashRequest request -> {
				// Same rule: the answer hashes chunks, which happens at the tail whose boundary it names.
				shadowAnswers.request(request);
			}
			case HandoverPackets.Abort abort -> {
				ownership.aborted(abort.attemptId());
				// Nothing this unit prepared can be attested after an abort, so its chunks stop being held - at the next
				// tail, on the server thread, because this handler runs on the link's reader.
				deferRelease(abort.attemptId());
				offers.retire(abort.attemptId());
				handBackStates.forget(abort.attemptId());
				// An aborted attempt is what an offer timeout produces, so this is the release: nothing it prepared can
				// be attested afterwards, and a member that arrives late cannot revive it.
				destination.forget(abort.attemptId());
				// An aborted attempt has no reply to give: its lanes went with the capture, and a marker after the
				// abort would report a handover the source already took back.
				var dropped = stops.abort(abort.attemptId());
				if (dropped != null) {
					// The unit is still this child's, so its lanes go back at the next tail rather than staying gone.
					restoring.add(dropped);
				}
				var answer = abortAnswer(abort.attemptId(), dropped != null);
				if (answer != null) {
					// This child held the stop, so it is the attempt's source and the handover abort's confirmation is its to
					// give. The consolidation release below is a different reader: without this frame the coordinator waited on
					// a confirmation its source had already earned, and re-sent the abort every retry window for the life of
					// the run.
					send(HandoverRelay.frame(answer));
					CoWorldLog.info("[subserver] source answered abort attempt={}", abort.attemptId());
				}
				CoWorldLog.debug("[subserver] abort attempt={}", abort.attemptId());
				// The real server gave this attempt up, so this child no longer holds it: that release is what retires
				// the real server's reservation for it.
				send(HandoverRelay.frame(new gladiatorsarius.coworld.common.protocol.ConsolidationPackets.Attempt(
					abort.attemptId(), false)));
			}
			case gladiatorsarius.coworld.common.protocol.ConsolidationPackets.PrepareRequest request -> {
				// The answer is this child's own observation of the units it owns, or nothing: a partial observation
				// would claim a boundary the child never reached.
				var prepared = ChildPreparedObservation.of(request.dimension(), request.chunks(), ownership, versions);
				if (prepared.isEmpty()) {
					CoWorldLog.debug("[subserver] consolidation prepare dropped chunks={} reason=not this child's to attest",
						request.chunks().size());
					return;
				}
				send(HandoverRelay.frame(prepared.get()));
				CoWorldLog.debug("[subserver] consolidation prepared chunks={} histories={}",
					request.chunks().size(), prepared.get().histories().size());
			}
			default -> CoWorldLog.debug("[subserver] handover step ignored kind={}", payload.type().id());
		}
	}

	/**
	 * One chunk snapshot the client relayed. It waits for this child's next paused tail, because the install reads and
	 * writes a level that must not be handling a tick; an undecodable frame is dropped with a line, because the child
	 * cannot tell a damaged frame from one it does not know yet.
	 */
	private void receiveSnapshot(byte[] frame) {
		// Counted before anything can refuse it: this frame has left the client's link, so the room it took has to
		// come back whether or not the intake wants the snapshot.
		consumedSnapshots.incrementAndGet();
		SnapshotPackets.Snapshot snapshot;
		try {
			snapshot = SnapshotRelay.payload(frame);
		} catch (RuntimeException undecodable) {
			CoWorldLog.debug("[subserver] snapshot dropped reason={}", undecodable.getMessage());
			return;
		}
		acceptSnapshot(snapshot);
	}

	/**
	 * One part of a snapshot too large for one link frame. The set is complete only when every index arrived, and
	 * only a complete set reaches the intake: a part that duplicates another, disagrees with the set's own boundary
	 * or exceeds the snapshot bound is refused with the reason it was refused for.
	 */
	private void receiveSnapshotPart(byte[] frame) {
		consumedSnapshots.incrementAndGet();
		SnapshotRelay.Part part;
		try {
			part = SnapshotRelay.partPayload(frame);
		} catch (RuntimeException undecodable) {
			CoWorldLog.debug("[subserver] snapshot part dropped reason={}", undecodable.getMessage());
			return;
		}
		PartAssemblies.Result result = snapshotParts.accept(part);
		switch (result.outcome()) {
			case COMPLETE -> acceptSnapshot(result.snapshot());
			case REFUSED -> CoWorldLog.debug("[subserver] snapshot part refused reason={}", result.reason());
			case PART -> {
			}
		}
	}

	/** One complete snapshot, however it reached this child, waits for the intake's next paused tail. */
	private void acceptSnapshot(SnapshotPackets.Snapshot snapshot) {
		CoWorldLog.debug("[subserver] snapshot received chunk={} version={} bytes={}",
			snapshot.x() + "," + snapshot.z(), snapshot.version(), snapshot.canonical().length);
		snapshots.accept(snapshot);
	}

	/**
	 * One entity group the client relayed. It waits for this child's next paused tail, because the install creates
	 * entities in a level that must not be handling a tick; an undecodable frame is dropped with a line, like a
	 * snapshot the child cannot read.
	 */
	private void receiveGroup(byte[] frame) {
		GroupPackets.EntityGroupState group;
		try {
			group = GroupRelay.payload(frame);
		} catch (RuntimeException undecodable) {
			CoWorldLog.debug("[subserver] entity group dropped reason={}", undecodable.getMessage());
			return;
		}
		if (!acceptGroup(groups, group, this::answer)) {
			CoWorldLog.debug("[subserver] entity group refused lead={} reason=intake full", group.lead());
			return;
		}
		CoWorldLog.debug("[subserver] entity group received dimension={} lead={} members={} generation={}",
			group.dimension(), group.lead(), group.members().size(), group.generation());
	}

	/**
	 * Install one relayed group at this tail. The child installs only a group whose lead chunk it owns at exactly the
	 * generation the payload names: a group for another owner's chunk, or for an older generation, is not this
	 * child's to install. The group replaces only the members it carries: every other entity in the lead's chunk is
	 * another group of its own, with its own transfer and its own hold, and removing it here would delete an entity
	 * whose install has already been answered.
	 */
	private SubServerGroupInstall.Outcome installGroup(GroupPackets.EntityGroupState group) {
		var level = levelFor(group.dimension());
		if (level == null) return SubServerGroupInstall.Outcome.REFUSED_NOT_PAUSED;
		var refusal = refusal(ownership.generationOf(group.dimension(), group.leadChunk()), group.generation(),
			level.isHandlingTick());
		if (refusal.isPresent()) return refusal.get();
		var outcome = installAt(new ServerEntityGroupSlots(level, GROUP_LIMITS), group.members());
		return outcome == EntityGroupInstall.Outcome.INSTALLED ? SubServerGroupInstall.Outcome.INSTALLED
			: SubServerGroupInstall.Outcome.FAILED;
	}

	/**
	 * Install one group over whatever the destination already holds. A repeated attempt finds the members it installed
	 * itself - the child answered and the answer was lost, or the child died after installing - so a group that is all
	 * here is the answer, and a half-installed one is replaced whole rather than added to. A present member's state is
	 * kept until the install ends, so an install that fails puts back exactly what it took out: the destination then
	 * holds neither a hole nor a copy that no longer matches the group.
	 *
	 * <p>Its own method over the slots seam, so the mixed case - some members here, some not - is provable without a
	 * level, which is the case the retry window turns on.
	 */
	public static EntityGroupInstall.Outcome installAt(EntityGroupInstall.Slots slots,
			List<GroupPackets.Member> members) {
		// Every member's state is read once, here, and handed to the install: a payload naming a player is refused before
		// the presence answer, so a group whose members are all here is not answered installed while it names one, and
		// the path that does install does not read a member twice.
		List<CompoundTag> admitted;
		try {
			admitted = slots.admit(members);
		} catch (RuntimeException refusal) {
			return EntityGroupInstall.Outcome.FAILED;
		}
		// Presence is asked after the admission read and before any capture: a group that is all here - the repeated
		// attempt whose answer was lost - costs one payload read and one lookup per member, and no capture at all.
		boolean allPresent = true;
		for (GroupPackets.Member member : members) {
			if (!slots.holds(member.uuid())) {
				allPresent = false;
				break;
			}
		}
		if (allPresent) return EntityGroupInstall.Outcome.INSTALLED;
		// A player is not something this destination can put back: its state is not a group's to recreate, so a group
		// that would take one out is refused before the first removal and answers the same verdict a refused install
		// gives. Asked of the destination and not of the payload: a payload claiming another type would otherwise take
		// the player out, and the restore would find nothing to put back. It sits here, after the all-present answer,
		// because a group that is entirely here removes nothing - and a member the destination holds as a player is not
		// "here" at all (Slots#holds), which is what sends that case down this path.
		for (GroupPackets.Member member : members) {
			if (slots.holdsPlayer(member.uuid())) return EntityGroupInstall.Outcome.FAILED;
		}
		var present = presentMembers(slots, members);
		for (UUID member : present.keySet()) slots.remove(member);
		var outcome = EntityGroupInstall.install(slots, members, admitted);
		if (outcome == EntityGroupInstall.Outcome.INSTALLED) return outcome;
		// One call for the whole set: the seam creates every member before it attaches any link, so a vehicle and its
		// passenger come back linked whichever order the map hands them over in.
		slots.restoreAll(present);
		return outcome;
	}

	/**
	 * The members of this group the level already holds, with the state it holds them in, which a repeated install must
	 * not create again and must put back if the install fails. Presence is asked first, because a capture is the
	 * expensive half: a group that is nowhere here costs one lookup per member and no capture at all.
	 */
	static Map<UUID, byte[]> presentMembers(EntityGroupInstall.Slots slots, List<GroupPackets.Member> members) {
		var present = new HashMap<UUID, byte[]>();
		for (GroupPackets.Member member : members) {
			if (!slots.holds(member.uuid())) continue;
			slots.resident(member.uuid()).ifPresent(state -> present.put(member.uuid(), state));
		}
		return present;
	}

	/**
	 * Whether this child must refuse a group before installing it. It installs only a group whose lead chunk it owns at
	 * exactly the generation the payload names, and only at a paused tail. The decision is its own method so it is
	 * provable without a level, which the install itself needs.
	 */
	static Optional<SubServerGroupInstall.Outcome> refusal(OptionalLong ownedGeneration, long generation,
			boolean handlingTick) {
		if (ownedGeneration.isEmpty() || ownedGeneration.getAsLong() != generation) {
			return Optional.of(SubServerGroupInstall.Outcome.REFUSED_NOT_OWNED);
		}
		if (handlingTick) return Optional.of(SubServerGroupInstall.Outcome.REFUSED_NOT_PAUSED);
		return Optional.empty();
	}


	/**
	 * Install one group a tail drained and answer it, including when the install itself throws: an unanswered group
	 * keeps the server's hold for the whole transfer window, and the drain's catch would record a failure nobody
	 * on the server side ever hears about. The failure is rethrown after the answer, so the drain still logs it and
	 * still records the attempt as failed.
	 */
	static SubServerGroupInstall.Outcome installAndAnswer(GroupPackets.EntityGroupState group,
			SubServerGroupInstall.Install install, java.util.function.Consumer<GroupPackets.GroupInstalled> answer) {
		SubServerGroupInstall.Outcome outcome;
		try {
			outcome = install.install(group);
		} catch (RuntimeException failure) {
			answer.accept(answerTo(group, false));
			throw failure;
		}
		answer.accept(answerTo(group, outcome == SubServerGroupInstall.Outcome.INSTALLED));
		return outcome;
	}

	/**
	 * Take one relayed group into the intake, and answer it failed when there is no room for it. The server is holding
	 * the attempt, so an unanswered refusal would cost it the whole transfer window and then a retry that finds the
	 * intake just as full; the answer ends the hold now and counts the attempt at once.
	 *
	 * @return whether the group is waiting for a tail here
	 */
	static boolean acceptGroup(SubServerGroupInstall intake, GroupPackets.EntityGroupState group,
			java.util.function.Consumer<GroupPackets.GroupInstalled> answer) {
		if (intake.accept(group)) return true;
		answer.accept(answerTo(group, false));
		return false;
	}

	/** Write one install answer to the link, if this child still has one. */
	private void answer(GroupPackets.GroupInstalled answer) {
		OutputStream out = linkOut;
		if (out == null) return;
		try {
			synchronized (out) {
				SubServerLink.writeFrame(out, GroupRelay.installedFrame(answer));
			}
		} catch (IOException failed) {
			CoWorldLog.debug("[subserver] install answer not sent lead={} reason={}", answer.lead(),
				failed.getMessage());
		}
	}

	/** The answer one group's install sends back: it names the attempt, the boundary and the verdict. */
	static GroupPackets.GroupInstalled answerTo(GroupPackets.EntityGroupState group, boolean installed) {
		return new GroupPackets.GroupInstalled(group.attemptId(), group.dimension(), group.lead(),
			group.generation(), group.completedTick(), installed);
	}

	/**
	 * The producing side of the child's tail, in the order the two halves depend on each other: every chunk tracked
	 * before this tick produces its row and the tick's one cycle goes out, and only then are the snapshots that
	 * arrived since the last tail installed, so a chunk tracked at this tail starts producing on the next one. The
	 * install authority is this child's own commit, or the offer it is preparing the unit under before that commit.
	 */
	private void applySnapshots() {
		ServerTickEvents.END_SERVER_TICK.register(current -> {
			server = current;
			// A unit a commit took away is dropped before this tail produces, so a chunk this child no longer owns is
			// not advertised in another cycle and its lane cannot apply an input into a chunk another owner writes.
			int released = releases.drain(this::releaseUnit);
			if (released > 0) {
				CoWorldLog.debug("[subserver] units released count={}", released);
			}
			savePeriodically(current);
			answerHashQuestions(current);
			// The shadow answer runs before this tail produces: a unit this child has just been committed is still at
			// the boundary the commit named, and a tick of its own would make that state unanswerable. Verification is
			// off unless the real server asked, so the empty check is the whole cost of a tail without a request.
			if (shadowAnswers.waiting() > 0) {
				shadowAnswers.answerAtTail(current.getTickCount(), report -> send(HandoverRelay.frame(report)));
			}
			produceCycles(current);
			// Both of these start a track whose baseline is this tail's own tick, so they run after it has produced:
			// a track started here has nothing to say for this tick, and asking it in the same tail is the capture
			// that refuses a tick the level has not completed. From the next tail on they produce like any other.
			retrackCommitted();
			rebaselineRefused();
			// The prepared-chunk tickets: releases queued by a commit, an abort or a refusal are applied here, on the
			// server thread, and only once their tick has passed so the owned ticket exists first.
			drainPreparedTickets();
			// A chunk installed at an earlier tail is verified here, before this tail's snapshots: the engine has
			// had a tick to publish the light it queued, so the verdict is the chunk's own state, and a chunk that
			// fails is dropped rather than advertised as caught up.
			for (var attempt : snapshots.verifyAtTickTail(this::verifySnapshot)) {
				settle(attempt);
			}
			if (snapshots.waiting() != 0) {
				for (var attempt : snapshots.drainAtTickTail(this::installSnapshot)) {
					worldDirty = true;
					settle(attempt);
				}
			}
			// The source's relayed results land after this tail's installs and before the next tail produces, so a chunk
			// installed here takes its first catch-up record on the tick after its install.
			applyCatchUps();
			// A marker is answered from what this tail has just applied, so it runs after the catch-up and not before.
			applyFinalMarkers();
			// The client holds its relays while this child's intake has no room, so the room it reports is what keeps
			// a burst at a join from being refused for arriving before this tail. The client acts on the number, not
			// on how often it hears it, so a change is reported at once and the same number is repeated on a slow
			// beat: a first report that is lost on the way up would otherwise leave the client holding every snapshot
			// for a number that never changes, which is a child that runs and is handed nothing.
			long roomTick = current.getTickCount();
			long consumed = consumedSnapshots.get();
			if (intakeRoomDue(snapshots.waiting(), reportedIntakeWaiting, consumed, reportedIntakeConsumed,
					roomTick, reportedIntakeTick)) {
				reportedIntakeWaiting = snapshots.waiting();
				reportedIntakeConsumed = consumed;
				reportedIntakeTick = roomTick;
				send(HandoverRelay.frame(new HandoverPackets.IntakeRoom(SNAPSHOT_INTAKE_CAPACITY,
					reportedIntakeWaiting, reportedIntakeConsumed)));
			}
			// A relayed entity group installs at the same paused tail, and after the chunks it may sit in: a snapshot
			// installed above must not land on top of a group this tail already answered installed for.
			for (var outcome : groups.drainAtTickTail(
				group -> installAndAnswer(group, this::installGroup, this::answer))) {
				if (outcome != SubServerGroupInstall.Outcome.INSTALLED) {
					CoWorldLog.debug("[subserver] entity group not installed outcome={}", outcome);
				}
			}
		});
	}

	/**
	 * Whether this tail reports the intake room: a change is reported at once, and an unchanged number is repeated
	 * every {@link #INTAKE_ROOM_REPEAT_TICKS}. The first report is the one that matters most - the client holds every
	 * snapshot until it hears a room - so losing it may not leave the client waiting forever for a number that never
	 * changes.
	 */
	static boolean intakeRoomDue(int waiting, int reported, long consumed, long reportedConsumed, long tick,
			long reportedTick) {
		if (waiting != reported) return true;
		// A frame this child read is credit the client has back, and a client that is only sent the same waiting count
		// would never hear it: it holds until the number moves, which is exactly what a refusal leaves it doing.
		if (consumed != reportedConsumed) return true;
		return reportedTick == Long.MIN_VALUE || tick - reportedTick >= INTAKE_ROOM_REPEAT_TICKS;
	}

	/**
	 * Reports the intake room from the link's reader thread, when an arrival is refused because the queue is full.
	 *
	 * <p>The tail reports the same number on its own beat, and that is enough while the child is keeping up. It is not
	 * enough when it is not: a tail installing a full queue is busy for as long as those installs take, which is exactly
	 * the window in which the client keeps relaying into a queue that has no room. Run 53055053711 lost a prepare to it -
	 * 184 refusals across the view square, the unit's own chunk refused 19 times behind them - with the child's last
	 * report saying 63 of 64 free. This is the same fact, said at the moment it becomes false.
	 */
	private void reportIntakeRoomNow(int waiting) {
		if (linkOut == null) return;
		long consumed = consumedSnapshots.get();
		reportedIntakeConsumed = consumed;
		send(HandoverRelay.frame(new HandoverPackets.IntakeRoom(SNAPSHOT_INTAKE_CAPACITY, waiting, consumed)));
	}

	/**
	 * Tell the real server that this child dropped one of its snapshots and why, so it sends that chunk again on demand
	 * rather than on its twenty-tick timer - a timer that cannot tell a refusal from an install and re-sends either way,
	 * moving the destination's boundary out from under the relay carrying the same chunk.
	 *
	 * <p>Only a refusal a fresh snapshot can answer reaches here: the intake being full, and a chunk this child could
	 * not read. The report names the chunk and the tick of the snapshot that was dropped, so the server can check the
	 * chunk is one it is actually preparing before it acts on it.
	 */
	private void reportSnapshotRefused(SnapshotPackets.Snapshot snapshot, String reason) {
		if (linkOut == null || snapshot == null || reason == null) return;
		var dimension = snapshot.dimension();
		if (dimension == null) return;
		try {
			// A link that is gone or full is not an exception: send answers false and the frame goes nowhere, so the
			// report is named here rather than left to look as though it left.
			boolean reported = send(HandoverRelay.frame(new HandoverPackets.SnapshotRefused(dimension,
				new net.minecraft.world.level.ChunkPos(snapshot.x(), snapshot.z()), snapshot.completedTick(),
				reason)));
			if (!reported) {
				CoWorldLog.debug("[subserver] snapshot refusal not reported chunk={} reason={}",
					snapshot.x() + "," + snapshot.z(), "the frame did not reach the link");
			}
		} catch (RuntimeException notReportable) {
			CoWorldLog.debug("[subserver] snapshot refusal not reported chunk={} reason={}",
				snapshot.x() + "," + snapshot.z(), notReportable.getMessage());
		}
	}

	/**
	 * Writes this child's world at the tail, once per {@link #SAVE_INTERVAL_TICKS}. The chunks it installed are on disk
	 * from this moment on, which is what a rejoin reads: a session that ends before its first save leaves the next one
	 * nothing to reuse, and the partitions go with the chunks, in the same write.
	 */
	private void savePeriodically(MinecraftServer current) {
		long tick = current.getTickCount();
		long now = System.nanoTime();
		boolean first = lastSaveNanos == 0;
		boolean due = first || now - lastSaveNanos >= SAVE_INTERVAL_NANOS;
		boolean installed = worldDirty && (first || now - lastSaveNanos >= DIRTY_SAVE_NANOS);
		if (!due && !installed) return;
		lastSaveNanos = now;
		worldDirty = false;
		try {
			current.saveEverything(true, true, true);
			CoWorldLog.debug("[subserver] world saved while running tick={}", tick);
			saveChunkRandoms(current);
		} catch (RuntimeException refused) {
			CoWorldLog.warn("[subserver] world save refused reason={}", refused.getMessage());
		}
	}

	/**
	 * Answers what the client asked about the chunks it still holds. The question was taken on the link thread and is
	 * settled here, at the tail: nothing reads a level off the server thread, and a capture lands at the completed tick
	 * it requires. One reply goes out per dimension, once every chunk asked for is answered or given up.
	 */
	private void answerHashQuestions(MinecraftServer current) {
		// The partitions this world was left with are read before the first question is answered: a chunk this session
		// did not install has no partition otherwise, and a question about it can only be answered with nothing.
		loadChunkRandomsOnce(current);
		long tick = current.getTickCount();
		HashRelay.Request question;
		while ((question = hashQuestions.poll()) != null) {
			int held = hashes.accept(question, tick);
			var counts = hashes.lastCounts();
			// The asked set's bounds, because the counts alone could not say whether four questions in one tick carried
			// one area four times or four areas: run 53128503563 printed four byte-identical lines and the sets were
			// unknowable from them, while the refused chunks formed one contiguous strip.
			CoWorldLog.debug("[rejoin] child hash question dimension={} asked={} held={} present={} absent={}"
				+ " unknown={} from={} to={}", question.dimension(), question.chunks().size(), held, counts.present(),
				counts.absent(), counts.unknown(), firstAsked(question), lastAsked(question));
		}
		hashes.tick(tick, reply -> {
			send(HandoverRelay.frame(reply));
			CoWorldLog.debug("[rejoin] child hash answered dimension={} chunks={}", reply.dimension(),
				reply.chunks().size());
		}, ChildChunkHashes.CAPTURE_BUDGET_NANOS, System::nanoTime);
	}

	/**
	 * The asked set's first chunk, as {@code x,z}: the one with the lowest x, and the lowest z among those.
	 *
	 * <p>A chunk of the set, not the corner of its bounding box: a set that is not a rectangle has corners that were
	 * never asked about, and a line naming one of those would report an area the question did not cover.
	 */
	private static String firstAsked(HashRelay.Request question) {
		HashRelay.Ask first = null;
		for (HashRelay.Ask ask : question.chunks()) {
			if (first == null || ask.x() < first.x() || (ask.x() == first.x() && ask.z() < first.z())) first = ask;
		}
		return first == null ? "none" : first.x() + "," + first.z();
	}

	/** The asked set's last chunk, as {@code x,z}, by the same order. */
	private static String lastAsked(HashRelay.Request question) {
		HashRelay.Ask last = null;
		for (HashRelay.Ask ask : question.chunks()) {
			if (last == null || ask.x() > last.x() || (ask.x() == last.x() && ask.z() > last.z())) last = ask;
		}
		return last == null ? "none" : last.x() + "," + last.z();
	}

	/**
	 * One cycle per completed tick per level, carrying that tick's changed records or the heartbeat alone.
	 *
	 * <p>This must run before {@link #reportStops}: a stop's capture reads the boundary this driver advertised for the
	 * tick that just completed, and a report reads it again for the tick after the stop. Register this listener after
	 * the one that calls {@code reportStops}, and every reply refuses for want of a boundary that was about to be
	 * produced - silently, forever, which is why the capture names that case in its refusal.
	 */
	private void produceCycles(MinecraftServer current) {
		if (drivers.isEmpty()) {
			return;
		}
		long realTick = current.getTickCount();
		for (var entry : drivers.entrySet()) {
			ServerLevel level = levelFor(entry.getKey());
			if (level == null) {
				continue;
			}
			entry.getValue().tail(chunk -> entitiesOf(level, chunk), realTick).ifPresent(cycle -> {
				send(CycleRelay.frame(new CyclePackets.Cycle(cycle.sequence(), cycle.frontiers(),
					cycle.records())));
				CoWorldLog.debug("[subserver] cycle sent sequence={} histories={} records={}",
					cycle.sequence(), cycle.frontiers().size(), cycle.records().size());
			});
		}
	}

	/** What one attempt leaves for this child: a chunk to produce from, or one to drop. */
	private void settle(SubServerSnapshotInstall.Intake.Attempt attempt) {
		if (attempt.installed() != null) {
			trackInstalled(attempt.installed());
			attestReady(attempt.installed());
		} else {
			if (attempt.refusal() != null && terminalRefusal(attempt.refusal())) {
				reportInstallRefused(attempt.snapshot(), attempt.refusal());
				releaseRefused(attempt.snapshot());
			}
			if (attempt.untrustworthy()) {
				abandon(attempt.snapshot());
				releaseRefused(attempt.snapshot());
			}
		}
	}

	/**
	 * Gives back the tickets a refused attempt's unit already took. Only the paths that end the attempt here call this:
	 * an ordinary refusal leaves the unit preparing, and releasing then would put its installed chunks back on the
	 * unload path that drops their captures. The unit is found through the offer that authorized the chunk, because the
	 * attempt itself carries no id.
	 */
	private void releaseRefused(SnapshotPackets.Snapshot snapshot) {
		long holder = holderFor(snapshot);
		if (holder < 0) return;
		// Only the attempt that installed the chunk gives its ticket back: a unit's other chunks may belong to an
		// attempt that is still preparing them, and releasing those would unload a chunk something is still using.
		deferRelease(holder);
	}

	/**
	 * Whether a refused install is one this child cannot recover from at all, which is the only kind worth ending the
	 * attempt over.
	 *
	 * <p>A write that could not be verified is deliberately not one. The chunk is then neither its old state nor the
	 * snapshot's, the child already drops it through {@link #abandon}, and the unit has to stay offerable: the next
	 * attempt at a later state can install, and the handover's own scenario waits on exactly that second attempt. An
	 * outcome that only says the snapshot is stale, early or unauthorized is not terminal either - those are the
	 * ordinary refusals of an attempt that arrives at the wrong moment.
	 *
	 * <p>An unreadable state is the one cause this carries through from the install itself: the adapter has no mapping
	 * for the chunk's own state, so the capture neither the install nor its verification can do will ever succeed, and
	 * the attempt would otherwise be offered again at every later state until the caller's deadline ran out.
	 */
	static boolean terminalRefusal(SubServerSnapshotInstall.Outcome refusal) {
		return switch (refusal) {
			case REFUSED_NOT_A_PLAIN_CHUNK, REFUSED_MALFORMED, REFUSED_UNREADABLE_STATE -> true;
			case INSTALLED, PENDING_VERIFICATION, REFUSED_NOT_OWNED, REFUSED_SUPERSEDED, REFUSED_NOT_PAUSED,
				REFUSED_NOT_ONE_SLOT, REFUSED_UNSUPPORTED_PAIR, REFUSED_UNVERIFIED, REFUSED_IDENTITY_UNREACHABLE,
				FAILED -> false;
		};
	}

	/**
	 * Tell the real server that one attempt's unit will not install here, with the cause this child gave. Until this
	 * frame existed the refusal was silent: the server saw a stalled attempt, waited out the offer timeout, and offered
	 * the unit again, so a refusal that cannot clear was retried until the caller's deadline ran out. The real server
	 * ends the attempt on this frame and stops offering the unit to this child for the session.
	 *
	 * <p>Only an attempt this child was offered is reported. A view chunk's snapshot is authorized by no offer, and a
	 * refusal of one ends nothing the server is waiting on.
	 */
	private void reportInstallRefused(SnapshotPackets.Snapshot snapshot, SubServerSnapshotInstall.Outcome refusal) {
		var session = ownership.session();
		if (session.isEmpty()) {
			return;
		}
		var position = new net.minecraft.world.level.ChunkPos(snapshot.x(), snapshot.z());
		var attempt = offers.authorizedAttempt(session.get(), position, snapshot.generation());
		if (attempt.isEmpty()) {
			return;
		}
		var reason = "install " + refusal;
		if (send(HandoverRelay.frame(new HandoverPackets.InstallRefused(attempt.getAsLong(), snapshot.dimension(),
				snapshot.x(), snapshot.z(), snapshot.generation(), reason)))) {
			CoWorldLog.info("[subserver] install refused and reported attempt={} chunk={} reason={}",
				attempt.getAsLong(), snapshot.x() + "," + snapshot.z(), reason);
		}
	}

	/**
	 * One member of an offered unit is installed, so the destination role records the boundary it landed at: readiness
	 * goes out once every member of that attempt has one. A chunk no active offer authorizes is a catch-up snapshot
	 * rather than a unit being prepared and attests nothing, and two offers for the same chunk at the same generation
	 * make the attempt a guess, which attests nothing either.
	 */
	private void attestReady(SubServerSnapshotInstall.Intake.Installed installed) {
		var snapshot = installed.snapshot();
		var anchor = installed.anchor();
		var session = ownership.session();
		if (session.isEmpty()) {
			return;
		}
		var attempt = offers.authorizedAttempt(session.get(), anchor.position(), snapshot.generation());
		if (attempt.isEmpty()) {
			return;
		}
		destination.memberInstalled(attempt.getAsLong(), snapshot.dimension(), anchor.position(),
			snapshot.generation(), anchor.completedTick(), anchor.version()).ifPresent(ready -> {
				if (send(HandoverRelay.frame(ready))) {
					CoWorldLog.debug("[subserver] ready attempt={} members={}", ready.attemptId(),
						ready.installed().chunks().size());
				}
			});
	}

	/**
	 * One completed cycle the client relayed, taken here and applied at the next paused tail: a level write is not
	 * something the link's reader thread may do.
	 */
	private void receiveCatchUp(byte[] frame) {
		try {
			catchUpQueue.add(CycleRelay.payload(frame));
		} catch (RuntimeException undecodable) {
			CoWorldLog.debug("[subserver] cycle dropped reason={}", undecodable.getMessage());
		}
	}

	/**
	 * Every relayed cycle this child has taken, applied in arrival order to the copy it holds. A chunk this child does
	 * not hold loaded is not one it can write, so its record is dropped rather than generating terrain here, and a
	 * cycle that dropped any record advances no frontier.
	 */
	private void applyCatchUps() {
		CyclePackets.Cycle cycle;
		while ((cycle = catchUpQueue.poll()) != null) {
			var applied = catchUp.apply(cycle, this::writeRelayedSlot);
			CoWorldLog.debug("[subserver] catch-up sequence={} applied={} dropped={} advanced={} followed={}",
				cycle.sequence(), applied.records(), applied.dropped(), applied.advanced(), catchUp.followedChunks());
		}
	}

	/**
	 * Every final marker this child has taken, and the installation answer for each attempt that holds one. The answer
	 * goes out once this child holds every member of the unit at or after the frontier that marker names, at the tail
	 * that first does - the state can arrive after the marker, so the answer is asked for again on every tail until it
	 * is here. A marker for an attempt this child never prepared attests nothing.
	 */
	private void applyFinalMarkers() {
		HandoverPackets.FinalMarker marker;
		while ((marker = finalMarkers.poll()) != null) {
			if (!destination.finalState(marker.attemptId(), marker.state())) {
				CoWorldLog.debug("[subserver] final marker for an attempt this child does not hold attempt={}",
					marker.attemptId());
			}
		}
		// The marker names the state the source stopped at, and that state is made of results that travel their own
		// way: the source's cycle for the boundary it reports leaves on the source's own tail while the marker goes
		// through the coordinator, so the marker can arrive first. Every tail therefore asks which installations are
		// owed, so an attempt whose state lands a tail later is answered then rather than timing out.
		for (var installed : destination.attest(this::reachedFrontier)) {
			if (send(HandoverRelay.frame(installed))) {
				CoWorldLog.debug("[subserver] installed attempt={} members={}", installed.attemptId(),
					installed.state().boundary().chunks().size());
			}
		}
	}

	/** Where this child's copy of one member stands, or null when it holds none: only what it has applied counts. */
	private HandoverPackets.Frontier reachedFrontier(Identifier dimension, ChunkPos member) {
		return catchUp.reached(dimension, member)
			.map(reached -> new HandoverPackets.Frontier(reached.completedTick(), reached.version()))
			.orElse(null);
	}

	/**
	 * One relayed record's slot, written into this child's own copy. A chunk this child does not hold loaded, a slot
	 * that no longer holds the state the record names and a record it cannot place are each refused rather than
	 * forced, which is the same decision the client makes for its own world copy.
	 */
	private boolean writeRelayedSlot(Chunk chunk, BlockPos position, PlainSlotState from, PlainSlotState to) {
		var dimension = Identifier.tryParse(chunk.dimension());
		if (dimension == null) return false;
		ServerLevel level = levelFor(dimension);
		if (level == null || level.isHandlingTick()) return false;
		if (level.getChunkSource().getChunkNow(position.getX() >> 4, position.getZ() >> 4) == null) return false;
		var blocks = level.registryAccess().lookupOrThrow(Registries.BLOCK);
		var expected = from.parse(blocks);
		var next = to.parse(blocks);
		var decision = RelayedSlotReconciliation.decide(level.getBlockState(position), expected, next);
		if (decision == RelayedSlotReconciliation.Decision.ALREADY_APPLIED) return true;
		if (decision == RelayedSlotReconciliation.Decision.REFUSED) return false;
		level.setBlock(position, next, Block.UPDATE_ALL);
		return level.getBlockState(position) == next;
	}

	/** Finishes one deferred install at this tail, in the level the snapshot names. */
	private SubServerSnapshotInstall.Result verifySnapshot(Object state) {
		if (!(state instanceof SubServerSnapshotInstall.Pending pending)) {
			return new SubServerSnapshotInstall.Result(SubServerSnapshotInstall.Outcome.REFUSED_MALFORMED, null);
		}
		ServerLevel level = levelFor(pending.snapshot().dimension());
		if (level == null) {
			return new SubServerSnapshotInstall.Result(SubServerSnapshotInstall.Outcome.REFUSED_MALFORMED, null);
		}
		return SubServerSnapshotInstall.verify(level, pending);
	}

	/**
	 * Drops a chunk this child cannot vouch for and tells the real server, so it reclaims the session's chunks now
	 * rather than after a heartbeat timeout that a stopped child will never send. The chunk is neither its old state
	 * nor the snapshot's, so it must not be ticked and its unit cannot be advertised as completing ticks.
	 */
	private void abandon(SnapshotPackets.Snapshot snapshot) {
		CoWorldLog.warn("[subserver] chunk abandoned after an unverified install chunk={}",
			snapshot.x() + "," + snapshot.z());
		releaseChunk(snapshot.dimension().toString(), snapshot.x(), snapshot.z());
		if (!ownership.owns(snapshot.dimension(), new net.minecraft.world.level.ChunkPos(snapshot.x(),
				snapshot.z()))) {
			// The chunk belonged to an attempt this child was only preparing. Nothing was handed over, so nothing has
			// to be reclaimed beyond that attempt, and stopping here would take down every other attempt on this child
			// - including a committed unit one tick away from publishing its first cycle.
			CoWorldLog.warn("[subserver] attempt ended by an unverified install chunk={} reason={}",
				snapshot.x() + "," + snapshot.z(), "the chunk was never committed to this child");
			return;
		}
		reportFailure(SubServerLink.FAILURE_UNVERIFIED_INSTALL);
	}

	/**
	 * Start producing every member of a committed unit the driver is not already producing at the commit's generation.
	 * A member that was tracked while the unit was only being prepared is re-tracked, not kept: its track's authority
	 * is the generation the preparation ran at, and a unit changes hands at the commit, so every capture from that
	 * track is refused as expired and the child owns a unit it never simulates. A member already tracked at this
	 * generation keeps its track, so a commit that changes nothing does not reset a frontier.
	 */
	private void retrackCommitted() {
		Committed next;
		while ((next = committedUnits.poll()) != null) {
			for (var member : next.unit().chunks()) {
				ServerLevel level = levelFor(next.unit().dimension());
				if (level == null || !level.hasChunk(member.x(), member.z())) {
					// Named, because nothing comes back for this member later: a unit skipped here is one the child
					// owns and never produces, and the only trace of it was silence.
					CoWorldLog.info("[subserver] chunk tracking skipped chunk={} reason={}",
						member.x() + "," + member.z(), "the committed chunk is not loaded in this child");
					continue;
				}
				var driver = driverFor(level);
				if (driver.trackedGeneration(member).orElse(Long.MIN_VALUE) == next.generation()) continue;
				var anchor = versions.installedAnchor(next.unit().dimension(), member).orElse(null);
				if (anchor == null) {
					CoWorldLog.info("[subserver] chunk tracking refused chunk={} reason={}",
						member.x() + "," + member.z(), "the committed chunk was never installed here");
					continue;
				}
				// A track the preparation already advertised a boundary from restarts there, not at the install's
				// boundary: the real server holds that advertised tick, so restarting behind it is a cycle it refuses
				// as a missed tick, and the unit would publish nothing a second way.
				var advertised = driver.completed(next.unit().dimension(), member).orElse(null);
				long completedTick = advertised == null ? anchor.completedTick() : advertised.completedTick();
				long version = advertised == null ? anchor.version() : advertised.version();
				trackAt(level, next.unit().dimension(), member, completedTick, version, next.generation(),
					BlockPos.ZERO);
			}
		}
	}

	/**
	 * Give a chunk whose own track refused its content a fresh baseline at this tail. The track proves every capture
	 * against the plain state it was started on, and a chunk that changed elsewhere cannot be stated as a record from
	 * that state; docs/delta-sync.md's recovery is a complete fresh capture at a known tick, and the child holds the
	 * chunk, so it takes that capture itself and carries on from the boundary it names.
	 */
	private void rebaselineRefused() {
		for (var entry : drivers.entrySet()) {
			var refused = entry.getValue().takeContentRefusals();
			if (refused.isEmpty()) continue;
			Identifier dimension = entry.getKey();
			ServerLevel level = levelFor(dimension);
			if (level == null) continue;
			for (var chunk : refused) {
				long now = level.getGameTime();
				var last = lastRebaseline.get(chunk.chunk());
				int attempts = last == null ? 0 : last.attempts();
				// A chunk that changes more slots in one tick than a record can carry refuses every baseline it is
				// given, so re-baselining it on every tail is a loop that logs a line a tick and never produces. It is
				// tried a few times, spaced out, and then left to the client's own snapshot of it.
				if (attempts >= REBASELINE_ATTEMPTS) continue;
				if (last != null && now - last.tick() < REBASELINE_INTERVAL_TICKS) continue;
				lastRebaseline.put(chunk.chunk(), new Rebaseline(now, attempts + 1));
				var boundary = versions.boundary(dimension, chunk.chunk()).orElse(null);
				long version = boundary == null ? 0L : boundary.version() + 1;
				// The line below reports a recovery, so it may only be said for one: a fresh baseline that was refused
				// in its turn - the same unreadable state, or a chunk no slot can anchor - is already logged by the
				// tracking refusal that refused it, and claiming it here would name a recovery that did not happen.
				if (!trackAt(level, dimension, chunk.chunk(), now, version, chunk.generation(), BlockPos.ZERO)) continue;
				CoWorldLog.info("[subserver] cycle re-baselined chunk={} tick={} version={} attempt={}",
					chunk.chunk().x() + "," + chunk.chunk().z(), now, version, attempts + 1);
			}
		}
	}

	/** How often a chunk whose own track refuses its content is given a fresh baseline, and how many times. */
	private static final int REBASELINE_INTERVAL_TICKS = 40;
	private static final int REBASELINE_ATTEMPTS = 3;

	/** When a chunk was last re-baselined and how many times it has been. */
	private record Rebaseline(long tick, int attempts) { }

	private final Map<ChunkPos, Rebaseline> lastRebaseline = new HashMap<>();

	/**
	 * The ticket a prepared chunk is held with: loading, no timeout, so the chunk stays and does not simulate. Built on
	 * first use because a ticket type touches the game's registries, which a unit test has none of.
	 */
	private static final class PreparedHold {
		private static final TicketType TICKET = new TicketType(TicketType.NO_TIMEOUT, TicketType.FLAG_LOADING);
	}

	/**
	 * Holds one chunk for the attempt that installed it, so a stale attempt's release cannot strip a live retry's
	 * ticket. The hold only queues: the ticket is applied by {@link PreparedChunkTickets#drain()} at the tail.
	 */
	private void holdPrepared(long holder, Identifier dimension, net.minecraft.world.level.ChunkPos position) {
		if (holder < 0) return;
		preparations.hold(holder, dimension, position);
	}

	/**
	 * The attempt a snapshot's chunk belongs to, from the offer that authorized it, or -1 when no offer names it. An
	 * install that cannot be named is not held: a hold with no holder could only be released by guessing which attempt
	 * it belonged to, which is what lets a stale attempt strip a live one's ticket.
	 */
	private long holderFor(SnapshotPackets.Snapshot snapshot) {
		UUID session = ownership.session().orElse(null);
		long holder = holderFor(session, offers, snapshot);
		if (holder < 0) {
			CoWorldLog.debug("[subserver] prepared chunk not held chunk={} reason={}",
				snapshot.x() + "," + snapshot.z(),
				session == null ? "this child has no session"
					: "no offer of this child names the chunk at that generation");
		}
		return holder;
	}

	/**
	 * The attempt a snapshot's chunk belongs to, from the offer that authorized it, or -1 when nothing names it. Its own
	 * method so the composition - which snapshot is held, and which attempt a refusal releases - is driven without a
	 * level: an install that cannot be named is not held at all, because a hold with no holder can only be released by
	 * guessing which attempt took it.
	 */
	static long holderFor(UUID session, SubServerOffers offers, SnapshotPackets.Snapshot snapshot) {
		if (session == null || offers == null || snapshot == null) return -1L;
		var position = new net.minecraft.world.level.ChunkPos(snapshot.x(), snapshot.z());
		var attemptId = offers.authorizedAttempt(session, position, snapshot.generation());
		return attemptId.isEmpty() ? -1L : attemptId.getAsLong();
	}

	/** Queues the release of one attempt's chunks. Applied at the tail, and never on the thread that called this. */
	private void releasePrepared(long holder) {
		if (holder < 0) return;
		preparations.release(holder);
	}

	/**
	 * Releases queued by whatever ended an attempt - a commit, an abort, a revocation, a refusal - from whichever
	 * thread ended it. Concurrent, because the link's reader queues and the tail drains, and the queue carries only the
	 * holder: a tick read on the reader thread would be a tick read off the thread that owns the clock.
	 */
	private final java.util.concurrent.ConcurrentLinkedQueue<Long> queuedReleases =
		new java.util.concurrent.ConcurrentLinkedQueue<>();
	/** The holders the last tail took from the queue, given back by the next one. Server thread only. */
	private final java.util.Set<Long> stagedReleases = new java.util.LinkedHashSet<>();

	/**
	 * Queues one attempt's release for a later tail. A commit's chunk is forced at the end of the tick the commit
	 * arrived in, so releasing in that same tick would leave a window with no ticket at all, and the chunk would unload
	 * before the next tail could track it - "committed chunk is not loaded", with nothing to retry it.
	 */
	private void deferRelease(long holder) {
		if (holder < 0) return;
		queuedReleases.add(holder);
	}

	/**
	 * Gives back what the last tail staged, stages what this one found queued, then applies every queued ticket. The
	 * one-tail delay is what puts the owned ticket before the hold's release, and it costs no clock reading anywhere.
	 */
	private void drainPreparedTickets() {
		for (Long holder : stagedReleases) {
			releasePrepared(holder);
		}
		stagedReleases.clear();
		Long queued;
		while ((queued = queuedReleases.poll()) != null) {
			stagedReleases.add(queued);
		}
		preparations.drain();
	}

	/** Applies or gives back the one ticket that keeps a prepared chunk loaded. */
	private void applyTicket(Identifier dimension, net.minecraft.world.level.ChunkPos position, boolean take) {
		ServerLevel level = levelFor(dimension);
		if (level == null) return;
		if (take) {
			level.getChunkSource().addTicketWithRadius(PreparedHold.TICKET, position, 0);
		} else {
			level.getChunkSource().removeTicketWithRadius(PreparedHold.TICKET, position, 0);
		}
	}

	/** Starts producing one installed chunk from the boundary its install anchored it to. */
	private void trackInstalled(SubServerSnapshotInstall.Intake.Installed installed) {
		var snapshot = installed.snapshot();
		var anchor = installed.anchor();
		holdPrepared(holderFor(snapshot), snapshot.dimension(), anchor.position());
		trackAt(levelFor(snapshot.dimension()), snapshot.dimension(), anchor.position(), anchor.completedTick(),
			anchor.version(), anchor.generation(), anchor.selected());
	}

	/**
	 * Starts producing one chunk from the boundary that anchored it, on the level it belongs to. Both an install and a
	 * commit come through here, so a unit this child owns is tracked exactly the way the unit it prepared was.
	 *
	 * @return whether the chunk is now tracked, so a caller that reports a recovery says it only when one happened
	 */
	private boolean trackAt(ServerLevel level, Identifier dimension, net.minecraft.world.level.ChunkPos position,
			long completedTick, long version, long generation, BlockPos selected) {
		var anchor = new SubServerSnapshotInstall.Anchor(position, completedTick, version, generation, selected);
		if (level == null) {
			CoWorldLog.debug("[subserver] chunk tracking refused chunk={} reason={}",
				position.x() + "," + position.z(), "the level is not loaded");
			return false;
		}
		// Only a chunk this level already holds can be tracked. Asking for one it does not hold would generate it
		// from this child's own seed, and its first capture would then be terrain the real server never had.
		if (!level.hasChunk(position.x(), position.z())) {
			CoWorldLog.debug("[subserver] chunk tracking refused chunk={} reason={}",
				position.x() + "," + position.z(), "the installed chunk is not loaded");
			return false;
		}
		LevelChunk chunk = level.getChunk(position.x(), position.z());
		// The unit's history is derived from the unit, so the real server names the same one when it admits these
		// cycles; a random id here would be one the server cannot reproduce, and its cycles would be refused.
		var history = UnitHistory.of(new TransferUnit(dimension, Set.of(position)));
		var scope = new ChunkCatchUp.Scope(UUID.randomUUID(), dimension, position, generation);
		var boundary = new ChunkCatchUp.Boundary(completedTick, version);
		// The native source track reads one slot's state and supports exactly two plain states, so the slot it anchors
		// at has to hold one of them. The install's slot is only that when the install had something to write; a chunk
		// that already matched anchored at the middle of the chunk, where the block is air or stone by chance. A unit
		// with no interior stone or andesite at all is refused here, by name, instead of being tracked at a slot the
		// source track cannot read.
		BlockPos trackSlot = plainSlot(level, anchor);
		if (trackSlot == null) {
			CoWorldLog.info("[subserver] chunk tracking refused chunk={} reason={}",
				position.x() + "," + position.z(), "no interior stone or andesite slot");
			return false;
		}
		boolean tracked;
		try {
			tracked = driverFor(level).track(chunk, scope, trackSlot, boundary, history,
				entitiesOf(level, position));
		} catch (IllegalArgumentException refused) {
			// The source track proves its own preconditions and throws when one of them fails - the selected slot is
			// not interior to this chunk, is outside the build height, or the chunk is not the resident singleton the
			// scope names. That is a refusal of this unit, not a reason to end the server's tick loop: a child that
			// throws here takes every later link down with it, which is what a crash in this path costs.
			CoWorldLog.debug("[subserver] chunk tracking refused chunk={} reason={}",
				position.x() + "," + position.z(), refused.getMessage());
			return false;
		}
		if (!tracked) {
			CoWorldLog.debug("[subserver] chunk tracking refused chunk={} reason={}",
				position.x() + "," + position.z(), "the baseline was not verified");
		}
		return tracked;
	}

	/**
	 * The slot the source track anchors this chunk at: the install's own slot when it holds a supported plain state,
	 * and otherwise the first interior slot of the chunk that does. The middle column is searched first, because a
	 * chunk that already matched the source anchored there.
	 *
	 * @return the slot, or null when the chunk holds no interior stone or andesite at all
	 */
	private static BlockPos plainSlot(ServerLevel level, SubServerSnapshotInstall.Anchor anchor) {
		BlockPos selected = anchor.selected();
		if (supportedPlainSlot(level, selected)) return selected;
		ChunkPos position = anchor.position();
		int minY = level.getMinY();
		int maxY = level.getMaxY();
		for (int x = 1; x <= 14; x++) {
			for (int z = 1; z <= 14; z++) {
				if (x != 8 || z != 8) continue;
				for (int y = minY; y < maxY; y++) {
					var candidate = new BlockPos(position.getMinBlockX() + x, y, position.getMinBlockZ() + z);
					if (supportedPlainSlot(level, candidate)) return candidate;
				}
			}
		}
		for (int x = 1; x <= 14; x++) {
			for (int z = 1; z <= 14; z++) {
				if (x == 8 && z == 8) continue;
				for (int y = minY; y < maxY; y++) {
					var candidate = new BlockPos(position.getMinBlockX() + x, y, position.getMinBlockZ() + z);
					if (supportedPlainSlot(level, candidate)) return candidate;
				}
			}
		}
		return null;
	}

	/** Whether this slot is interior to its chunk and holds a state the native source track can read. */
	private static boolean supportedPlainSlot(ServerLevel level, BlockPos slot) {
		if (slot == null) return false;
		int x = slot.getX() & 15;
		int z = slot.getZ() & 15;
		if (x == 0 || x == 15 || z == 0 || z == 15) return false;
		if (level.isOutsideBuildHeight(slot)) return false;
		var state = level.getBlockState(slot);
		return state.is(net.minecraft.world.level.block.Blocks.STONE)
			|| state.is(net.minecraft.world.level.block.Blocks.ANDESITE);
	}

	/** This level's producing driver, built on first use so a level with nothing installed costs nothing. */
	private SubServerCycleDriver driverFor(ServerLevel level) {
		Identifier dimension = level.dimension().identifier();
		return drivers.computeIfAbsent(dimension, key -> SubServerCycleDriver.forLevel(level, CanonicalReader.SNAPSHOT_LIMITS,
			randoms, new HeartbeatEmitter(new DeltaProducer(new CycleEnvelopeCodec(),
				new ResendHistory(config.resendHistoryTicks(), config.resendHistoryBytes()))),
			// A chunk with no lane answers zero rather than nothing: the driver reads "no answer" as a regression and
			// drops the chunk as lost, which would stop a chunk that never received a delivery from ever producing.
			chunk -> java.util.OptionalLong.of(inputs.appliedFloor(key, chunk)), versions));
	}

	/** The entities of one chunk, which a capture and a producer both compare as part of it. */
	private List<? extends Entity> entitiesOf(ServerLevel level, ChunkPos position) {
		// A player is not part of a chunk's entity set, which is the rule the capture side already applies
		// (`ServerChunkEntities` skips `Player` rows): vanilla saves no player with a chunk, the adapter's graph declines
		// player rows, and a snapshot never carries one. An install that listed the destination's own player among the
		// chunk's entities would either discard it in the removal step or fail the recapture comparison against a
		// snapshot that cannot carry it, which is a refused chunk for a player standing in the wrong place.
		return level.getEntities(EntityTypeTest.forClass(Entity.class),
			entity -> entity.chunkPosition().equals(position)
				&& !(entity instanceof net.minecraft.world.entity.player.Player));
	}

	/** The boundary this child holds one member at, which a shadow answer compares with the requested one. */
	private java.util.Optional<SubServerChunkVersions.Boundary> shadowBoundary(Identifier dimension, ChunkPos member) {
		return versions.boundary(dimension, member);
	}

	/**
	 * The canonical digest of one member at a completed tick, taken at this tail. Null when this child cannot capture
	 * it: an answer it cannot prove is no answer, never a digest of some other tick. The capture names the state
	 * behind the boundary - the frontier's own tick less one - and only succeeds on the level's own clock, so a
	 * boundary this child has already ticked past answers nothing and the real server lets its shadow expire.
	 */
	private byte[] shadowDigest(Identifier dimension, ChunkPos member, long completedTick) {
		if (completedTick <= 0) return null;
		ServerLevel level = levelFor(dimension);
		if (level == null || level.isHandlingTick()) return null;
		LevelChunk chunk = level.getChunkSource().getChunkNow(member.x(), member.z());
		if (chunk == null) return null;
		try {
			return CanonicalChunkHasher.hash(ChunkSnapshotCapture.captureAtTickTail(level, chunk, completedTick - 1,
				entitiesOf(level, member), randoms.partitions(dimension)));
		} catch (PublishedLightGate.Busy busy) {
			return null;
		} catch (RuntimeException refused) {
			return null;
		}
	}

	/** One install at the tail: this child's level for the snapshot's dimension, with that chunk's own entities. */
	private SubServerSnapshotInstall.Result installSnapshot(SnapshotPackets.Snapshot snapshot,
			ChunkCatchUpSession session) {
		ServerLevel level = levelFor(snapshot.dimension());
		if (level == null) {
			return new SubServerSnapshotInstall.Result(SubServerSnapshotInstall.Outcome.REFUSED_MALFORMED, null);
		}
		LevelChunk chunk = level.getChunk(snapshot.x(), snapshot.z());
		// The install anchor per chunk is what lets a member this child already holds in another chunk be moved rather
		// than refused: the copy there is the older one exactly when this snapshot's boundary is newer than the boundary
		// that chunk was installed at. An install that has written its chunk and is still waiting for its verdict has no
		// anchor yet, so the boundary it wrote there is the fallback: same comparison, one fewer reason to refuse.
		return SubServerSnapshotInstall.install(level, installAuthority, snapshot, session, CanonicalReader.SNAPSHOT_LIMITS,
			entitiesOf(level, chunk.getPos()), randoms,
			SubServerSnapshotInstall.anchors(versions, snapshots, ownership, snapshot.dimension()));
	}

	/** The units this child currently owns, as the real server committed them. */
	public SubServerOwnership ownership() {
		return ownership;
	}

	private void rejectPlayers() {
		ServerPlayConnectionEvents.JOIN.register((listener, sender, current) -> {
			CoWorldLog.info("[subserver] rejected player={}", listener.player.getGameProfile().name());
			listener.disconnect(Component.literal("CoWorld sub-server: no player connections"));
		});
		ServerLifecycleEvents.SERVER_STARTED.register(started -> server = started);
	}

	/**
	 * One delivery frame, answered by the lane for its chunk. A delivery that cannot be answered is a line, not a
	 * dead link: the child cannot tell a damaged frame from one it does not know yet.
	 */
	private void receiveInput(byte[] frame) {
		try {
			CoWorldLog.debug("[subserver] input delivery result={}", inputs.receive(frame));
		} catch (RuntimeException refused) {
			CoWorldLog.warn("[subserver] input delivery dropped reason={}", refused.getMessage());
		}
	}

	/**
	 * Applies every input lane at the end of a server tick and sends back the watermarks that advanced. A child
	 * with no lane, which is every child that has received no delivery for an owned chunk, does nothing here.
	 *
	 * <p>The stop report runs here, and it depends on {@link #produceCycles} having run for this tail first: the
	 * boundary a stop reports is the one that loop just advertised. That order is a registration order, so this
	 * listener is registered after it.
	 */
	private void applyInputs() {
		ServerTickEvents.END_SERVER_TICK.register(current -> {
			server = current;
			reportStops(current.getTickCount());
			if (inputs.laneCount() == 0) {
				return;
			}
			for (byte[] frame : inputs.tick(current.getTickCount())) {
				send(frame);
			}
		});
	}

	/**
	 * Report the stops that arrived since the last tail. A stop is captured at the first tail after it arrives and its
	 * lanes are frozen there; the reply goes out at the next tail, which completes the tick the frontier names, because
	 * the ledger refuses a state whose frontier is not exactly one past the stop tick.
	 */
	private void reportStops(long tick) {
		// The queue is drained before the empty check: an attempt that was aborted is gone from the book, so a tail with
		// nothing left to report is exactly the tail that has to put its lanes back.
		SubServerStops.Pending back;
		while ((back = restoring.poll()) != null) {
			stopReport.restore(back);
		}
		// A preparation state is captured while this child still ticks, at this tail, for every unit it was offered
		// towards the real server.
		int prepared = handBackStates.prepare(tick);
		if (prepared > 0) {
			CoWorldLog.debug("[subserver] hand-back states prepared count={}", prepared);
		}
		if (stops.isEmpty()) return;
		int captured = stops.capture(this::completedBoundary, versions::installedAnchor, inputs, tick);
		if (captured > 0) {
			CoWorldLog.debug("[subserver] stops captured count={}", captured);
			// The stop's own tick is the only boundary its installation state may describe, so the state is captured
			// at this tail, the one the freeze named, and never a tail later.
			int stopped = handBackStates.stopped(stops.frozenAt(tick));
			if (stopped > 0) {
				CoWorldLog.debug("[subserver] hand-back states stopped count={}", stopped);
			}
		}
		int answered = stops.drain(tick, this::reportStop);
		if (answered > 0) {
			CoWorldLog.debug("[subserver] stops answered count={}", answered);
		}
	}

	/**
	 * The boundary the driver for one dimension last advertised for a chunk, which is the tick the child actually
	 * reached: the produced boundary, which is what a snapshot's stale check is measured against. It comes from the
	 * driver rather than a per-tick mirror of it: the driver already holds this, and a boundary read here is read once,
	 * when a stop needs it, instead of written for every chunk on every tick.
	 *
	 * <p>The other record is the install anchor, {@link SubServerChunkVersions#installedAnchor}: the boundary the
	 * install itself put the chunk at, which no produced cycle moves. {@link #reportStops} freezes both for a stop,
	 * because a reply needs the produced tick and the anchor it is compared against.
	 */
	private java.util.Optional<SubServerChunkVersions.Boundary> completedBoundary(Identifier dimension,
			ChunkPos position) {
		var driver = drivers.get(dimension);
		return driver == null ? java.util.Optional.empty() : driver.completed(dimension, position);
	}

	/**
	 * One member's complete state at a completed tick, for the real server's hand-back install. Null when this child
	 * cannot capture it there: no level, a level in the middle of its own tick, a clock that has moved past the tick,
	 * a boundary that did not complete it, a chunk that is not resident, or light the engine still holds.
	 */
	private SubServerHandBackStates.State captureHandBack(Identifier dimension, ChunkPos chunk, long completedTick) {
		ServerLevel level = levelFor(dimension);
		if (level == null) return refuseHandBack(chunk, completedTick, "no level for the dimension");
		if (level.isHandlingTick()) return refuseHandBack(chunk, completedTick, "the level is handling a tick");
		if (level.getGameTime() != completedTick) {
			return refuseHandBack(chunk, completedTick, "the level's clock is not at the tick game_time=" + level.getGameTime());
		}
		var boundary = completedBoundary(dimension, chunk).orElse(null);
		if (boundary == null) {
			// A chunk whose producer never completed a tick has no version to hand back, and the receiving side has
			// nothing to compare: it is the one case that cannot be captured at all (run 53068139252: 6124 of 11209
			// refusals). The other half, a boundary at an earlier tick, is not a refusal - see below.
			return refuseHandBack(chunk, completedTick, "the chunk has no completed boundary to hand back");
		}
		LevelChunk loaded = level.getChunkSource().getChunkNow(chunk.x(), chunk.z());
		if (loaded == null) return refuseHandBack(chunk, completedTick, "the chunk is not resident");
		try {
			byte[] canonical = ChunkSnapshotCapture.captureAtTickTail(level, loaded, completedTick,
				entitiesOf(level, chunk), randoms.partitions(dimension));
			// The state carries the boundary's own version, which may belong to an earlier tick than this capture. That is
			// deliberate: the receiving side reads the version as a monotonic number, takes its clock offset from the
			// capture tick, and records the pair as the member's frontier - it never reads the version's own tick. A chunk
			// that stopped producing before this tail is exactly the chunk a leaving unit still has to hand back, and the
			// stop path already carries each member's own tick for the same reason rather than one tick for all of them.
			return new SubServerHandBackStates.State(canonical, boundary.version());
		} catch (PublishedLightGate.Busy busy) {
			return refuseHandBack(chunk, completedTick, "the engine holds the light publication gate");
		} catch (RuntimeException refused) {
			return refuseHandBack(chunk, completedTick, "the capture threw " + refused.getMessage());
		}
	}

	/**
	 * Says why one member's state could not be captured, and answers the null the hand-back reads as "not this tail".
	 *
	 * <p>Without it the caller only ever logs {@code the chunk cannot be captured at that tick}, which is true of five
	 * different faults and hides which one is in play: run 53058503324 logged it 5157 times over ~60 chunks and could
	 * not say whether the clock, a boundary, residency or the light gate was the reason.
	 */
	private static SubServerHandBackStates.State refuseHandBack(ChunkPos chunk, long completedTick, String reason) {
		CoWorldLog.debug("[subserver] hand-back capture refused chunk={} tick={} reason={}",
			chunk.x() + "," + chunk.z(), completedTick, reason);
		return null;
	}

	/** The reply path for one frozen stop: the rules live there, so a test can drive them. */
	private boolean reportStop(long attemptId, SubServerStops.Pending pending) {
		return stopReport.answer(attemptId, pending);
	}

	/**
	 * Where the player this child simulates is, once per tick, on its way to the real server.
	 *
	 * <p>One frame per tick and no more: the sender refuses a tick it has already published, and with nobody simulated -
	 * which is every child that has not been handed a player - a tick costs one null check and writes nothing.
	 */
	private void publishPlayerPosition() {
		ServerTickEvents.END_SERVER_TICK.register(current -> {
			server = current;
			// A state that arrived becomes this child's player here, on the server thread, and that player is who the
			// position frames are about from the next tick on.
			playerArrivals.take(state -> {
				ServerLevel level = levelFor(state.dimension());
				if (level == null) {
					CoWorldLog.debug("[subserver] player state for an unloaded dimension player={} dimension={}",
						state.playerId(), state.dimension());
					return java.util.Optional.empty();
				}
				// A new state for the player this child already simulates replaces that player: the old one is taken
				// out of the level first, because two registered players cannot share a UUID.
				positionSender.stop(this::send);
				var made = ChildSidePlayer.spawn(level, state);
				made.ifPresent(player -> positionSender.simulate(player, state.sessionId(), state.destinationGeneration()));
				if (made.isEmpty()) {
					CoWorldLog.debug("[subserver] player state did not read player={}", state.playerId());
				}
				return made;
			});
			// A release says the real server has this player back: the child stops simulating them, on this thread.
			for (var release = releaseQueue.poll(); release != null; release = releaseQueue.poll()) {
				var verdict = ChildPlayerRelease.decide(
					positionSender.sessionId(),
					positionSender.simulated().map(net.minecraft.server.level.ServerPlayer::getUUID), release);
				switch (verdict) {
					case RELEASE -> {
						positionSender.stop(this::send);
						CoWorldLog.debug("[subserver] released player={} session={}", release.playerId(),
							release.sessionId());
					}
					case IGNORE_OTHER_PLAYER -> CoWorldLog.debug(
						"[subserver] release names another player ignored player={} simulating={}", release.playerId(),
						positionSender.simulated().map(net.minecraft.server.level.ServerPlayer::getUUID).orElse(null));
					case IGNORE_OTHER_SESSION -> CoWorldLog.debug(
						"[subserver] release names another session ignored session={} simulating={}",
						release.sessionId(), positionSender.sessionId().orElse(null));
					case NOTHING_SIMULATED -> CoWorldLog.debug(
						"[subserver] release ignored because nobody is simulated player={}", release.playerId());
				}
			}
			// The level ticks the player's entity, and that is not the whole tick: vanilla drives a server player's
			// own simulation - its movement, its interaction with the world - from its connection, which calls
			// ServerPlayer.doTick. A simulated player's connection goes nowhere and nothing ticks it, so without this
			// call the player is level-ticked, motionless, and the same position is published every tick. Calling
			// tick() here as well would be the double tick; calling the simulation is the missing half.
			positionSender.simulated().ifPresent(ChildSidePlayer::simulate);
			positionSender.tick(current.getTickCount(), this::send);
		});
	}

	/** The child's level for a dimension, or null when the server does not have it loaded. */
	private ServerLevel levelFor(Identifier dimension) {
		MinecraftServer current = server;
		return current == null ? null : current.getLevel(ResourceKey.create(Registries.DIMENSION, dimension));
	}

	/**
	 * One frame to the real server. A closed link is not this method's to report; the reader sees it end. The answer
	 * matters to a caller that has to know whether the bytes left - a stop reply is recorded as sent only when it was.
	 *
	 * @return whether the frame reached the link
	 */
	private boolean send(byte[] frame) {
		if (linkOut == null) {
			return false;
		}
		// Handed to the writer thread rather than written here: this runs on the tick, and a socket write is the one
		// thing on this path that can take as long as the peer feels like taking. A client that is loading the world it
		// was just sent stops draining for a moment, the socket buffer fills, and the write blocked the child's tick
		// for minutes - which left the child with no second tail, and a rejoin needs one (run 52862421131: one tail in
		// two minutes, the world never reaching the disk).
		if (outbound.offer(frame)) {
			return true;
		}
		if (queueOverflowReported.compareAndSet(false, true)) {
			CoWorldLog.warn("[subserver] link queue full count={}", LINK_QUEUE_FRAMES);
		}
		return false;
	}

	/**
	 * Writes the frames the tick hands over, on its own thread, so the tick never waits on the peer. Frames are whole,
	 * so they go one at a time under the stream's own lock, and the thread ends when the link does.
	 */
	private void startWriter() {
		Thread thread = new Thread(() -> {
			while (true) {
				byte[] frame;
				try {
					frame = outbound.take();
				} catch (InterruptedException interrupted) {
					Thread.currentThread().interrupt();
					return;
				}
				OutputStream out = linkOut;
				if (out == null) return;
				try {
					synchronized (out) {
						SubServerLink.writeFrame(out, frame);
					}
				} catch (IOException closed) {
					CoWorldLog.debug("[subserver] link write failed reason={}", closed.getMessage());
					return;
				}
			}
		}, "coworld-subserver-link-writer");
		thread.setDaemon(true);
		thread.start();
	}

	/**
	 * Lets the frames already handed over reach the link before the process goes away, bounded: a stop's own report is
	 * one of them, and a halt that dropped it would leave the client waiting for an answer that was already made.
	 */
	private void flushLink() {
		long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.MILLISECONDS.toNanos(LINK_FLUSH_MILLIS);
		while (!outbound.isEmpty() && System.nanoTime() < deadline) {
			try {
				Thread.sleep(5);
			} catch (InterruptedException interrupted) {
				Thread.currentThread().interrupt();
				return;
			}
		}
	}

	private void applyOwnedChunks() {
		ServerTickEvents.END_SERVER_TICK.register(current -> {
			server = current;
			if (owned.isEmpty()) {
				return;
			}
			for (ServerLevel level : current.getAllLevels()) {
				OwnedChunkTickets tickets = owned.get(level.dimension().identifier().toString());
				if (tickets != null) {
					apply(level, tickets);
				}
			}
		});
	}

	private void apply(ServerLevel level, OwnedChunkTickets tickets) {
		try {
			for (long packed : tickets.takeToForce()) {
				ChunkPos position = ChunkPos.unpack(packed);
				level.setChunkForced(position.x(), position.z(), true);
			}
			for (long packed : tickets.takeToRelease()) {
				ChunkPos position = ChunkPos.unpack(packed);
				level.setChunkForced(position.x(), position.z(), false);
			}
		} catch (RuntimeException exception) {
			CoWorldLog.error("[subserver] owned chunk ticket failed: {}", exception.getMessage());
			reportFailure(1);
		}
	}

	/** The child's lifeline: it exists only while its parent holds its stdin open. */
	static Thread lifeline(InputStream in, Runnable onEof) {
		Thread thread = new Thread(() -> {
			try {
				while (in.read() != -1) {
					// The child reads no console input; anything that arrives is discarded.
				}
			} catch (IOException ignored) {
				// A broken stdin is the same as a closed one for a child with no console.
			}
			onEof.run();
		}, "coworld-subserver-lifeline");
		thread.setDaemon(true);
		thread.start();
		return thread;
	}

	private void halt(String reason) {
		CoWorldLog.info("[subserver] stopping reason={}", reason);
		MinecraftServer current = server;
		// A chunk held for a rejoin answer is given back here: the tickets are this child's, and a stopped child must
		// not leave them forcing chunks in a world another process is about to take over.
		if (current != null && current.isSameThread()) {
			hashes.clear();
			chunkSource.clear();
			shadowAnswers.clear();
			handBackStates.clear();
		}
		if (current == null) {
			Runtime.getRuntime().halt(0);
			return;
		}
		// This world is the only copy of the chunks a later session can reuse. docs/rejoin.md has the client ask this
		// child which cached chunks it can still produce, and that answer is read from this world's region files: a
		// child that halts without saving leaves none, so every rejoin after it declares nothing and the real server
		// sends every chunk again. The save runs where a level may be written, and the stop waits for it, bounded.
		saveForTheNextSession(current, reason);
		// Frames the tick handed over are the stop's own report among them, so they go before the process does.
		flushLink();
		current.halt(false);
		watchdog();
	}

	/**
	 * Saves this child's world before it stops, so the chunks it holds survive into the next session. A stop after a
	 * reported failure does not save: the state it would write is the one the failure left behind, and the real server
	 * has already reclaimed the unit.
	 */
	private void saveForTheNextSession(MinecraftServer server, String reason) {
		if (reason.startsWith("failure reported")) return;
		var saved = new java.util.concurrent.CountDownLatch(1);
		try {
			server.execute(() -> {
				try {
					server.saveEverything(true, true, true);
					CoWorldLog.info("[subserver] world saved for the next session");
					saveChunkRandoms(server);
				} catch (RuntimeException refused) {
					CoWorldLog.warn("[subserver] world save refused reason={}", refused.getMessage());
				} finally {
					saved.countDown();
				}
			});
			if (!saved.await(SAVE_ON_STOP_MILLIS, java.util.concurrent.TimeUnit.MILLISECONDS)) {
				CoWorldLog.warn("[subserver] world save refused reason={}", "timed out after " + SAVE_ON_STOP_MILLIS
					+ " ms");
			}
		} catch (InterruptedException interrupted) {
			Thread.currentThread().interrupt();
		}
	}

	/**
	 * Writes the random partitions this child's chunks were captured under, beside the world it just saved. The chunks
	 * are only half of what a rejoin needs: the digest the client cached carries each chunk's partition, and a
	 * partition lives only as long as the session that adopted it, so a store that is not written here leaves the next
	 * session unable to reproduce a single digest (run 52840460199: every present chunk was released with
	 * {@code missing chunk random partition} and the child answered nothing).
	 */
	private void saveChunkRandoms(MinecraftServer server) {
		try {
			int written = SubServerChunkRandomsFile.write(server.getWorldPath(
				net.minecraft.world.level.storage.LevelResource.ROOT), randoms);
			CoWorldLog.info("[subserver] chunk random partitions saved count={}", written);
		} catch (java.io.IOException | RuntimeException refused) {
			CoWorldLog.warn("[subserver] chunk random partitions unwritable reason={}", refused.getMessage());
		}
	}

	/**
	 * Reads the partitions this world was left with, once per session, before the first question about a cached chunk is
	 * answered. A chunk this session installed keeps the partition its snapshot carried; every other chunk is asked
	 * about from the store, which is what lets the child reproduce a digest from a world it only reloaded.
	 */
	private void loadChunkRandomsOnce(MinecraftServer server) {
		if (chunkRandomsLoaded) return;
		chunkRandomsLoaded = true;
		try {
			var entries = SubServerChunkRandomsFile.read(server.getWorldPath(
				net.minecraft.world.level.storage.LevelResource.ROOT));
			int adopted = 0;
			for (var entry : entries) {
				if (randoms.holds(entry.dimension(), entry.position())) continue;
				randoms.adopt(entry.dimension(), entry.position(), entry.state());
				adopted++;
			}
			CoWorldLog.debug("[rejoin] child random partitions read stored={} adopted={}", entries.size(), adopted);
		} catch (java.io.IOException | RuntimeException unreadable) {
			CoWorldLog.warn("[subserver] chunk random partitions unreadable reason={}", unreadable.getMessage());
		}
	}

	/** A server that will not stop on its own must not outlive the client that launched it. */
	private static void watchdog() {
		Thread thread = new Thread(() -> {
			try {
				Thread.sleep(HALT_WATCHDOG_MILLIS);
			} catch (InterruptedException exception) {
				Thread.currentThread().interrupt();
			}
			Runtime.getRuntime().halt(0);
		}, "coworld-subserver-halt-watchdog");
		thread.setDaemon(true);
		thread.start();
	}

	private static void fatal(String reason) {
		CoWorldLog.error("[subserver] cannot serve its client reason={}", reason);
		Runtime.getRuntime().halt(1);
	}

	private static void closeQuietly(Socket socket) {
		try {
			socket.close();
		} catch (IOException ignored) {
			// A refused connection has nothing left to release.
		}
	}
}
