package gladiatorsarius.coworld.server;

import gladiatorsarius.coworld.common.CoWorldCommon;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.networking.v1.PacketSender;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundKeepAlivePacket;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.dedicated.DedicatedServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.storage.LevelResource;
import gladiatorsarius.coworld.common.hash.SnapshotAdapter;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets;
import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.protocol.HandoverShadowPackets;
import gladiatorsarius.coworld.common.protocol.ProtocolVersion;
import gladiatorsarius.coworld.common.config.CoWorldDefaults;
import gladiatorsarius.coworld.common.config.OffloadLevel;
import gladiatorsarius.coworld.server.subserver.SubServerFailureCooldown;
import gladiatorsarius.coworld.server.config.CoWorldConfig;
import gladiatorsarius.coworld.server.config.ModStateDomains;
import gladiatorsarius.coworld.server.ownership.ChunkStateMods;
import gladiatorsarius.coworld.server.ownership.CommittedOwnership;
import gladiatorsarius.coworld.server.handshake.HandshakeHandler;
import gladiatorsarius.coworld.server.handshake.HandshakeTick;
import gladiatorsarius.coworld.server.handshake.ServerSettings;
import java.io.IOException;
import gladiatorsarius.coworld.common.sync.ExecutionRoot;
import gladiatorsarius.coworld.common.sync.ManifestBuilder;
import gladiatorsarius.coworld.common.sync.SyncFailure;
import gladiatorsarius.coworld.common.sync.WorldRoots;
import gladiatorsarius.coworld.server.sync.ModStateEvidence;
import gladiatorsarius.coworld.server.sync.ServerChunkVersions;
import gladiatorsarius.coworld.server.sync.WorldManifestSend;
import gladiatorsarius.coworld.server.sync.WorldPartSender;
import gladiatorsarius.coworld.server.sync.WorldPartSource;
import gladiatorsarius.coworld.server.sync.WorldTransferHandoff;
import gladiatorsarius.coworld.server.sync.WorldManifestSource;
import gladiatorsarius.coworld.server.sync.TableModStateEvidence;
import gladiatorsarius.coworld.server.sync.ModStateTable;
import gladiatorsarius.coworld.server.handshake.Rejection;
import gladiatorsarius.coworld.server.handshake.PingMonitor;
import gladiatorsarius.coworld.server.handshake.SessionManager;
import gladiatorsarius.coworld.server.handover.HandoverCoordinator;
import gladiatorsarius.coworld.server.handover.HandBackMemberInstall;
import gladiatorsarius.coworld.server.handover.HandBackSnapshotAssembly;
import gladiatorsarius.coworld.server.handover.HandoverShadowRecovery;
import gladiatorsarius.coworld.server.handover.HandoverShadowVerification;
import gladiatorsarius.coworld.server.handover.ShadowDigests;
import gladiatorsarius.coworld.server.handover.HandoverPeers;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer;
import gladiatorsarius.coworld.server.ownership.OwnershipSessions;
import gladiatorsarius.coworld.server.ownership.OwnershipSpine;
import gladiatorsarius.coworld.server.ownership.MovementClaims;
import gladiatorsarius.coworld.server.playerborder.PlayerBorderCoordinator;
import gladiatorsarius.coworld.server.rejoin.RejoinHashExchange;
import gladiatorsarius.coworld.common.hash.CanonicalChunkHasher;
import gladiatorsarius.coworld.common.hash.CanonicalMemberDigests;
import gladiatorsarius.coworld.common.protocol.RejoinPackets;
import gladiatorsarius.coworld.server.ownership.SessionReadiness;
import gladiatorsarius.coworld.server.ownership.LiveClaimFacts;
import gladiatorsarius.coworld.server.ownership.ClaimEligibility;
import gladiatorsarius.coworld.server.ownership.ClaimRounds;
import gladiatorsarius.coworld.server.ownership.ConsolidationDriver;
import gladiatorsarius.coworld.server.ownership.ConsolidationCoordinator;
import gladiatorsarius.coworld.server.ownership.ConsolidationPreparation;
import gladiatorsarius.coworld.server.redstone.BorderTopology;
import gladiatorsarius.coworld.server.redstone.RedstoneRuleGate;
import gladiatorsarius.coworld.server.redstone.capture.BandChangeTrigger;
import gladiatorsarius.coworld.server.redstone.capture.BorderBandCaptureDriver;
import gladiatorsarius.coworld.server.redstone.capture.BandFactCanary;
import gladiatorsarius.coworld.server.redstone.capture.PistonMoveDeferral;
import gladiatorsarius.coworld.server.redstone.capture.PistonMoveDeferrals;
import gladiatorsarius.coworld.server.redstone.capture.PistonProposalHold;
import gladiatorsarius.coworld.server.deltasync.LevelChunkSlots;
import gladiatorsarius.coworld.server.deltasync.ServerChunkInstall;
import gladiatorsarius.coworld.server.deltasync.ServerCycleLanes;
import gladiatorsarius.coworld.server.sync.ServerSyncCoordinator;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles;
import gladiatorsarius.coworld.common.protocol.ConsolidationPackets;
import gladiatorsarius.coworld.common.protocol.CyclePackets;
import gladiatorsarius.coworld.common.protocol.GroupPackets;
import gladiatorsarius.coworld.common.protocol.InputPackets;
import gladiatorsarius.coworld.server.sync.ServerChunkMarks;
import gladiatorsarius.coworld.server.sync.ServerChunkSnapshotChain;
import gladiatorsarius.coworld.server.sync.ChunkSnapshotSender;
import gladiatorsarius.coworld.server.sync.SessionSnapshots;
import gladiatorsarius.coworld.server.sync.ServerChunkCaptures;
import gladiatorsarius.coworld.server.sync.ServerChunkEntities;
import gladiatorsarius.coworld.server.sync.ServerChunkRandoms;
import gladiatorsarius.coworld.server.sync.ServerChunkSeeds;
import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.protocol.SnapshotPackets;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.syncorder.BackgroundSyncQueue;
import gladiatorsarius.coworld.common.protocol.SyncPackets;
import gladiatorsarius.coworld.common.simdistance.SimulationDistanceUpdate;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import gladiatorsarius.coworld.server.playerborder.PlayerFreeze;
import gladiatorsarius.coworld.server.playerborder.PlayerReleaseOnLift;
import gladiatorsarius.coworld.server.subserver.SubServerAgent;
import gladiatorsarius.coworld.server.disconnect.OwnershipReclaimer;
import gladiatorsarius.coworld.server.disconnect.ReclaimRetries;
import gladiatorsarius.coworld.server.entity.EntityGroupInstalls;
import gladiatorsarius.coworld.server.entity.EntityTickHold;
import gladiatorsarius.coworld.server.entity.EntityTransferCoordinator;
import gladiatorsarius.coworld.server.entity.GroupedBoundary;
import gladiatorsarius.coworld.server.entity.ServerEntityGroupSlots;
import gladiatorsarius.coworld.server.entity.ServerEntityGroupDelivery;
import gladiatorsarius.coworld.server.entity.ServerEntityRoster;
import gladiatorsarius.coworld.server.entity.ServerEntityStates;
import gladiatorsarius.coworld.server.arbitration.SessionTpsWindows;
import gladiatorsarius.coworld.server.handover.HandBackSnapshotIntake;
import gladiatorsarius.coworld.server.handover.HandBackInstalls;
import gladiatorsarius.coworld.server.handover.HandBackEligibility;
import gladiatorsarius.coworld.server.handover.LocalDestination;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
import java.util.concurrent.ConcurrentHashMap;
import gladiatorsarius.coworld.common.hash.PlainSlotState;
import gladiatorsarius.coworld.common.hash.ResidentChangeRecord;
import gladiatorsarius.coworld.common.inputsync.InputScope;
import gladiatorsarius.coworld.common.protocol.InputRelay;
import gladiatorsarius.coworld.common.protocol.PlayerPosition;
import gladiatorsarius.coworld.common.protocol.PlayerRelease;
import gladiatorsarius.coworld.common.protocol.PlayerStatePackets;
import gladiatorsarius.coworld.server.deltasync.CycleInstaller;
import gladiatorsarius.coworld.server.deltasync.PendingDrops;
import gladiatorsarius.coworld.server.deltasync.PlayerInputAction;
import gladiatorsarius.coworld.server.deltasync.PredictionReverts;
import gladiatorsarius.coworld.server.deltasync.ResultBroadcaster;
import gladiatorsarius.coworld.server.deltasync.ServerInputForwarding;
import gladiatorsarius.coworld.server.deltasync.ServerInputLanes;
import gladiatorsarius.coworld.server.deltasync.ServerInputPath;
import gladiatorsarius.coworld.server.playerborder.PlayerBorderCrossingFeed;
import gladiatorsarius.coworld.server.playerborder.PlayerBorderFreezes;
import gladiatorsarius.coworld.server.playerborder.PlayerBorderMoves;
import gladiatorsarius.coworld.server.playerborder.PlayerPositionApplier;
import gladiatorsarius.coworld.server.playerborder.PlayerPositionRelay;
import gladiatorsarius.coworld.server.playerborder.PlayerStateReturn;
import gladiatorsarius.coworld.server.playerborder.ServerPlayerPositionTarget;
import gladiatorsarius.coworld.server.playerborder.ServerPlayerStateTransfer;
import gladiatorsarius.coworld.server.playerborder.ServerPlayerTarget;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;

public class CoWorldServer implements DedicatedServerModInitializer {
	public static final String MOD_ID = "coworld";

	private static final Map<ServerPlayer, HandshakeHandler> HANDSHAKES = new ConcurrentHashMap<>();
	private static SessionManager sessions;
	private static ServerSyncCoordinator sync;
	/** The chunk snapshot chain, and the players behind the sessions it sends them to. */
	private static ServerChunkSnapshotChain chunkSnapshots;
	/** The relays carrying a source unit's own completed ticks to the destination child while it prepares. */
	private static gladiatorsarius.coworld.server.deltasync.SourceCycleRelays sourceRelays;
	private static SnapshotSessions snapshotSessions;
	private static BorderBandCaptureDriver borders;

	/**
	 * The band capture driver of this server, for a game test that has to prove the production wiring: the chunks it
	 * loads are observed and ticked by the server's own handlers, not by a driver the test made for itself.
	 */
	public static BorderBandCaptureDriver bandCapture() {
		return borders;
	}

	/**
	 * The movement trigger of this server, for a game test that has to prove the production wiring: the sample a
	 * disconnect drops and the seeds a rejoin must not name, taken through the instance the tick loop itself samples.
	 */
	public static MovementClaims movementTrigger() {
		return movementClaims;
	}

	/**
	 * The owners a game test claims its chunk at, and the player an action for that chunk is sent to. Both are null on
	 * a shipped server, which reads its own ledger and its own session view instead.
	 */
	private static java.util.function.Function<ChunkHashComparer.ChunkKey,
		java.util.Optional<InputScope<ChunkHashComparer.ChunkKey>>> inputOwnersForTest;
	private static java.util.function.Function<UUID, ServerPlayer> inputOwnerPlayerForTest;

	/**
	 * The input path's wiring for one game test: the path, the owner its chunk is claimed at, the owner's player and
	 * the drop ledger, in the same shape as {@link #bandCapture()}. A game test that proves the forwarding chain needs
	 * a chunk a child owns, a session with a player and a route for it, and none of those exist without a client.
	 *
	 * <p>The returned action puts every shipped value back, so a test that fails halfway leaves the server as it found
	 * it. Nothing here changes what the server does on its own: with nothing installed every read below is the one the
	 * server has always made.
	 */
	public static Runnable installInputWiringForTest(ServerInputPath path,
			java.util.function.Function<ChunkHashComparer.ChunkKey,
				java.util.Optional<InputScope<ChunkHashComparer.ChunkKey>>> owners,
			java.util.function.Function<UUID, ServerPlayer> ownerPlayer, PendingDrops drops) {
		var previousPath = inputPath;
		var previousOwners = inputOwnersForTest;
		var previousPlayer = inputOwnerPlayerForTest;
		var previousDrops = pendingDrops;
		var previousForward = forwardPlayerInput;
		inputPath = path;
		inputOwnersForTest = owners;
		inputOwnerPlayerForTest = ownerPlayer;
		pendingDrops = drops;
		forwardPlayerInput = true;
		return () -> {
			inputPath = previousPath;
			inputOwnersForTest = previousOwners;
			inputOwnerPlayerForTest = previousPlayer;
			pendingDrops = previousDrops;
			forwardPlayerInput = previousForward;
		};
	}
	private static ConsolidationDriver consolidation;
	private static ConsolidationPreparation consolidationPreparation;
	private static ConsolidationCoordinator consolidationCoordinator;
	private static OwnershipSpine ownership;
	private static OwnershipSessions ownershipSessions;
	/** Hand-back requests raised off the server thread by the ping monitor and the TPS guard, drained by the tick. */
	private static gladiatorsarius.coworld.server.handover.HandBackRequests handBackRequests;
	/** How many units one trigger may reserve in a single tick, so a burst cannot take a whole radius at once. */
	static final int HAND_BACK_ATTEMPTS_PER_TICK = 8;
	private static HandoverCoordinator handovers;
	/** The roles a handover message is addressed to, which the shadow request uses to reach the new owner. */
	private static java.util.function.Function<OwnershipLedger.Owner, HandoverCoordinator.Peer> handoverPeers;
	/** The real server's own chunk captures, shared with the snapshot chain so a partition is adopted once. */
	private static ServerChunkCaptures chunkCaptures;
	/** The optional shadow verification of a committed handover: off unless {@code handover_verification_ticks} is set. */
	private static HandoverShadowVerification shadows;
	/** The grace, then the return, of every session whose connection ended. */
	private static OwnershipReclaimer handBacks;
	/** The per-session TPS windows that reduce an offloading radius when a child falls below the minimum. */
	private static SessionTpsWindows tpsWindows;
	/** The gate a hand-back snapshot has to pass before it may write a real world chunk. */
	private static HandBackSnapshotIntake handBackIntake;
	/** The real server's own destination role for a hand-back: it answers readiness and installation. */
	private static LocalDestination localDestination;
	/** The seam that writes an accepted hand-back member into the real server's own copy at a paused tick tail. */
	private static HandBackInstalls handBackInstalls;
	/** The real server's own source role: it answers the stop it sent itself with the final marker. */
	private static gladiatorsarius.coworld.server.handover.LocalSource localSource;
	/** The entity groups on their way to another owner, reconciled once per completed tick per owned level. */
	private static EntityTransferCoordinator entityTransfers;
	/** The members a group in flight holds out of the tick, shared with {@link EntityTickHold}. */
	private static EntityGroupInstalls entityInstalls;
	/** The recovery a detected shadow mismatch selects: revoke the owner, reinstall the compared state, move it back. */
	private static HandoverShadowRecovery shadowRecovery;
	/** How long a session whose child failed is held back from new offers, so a failing chunk cannot loop. */
	private static final SubServerFailureCooldown childFailures = new SubServerFailureCooldown();
	/** The sessions whose failure reclaim kept a fenced member, retried until no live attempt pins one. */
	private static final ReclaimRetries reclaimRetries = new ReclaimRetries();
	private static ClaimRounds claimRounds;
	/** The mod state-domain declarations of docs/handover.md; a chunk whose mods are unknown pins. */
	private static ModStateDomains stateDomains = ModStateDomains.empty();
	/** The movement trigger: which chunks a player entered since the previous tick. */
	private static final MovementClaims movementClaims = new MovementClaims();
	/** The authority view of every standing player: which simulator the ledger commits and which one is warming. */
	private static PlayerBorderCoordinator playerBorders;
	/** The crossings the coordinator decided and this server has not handed on yet. */
	private static PlayerBorderCrossingFeed playerCrossings;
	/** What a handed-on crossing does: freeze for the child it enters, lift for the server it comes home to. */
	private static PlayerBorderFreezes playerFreezes;
	/** What each accepted session declared it already holds, and the answer its next capture gets. */
	private static RejoinHashExchange rejoinHashes;
	private static ClaimEligibility claimEligibility;
	/** The completed-cycle lane of every session that owns something, ticked for liveness. */
	private static ServerCycleLanes cycleLanes;
	/** Routes one installed cycle's changed chunks to the other sessions whose view holds them. */
	private static ResultBroadcaster cycleRelays;
	/** The input routes and acknowledged floors of every session that owns something. */
	private static ServerInputLanes inputLanes;
	private static ServerInputPath inputPath;
	/** Whether a player action on a chunk a child owns leaves the real server as that owner's input. */
	private static boolean forwardPlayerInput;
	/** Where a frozen player's position comes from while a child simulates them. */
	private static PlayerPositionRelay playerPositions;
	/** How far a frozen player's client may drift before it is corrected, in blocks. */
	private static double positionCorrectionThreshold;
	/** Where a player's state comes home from the child that was publishing it. */
	private static PlayerStateReturn playerStateReturns;
	/** What this server sent down, so a transfer that arrives back can be checked against it. */
	private static ServerPlayerStateTransfer playerStateTransfers;
	/** The breaks that left the real server and wait for the owner's cycle to confirm them before they drop. */
	private static PendingDrops pendingDrops;
	/** The predictions given up on, waiting to be corrected a few per tick. */
	private static PredictionReverts predictionReverts;
	/** The server's tick as of its last completed tick, which is the clock the input path ages by. */
	private static long serverTick;
	/** The sessions whose client asked to leave, and the connection that asked, until that connection ends. */
	private static final Map<UUID, ServerPlayer> leaving = new ConcurrentHashMap<>();
	/** The facts of the last ranked round, so an eligibility check can ask what is true now. */
	private static volatile ClaimRounds.Facts lastClaimFacts;
	/** Whether a won claim may be handed over, from the server config. */
	private static boolean offloadEnabled;
	/** {@code offload_level}: whether a session at or below max_ping may also claim tracked units away from itself. */
	private static OffloadLevel offloadLevel = OffloadLevel.DEFAULT;
	/** The launch verdict this server's selected mod files and the curated table support. */
	private static ModStateEvidence modStateEvidence = ModStateEvidence.NONE;
	/** The gameplay settings every accept carries, read once from this server's own dedicated properties. */
	private static java.util.Map<String, String> carriedSettings = java.util.Map.of();
	/** How far from a member a session's player must stand to claim it, from the server config. */
	private static int claimRadiusChunks = CoWorldDefaults.REDSTONE_CLAIM_RADIUS_CHUNKS;
	/**
	 * How many ticks apart a claim round is ranked. The round walks every tracked boundary and samples every
	 * standing player, so it runs on a cadence instead of every tick; a tick that captured a band is skipped too,
	 * because the sample would not be complete and the round could not be attested.
	 */
	static final int CLAIM_ROUND_INTERVAL_TICKS = 5;

	@Override
	public void onInitializeServer() {
		CoWorldLog.info("Server loading");
		CoWorldConfig config = CoWorldConfig.load(FabricLoader.getInstance().getConfigDir());
		stateDomains = ModStateDomains.load(net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir()
			.resolve("coworld/state-domains.json"));
		stateDomains.report();
		forwardPlayerInput = config.forwardPlayerInput();
		// Off unless the config says otherwise: a freeze without the whole player round trip leaves players stuck.
		PlayerFreeze.server().setEnabled(config.playerFreezeEnabled());
		positionCorrectionThreshold = config.playerPositionCorrectionThreshold();
		CoWorldLog.configure(config.logLevel());
		SnapshotAdapter.load();
		ServerLifecycleEvents.SERVER_STARTING.register(server -> {
			BandFactCanary.verify();
			RedstoneRuleGate.start(server);
			borders = borderCapture();
			if (borders != null) {
				BandChangeTrigger.install(borders);
				PistonProposalHold.install(new PistonProposalHold());
			}
			var missingRoots = ServerSyncCoordinator.missingRoots(
				server.getServerDirectory());
			if (missingRoots.contains("mods")) {
				// The mod set is the one root a session cannot be described without: the mod-state rule already treats
				// a server whose mods root cannot be read as having no evidence, and no evidence vetoes the child
				// launch. Say it once, at start, instead of declining every join that follows.
				CoWorldLog.warn("[ownership] no client can be admitted reason=missing mods root {}; offloading stays off"
					+ " until it exists", missingRoots);
			} else if (!missingRoots.isEmpty()) {
				// versions/ and libraries/ belong to the layout an installation happens to have: a bundler server jar
				// unpacks both on its first start, a development run has neither, and a launcher-managed directory
				// carries versions/ only. A missing one is skipped rather than fatal, so it is named at debug.
				CoWorldLog.debug("[sync] selected roots the installation does not have {}", missingRoots);
			}
			ownership = SubServerAgent.isSubServerRole() ? null : OwnershipSpine.from(config);
			handBacks = ownership == null ? null : new OwnershipReclaimer(config.disconnectGraceTicks());
			tpsWindows = ownership == null ? null : new SessionTpsWindows(ownership.tpsGuard());
			handBackIntake = ownership == null ? null : new HandBackSnapshotIntake(ownership.ledger());
			ownershipSessions = ownership == null ? null : new OwnershipSessions();
			playerBorders = ownership == null ? null : new PlayerBorderCoordinator(ownership.ledger(),
				dimension -> knownDimension(server, dimension), config.playerHandoverPredictionTicks());
			rejoinHashes = ownership == null ? null : new RejoinHashExchange();
			// Built per server start, not once per process: a server that stops and starts again in the same JVM gets
			// these back, and a receiver that outlived its table would drop every position and every returned state.
			playerPositions = new PlayerPositionRelay(PlayerFreeze.server());
			playerStateTransfers = new ServerPlayerStateTransfer(
				playerId -> java.util.Optional.ofNullable(server.getPlayerList().getPlayer(playerId)),
				server::getTickCount);
			// The child is told to stop publishing a player whenever that player's freeze ends, whatever ended it: a
			// state that came home, a crossing home, a send that failed, a session reclaimed, a shutdown. A child left
			// simulating a player nobody owns is a second authority over the same inventory.
			// The release goes to a child that may already have stopped, and the record says which case this is: a
			// returned state lifts the freeze too, but a client can replay the transfer it was sent, and that must
			// still tell the child to stop.
			PlayerReleaseOnLift releases = new PlayerReleaseOnLift((playerId, sessionId) -> {
				var released = server.getPlayerList().getPlayer(playerId);
				if (released != null) ServerPlayNetworking.send(released, new PlayerRelease(sessionId, playerId));
			}, new PlayerReleaseOnLift.Asked() {
				@Override
				public boolean released(UUID playerId, UUID sessionId) {
					return playerStateTransfers != null && playerStateTransfers.released(playerId, sessionId);
				}

				@Override
				public void forget(UUID playerId) {
					if (playerStateTransfers != null) playerStateTransfers.forgetRelease(playerId);
				}
			});
			PlayerFreeze.server().onLifted(releases::lifted);
			playerStateReturns = new PlayerStateReturn(PlayerFreeze.server(),
				transfer -> playerStateTransfers != null && playerStateTransfers.wasSent(transfer));
			playerCrossings = ownership == null ? null
				: new PlayerBorderCrossingFeed();
			playerFreezes = ownership == null ? null
				: new PlayerBorderFreezes(PlayerFreeze.server(),
					playerBorders::crossing,
					playerStateTransfers);
			claimRounds = ownership == null || borders == null ? null
				: new ClaimRounds(ownership.ledger(), ownership.arbiter(), borders.topology());
			claimEligibility = claimRounds == null ? null
				: new ClaimEligibility(borders.topology(), ownership.ledger(), ownership.arbiter(),
					() -> lastClaimFacts);
			// A topology change merges or splits sets. The driver classifies the resulting units and holds the ones
			// that span owners, so a set is never split again while it is brought back under one owner. Off while
			// offloading is off, because nothing is offloaded then.
			consolidation = ownership == null || borders == null || !config.offloadEnabled() ? null
				: new ConsolidationDriver(ownership.ledger(), ownership.arbiter().maxSetChunks());
			if (consolidation != null) {
				var driver = consolidation;
				borders.topology().setSetChange((dimension, boundary, first, second) -> driver.boundaryChanged(
					borders.topology(), dimension, boundary, first, second, server.getTickCount()));

				// A classification the evidence refused asks for that boundary's bands to be read again. The capture
				// driver owns that queue, so the retry is routed through it rather than reading a band from here.
				driver.recapture(borders::recapture);
				// Ownership can move with nothing in the level changing, so a set can come to sit under two owners
				// with no connectivity change for the topology to report. The capture pass reports the chunk a commit
				// moved once its boundary has been read at the new generation, and the driver holds the set.
				borders.ownershipMoved((dimension, chunk) -> driver.ownershipMoved(borders.topology(), dimension,
					chunk, server.getTickCount()));
			}
			// A cross-owner piston move only exists while something is offloaded, so the verdict is only worth asking
			// then; the book stays empty exactly like the consolidation driver it feeds.
			PistonMoveDeferral.install(consolidation == null ? null : ownership.ledger());
			// A held piston move is re-triggered from the tick below; the book only exists where offloading does.
			if (consolidation == null) {
				PistonMoveDeferrals.clear();
			} else {
				// How long a held move may wait is the ledger's own handover offer timeout, so a deferral outlives
				// neither the offer it is waiting for nor the ledger's answer to it.
				PistonMoveDeferrals.install(ownership.ledger().offerTimeoutTicks());
			}
			// The preparation half of a hold: a source's observation becomes the ledger's receipt for that exact hold,
			// which is what beginConsolidation needs before any source can be asked to stop.
			consolidationPreparation = consolidation == null ? null : new ConsolidationPreparation(ownership.ledger());
			consolidationCoordinator = consolidation == null || cycleLanes == null ? null
				: new ConsolidationCoordinator(ownership.ledger(), consolidation, session -> {
					var lanes = cycleLanes;
					return lanes == null ? java.util.Optional.empty() : lanes.cycles(session.sessionId());
				});
			if (handBackIntake != null && consolidationCoordinator != null) {
				var attemptGroups = consolidationCoordinator;
				// The snapshot gate finds a consolidation attempt's own offer here, because the ledger's ordinary
				// live attempts are hand-backs only.
				handBackIntake.consolidation(attemptGroups::offerFor);
			}
			if (consolidation != null) {
				// A hold asks its sources for the observation they prepared, through the client that hosts each one.
				// The attempt's own offer and abort take the same route, and the driver's expiry is the coordinator's
				// to dispatch, because the ledger's cancellation work for a hold is retained there.
				ConsolidationDriver.Peers sourcePeers = (source, payload) -> {
					var lanes = ownershipSessions;
					if (lanes == null) return;
					for (var player : server.getPlayerList().getPlayers()) {
						if (source.sessionId().equals(lanes.session(player.getUUID()))) {
							ServerPlayNetworking.send(player, payload);
							return;
						}
					}
				};
				consolidation.peers(sourcePeers);
				var attemptGroups = consolidationCoordinator;
				if (attemptGroups != null) {
					attemptGroups.peers(sourcePeers::deliver);
					consolidation.expiry(attemptGroups::expire);
				}
			}
			claimRadiusChunks = config.redstoneClaimRadiusChunks();
			offloadEnabled = config.offloadEnabled();
			offloadLevel = config.offloadLevel();
			CoWorldLog.debug("[ownership] offload level={} away claims={}", offloadLevel.configName(),
				offloadLevel == OffloadLevel.MAXIMUM);
			modStateEvidence = tableEvidence(server);
			// Only a dedicated server has properties to carry; an integrated one carries nothing.
			carriedSettings = server instanceof DedicatedServer dedicated
				? ServerSettings.carried(dedicated.getProperties(),
					serverPropertiesFile(server.getServerDirectory()), config.subserverPropertyCarry())
				: java.util.Map.of();
			if (sessions != null) {
				snapshotSessions = new SnapshotSessions(server, sessions, this::declaredBeforeView);
				var snapshotMarks = new ServerChunkMarks();
				ServerChunkMarks.install(snapshotMarks);
				chunkCaptures = new ServerChunkCaptures(
					dimension -> server.getLevel(ResourceKey.create(Registries.DIMENSION, dimension)),
					new ServerChunkEntities(),
					new ServerChunkRandoms(new ServerChunkSeeds(RandomSource.create())), CanonicalReader.SNAPSHOT_LIMITS);
				chunkSnapshots = new ServerChunkSnapshotChain(server::getTickCount, chunkCaptures,
					ownershipOf(ownership == null ? null : ownership.ledger()), snapshotSessions, snapshotMarks,
					new ChunkSnapshotSender.Hashes() {
						@Override
						public boolean reuse(UUID session, ChunkHashComparer.ChunkKey chunk, byte[] canonical) {
							return settleDeclaredHash(session, chunk, canonical);
						}

						@Override
						public boolean reuseDigest(UUID session, ChunkHashComparer.ChunkKey chunk, byte[] digest) {
							return settleDeclaredDigest(session, chunk, digest);
						}
					});
				CoWorldLog.debug("[sync] chunk snapshot chain ready");
			}
			localDestination = ownership == null ? null
				: new LocalDestination(payload -> receiveHandover(OwnershipLedger.RealServer.INSTANCE, payload, server));
			handBackInstalls = localDestination == null ? null
				: new HandBackInstalls(localDestination, HandBackInstalls.Member.production(
						dimension -> server.getLevel(ResourceKey.create(Registries.DIMENSION, dimension)),
						new ServerChunkEntities()::entities), ownership.ledger().offerTimeoutTicks());
			var eligibility = claimEligibility;
			// The peer table routes a handover to the role it is addressed to, and the only role it looks up is a
			// sub-server session, so it is built with the spine that holds them. A server without one has no session
			// to look up: the child runs in the sub-server role and owns nothing, and building the table there
			// dereferenced a null session table inside the child's own starting hook, which killed it before its
			// first tick. The shadow verification already treats a missing peer table as "no destination to ask".
			handoverPeers = ownershipSessions == null ? null
				: new HandoverPeers<ServerPlayer>(ownershipSessions,
					id -> server.getPlayerList().getPlayer(id),
					payload -> receiveLocal(payload, server),
					ServerPlayNetworking::send);
			handovers = ownership == null ? null : new HandoverCoordinator(ownership.ledger(),
					eligibility == null ? offer -> false : eligibility, handoverPeers);
			if (handovers != null && eligibility != null) {
				// A round keeps each win's sample until its attempt ends, so a stop-time recheck answers for exactly the
				// attempts that are still live. The coordinator reports every end, committed or aborted.
				handovers.onEnd(eligibility::forget);
			}
			if (handovers != null && ownership != null) {
				handovers.handBackEligibility(new HandBackEligibility(ownership.ledger(), handBackFacts(server),
					HandBackEligibility.Reason.ROUTINE, config.vanillaPlayerHandoverReleaseDistance()));
				startShadowVerification(server, config, ownership.ledger());
			}
			localSource = handovers == null ? null
				: new gladiatorsarius.coworld.server.handover.LocalSource(
					payload -> receiveHandover(OwnershipLedger.RealServer.INSTANCE, payload, server),
					server::getTickCount,
					// The version the frontier this source last sent carries for the member, which is the version the
					// destination was actually sent and the only one its copy can be compared with. The snapshot
					// chain's own version store is not that number: it counts changes the relay never carried, and a
					// marker built from it refused a destination that had followed every cycle it was given. The chain
					// answers only when no relay has sent this unit anything yet, and a chain that is not up yet names
					// zero, which is the best a source without one can say.
					(unit, dimension, chunk) -> {
						var relays = sourceRelays;
						if (relays != null) {
							var sent = relays.versionSent(unit, dimension, chunk);
							if (sent.isPresent()) return sent.getAsLong();
						}
						return chunkSnapshots == null ? 0L
							: chunkSnapshots.versions()
								.boundary(new ChunkHashComparer.ChunkKey(dimension, chunk))
								.map(gladiatorsarius.coworld.server.sync.ServerChunkVersions.Boundary::version)
								.orElse(0L);
					});
			if (handovers != null && chunkSnapshots != null && chunkCaptures != null) {
				// The source's own deltas: a unit this server is handing to a child is carried to that child as cycles,
				// from the bytes its snapshot sent, so the child's copy holds the state a stop asks it to attest.
				var captures = chunkCaptures;
				var chain = chunkSnapshots;
				sourceRelays = new gladiatorsarius.coworld.server.deltasync.SourceCycleRelays(handovers,
					(dimension, chunk, completedTick) -> {
						// The capture names the tick the level has just completed, not the tick the caller asked for:
						// a capture is only valid at the tail it is taken at, and the relay runs a moment after the
						// chain computed its own completed tick, so a boundary built from the caller's number is one
						// the capture refuses with "not the supplied completed level tick".
						var level = server.getLevel(net.minecraft.resources.ResourceKey.create(
							net.minecraft.core.registries.Registries.DIMENSION, dimension));
						long tick = level == null ? completedTick : level.getGameTime();
						var captured = captures.capture(new ChunkHashComparer.ChunkKey(dimension, chunk),
							new ChunkSnapshotSender.Boundary(tick, 0L, 0L));
						return captured.bytes().orElse(null);
					},
					dimension -> server.getLevel(net.minecraft.resources.ResourceKey.create(
						net.minecraft.core.registries.Registries.DIMENSION, dimension)),
					CanonicalReader.SNAPSHOT_LIMITS,
					(session, dimension, chunk, completedTick) -> chain.resend(session, dimension, chunk));
				chain.onSeeded(sourceRelays::seeded);
				// A chunk the relay carries is fed to the destination tick by tick from the boundary its snapshot opened
				// at, so the chain does not send it again on its own timer. Left in, every preparing attempt re-captured
				// and re-sent its unit's chunk every twenty ticks, and each send moved the destination's readiness past
				// the relay's baseline until the final marker was refused as behind it.
				chain.carriedByRelay(sourceRelays::carries);
			}
			entityInstalls = ownership == null || ownershipSessions == null ? null : new EntityGroupInstalls();
			entityTransfers = entityInstalls == null ? null
				: new EntityTransferCoordinator(entityInstalls,
					new ServerEntityGroupDelivery(
						playerId -> server.getPlayerList().getPlayer(playerId), ownershipSessions,
						ServerPlayNetworking::send),
					(dimension, members) -> dropSourceCopies(server, dimension, members));
			// A group in flight holds its members out of the entity tick from this point on.
			if (entityInstalls != null) EntityTickHold.arm(entityInstalls);
			var requests = ownership == null ? null : new gladiatorsarius.coworld.server.handover.HandBackRequests();
			handBackRequests = requests;
			// The ping monitor samples on the network thread and can only record the session there; the tick drains it.
			PingMonitor.setHandBackRequest(requests == null ? null
				: (sessionId, rttMillis, ticksAbove) -> requests.request(sessionId));
			var chain = chunkSnapshots;
			if (ownership != null && chain != null) {
				cycleRelays = new ResultBroadcaster();
				cycleLanes = ServerCycleLanes.from(ownership.ledger(), handovers,
					new ServerChunkInstall(new LevelChunkSlots(dimension -> server.getLevel(LevelChunkSlots.key(dimension))),
						chain.versions()),
					config, server::getTickCount);
				ownership.ledger().onCommit(commit -> {
					cycleLanes.committed(commit);
					// The unit is the destination's now; the catch-up relay that carried it there has nothing left to say.
					var relays = sourceRelays;
					if (relays != null && commit.ownership().owner() instanceof OwnershipLedger.SubServer destination) {
						relays.retire(destination.sessionId(), commit.offer().unit());
					}
				});
				handovers.onAbort(offer -> {
					// An attempt that ends without a new owner leaves its unit with the source, so the relay that was
					// carrying the unit to that destination has nothing to carry it to. Left open, it kept ticking and
					// capturing for a destination that was never going to install, which is how one stalled chunk's cost
					// accumulated across attempts.
					var relays = sourceRelays;
					if (relays != null && offer.destination() instanceof OwnershipLedger.SubServer destination) {
						relays.retire(destination.sessionId(), offer.unit());
					}
				});
				handovers.onSnapshotRefused((reporter, refused) -> {
					// A destination dropped a snapshot and said so. Only a chunk this session was actually sent can be
					// re-sent on that word, and the sender spaces two reports for one chunk, so a child that repeats itself
					// costs one capture rather than one per report. Nothing here adopts a boundary: the snapshot that goes
					// out next is the server's own, and the relay that carries the chunk rebaselines from it.
					if (!(reporter instanceof OwnershipLedger.SubServer destination)) return;
					var snapshots = chunkSnapshots;
					if (snapshots == null) return;
					boolean reSent = snapshots.resendOnRefusal(destination.sessionId(), refused.dimension(), refused.chunk());
					// The reason is the whole value of the report to a reader: it is the child saying why it dropped the
					// snapshot, and whether the chunk goes again. Said at debug, once per report, because a child can
					// report the same refusal many times and the sender spaces what it acts on.
					CoWorldLog.debug("[sync] snapshot refused by the destination session={} chunk={},{} tick={} re_sent={}"
						+ " reason={}", destination.sessionId(), refused.chunk().x(), refused.chunk().z(),
						refused.completedTick(), reSent, refused.reason());
				});
				cycleLanes.relay(CoWorldServer::relayInstalled);
				inputLanes = new ServerInputLanes();
				inputPath = new ServerInputPath(
					CoWorldServer::committedOwner, inputLanes);
				pendingDrops = new PendingDrops();
				predictionReverts = new PredictionReverts();
				cycleLanes.inputs(inputLanes);
			}
			if (ownership != null) {
				CoWorldLog.debug("[ownership] spine ready max_set_chunks={} release_distance={} offer_timeout_ticks={}",
						config.redstoneTakeoverMaxChunks(), config.vanillaPlayerHandoverReleaseDistance(),
						config.handoverOfferTimeoutTicks());
			}
		});
		ServerLifecycleEvents.SERVER_STARTED.register(server -> ServerTickWatchdog.arm());
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			ServerTickWatchdog.disarm();
			// Nothing outlives this server's freeze: a player frozen at shutdown is a player whose file was never
			// written as the server last had them.
			PlayerFreeze.server().reclaim(PlayerFreeze.Reason.RECLAIMED);
			BandChangeTrigger.clear();
			PistonProposalHold.clear();
			PistonMoveDeferral.clear();
			PistonMoveDeferrals.clear();
			ServerChunkMarks.clear();
			offloaded = java.util.Set.of();
			offloadedVersion = -1;
			lastReconcileFailure.clear();
			var snapshots = chunkSnapshots;
			if (snapshots != null) snapshots.stop();
			chunkSnapshots = null;
			snapshotSessions = null;
			borders = null;
			consolidation = null;
			consolidationPreparation = null;
			consolidationCoordinator = null;
			ownership = null;
			ownershipSessions = null;
			handovers = null;
			handoverPeers = null;
			chunkCaptures = null;
			sourceRelays = null;
			shadows = null;
			PingMonitor.setHandBackRequest(null);
			if (handBackRequests != null) handBackRequests.clear();
			handBackRequests = null;
			if (handBacks != null) handBacks.clear();
			leaving.clear();
			reclaimRetries.clear();
			if (shadowRecovery != null) shadowRecovery.clear();
			shadowRecovery = null;
			handBacks = null;
			if (tpsWindows != null) tpsWindows.clear();
			tpsWindows = null;
			if (handBackIntake != null) handBackIntake.clear();
			handBackIntake = null;
			if (handBackInstalls != null) handBackInstalls.clear();
			handBackInstalls = null;
			if (localDestination != null) localDestination.clear();
			localDestination = null;
			localSource = null;
			if (entityTransfers != null) entityTransfers.clear();
			entityTransfers = null;
			EntityTickHold.clear();
			GroupedBoundary.clear();
			entityInstalls = null;
			claimRounds = null;
			claimEligibility = null;
			lastClaimFacts = null;
			cycleLanes = null;
			cycleRelays = null;
			inputLanes = null;
			inputPath = null;
			pendingDrops = null;
			playerBorders = null;
			playerCrossings = null;
			playerFreezes = null;
			rejoinHashes = null;
			predictionReverts = null;
			forwardPlayerInput = false;
			playerPositions = null;
			playerStateReturns = null;
			playerStateTransfers = null;
			modStateEvidence = ModStateEvidence.NONE;
			carriedSettings = java.util.Map.of();
			RedstoneRuleGate.stop();
		});
		// The watchdog brackets every tick, so a tick that never returns is reported with its own stack instead of
		// looking like a quiet server.
		ServerTickEvents.START_SERVER_TICK.register(server -> ServerTickWatchdog.tickStarted());
		ServerTickEvents.END_SERVER_TICK.register(server -> ServerTickWatchdog.tickEnded());
		if (SubServerAgent.isSubServerRole()) {
			SubServerAgent.start(config);
			return;
		}
		sessions = new SessionManager(config.maxSubServers());
		sync = new ServerSyncCoordinator();
		ServerPlayConnectionEvents.JOIN.register((listener, sender, server) -> {
			HandshakeHandler handler = new HandshakeHandler(config, sessions, listener,
				CoWorldCommon.releaseVersion(), ProtocolVersion.V1_SCHEMA_ID, ProtocolVersion.V1_SCHEMA_VERSION,
				modStateEvidence, carriedSettings);
			handler.start(server.getTickCount());
			HANDSHAKES.put(listener.player, handler);
		});
		ServerPlayConnectionEvents.DISCONNECT.register((listener, server) -> {
			// A player who leaves while frozen must not stay frozen: nobody is left to lift it, and the next join would
			// find a player this server had stopped publishing.
			PlayerFreeze.server().unfreeze(listener.player.getUUID(), PlayerFreeze.Reason.DISCONNECTED);
			var drops = pendingDrops;
			if (drops != null) drops.forgetPlayer(listener.player.getUUID());
			var bordersView = playerBorders;
			if (bordersView != null) bordersView.forget(listener.player.getUUID());
			// Their crossing history goes with them: the unit they last crossed from and the newest tick a child
			// published would otherwise decide the first crossing of their next session, which is a different one.
			var crossingsView = playerCrossings;
			if (crossingsView != null) crossingsView.forget(listener.player.getUUID());
			var positionsView = playerPositions;
			if (positionsView != null) positionsView.forget(listener.player.getUUID());
			// The movement trigger's last sample goes with them too: without this a rejoin at another chunk reads as a
			// crossing, so the join ranks two chunks as movement seeds ahead of the join trigger, and the trigger keeps
			// counting a player who left.
			movementClaims.forget(listener.player.getUUID());
			var reverts = predictionReverts;
			if (reverts != null) reverts.forgetPlayer(listener.player.getUUID());
			HandshakeHandler handler = HANDSHAKES.remove(listener.player);
			if (handler != null) {
				leaveChunkSnapshots(handler.activeSession());
				handler.disconnect();
			}
			var owned = ownershipSessions;
			if (owned != null) {
				var session = owned.unbind(listener.player.getUUID());
				var declared = rejoinHashes;
				if (session != null && declared != null) declared.forget(session.sessionId());
				var coordinator = handovers;
				if (session != null && coordinator != null) coordinator.abandon(session, listener.player.level().getGameTime());
				var lanes = cycleLanes;
				if (session != null && lanes != null) lanes.disconnect(session.sessionId());
				if (session != null) worldTransfers.forget(session.sessionId());
				// A session id is never reused, so its failure history ends with the connection.
				if (session != null) childFailures.forget(session.sessionId());
				// Its chunks are not the real server's again yet: the grace runs first, and the return happens on a
				// later tick, after the child has had its second to finish what it was simulating.
				var backs = handBacks;
				// A session whose client asked to leave already ran its grace and was returned, so its entry is
				// cleared here and the disconnect starts no second, empty one.
				if (session != null && leaving.remove(session.sessionId()) == null && backs != null) {
					backs.begin(session, server.getTickCount());
				}
			}
			sync.disconnect(listener.player);
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			long tick = server.getTickCount();
			sync.tick();
			HANDSHAKES.forEach((player, handler) -> {
				// The accept this session gets is decided here, so the peer facts it carries are read here: the tick
				// loop is the only path that produces one.
				HandshakeTick.Result probed = HandshakeTick.poll(handler, tick);
				if (probed != null) sendHandshakeResult(player, null, probed);
				HandshakeTick.Result expired = HandshakeTick.expired(handler);
				if (expired != null) sendHandshakeResult(player, null, expired);
			});
		});
		CoWorldLog.info("[sync] cache status receiver registered id={}", SyncPackets.SyncCacheStatus.ID);
		ServerPlayNetworking.registerGlobalReceiver(SyncPackets.SyncCacheStatus.TYPE,
			(payload, context) -> sync.onCacheStatus(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(SyncPackets.SyncWorldHave.TYPE,
			(payload, context) -> receiveWorldHave(context.player(), context.responseSender(), payload));
		ServerPlayNetworking.registerGlobalReceiver(SyncPackets.SyncAdmissionResult.TYPE,
			(payload, context) -> sync.onResult(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(CoWorldPackets.Hello.TYPE, (payload, context) -> {
			HandshakeHandler handler = HANDSHAKES.computeIfAbsent(context.player(),
				player -> new HandshakeHandler(config, sessions, player.connection,
					CoWorldCommon.releaseVersion(), ProtocolVersion.V1_SCHEMA_ID, ProtocolVersion.V1_SCHEMA_VERSION,
					modStateEvidence, carriedSettings));
			Object result = handler.receiveHello(payload);
			sendHandshakeResult(context.player(), context.responseSender(), HandshakeTick.of(handler, result));
		});
		ServerChunkEvents.CHUNK_LOAD.register((level, chunk, status) -> {
			var driver = borders;
			if (driver != null) {
				driver.observe(level.dimension().identifier().toString(), level.getMinY(), level.getHeight(),
					new Chunk(chunk.getPos().x(), chunk.getPos().z()));
			}
		});
		ServerChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> {
			var driver = borders;
			if (driver != null) {
				driver.retire(level.dimension().identifier().toString(),
					new Chunk(chunk.getPos().x(), chunk.getPos().z()));
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			tickChunkSnapshots();
			// A hand-back member is written at this tail, before anything else this tick publishes: the level is not in
			// the middle of its own tick here, which is the boundary the install requires.
			var installs = handBackInstalls;
			if (installs != null) installs.tick();
			// A selected shadow recovery installs the state it kept at the compared boundary here, where the level is
			// not in the middle of its own tick, and moves the ownership back once every member landed.
			var recoveries = shadowRecovery;
			var recoveryChain = chunkSnapshots;
			var recoverySpine = ownership;
			if (recoveries != null && recoveryChain != null && recoverySpine != null) {
				var recoveryVersions = recoveryChain.versions();
				recoveries.tick((attempt, dimension, member, completedTick, version, generation, state) ->
						installShadowMember(server, attempt, dimension, member, completedTick, version, generation, state),
					(dimension, member) -> nextShadowVersion(recoveryVersions, dimension, member),
					recoverySpine.ledger());
			}
			// The coordinator expires before the spine does, because it is the only holder of the attempts themselves:
			// ledger.expire retires an offer at both endpoints, and an attempt the spine expired first is one the
			// coordinator's own loop then finds nothing for - it keeps the attempt in `active` and the source never
			// gets its abort. Run on the old order, no offer timeout ever produced an abort at all.
			expireAttempts(server.getTickCount(), ownership, handovers);
			var verification = shadows;
			if (verification != null) verification.expire(server.getTickCount());
			var driver = borders;
			var holds = PistonProposalHold.installed();
			if (holds != null) {
				var borderDriver = borders;
				for (var released : holds.advance(server.getTickCount())) {
					// The hold refused this boundary and nothing in the level changed since, so marking it dirty is
					// not enough: the capture skips a side it already holds at the current revision. Both sides get a
					// new revision, which is what makes the released boundary resolve again.
					if (borderDriver != null) borderDriver.recapture(released.dimension(), released.boundary());
				}
			}
			var consolidations = consolidation;
			if (consolidations != null) consolidations.tick(server.getTickCount());
			var consolidationGroups = consolidationCoordinator;
			if (consolidationGroups != null) consolidationGroups.tick(server.getTickCount());
			retriggerDeferredPistons(server);
			if (driver != null) driver.tick(server);
			var lanes = cycleLanes;
			if (lanes != null) closeTimedOutSessions(lanes.tick(server.getTickCount()));
			retryFailureReclaims(server.getTickCount());
			resendUnacknowledgedInputs(server.getTickCount());
			revertGivenUpPredictions(server);
			var drops = pendingDrops;
			if (drops != null) drops.expire(server.getTickCount());
			returnDisconnected(server, server.getTickCount());
			startRequestedHandBacks(server.getTickCount());
			guardSubServerTps(server.getTickCount());
			rankClaims(server, server.getTickCount());
			tickPlayerBorders(server, server.getTickCount());
			tickEntityTransfers(server);
		});
		ServerPlayNetworking.registerGlobalReceiver(HandoverPackets.Ready.TYPE,
			(payload, context) -> receiveHandover(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(HandoverPackets.FinalMarker.TYPE,
			(payload, context) -> receiveHandover(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(HandoverPackets.Installed.TYPE,
			(payload, context) -> receiveHandover(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(HandoverPackets.AbortApplied.TYPE,
			(payload, context) -> receiveHandover(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(HandoverPackets.InstallRefused.TYPE,
			(payload, context) -> receiveHandover(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(HandoverShadowPackets.ShadowHashReport.TYPE,
			(payload, context) -> receiveShadowReport(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(CoWorldPackets.SubServerFailed.TYPE,
			(payload, context) -> receiveChildFailure(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(CoWorldPackets.SubServerState.TYPE,
			(payload, context) -> receiveSubServerState(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(CoWorldPackets.Leaving.TYPE,
			(payload, context) -> receiveLeaving(context.player()));
		ServerPlayNetworking.registerGlobalReceiver(SnapshotPackets.Snapshot.TYPE,
			(payload, context) -> receiveHandBackSnapshot(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(SnapshotPackets.SnapshotPart.TYPE,
			(payload, context) -> receiveHandBackPart(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(GroupPackets.GroupInstalled.TYPE, (payload, context) -> {
			var coordinator = entityTransfers;
			var owned = ownershipSessions;
			if (coordinator == null || owned == null) return;
			var owner = owned.owner(context.player().getUUID());
			// Only a session owns chunks, so a report from a player with no accepted session cannot end a hold.
			if (!(owner instanceof OwnershipLedger.SubServer)) return;
			boolean applied = payload.installed()
				? coordinator.installed(payload.attemptId(), payload.dimension(), payload.lead(), payload.generation(),
					payload.completedTick(), owner)
				: coordinator.failed(payload.attemptId(), payload.dimension(), payload.lead(), payload.generation(),
					payload.completedTick(), serverTick, owner);
			if (!applied) {
				CoWorldLog.debug("[entity] install report refused lead={} attempt={} installed={}",
					payload.lead(), payload.attemptId(), payload.installed());
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(CyclePackets.Cycle.TYPE,
			(payload, context) -> receiveCycle(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(ConsolidationPackets.Prepared.TYPE,
			(payload, context) -> {
				var player = context.player();
				context.server().execute(() -> receiveConsolidationPrepared(player, payload));
			});
		ServerPlayNetworking.registerGlobalReceiver(ConsolidationPackets.Attempt.TYPE,
			(payload, context) -> {
				var player = context.player();
				context.server().execute(() -> receiveConsolidationAttempt(player, payload));
			});
		ServerPlayNetworking.registerGlobalReceiver(InputPackets.Watermark.TYPE,
			(payload, context) -> receiveWatermark(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(RejoinPackets.ChunkHashes.TYPE,
			(payload, context) -> receiveDeclaredHashes(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(
			PlayerStatePackets.Transfer.TYPE, (transfer, context) -> {
				var sender = context.player();
				context.server().execute(() -> {
					var returns = playerStateReturns;
					if (returns == null) return;
					if (!transfer.playerId().equals(sender.getUUID())) {
						CoWorldLog.debug("[playerborder] returned state for another player dropped player={} from={}",
							transfer.playerId(), sender.getUUID());
						return;
					}
					java.util.Optional<gladiatorsarius.coworld.server.playerborder.PlayerStateReturn.Outcome> outcome;
					try {
						outcome = returns.returned(transfer, playerId -> {
							var player = context.server().getPlayerList().getPlayer(playerId);
							return player == null ? java.util.Optional.empty()
								: java.util.Optional.of(new ServerPlayerTarget(player));
						});
					} catch (RuntimeException unreadable) {
						// Reading the target's own state to roll back to, or the install itself, can throw. The freeze
						// stays and the deadline recovers the player; a throw here would come out of a packet handler.
						CoWorldLog.debug("[playerborder] returned state could not be applied player={} why={}",
							transfer.playerId(), unreadable.getMessage());
						return;
					}
					outcome.ifPresent(result -> {
						CoWorldLog.debug("[playerborder] returned state player={} result={} unfrozen={}",
							transfer.playerId(), result.result().name().toLowerCase(java.util.Locale.ROOT),
							result.unfrozen());
						// The release is not sent here: every freeze that ends is lifted through the freeze table, and
						// the table's listener sends the release. One path for one fact, whichever way the freeze
						// ended.
						if (result.unfrozen()) {
							// The freeze is over, so the record of what was sent for it has done its job. Left behind,
							// it is one entry per player per session for as long as the server runs, and a later
							// session's return would be checked against a chain nobody is on.
							var transfers = playerStateTransfers;
							if (transfers != null) transfers.forget(transfer.playerId());
							// The install record belongs to the freeze that just ended, for the same reason: a player
							// who crosses into the same child again is stamped with the same destination generation,
							// so a record kept from this freeze would refuse the next one's return as stale.
							var stateReturns = playerStateReturns;
							if (stateReturns != null) stateReturns.forget(transfer.playerId());
						}
					});
				});
			});
		ServerPlayNetworking.registerGlobalReceiver(
			PlayerPosition.TYPE, (position, context) -> {
				var player = context.player();
				context.server().execute(() -> {
					var relay = playerPositions;
					if (relay == null) return;
					if (!position.playerId().equals(player.getUUID())) {
						CoWorldLog.debug("[playerborder] position for another player dropped player={} from={}",
							position.playerId(), player.getUUID());
						return;
					}
					var applier = new PlayerPositionApplier(
						new ServerPlayerPositionTarget(player),
						positionCorrectionThreshold);
					var result = relay.accept(position, applier);
					if (result != PlayerPositionRelay.Result.APPLIED) {
						CoWorldLog.debug("[playerborder] position dropped player={} reason={}", player.getUUID(),
							result.name().toLowerCase(java.util.Locale.ROOT));
					}
				});
			});
		ServerPlayNetworking.registerGlobalReceiver(SimulationDistanceUpdate.TYPE, (payload, context) -> {
			HandshakeHandler handler = HANDSHAKES.get(context.player());
			if (handler != null) handler.receiveSimulationDistance(payload);
		});
	}

	/**
	 * Age every session whose connection ended and, once its grace is over, take back what it still owned. The
	 * coordinator first stops retrying aborts a dead source can never confirm, the ledger then retires the fences
	 * those attempts hold, and the reclaim returns the chunks to the real server at a generation newer than the
	 * session's own, on the frontier the real server already installed.
	 */
	private static void returnDisconnected(MinecraftServer server, long tick) {
		var backs = handBacks;
		var spine = ownership;
		if (backs == null || spine == null) return;
		var ledger = spine.ledger();
		for (var returned : backs.tick(tick, ledger::ownedChunks)) {
			var session = returned.session();
			var coordinator = handovers;
			if (coordinator != null) coordinator.abandon(session, tick);
			var retired = ledger.abandonSource(session);
			var reclaimed = ledger.reclaim(session);
			backs.end(session);
			CoWorldLog.debug("[disconnect] hand-back session={} owned={} retired_attempts={} reclaimed={} kept={} tick={}",
				session.sessionId(), returned.units().size(), retired.size(), reclaimed.reclaimed().size(),
				reclaimed.kept().size(), tick);
			// A client that asked to leave before its connection ended may close now: this session's return is done.
			// The entry stays until that connection ends, so the disconnect that follows runs no second, empty grace.
			var leavingPlayer = leaving.get(session.sessionId());
			if (leavingPlayer != null) replyLeft(server, session, leavingPlayer);
		}
	}

	/**
	 * A client is logging out and asks for its chunks back before it closes anything. Only that player's own accepted
	 * session can start this: the session comes from the binding behind the connection that sent the message, never from
	 * the message, and a player without one is dropped. The grace runs as it does for a disconnect, started here while
	 * the connection is still there, and the answer {@code left} follows once this session's return is done.
	 */
	private static void receiveLeaving(ServerPlayer player) {
		var owned = ownershipSessions;
		var backs = handBacks;
		if (owned == null || backs == null) return;
		var sessionId = owned.session(player.getUUID());
		if (sessionId == null) return;
		leaving.put(sessionId, player);
		backs.begin(new OwnershipLedger.SubServer(sessionId), serverTick);
		CoWorldLog.debug("[disconnect] leaving session={} player={}", sessionId, player.getUUID());
	}

	/**
	 * Tell a client that this session's return is done, so the bounded wait on its side can end. The answer goes to
	 * the connection that asked and no other: a player who left and came back is a different connection with a
	 * different session, and that child is not this answer's to tear down.
	 */
	private static void replyLeft(MinecraftServer server, OwnershipLedger.SubServer session, ServerPlayer asking) {
		var player = server.getPlayerList().getPlayer(asking.getUUID());
		if (player != asking) return;
		var owned = ownershipSessions;
		if (owned == null || !session.sessionId().equals(owned.session(asking.getUUID()))) return;
		ServerPlayNetworking.send(player, new CoWorldPackets.Left());
		CoWorldLog.debug("[disconnect] left sent player={} session={}", player.getUUID(), session.sessionId());
	}

	/**
	 * Start the hand-backs the ping monitor and the TPS guard asked for. Both raise their request off the tick path and
	 * only record a session there; every reservation, offer and ownership change happens here, on the serialized thread.
	 */
	private static void startRequestedHandBacks(long tick) {
		var requests = handBackRequests;
		var spine = ownership;
		var coordinator = handovers;
		if (requests == null || spine == null || coordinator == null) return;
		gladiatorsarius.coworld.server.handover.RequestedHandBacks.start(spine.ledger(), coordinator,
			CoWorldServer::unitOf, requests, tick, HAND_BACK_ATTEMPTS_PER_TICK);
	}

	/**
	 * The whole unit a chunk was committed under, which is the unit a hand-back has to return: null when the ledger
	 * has never committed that chunk under one.
	 *
	 * <p>The committed unit, not the live topology: a component the topology cannot resolve would otherwise count as a
	 * unit of its own and hand a partial redstone set back, a dimension the topology does not track would never hand
	 * anything back at all, and a set that merged or split since the commit would hand back members the session does
	 * not own.
	 */
	private static gladiatorsarius.coworld.common.types.TransferUnit unitOf(Identifier dimension, ChunkPos chunk) {
		var spine = ownership;
		if (spine == null) return null;
		return spine.ledger().unitAt(dimension, chunk).orElse(null);
	}

	/**
	 * Measure every owning session's sub-server TPS over its own window and apply the reduction a failed window
	 * earns. A reduction lowers the radius the session may claim next, so a child that cannot keep up offloads
	 * less without any transfer: the chunks it already owns keep their owner. A session the window left with no
	 * reach at all cannot claim anything next, so it is recorded on the hand-back queue, which the tick drains.
	 */
	private static void guardSubServerTps(long tick) {
		var windows = tpsWindows;
		var lanes = cycleLanes;
		var live = sessions;
		var spine = ownership;
		if (windows == null || lanes == null || live == null || spine == null) return;
		var closed = windows.tick(tick, System.nanoTime(), lanes.sessions(), lanes::installedTick);
		for (var window : closed) {
			var session = live.session(window.sessionId());
			if (session == null) continue;
			session.applyReduction(window.reduction());
			CoWorldLog.debug("[tps] window session={} completed_ticks={} elapsed_ms={} reduction={} radius={} failed={}",
				window.sessionId(), window.completedTicks(), window.elapsedNanos() / 1_000_000L, window.reduction(),
				session.requestedRadius(), window.failed());
		}
		var requests = handBackRequests;
		if (requests == null) return;
		// A session the guard has taken all reach from cannot claim, so the units it owns go back: recorded on the same
		// queue the ping trigger uses, and started by the same drain with the same per-tick bound.
		int exhausted = gladiatorsarius.coworld.server.handover.ZeroReachHandBacks.record(spine.ledger(), live, closed,
			requests);
		if (exhausted > 0) {
			CoWorldLog.debug("[tps] reach exhausted sessions={} queued for the next hand-back drain", exhausted);
		}
	}

	/**
	 * Whether this tick ranks a round. The cadence is the whole condition: completeness is decided per unit by the
	 * round itself, which holds back only the components that touch a seam still queued for capture. Waiting for the
	 * whole capture queue to drain instead stopped the round for good on a server a player was moving on, because a
	 * tracked world has thousands of boundaries and the driver reads four a tick, so the queue never emptied and no
	 * unit was ever offered.
	 */
	static boolean claimRoundDue(long tick) {
		return tick % CLAIM_ROUND_INTERVAL_TICKS == 0;
	}

	/**
	 * One tick of the player authority view over every standing player. The real server is what ticks players, so a
	 * player's authority is read from the committed ledger at its own chunk and the tick that produced its position is
	 * completed here; a crossing hands its transfer ticket to the coordinator as owed state rather than moving anybody.
	 */
	private static void tickPlayerBorders(MinecraftServer server, long tick) {
		var view = playerBorders;
		if (view == null) return;
		var players = server.getPlayerList().getPlayers();
		var standing = new java.util.ArrayList<PlayerBorderCoordinator.Standing>(players.size());
		for (var player : players) {
			standing.add(new PlayerBorderCoordinator.Standing(player.getUUID(),
				player.level().dimension().identifier(), player.getX(), player.getZ()));
		}
		view.tick(tick, standing);
		var crossings = playerCrossings;
		var freezes = playerFreezes;
		var spine = ownership;
		if (crossings == null || freezes == null || spine == null) return;
		// Nothing to hand on while freezing is off, so the whole loop costs one boolean read in that case.
		if (!PlayerFreeze.server().enabled()) return;
		var ids = new java.util.ArrayList<java.util.UUID>(standing.size());
		for (var state : standing) ids.add(state.playerId());
		crossings.tick(ids,
			PlayerBorderCrossingFeed.crossingsOf(view),
			PlayerBorderMoves.unitsOf(spine.ledger()), freezes);
	}

	/**
	 * The destination installed a group, so the source's copies of its members are no longer authoritative and leave the
	 * level. This is the other half of the no-duplicate rule: the hold stopped them ticking, and this takes them away
	 * once the answer says the destination has them.
	 *
	 * @return the members that actually left, which is what the authority may move for
	 */
	private static Set<UUID> dropSourceCopies(MinecraftServer server, Identifier dimension, Set<UUID> members) {
		var level = server.getLevel(ResourceKey.create(Registries.DIMENSION, dimension));
		if (level == null) return Set.of();
		var removed = ServerEntityGroupSlots.discard(level, members);
		CoWorldLog.debug("[entity] source copies dropped dimension={} removed={} requested={}", dimension,
			removed.size(), members.size());
		return removed;
	}

	/**
	 * One declaration of the chunks a session already holds. The session comes from the connection, so a message cannot
	 * name somebody else's, and what it declares is only ever compared: it is bounded by the message and by the
	 * exchange, and it can change nothing but whether one capture is sent.
	 */
	private static void receiveDeclaredHashes(ServerPlayer player, RejoinPackets.ChunkHashes hashes) {
		var exchange = rejoinHashes;
		var owned = ownershipSessions;
		var server = player.level().getServer();
		if (exchange == null || owned == null || server == null) return;
		var session = owned.session(player.getUUID());
		if (session == null) return;
		int kept = exchange.accept(session, hashes, server.getTickCount());
		CoWorldLog.debug("[rejoin] declared hashes session={} dimension={} declared={} kept={}", session,
			hashes.dimension(), hashes.entries().size(), kept);
		// A declaration can arrive after the chunks it names have already been streamed, and the send path is the only
		// other place a declared hash is compared: those chunks would never be settled, and the client would wait out
		// its whole window for a verdict that cannot come (run 52931967167: `declared=14 kept=14` on this line and no
		// ChunkAnswers at all). Each declared chunk is settled from the digest this server sent for it, with no capture
		// taken; a chunk that turns out to be replaced is left to the plan, which offers it on its own schedule. The
		// authoritative-owner rule is the chain's own: a chunk a sub-server owns is never confirmed from this server's
		// copy.
		var chain = chunkSnapshots;
		if (chain == null) return;
		for (var entry : hashes.entries()) {
			chain.settleDeclared(session, hashes.dimension(), new net.minecraft.world.level.ChunkPos(entry.x(), entry.z()));
		}
	}

	/** The declaration's verdict from the digest this server sent for the chunk, with no capture taken. */
	private static boolean settleDeclaredDigest(UUID session, ChunkHashComparer.ChunkKey chunk, byte[] digest) {
		var exchange = rejoinHashes;
		var spine = ownership;
		var view = snapshotSessions;
		if (exchange == null || spine == null || view == null) return false;
		boolean authoritative = spine.ledger().ownership(chunk.dimension(), chunk.position()).owner()
			== OwnershipLedger.RealServer.INSTANCE;
		var decision = exchange.settle(session, chunk.dimension(), chunk.position(), digest, authoritative);
		if (decision.isEmpty()) return false;
		boolean reuse = decision.get() == RejoinPackets.Decision.REUSE;
		ServerPlayer player = view.player(session);
		if (player == null) return reuse;
		var answers = new RejoinPackets.ChunkAnswers(session, chunk.dimension(),
			List.of(new RejoinPackets.Answer(chunk.position().x(), chunk.position().z(), decision.get())));
		long bytes = RejoinPackets.accountedBytes(answers);
		var coordinator = sync;
		if (coordinator == null || !coordinator.chargeRelay(player, (int) Math.min(Integer.MAX_VALUE, bytes))) {
			CoWorldLog.debug("[rejoin] answer not sent session={} chunk={},{} reason=budget", session,
				chunk.position().x(), chunk.position().z());
			return reuse;
		}
		ServerPlayNetworking.send(player, answers);
		CoWorldLog.debug("[rejoin] answered session={} chunk={},{} decision={} bytes={}", session,
			chunk.position().x(), chunk.position().z(), decision.get(), bytes);
		return reuse;
	}

	/**
	 * Whether this session already holds the capture the snapshot chain is about to send, which is docs/rejoin.md's
	 * "a matching hash confirms that snapshot/version without resending its payload".
	 *
	 * <p>The capture is hashed here, once, and either skipped or sent: no second capture is taken for a comparison. A
	 * chunk a sub-server owns is never confirmed from this server's copy, because that owner holds its authoritative
	 * completed state and a digest here may lag behind it.
	 *
	 * <p>The digest is the comparison digest, not the format-1 one: the canonical carries the level's own sub-tick
	 * counter, which advances with the level and belongs to no chunk, so the format-1 digest of an unchanged chunk
	 * differs between two captures of it and no cross-session comparison could ever match (run 52950796741). The
	 * canonical value itself keeps the real counter for the install that restores it.
	 */
	private static boolean settleDeclaredHash(UUID session, ChunkHashComparer.ChunkKey chunk, byte[] canonical) {
		var exchange = rejoinHashes;
		var spine = ownership;
		var view = snapshotSessions;
		if (exchange == null || spine == null || view == null) return false;
		boolean authoritative = spine.ledger().ownership(chunk.dimension(), chunk.position()).owner()
			== OwnershipLedger.RealServer.INSTANCE;
		var decision = exchange.settle(session, chunk.dimension(), chunk.position(),
			CanonicalChunkHasher.comparison(canonical), authoritative);
		if (decision.isEmpty()) return false;
		boolean reuse = decision.get() == RejoinPackets.Decision.REUSE;
		if (!reuse && CoWorldLog.isDebugEnabled()) {
			// A replacement says only that the two values differ. This names the members of the capture the session's
			// own per-member line can be read against, so a rejoin that replaced a chunk it could have kept is a
			// comparison to read rather than a guess about what the server did in the meantime.
			CoWorldLog.debug("[rejoin] differs chunk={},{} members={}", chunk.position().x(), chunk.position().z(),
				CanonicalMemberDigests.line(canonical));
		}
		ServerPlayer player = view.player(session);
		if (player == null) return reuse;
		var answers = new RejoinPackets.ChunkAnswers(session, chunk.dimension(),
			List.of(new RejoinPackets.Answer(chunk.position().x(), chunk.position().z(), decision.get())));
		long bytes = RejoinPackets.accountedBytes(answers);
		var coordinator = sync;
		if (coordinator == null || !coordinator.chargeRelay(player, (int) Math.min(Integer.MAX_VALUE, bytes))) {
			// The decision stands for the send; a client that cannot be told learns the chunk's state from the
			// snapshot it receives, and a reused chunk needs no message to stay as it is.
			CoWorldLog.debug("[rejoin] answer not sent session={} chunk={},{} reason=budget", session,
				chunk.position().x(), chunk.position().z());
			return reuse;
		}
		ServerPlayNetworking.send(player, answers);
		CoWorldLog.debug("[rejoin] answered session={} chunk={},{} decision={} bytes={}", session,
			chunk.position().x(), chunk.position().z(), decision.get(), bytes);
		return reuse;
	}

	/** A dimension key the ledger may be asked about, or null when this server has no such level. */
	private static Identifier knownDimension(MinecraftServer server, String key) {
		var dimension = Identifier.tryParse(key);
		if (dimension == null) return null;
		return server.getLevel(ResourceKey.create(Registries.DIMENSION, dimension)) == null ? null : dimension;
	}

	/** Where every standing player is this tick, for the movement trigger. */
	private static java.util.List<MovementClaims.Standing> movementStanding(MinecraftServer server) {
		var players = server.getPlayerList().getPlayers();
		var standing = new java.util.ArrayList<MovementClaims.Standing>(players.size());
		for (var player : players) {
			standing.add(MovementClaims.standing(player));
		}
		return standing;
	}

	/** Drops the evidence a round kept for wins that were never adopted, so only live attempts stay remembered. */
	private static void forgetUnadopted(ClaimEligibility eligibility, List<ClaimRounds.Won> wins) {
		for (var win : wins) eligibility.forget(win.offer().id());
	}

	/**
	 * Ranks one claim round over everything this server captured this tick. It reserves only: no offer is sent,
	 * no phase advances and no chunk changes hands, so a server that never adopts a won offer is unaffected by
	 * this running. Completeness is decided per unit inside the round: a component that touches a boundary still
	 * queued for capture is held back, and every other component is ranked on the topology the capture has settled.
	 */
	private static void rankClaims(MinecraftServer server, long tick) {
		var rounds = claimRounds;
		var driver = borders;
		var sessions = ownershipSessions;
		if (rounds == null || driver == null || sessions == null) {
			return;
		}
		// The movement trigger of handover.md: a crossing is ranked on the tick it happens, not on the next cadence
		// tick, and the direction of travel is ranked before the chunks behind the player. Sampling is one small
		// record per standing player; everything below stays behind the gate.
		boolean due = claimRoundDue(tick);
		var moved = movementClaims.entered(movementStanding(server));
		if (!due && moved.isEmpty()) {
			return;
		}
		var standing = new java.util.ArrayList<LiveClaimFacts.Standing>();
		for (var player : server.getPlayerList().getPlayers()) {
			var level = player.level();
			standing.add(new LiveClaimFacts.Standing() {
				@Override
				public java.util.UUID playerId() {
					return player.getUUID();
				}

				@Override
				public net.minecraft.resources.Identifier dimension() {
					return level.dimension().identifier();
				}

				@Override
				public double x() {
					return player.getX();
				}

				@Override
				public double z() {
					return player.getZ();
				}

				@Override
				public boolean modded() {
					return sessions.session(player.getUUID()) != null;
				}
			});
		}
		var facts = new LiveClaimFacts(standing, sessions, sync == null ? SessionReadiness.NONE : sync,
			LiveClaimFacts.effective(CoWorldServer.sessions, claimRadiusChunks), CoWorldServer::childRunning,
			offloadLevel, PingMonitor::atOrBelowCap);
		lastClaimFacts = facts;
		var candidates = facts.candidates();
		if (candidates.isEmpty()) {
			// A round with no candidate can offer nothing, and sampling the seeds is not free: every seed costs one
			// palette probe per section of its chunk, and a tracked world seeds thousands. The line still says the
			// round ran and had no destination, because a chain that never offers has to be able to tell that from a
			// round that had one and lost it.
			if (due) {
				CoWorldLog.debug("[ownership] claim round tick={} candidates=0", tick);
			}
			return;
		}
		var eligibility = claimEligibility;
		var coordinator = handovers;
		// The seeds are the whole sample this tick's capture settled, and the round holds back every component that
		// touches a seam the capture has not visited yet, so the caller can attest the sample as complete.
		boolean complete = true;
		var topology = driver.topology();
		int seeds = 0;
		int offers = 0;
		for (var dimensionId : topology.dimensions()) {
			var dimension = net.minecraft.resources.Identifier.parse(dimensionId);
			var dimensionSeeds = MovementClaims.priority(
				rounds.seeds(dimension), moved.stream()
					.filter(seed -> seed.dimension().equals(dimension)).toList());
			// A member whose mods nobody declared pins to the real server, so it is never ranked for a move. The
			// answer is one palette probe per section plus one per declared mod, never a walk of the chunk.
			var level = server.getLevel(ResourceKey.create(Registries.DIMENSION, dimension));
			if (level != null) {
				dimensionSeeds = dimensionSeeds.stream()
					.filter(seed -> ChunkStateMods.answer(level, seed.member(), stateDomains).transferable())
					.toList();
			}
			if (dimensionSeeds.isEmpty()) {
				continue;
			}
			seeds += dimensionSeeds.size();
			var wins = rounds.round(tick, complete, dimensionSeeds, facts).orElse(List.of());
			offers += wins.size();
			if (eligibility == null || coordinator == null) {
				continue;
			}
			eligibility.remember(wins);
			if (!offloadEnabled) {
				// Nothing is adopted, so no attempt will ever end and report these wins: drop them here rather than
				// keeping evidence for attempts that never start.
				forgetUnadopted(eligibility, wins);
				continue;
			}
			for (var win : wins) {
				if (!eligibleAfterFailure(win.offer(), tick) || !eligibility.stillEligible(win.offer())) {
					decline(win.offer(), tick);
					continue;
				}
				// An offer this destination cannot be snapshotted for before its timeout is one it refuses, and its
				// reservation holds a chunk nobody can claim until then: offer it once the destination has room.
				if (coordinator.inFlight(win.offer().destination()) >= MAX_PREPARING_PER_DESTINATION) {
					decline(win.offer(), tick);
					continue;
				}
				if (coordinator.adopt(win.offer(), tick).isEmpty()) {
					decline(win.offer(), tick);
					continue;
				}
				CoWorldLog.debug("[ownership] claim adopted offer={} unit={}", win.offer().id(),
					win.offer().unit());
			}
		}
		if (seeds > 0) {
			// A round that reserves nothing has to say where it lost it: how many units it sampled, how many it
			// could not (an unresolved component, a member without a revision, a dimension with no graph), how many
			// candidates its readiness answered for, and whether the reservation itself was refused.
			var measured = rounds.measure();
			var phase = sync == null ? "none" : sync.phaseOf(candidates.getFirst().sessionId());
			CoWorldLog.debug("[ownership] claim round tick={} seeds={} offers={} complete={} units={} no_graph={}"
					+ " unresolved={} pending={} ready={} largest={} radius={} refused={}"
					+ " phase={} components={} unresolved_owned={}",
				tick, seeds, offers, complete, measured.units(), measured.noGraph(), measured.unresolved(),
				measured.pending(), measured.readyCandidates(),
				measured.largest(), candidates.getFirst().radius(), measured.refused(),
				phase, measured.components(), measured.unresolvedOwned());
		}
	}

	/** How many units one destination may be preparing at once, which bounds how far its snapshot plan can fall behind. */
	private static final int MAX_PREPARING_PER_DESTINATION = 4;

	/**
	 * Hand a reservation this round will not start back to the ledger. An offer that is created and never started
	 * holds its chunks out of every later round until it times out, so a round that declines one has to release it.
	 */
	private static void decline(OwnershipLedger.Offer offer, long tick) {
		var spine = ownership;
		if (offer == null || spine == null) return;
		// A declined win never becomes an attempt, so nothing will ask this rule about it again: dropping it here is
		// what keeps the rule's evidence bounded by the attempts that are still live.
		var eligibility = claimEligibility;
		if (eligibility != null) eligibility.forget(offer.id());
		spine.ledger().abort(offer).ifPresent(released -> CoWorldLog.debug(
			"[ownership] claim declined offer={} unit={} tick={}", offer.id(), offer.unit(), tick));
	}

	/**
	 * The live facts a hand-back's stop-time rule reads: the old owner's player chunk, and whether an unmodded player
	 * stands in a member. Both are sampled when the stop is decided, never cached across ticks.
	 */
	private static HandBackEligibility.Facts handBackFacts(MinecraftServer server) {
		var owned = ownershipSessions;
		return new HandBackEligibility.Facts() {
			@Override
			public ChunkPos ownerChunk(UUID sessionId, Identifier dimension) {
				var playerId = owned == null ? null : owned.player(sessionId);
				var player = playerId == null ? null : server.getPlayerList().getPlayer(playerId);
				return player == null || !player.level().dimension().identifier().equals(dimension) ? null
					: player.chunkPosition();
			}

			@Override
			public boolean unmoddedPlayerAt(Identifier dimension, ChunkPos chunk) {
				for (var player : server.getPlayerList().getPlayers()) {
					if (!player.level().dimension().identifier().equals(dimension)) continue;
					if (owned != null && owned.session(player.getUUID()) != null) continue;
					if (player.chunkPosition().equals(chunk)) return true;
				}
				return false;
			}
		};
	}

	/**
	 * One handover payload the real server received as a role rather than as the coordinator. The destination's own
	 * copies of the offer and the final marker are the local destination's to hold; everything else is the
	 * coordinator's, exactly as a remote role's message is.
	 */
	private static void receiveLocal(CustomPacketPayload payload, MinecraftServer server) {
		routeLocal(payload, localDestination, CoWorldServer::forgetHandBack, CoWorldServer::stoppedHandBack,
			handOver -> {
				// The stop the coordinator sent to this server as the source comes back here; the source answers it
				// with the final marker the destination attests against.
				var source = localSource;
				if (source != null && source.accept(handOver)) return;
				receiveHandover(OwnershipLedger.RealServer.INSTANCE, handOver, server);
			});
	}

	/**
	 * Expire this tick's attempts in the order that lets the coordinator see them: it is the only holder of the attempts
	 * themselves, so it expires first and the spine's own tick then finds nothing left to retire. The other order
	 * retires the offers in the ledger and leaves every attempt in the coordinator's {@code active} map, where no abort
	 * is dispatched and a stopped source is never told to resume - which is what happened to every offer timeout on
	 * main until this order was fixed.
	 */
	static void expireAttempts(long now,
			gladiatorsarius.coworld.server.ownership.OwnershipSpine spine,
			gladiatorsarius.coworld.server.handover.HandoverCoordinator coordinator) {
		if (coordinator != null) coordinator.expire(now);
		if (spine != null) spine.tick(now);
	}

	/**
	 * The order one locally received payload is handled in, with every effect passed in so it can be driven without a
	 * server.
	 *
	 * <p>The destination is asked first, because what a payload means depends on what it just did: a final marker is
	 * only held once the destination has taken it, so the seam can only be told of the stop tick after that. The
	 * attempt's own ending is then acted on whether or not the destination still held the attempt - the installation
	 * attestation drops it before the commit reaches the real server, so a forget gated on the destination's answer
	 * would leave the seam's installed members and the buffer's bytes behind for good - and everything the destination
	 * did not consume is the coordinator's, exactly as a remote role's message is.
	 *
	 * @return whether the destination consumed the payload, so the coordinator must not see it
	 */
	static boolean routeLocal(CustomPacketPayload payload, LocalDestination destination,
			java.util.function.LongConsumer forget, java.util.function.LongConsumer stopped,
			java.util.function.Consumer<CustomPacketPayload> coordinator) {
		boolean consumed = destination != null && destination.accept(payload);
		if (payload instanceof HandoverPackets.Commit commit) forget.accept(commit.attemptId());
		else if (payload instanceof HandoverPackets.Abort abort) forget.accept(abort.attemptId());
		else if (payload instanceof HandoverPackets.FinalMarker marker) stopped.accept(marker.attemptId());
		if (consumed) return true;
		coordinator.accept(payload);
		return false;
	}

	/**
	 * The attempt's marker is held, so a member that already landed at the tick it names is the installation. The seam
	 * settles exactly that attempt and nothing else, which is why it is told here rather than asking every tail.
	 */
	private static void stoppedHandBack(long attemptId) {
		var installs = handBackInstalls;
		if (installs != null) installs.stopped(attemptId);
	}

	/** Drop the seam's and the buffer's members for an attempt that committed or aborted. */
	private static void forgetHandBack(long attemptId) {
		var installs = handBackInstalls;
		if (installs != null) installs.forget(attemptId);
		var intake = handBackIntake;
		if (intake != null) intake.assembly().forget(attemptId);
	}

	/**
	 * Asks every held piston whose interval is up again, through the game's own neighbour path, so the move is
	 * resolved and classified from scratch before it can run. A move the rule still refuses is held again from the
	 * mixin's own call, and one it now allows simply happens.
	 */
	private static void retriggerDeferredPistons(MinecraftServer server) {
		if (PistonMoveDeferrals.empty()) return;
		var spine = ownership;
		if (spine == null) return;
		var ledger = spine.ledger();
		// A level no session owns a chunk in has no handover left to wait for, so a hold there would outlive the
		// ownership it was made under; those holds end here rather than waiting for a reconcile that no longer runs.
		// The levels are read once per commit rather than once per tick, as the entity transfers read them: the
		// committed map keeps every chunk it has ever handed over, and only a commit can change a level's answer.
		long version = ledger.commits();
		if (version != offloadedVersion) {
			offloaded = ledger.offloadedDimensions();
			offloadedVersion = version;
		}
		PistonMoveDeferrals.releaseDimensionsNotIn(
			offloaded.stream().map(Identifier::toString).collect(java.util.stream.Collectors.toSet()));
		long now = server.getTickCount();
		for (var level : server.getAllLevels()) {
			var dimension = level.dimension().identifier();
			for (var position : PistonMoveDeferrals.due(dimension.toString(), now)) {
				if (!level.isLoaded(position)) continue;
				var state = level.getBlockState(position);
				if (!(state.getBlock() instanceof PistonBaseBlock)) continue;
				// Only a chunk this server still owns may be moved from here: after a handover inside the deferral
				// window the chunk belongs to a session, and a move this server applied there would be a move in a
				// chunk it does not tick.
				if (ledger.ownership(dimension, new ChunkPos(position.getX() >> 4, position.getZ() >> 4)).owner()
						!= RealServer.INSTANCE) {
					continue;
				}
				// The piston is notified at its own position: a notification of the six faces would reach its
				// neighbours and never the piston itself, which is the cell that has to resolve the move again. The
				// source side is left unnamed because the move is asked again on its own account, not because a
				// particular neighbour changed.
				level.neighborChanged(position, state.getBlock(), null);
			}
		}
	}

	/**
	 * One inbound handover message, attributed to the owner that holds the session behind this connection. A
	 * connection without an accepted session has no owner here, so its message is dropped rather than attributed
	 * to the real server.
	 */
	private static void receiveHandover(OwnershipLedger.Owner reporter, CustomPacketPayload payload,
										MinecraftServer server) {
		// A consolidation attempt rides the same link as a handover, but its attempt id is this server's own and the
		// handover book has no offer for it, so the frame is answered here before it can be dropped as unknown.
		var consolidations = consolidationCoordinator;
		if (consolidations != null && payload instanceof HandoverPackets.FinalMarker marker
				&& reporter instanceof OwnershipLedger.SubServer source && consolidations.handles(marker.attemptId())) {
			consolidations.received(source, marker, server.getTickCount());
			return;
		}
		var coordinator = handovers;
		if (coordinator != null) coordinator.receive(reporter, payload, server.getTickCount());
	}

	private static void receiveHandover(ServerPlayer player, CustomPacketPayload payload) {
		var owned = ownershipSessions;
		var server = player.level().getServer();
		if (owned == null || server == null) {
			// A handover message from a connection this server keeps no ownership book for is dropped, and until this
			// line existed the drop was silent: the destination's chain waits for the answer the message would have
			// earned, with nothing in either log saying the message arrived.
			CoWorldLog.info("[handover] dropped payload={} reason={}", payload.getClass().getSimpleName(),
				"this server keeps no ownership book");
			return;
		}
		var session = owned.session(player.getUUID());
		if (session == null) {
			CoWorldLog.info("[handover] dropped payload={} reason={}", payload.getClass().getSimpleName(),
				"the player has no accepted session");
			return;
		}
		CoWorldLog.info("[handover] received payload={} session={}", payload.getClass().getSimpleName(), session);
		receiveHandover(new OwnershipLedger.SubServer(session), payload, server);
	}

	/**
	 * Build the optional shadow verification and hang it on the coordinator's commits. Off is the default: with
	 * {@code handover_verification_ticks} at 0 nothing is built, no capture is taken and no message is sent.
	 */
	private static void startShadowVerification(MinecraftServer server, CoWorldConfig config, OwnershipLedger ledger) {
		if (config.handoverVerificationTicks() <= 0 || chunkCaptures == null || handovers == null) return;
		// Detection only: a mismatch is reported, and the recovery that would install the former owner's state at the
		// compared tick waits for its own install seam (docs/handover.md, optional verification).
		var digests = new ShadowDigests(ledger, chunkCaptures);
		shadows = new HandoverShadowVerification(config.handoverVerificationTicks(), digests, digests);
		shadowRecovery = new HandoverShadowRecovery();
		handovers.onCommit(commit -> shadowCommitted(commit, server.getTickCount()));
	}

	/**
	 * Start a shadow for a commit whose state this server held, and ask the new owner for its digests before the commit
	 * itself reaches it.
	 *
	 * <p>Only a unit the real server sourced has a baseline here: for a hand-back or a sub-to-sub transfer the former
	 * owner holds the authoritative state, so the real server has nothing of its own to compare the destination with
	 * and starts no shadow rather than comparing two states it cannot vouch for.
	 */
	private static void shadowCommitted(OwnershipLedger.Commit commit, long tick) {
		var verification = shadows;
		var peers = handoverPeers;
		if (verification == null || peers == null) return;
		if (!OwnershipLedger.RealServer.INSTANCE.equals(commit.offer().source())) return;
		if (!(commit.ownership().owner() instanceof OwnershipLedger.SubServer)) return;
		var shadow = verification.committed(commit, tick).orElse(null);
		if (shadow == null) return;
		var peer = peers.apply(shadow.newOwner());
		if (peer == null) {
			verification.drop(shadow.attemptId());
			return;
		}
		peer.deliver(new HandoverShadowPackets.ShadowHashRequest(shadow.attemptId(), shadow.unit(),
			shadow.boundary()));
	}

	/**
	 * One shadow report from the connection that holds a session. The session comes from the connection, never from the
	 * payload, and the shadow itself refuses a report from any role but the owner it names.
	 */
	private static void receiveShadowReport(ServerPlayer player, HandoverShadowPackets.ShadowHashReport report) {
		var verification = shadows;
		var owned = ownershipSessions;
		var server = player.level().getServer();
		if (verification == null || owned == null || server == null) return;
		var session = owned.session(player.getUUID());
		if (session == null) return;
		// The shadow is read before the comparison: a report ends it, and a mismatch needs the state it kept.
		var shadow = verification.shadow(report.attemptId()).orElse(null);
		var verdict = verification.report(report.attemptId(), new OwnershipLedger.SubServer(session),
			report.digests(), server.getTickCount());
		if (verdict != HandoverShadowVerification.Verdict.DETECTED || shadow == null) return;
		recoverShadow(shadow);
	}

	/**
	 * A shadow disagreed: select its recovery, which tells the owner its generation is revoked and keeps the state the
	 * real server held at the compared boundary for the install the next tail runs. A mismatch whose shadow kept no
	 * complete state is reported and nothing moves.
	 */
	private static void recoverShadow(HandoverShadowVerification.Shadow shadow) {
		var recovery = shadowRecovery;
		var spine = ownership;
		if (recovery == null || spine == null) return;
		long generation = 0;
		for (var member : shadow.unit().chunks()) {
			generation = spine.ledger().ownership(shadow.unit().dimension(), member).generation();
			break;
		}
		recovery.selected(shadow, generation, (owner, message) -> {
			var peers = handoverPeers;
			var peer = peers == null ? null : peers.apply(owner);
			if (peer == null) return;
			peer.deliver(message);
		});
	}

	/** One member of a selected recovery, written into the real server's own copy at the boundary it commits. */
	private static boolean installShadowMember(MinecraftServer server, long attemptId, Identifier dimension,
			ChunkPos member, long completedTick, long version, long generation, byte[] state) {
		if (server == null || state == null) return false;
		var level = server.getLevel(ResourceKey.create(Registries.DIMENSION, dimension));
		if (level == null) return false;
		var assembled = new HandBackSnapshotAssembly.Assembled(attemptId, dimension, member, completedTick, version,
			generation, state);
		var result = HandBackMemberInstall.install(level, assembled, CanonicalReader.SNAPSHOT_LIMITS,
			new ServerChunkEntities().entities(level, member));
		CoWorldLog.debug("[handover] shadow recovery member attempt={} chunk={},{},{} outcome={} reason={}",
			attemptId, dimension, member.x(), member.z(), result.outcome(), result.reason());
		return result.installed();
	}

	/** The version one recovered member is installed at: newer than any version it published before the recovery. */
	private static long nextShadowVersion(ServerChunkVersions versions, Identifier dimension, ChunkPos member) {
		var key = new ChunkHashComparer.ChunkKey(dimension, member);
		return versions.boundary(key).map(boundary -> boundary.version() + 1).orElse(1L);
	}

	/**
	 * One source's prepared observation for a live consolidation hold. The hold is found by the chunks the observation
	 * names, the destination's side of the receipt is this session's own installed scope, and the answer is the receipt
	 * for exactly that observation. A hold that is not live, a session that owns nothing and a scope that is not there
	 * all answer nothing: preparation is evidence, and evidence that cannot be built is not sent.
	 */
	private static void receiveConsolidationPrepared(ServerPlayer player, ConsolidationPackets.Prepared prepared) {
		var driver = consolidation;
		var lanes = cycleLanes;
		var owned = ownershipSessions;
		var preparation = consolidationPreparation;
		var server = player.level().getServer();
		if (driver == null || lanes == null || owned == null || preparation == null || server == null) return;
		var session = owned.session(player.getUUID());
		if (session == null) return;
		var histories = prepared.histories();
		var chunks = new java.util.HashSet<ChunkPos>();
		for (var history : histories) chunks.addAll(history.versions().keySet());
		var hold = driver.live(histories.getFirst().dimension(), chunks);
		if (hold == null) {
			CoWorldLog.debug("[redstone] consolidation prepared without a live hold session={} chunks={}", session,
				chunks.size());
			return;
		}
		var applied = lanes.installedScope(session);
		var receipt = applied.isEmpty() ? java.util.Optional.<ConsolidationPackets.Applied>empty()
			: preparation.record(hold, new OwnershipLedger.SubServer(session), prepared, applied.get(),
				server.getTickCount());
		if (receipt.isEmpty()) {
			CoWorldLog.debug("[redstone] consolidation prepared refused session={} chunks={} histories={}", session,
				chunks.size(), histories.size());
			return;
		}
		ServerPlayNetworking.send(player, receipt.get());
		CoWorldLog.debug("[redstone] consolidation prepared recorded session={} chunks={} histories={}", session,
			chunks.size(), histories.size());
	}

	/**
	 * One source's answer about the consolidation attempt its offer named: whether this child holds it, or has let it
	 * go. The session comes from the connection that sent it, so a child cannot answer for another, and a connection
	 * without an accepted session has no endpoint to answer for.
	 */
	private static void receiveConsolidationAttempt(ServerPlayer player, ConsolidationPackets.Attempt answer) {
		var groups = consolidationCoordinator;
		var owned = ownershipSessions;
		var server = player.level().getServer();
		if (groups == null || owned == null || server == null) return;
		var session = owned.session(player.getUUID());
		if (session == null) return;
		groups.received(new OwnershipLedger.SubServer(session), answer, server.getTickCount());
	}

	/**
	 * One completed cycle the owner's child reported. The session comes from the connection that sent it, so a message
	 * cannot name somebody else's session, and a connection without an accepted session has no lane and is dropped.
	 * Admission and installation both run on this thread, serialized with ownership commits and recovery.
	 */
	private static void receiveCycle(ServerPlayer player, CyclePackets.Cycle cycle) {
		var lanes = cycleLanes;
		var owned = ownershipSessions;
		var server = player.level().getServer();
		if (lanes == null || owned == null || server == null) return;
		var session = owned.session(player.getUUID());
		if (session == null) return;
		var received = lanes.receive(session, cycle, server.getTickCount());
		if (received.isEmpty()) {
			CoWorldLog.debug("[deltasync] cycle without a committed unit session={} sequence={}",
				session, cycle.sequence());
			return;
		}
		var lane = received.get();
		if (lane.install() == CycleInstaller.Outcome.INSTALLED) {
			var drops = pendingDrops;
			if (drops != null) dropConfirmed(drops, cycle, server);
		}
		CoWorldLog.debug("[deltasync] cycle session={} sequence={} admission={} install={} refused={}",
			session, cycle.sequence(), lane.admission().admission(), lane.install(), lane.refusal());
	}

	/**
	 * One write a player action caused. When the server forwards player actions and a child owns the chunk, the write
	 * leaves as that owner's sequenced input and the real server does not apply it; the caller cancels its own write
	 * on a true answer. A state that is not one plain block write, a chunk nobody owns, a route that does not exist
	 * and a server that was not configured to forward all answer false, so the real server keeps its own behaviour
	 * rather than dropping a player's action.
	 */
	public static boolean forwardPlayerAction(net.minecraft.resources.Identifier dimension,
			net.minecraft.core.BlockPos position, net.minecraft.world.level.block.state.BlockState previous,
			net.minecraft.world.level.block.state.BlockState state) {
		var path = inputPath;
		if (!forwardPlayerInput || path == null) return false;
		PlainSlotState carried;
		try {
			carried = PlainSlotState.of(state);
		} catch (IllegalArgumentException notOneWrite) {
			return false;
		}
		var chunk = new ChunkHashComparer.ChunkKey(dimension,
			new net.minecraft.world.level.ChunkPos(position.getX() >> 4, position.getZ() >> 4));
		var owner = committedOwner(chunk);
		if (owner.isEmpty()) return false;
		var forwarding = path.action(dimension, position,
			PlayerInputAction.cause(dimension, position, carried.id()), PlayerInputAction.player(),
			new InputPackets.BlockUpdate(position.getX(), position.getY(), position.getZ(), carried.id()));
		if (forwarding.decision() != ServerInputForwarding.Decision.FORWARDED) {
			CoWorldLog.debug("[deltasync] player action not forwarded chunk={},{} decision={}", chunk.position().x(),
				chunk.position().z(), forwarding.decision());
			return false;
		}
		// The write is only given up when the delivery actually left: a refused budget or a session with no player
		// would otherwise consume the action and produce nothing, which is an item lost for good.
		if (!forwardInput(owner.get().ownerSession(), forwarding)) return false;
		// A break removes a block the real server never removed, so vanilla never produced its drop here. The drop is
		// owed once the owner's cycle confirms the removal, and this is where that debt is recorded.
		var drops = pendingDrops;
		if (drops != null && state.isAir()) {
			try {
				drops.broke(PlayerInputAction.player(), dimension, position,
					PlainSlotState.of(previous), currentTick());
			} catch (IllegalArgumentException notOneWrite) {
				return true;
			}
		}
		return true;
	}

	/** The server's own tick, kept by the tick hook, which is the clock everything on this path ages by. */
	private static long currentTick() {
		return serverTick;
	}

	/**
	 * The chunk's committed owner as the input path asks for it: the real server's own routing, and nothing when no
	 * child owns the chunk or the real server holds it itself.
	 */
	private static java.util.Optional<InputScope<
			ChunkHashComparer.ChunkKey>> committedOwner(
			ChunkHashComparer.ChunkKey chunk) {
		var test = inputOwnersForTest;
		if (test != null) return test.apply(chunk);
		var spine = ownership;
		if (spine == null) return java.util.Optional.empty();
		var committed = spine.ledger().ownership(chunk.dimension(), chunk.position());
		if (!(committed.owner() instanceof OwnershipLedger.SubServer owner)) return java.util.Optional.empty();
		return java.util.Optional.of(new InputScope<>(chunk,
			owner.sessionId(), committed.generation()));
	}

	/**
	 * One acknowledgement from an owner: the last input sequence it applied on one target. The session comes from the
	 * connection, and a session can only acknowledge its own route. The acknowledged floor is what its next completed
	 * cycle has to carry, so a cycle that falls behind it is refused rather than installed.
	 */
	private static void receiveWatermark(ServerPlayer player, InputPackets.Watermark watermark) {
		var path = inputPath;
		var owned = ownershipSessions;
		if (path == null || owned == null) return;
		var session = owned.session(player.getUUID());
		if (session == null) return;
		boolean acknowledged = path.acknowledge(session, watermark);
		CoWorldLog.debug("[deltasync] watermark session={} chunk={},{},{} sequence={} accepted={}", session,
			watermark.scope().x(), watermark.scope().z(), watermark.scope().generation(),
			watermark.lastAppliedSequence(), acknowledged);
	}

	/**
	 * Corrects the predictions this server has stopped trying to deliver: every position whose action will never be
	 * confirmed gets the real server's own state there, as a vanilla block update, because the action was never
	 * applied here. The queue is drained a few per tick, and what the cap defers stays queued for the next tick
	 * rather than being dropped, so a large give-up is a slower correction and not a lost one. The give-up hand-off is
	 * taken for every player each tick, and a correction whose player is no longer on this server is dropped rather
	 * than held for a client that never comes back; a correction for a level the player has left or a position whose
	 * chunk this server does not hold is dropped the same way, rather than loading the chunk to answer it.
	 */
	private static void revertGivenUpPredictions(MinecraftServer server) {
		var path = inputPath;
		var reverts = predictionReverts;
		if (path == null || reverts == null) {
			return;
		}
		for (var givenUpByPlayer : path.takeGivenUp().values()) {
			for (var givenUp : givenUpByPlayer) {
				if (!reverts.revert(givenUp.actor(), givenUp.dimension(), givenUp.position())) {
					CoWorldLog.warn("[deltasync] prediction correction queued out player={} position={}",
						givenUp.actor(), givenUp.position());
				}
			}
		}
		// The player to correct is the one that made the prediction, which is not the session the action was forwarded
		// to: the owner session is the child simulating the chunk, and it is the acting player's client that holds the
		// state the real server never applied. So the drain walks the players that have a correction rather than the
		// sessions with a route, or a correction for another player's prediction would never be sent.
		for (var playerId : reverts.players()) {
			var player = server.getPlayerList().getPlayer(playerId);
			if (player == null) {
				// A player who left owes nothing: the correction is dropped rather than held for a client that never
				// comes back, which is what docs/delta-sync.md says the give-up hand-off does for a session with no
				// client left.
				reverts.forgetPlayer(playerId);
				continue;
			}
			for (var revert : reverts.drain(playerId, PredictionReverts.MAX_PER_TICK)) {
				var level = player.level();
				if (!level.dimension().identifier().equals(revert.dimension())) {
					continue;
				}
				var chunk = level.getChunkSource().getChunkNow(revert.position().getX() >> 4,
					revert.position().getZ() >> 4);
				if (chunk == null) {
					continue;
				}
				player.connection.send(new ClientboundBlockUpdatePacket(
					revert.position(), chunk.getBlockState(revert.position())));
				CoWorldLog.debug("[deltasync] prediction reverted player={} dimension={} position={}",
					player.getUUID(), revert.dimension(), revert.position());
			}
		}
	}

	/**
	 * Send again what an owner has not acknowledged. A delivery lost on the way leaves its sequence unacknowledged, and
	 * retention still holds the action with the sequence and cause it was given, so this resends the same action rather
	 * than a new one; the owner's deduplication turns the repeat into one application. Each message pays the receiving
	 * session's budget like any other bulk frame, and a session that cannot afford one waits for a later tick.
	 */
	private static void resendUnacknowledgedInputs(long tick) {
		serverTick = tick;
		var path = inputPath;
		var view = snapshotSessions;
		if (path == null || view == null) return;
		path.tick(serverTick);
		for (var session : path.sessions()) {
			for (var delivery : path.replay(session)) {
				var player = view.player(session);
				if (player == null) break;
				long bytes = InputPackets.accountedBytes(delivery);
				var sync = CoWorldServer.sync;
				if (sync == null || !sync.chargeRelay(player, (int) Math.min(Integer.MAX_VALUE, bytes))) break;
				ServerPlayNetworking.send(player, delivery);
				CoWorldLog.debug("[deltasync] input resent session={} chunk={},{} sequence={} bytes={}", session,
					delivery.scope().x(), delivery.scope().z(), delivery.sequence(), bytes);
			}
		}
	}

	/**
	 * Whether the producing session predicted a write at any position this cycle changed, which is what makes the
	 * authoritative answer worth sending back to it.
	 */
	private static boolean predictedAny(UUID producer, CyclePackets.Cycle cycle) {
		var path = inputPath;
		if (path == null) return false;
		for (var change : cycle.records().values()) {
			var payload = ResidentChangeRecord.decode(change.encoded()).orElse(null);
			if (payload == null) continue;
			if (!(change.target() instanceof CompletedCycles.Chunk chunk)) continue;
			for (var slot : payload.slots()) {
				if (path.predicted(producer, net.minecraft.resources.Identifier.parse(chunk.dimension()),
					slot.position())) return true;
			}
		}
		return false;
	}

	/**
	 * The breaks an installed cycle confirmed. A record that now holds air is a block the owner removed, so the drop
	 * the real server owes for it is produced here, from the state the owner confirmed rather than from a copy this
	 * server no longer maintains. A cycle that removed nothing, or one whose payload does not decode, owes nothing.
	 */
	private static void dropConfirmed(PendingDrops drops,
			CyclePackets.Cycle cycle, net.minecraft.server.MinecraftServer server) {
		for (var change : cycle.records().values()) {
			var payload = ResidentChangeRecord.decode(change.encoded()).orElse(null);
			if (payload == null) continue;
			var removed = new java.util.HashSet<net.minecraft.core.BlockPos>();
			for (var slot : payload.slots()) {
				if (slot.to().id().equals("minecraft:air")) removed.add(slot.position());
			}
			if (removed.isEmpty()) continue;
			if (!(change.target() instanceof CompletedCycles.Chunk chunk)) continue;
			var dimension = net.minecraft.resources.Identifier.parse(chunk.dimension());
			var confirmed = drops.confirmed(dimension, new net.minecraft.world.level.ChunkPos(chunk.x(), chunk.z()),
				java.util.Set.copyOf(removed));
			for (var broken : confirmed) {
				drop(broken, server);
			}
		}
	}

	/** Produce the one drop the player is owed for a break the owner confirmed. */
	private static void drop(PendingDrops.Broken broken,
			net.minecraft.server.MinecraftServer server) {
		var level = server.getLevel(net.minecraft.resources.ResourceKey.create(
			net.minecraft.core.registries.Registries.DIMENSION, broken.dimension()));
		var player = server.getPlayerList().getPlayer(broken.player());
		if (level == null || player == null) return;
		net.minecraft.world.level.block.state.BlockState state;
		try {
			state = broken.state().parse(level.registryAccess().lookupOrThrow(
				net.minecraft.core.registries.Registries.BLOCK));
		} catch (IllegalArgumentException unknown) {
			return;
		}
		net.minecraft.world.level.block.Block.dropResources(state, level, broken.position(), null, player,
			player.getMainHandItem());
		CoWorldLog.debug("[deltasync] input drop confirmed player={} pos={},{},{}", broken.player(),
			broken.position().getX(), broken.position().getY(), broken.position().getZ());
	}

	/**
	 * One action the real server decided to forward, sent to its chunk's owner as the sequenced delivery. The session
	 * that owns the chunk is the only recipient, and the message pays that session's transfer budget like any other
	 * bulk frame, so an owner that cannot afford it does not get the action this tick. A decision that forwards nothing
	 * sends nothing.
	 */
	private static boolean forwardInput(UUID owner,
			ServerInputForwarding.Forwarding forwarding) {
		if (forwarding.decision() != ServerInputForwarding.Decision.FORWARDED) {
			return false;
		}
		var test = inputOwnerPlayerForTest;
		var view = snapshotSessions;
		var player = test != null ? test.apply(owner) : (view == null ? null : view.player(owner));
		if (player == null) return false;
		var delivery = InputRelay.delivery(forwarding.frame().orElseThrow());
		long bytes = InputPackets.accountedBytes(delivery);
		var sync = CoWorldServer.sync;
		// A player a game test installed has no session and so no transfer budget: charging it would refuse the action
		// before it could be sent, which is a property of the fixture rather than of the path.
		if (test == null
				&& (sync == null || !sync.chargeRelay(player, (int) Math.min(Integer.MAX_VALUE, bytes)))) {
			CoWorldLog.debug("[deltasync] input not sent session={} bytes={} reason=budget", owner, bytes);
			return false;
		}
		ServerPlayNetworking.send(player, delivery);
		CoWorldLog.debug("[deltasync] input forwarded session={} chunk={},{} sequence={} bytes={}", owner,
			delivery.scope().x(), delivery.scope().z(), delivery.sequence(), bytes);
		return true;
	}

	/**
	 * One cycle the real server installed, relayed to the other sessions whose view holds a chunk it changed. The
	 * producer is never sent its own result, a session is never sent a version it already received, and the message
	 * pays the receiving session's transfer budget: a relay is bulk data, so a session that cannot afford it simply
	 * does not get it this tick. The whole envelope travels, because a cycle is one message; a receiver applies only
	 * the records for chunks it holds.
	 */
	private static void relayInstalled(UUID producer, CyclePackets.Cycle cycle, CompletedCycles.Header header) {
		var broadcaster = cycleRelays;
		var view = snapshotSessions;
		if (broadcaster == null || view == null) return;
		var subscribers = new java.util.ArrayList<ResultBroadcaster.Subscriber>();
		for (UUID session : view.sessions()) {
			// The producer is normally excluded: it already has what its own child produced. A player's forwarded
			// action is the exception, because that client drew the write itself and has never been told the answer.
			if (session.equals(producer) && !predictedAny(producer, cycle)) continue;
			var player = view.player(session);
			if (player == null) continue;
			var dimension = player.level().dimension().identifier().toString();
			var center = player.chunkPosition();
			int radius = view.viewDistance(session);
			var chunks = new java.util.HashSet<CompletedCycles.Chunk>();
			for (int dx = -radius; dx <= radius; dx++) {
				for (int dz = -radius; dz <= radius; dz++) {
					chunks.add(new CompletedCycles.Chunk(dimension, center.x() + dx, center.z() + dz));
				}
			}
			subscribers.add(new ResultBroadcaster.Subscriber(session, chunks));
		}
		var plan = broadcaster.plan(header, cycle.records(), producer, subscribers);
		long bytes = CyclePackets.accountedBytes(cycle);
		for (UUID session : plan.deliveries().keySet()) {
			var player = view.player(session);
			if (player == null) continue;
			var sync = CoWorldServer.sync;
			if (sync == null || !sync.chargeRelay(player, (int) Math.min(Integer.MAX_VALUE, bytes))) {
				CoWorldLog.debug("[deltasync] relay not sent session={} bytes={} reason=budget", session, bytes);
				continue;
			}
			ServerPlayNetworking.send(player, cycle);
			CoWorldLog.debug("[deltasync] relay session={} chunks={} bytes={}", session,
				plan.deliveries().get(session).size(), bytes);
		}
	}

	/**
	 * Whether a child failure still holds this offer's destination back. A session whose child reported a failure is
	 * not offered work again until its cooldown passes, because the report does not name the chunk that failed and
	 * the same chunk would otherwise be reclaimed and offered again in a loop.
	 */
	private static boolean eligibleAfterFailure(OwnershipLedger.Offer offer, long tick) {
		if (!(offer.destination() instanceof OwnershipLedger.SubServer destination)) return true;
		if (childFailures.allows(destination.sessionId(), tick)) return true;
		CoWorldLog.debug("[ownership] offer held back by a child failure offer={} session={} failures={} unit={}",
			offer.id(), destination.sessionId(), childFailures.failures(destination.sessionId()), offer.unit());
		return false;
	}

	/**
	 * A client's child reported a sub-server-only failure. The session comes from the connection that sent it, so a
	 * message cannot name somebody else's session, and a connection without an accepted session is dropped. The
	 * session's in-flight attempts are abandoned first, because a member a live attempt still fences is not
	 * reclaimed, and only then does the ledger take its chunks back for the real server. The session is unbound
	 * last, so a later handover message from this connection finds no session instead of a dead one.
	 */
	private static void receiveChildFailure(ServerPlayer player, CoWorldPackets.SubServerFailed failure) {
		childFailed(player, failure.reason());
	}

	/**
	 * The report path itself, without the packet: a child's sub-server-only failure, attributed to the session bound to
	 * this player's connection and never to an id the message names, answered by reclaiming that session's chunks at
	 * once instead of waiting out the heartbeat timeout. The packet receiver is the only production caller; a game test
	 * drives it directly because the alternative - a real child that fails on purpose - would have to crash a whole
	 * Minecraft process inside the test run.
	 *
	 * @return what the reclaim took back and what a live attempt still fenced, or null when there is nothing to reclaim
	 */
	public static OwnershipLedger.Reclaimed childFailed(ServerPlayer player, int reason) {
		var owned = ownershipSessions;
		var ledger = ownership;
		var server = player.level().getServer();
		if (owned == null || ledger == null || server == null) return null;
		var session = owned.session(player.getUUID());
		if (session == null) return null;
		var gone = new OwnershipLedger.SubServer(session);
		var reclaimed = reclaimFailed(gone, server.getTickCount());
		if (!reclaimed.kept().isEmpty()) reclaimRetries.retry(reclaimed);
		owned.unbind(player.getUUID());
		// The child that simulated this player is the one that failed, so nothing is left to lift a freeze on them: a
		// player left frozen would keep standing at the last position the child relayed, and no lane owns it any more.
		PlayerFreeze.server().unfreeze(player.getUUID(), PlayerFreeze.Reason.CHILD_GONE);
		// The lane belongs to an owner that owns nothing now. Left in place it would keep ageing a session that can no
		// longer publish a cycle, and its input routing would outlive the ownership it was opened for.
		var lanes = cycleLanes;
		if (lanes != null) lanes.disconnect(session);
		var transfers = worldTransfers;
		if (transfers != null) transfers.forget(session);
		long until = childFailures.recordFailure(session, server.getTickCount());
		CoWorldLog.debug("[disconnect] child failed session={} reason={} reclaimed={} kept={}",
			session, reason, reclaimed.reclaimed().size(), reclaimed.kept().size());
		CoWorldLog.debug("[disconnect] offers held back session={} failures={} until={}", session,
			childFailures.failures(session), until);
		return reclaimed;
	}

	/**
	 * The spine the running server owns chunks through, and the session bindings beside it: a game test drives a real
	 * commit through them so the report has something to reclaim.
	 */
	public static OwnershipSpine ownershipSpineForTest() {
		return ownership;
	}

	/** The running server's session bindings, for the same reason. */
	public static OwnershipSessions sessionBindingsForTest() {
		return ownershipSessions;
	}

	/**
	 * A session whose completed-cycle lane timed out owns nothing any more: the lane abandoned its attempts and the
	 * ledger took its chunks back at a generation newer than the session's own, on the frontier the real server had
	 * already installed. The session itself is closed here as well, because this timer is the one path that decides an
	 * owner is gone while its connection may still be up: the player is unbound, so a later message from that
	 * connection finds no session instead of a dead one, and everything this server kept for it is forgotten. The
	 * connection is left alone, because a timeout says the owner stopped publishing, not that the client closed.
	 *
	 * <p>A member the timeout's own reclaim kept is fenced by an attempt whose source is still alive, so it goes to the
	 * same retry list a reported child failure uses: the fence is released by that source's abort confirmation or by
	 * the attempt's offer timeout, and the member comes home in the tick after.
	 */
	private static void closeTimedOutSessions(List<OwnershipLedger.Reclaimed> timedOut) {
		if (timedOut.isEmpty()) return;
		var owned = ownershipSessions;
		for (var reclaimed : timedOut) {
			var sessionId = reclaimed.gone().sessionId();
			var playerId = owned == null ? null : owned.player(sessionId);
			if (playerId != null) owned.unbind(playerId);
			// The child that published this player stopped publishing, so nothing lifts a freeze on them.
			PlayerFreeze.server().unfreezeSession(sessionId, PlayerFreeze.Reason.CHILD_GONE);
			var declared = rejoinHashes;
			if (declared != null) declared.forget(sessionId);
			var transfers = worldTransfers;
			if (transfers != null) transfers.forget(sessionId);
			leaving.remove(sessionId);
			if (!reclaimed.kept().isEmpty()) reclaimRetries.retry(reclaimed);
			CoWorldLog.info("[disconnect] timed-out session closed session={} player={} reclaimed={} kept={}",
				sessionId, playerId, reclaimed.reclaimed().size(), reclaimed.kept().size());
		}
	}

	/**
	 * Take a failed session's chunks back. The abandon comes first, because a member a live attempt fences is never
	 * reclaimed; a member that is still fenced after that is reported back by the ledger, and the caller decides
	 * whether it is retried.
	 */
	private static OwnershipLedger.Reclaimed reclaimFailed(OwnershipLedger.SubServer gone, long tick) {
		var coordinator = handovers;
		if (coordinator != null) coordinator.abandon(gone, tick);
		return ownership.ledger().reclaim(gone);
	}

	/**
	 * Retry the reclaims whose members a live attempt still fenced. Nothing here fabricates an abort confirmation: the
	 * fence is released by the source that still holds it, or by the attempt's own offer timeout, and only then does
	 * the next reclaim take the member back.
	 */
	private static void retryFailureReclaims(long tick) {
		if (reclaimRetries.pending() == 0) return;
		var spine = ownership;
		if (spine == null) {
			reclaimRetries.clear();
			return;
		}
		for (var finished : reclaimRetries.tick(gone -> reclaimFailed(gone, tick))) {
			CoWorldLog.debug("[disconnect] reclaim retried session={} attempts={} reclaimed={} kept=0",
				finished.session().sessionId(), finished.attempts(), finished.reclaimed().reclaimed().size());
		}
	}

	/**
	 * A client attested whether its child runs. The session comes from the connection that sent it, so a message cannot
	 * name somebody else's session, and a report that does not advance the session's sequence is dropped. A claim is
	 * ranked only for a session whose child runs, so this is the one fact that makes a destination a real destination.
	 */
	private static void receiveSubServerState(ServerPlayer player, CoWorldPackets.SubServerState state) {
		var sessions = CoWorldServer.sessions;
		var owned = ownershipSessions;
		if (sessions == null || owned == null) return;
		if (!state.sessionId().equals(owned.session(player.getUUID()))) return;
		var accepted = sessions.session(state.sessionId());
		if (accepted == null) return;
		boolean running = state.state() == CoWorldPackets.SubServerState.RUNNING;
		if (!accepted.childState(state.sequence(), running)) return;
		CoWorldLog.debug("[ownership] child state session={} running={} sequence={}", state.sessionId(), running,
			state.sequence());
	}

	/** Whether the client of this session has attested a running child; the claim path's one liveness fact. */
	private static boolean childRunning(UUID sessionId) {
		var sessions = CoWorldServer.sessions;
		if (sessions == null) return false;
		var accepted = sessions.session(sessionId);
		return accepted != null && accepted.childRunning();
	}

	/**
	 * One chunk state a child sent back for a hand-back attempt it sources. The gate decides whether this connection
	 * may write that chunk at all: the session has to be the committed source of a live attempt, at the generation
	 * that attempt recorded for the member. A payload that completes its member is handed to the install seam, which
	 * writes it at the next paused tail and attests the result.
	 */
	private static void receiveHandBackSnapshot(ServerPlayer player, SnapshotPackets.Snapshot snapshot) {
		var intake = handBackIntake;
		var owned = ownershipSessions;
		if (intake == null || owned == null) return;
		var session = owned.session(player.getUUID());
		var verdict = intake.chunk(session, snapshot.sessionId(), snapshot.dimension(), snapshot.x(), snapshot.z(),
			snapshot.completedTick(), snapshot.version(), snapshot.generation(), snapshot.canonical(), serverTick);
		logHandBackVerdict("chunk", session, verdict, snapshot.dimension(), snapshot.x(), snapshot.z());
		handBackMember(verdict, snapshot.dimension(), snapshot.x(), snapshot.z());
	}

	/** One part of a chunk state a child sent back; the same gate, with the payload's own part bound. */
	private static void receiveHandBackPart(ServerPlayer player, SnapshotPackets.SnapshotPart part) {
		var intake = handBackIntake;
		var owned = ownershipSessions;
		if (intake == null || owned == null) return;
		var session = owned.session(player.getUUID());
		var verdict = intake.part(session, part.sessionId(), part.dimension(), part.x(), part.z(), part.index(),
			part.total(), part.completedTick(), part.version(), part.generation(), part.part(), serverTick);
		logHandBackVerdict("part", session, verdict, part.dimension(), part.x(), part.z());
		handBackMember(verdict, part.dimension(), part.x(), part.z());
	}

	/**
	 * Hand one member the gate accepted and the assembly completed to the install seam. The member leaves the buffer
	 * here, so the seam is the only holder and a second payload for it has to be a fresh state.
	 */
	private static void handBackMember(HandBackSnapshotIntake.Verdict verdict, Identifier dimension, int x, int z) {
		var installs = handBackInstalls;
		var intake = handBackIntake;
		if (installs == null || intake == null || !verdict.complete()) return;
		var state = intake.assembly().take(verdict.offer(), dimension, x, z);
		if (state == null) return;
		if (!installs.accept(verdict.offer(), state)) return;
		// A consolidation attempt's members are written here too; the coordinator records the installation against the
		// state that source stopped at, and commits the whole group once every source's unit is in.
		var consolidations = consolidationCoordinator;
		if (consolidations != null) consolidations.installed(verdict.offer(), new net.minecraft.world.level.ChunkPos(x, z),
			serverTick);
	}

	private static void logHandBackVerdict(String kind, UUID session, HandBackSnapshotIntake.Verdict verdict,
			Identifier dimension, int x, int z) {
		if (verdict.accepted()) {
			CoWorldLog.debug("[handover] hand-back {} accepted session={} chunk={},{},{} attempt={} stored={} complete={}",
				kind, session, dimension, x, z, verdict.offer().id(), verdict.stored(), verdict.complete());
			return;
		}
		CoWorldLog.debug("[handover] hand-back {} refused session={} chunk={},{},{} reason={}", kind, session,
			dimension, x, z, verdict.decision());
	}

	/** The real server's own {@code server.properties}, as the file itself holds it; empty when it cannot be read. */
	private static java.util.Properties serverPropertiesFile(java.nio.file.Path serverDirectory) {
		java.nio.file.Path file = serverDirectory.resolve("server.properties");
		if (!java.nio.file.Files.isRegularFile(file)) return new java.util.Properties();
		var properties = new java.util.Properties();
		try (var in = java.nio.file.Files.newInputStream(file)) {
			properties.load(in);
			return properties;
		} catch (java.io.IOException | RuntimeException unreadable) {
			CoWorldLog.warn("[handshake] server properties unreadable path={} reason={}", file,
				unreadable.getMessage());
			return new java.util.Properties();
		}
	}

	private static ModStateEvidence tableEvidence(MinecraftServer server) {
		try (var stream = CoWorldServer.class.getResourceAsStream("/coworld-modstate.json")) {
			var table = stream == null ? ModStateTable.empty()
				: ModStateTable.parse(new String(stream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
			var modsRoot = ServerSyncCoordinator.executionRoot(server, ExecutionRoot.MODS);
			var mods = new ManifestBuilder().entries(modsRoot);
			var evidence = TableModStateEvidence.of(table, mods, modsRoot.base());
			CoWorldLog.debug("[handshake] mod-state evidence entries={} mods={} verdict={}", table.size(),
				mods.size(), evidence.verdict());
			return evidence;
		} catch (IOException | SyncFailure | RuntimeException exception) {
			CoWorldLog.warn("[handshake] mod-state evidence unavailable reason={}", exception.getMessage());
			return ModStateEvidence.NONE;
		}
	}

	/**
	 * The chunks a session is waiting on and cannot get any other way, ahead of its view square: the unit it is
	 * preparing, and every chunk it declared it still holds.
	 *
	 * <p>A declared chunk settles only from a capture this server sends for it - {@code RejoinHashExchange.settle}
	 * answers nothing without one - so a declaration waits on the plan exactly as a preparation does. Leaving those chunks
	 * in view order made a rejoin's declaration settle at the speed of the square: run 53063696483 declared 53 chunks,
	 * settled 10 in the second it arrived, and the other 43 never settled inside the test's window, while main's green run
	 * settled every declaration completely and at once. A client that has just rejoined is waiting on every one of them,
	 * which is the same reason a preparing unit goes first.
	 */
	private java.util.List<net.minecraft.world.level.ChunkPos> declaredBeforeView(UUID session, Identifier dimension) {
		var preparing = handovers == null ? java.util.List.<net.minecraft.world.level.ChunkPos>of()
			: handovers.preparing(new OwnershipLedger.SubServer(session), dimension);
		var exchange = rejoinHashes;
		if (exchange == null) return preparing;
		var declared = exchange.declared(session, dimension);
		if (declared.isEmpty()) return preparing;
		var ordered = new java.util.ArrayList<net.minecraft.world.level.ChunkPos>(preparing.size() + declared.size());
		ordered.addAll(preparing);
		for (var position : declared) {
			if (!ordered.contains(position)) ordered.add(position);
		}
		return java.util.List.copyOf(ordered);
	}

	/** The border capture of this server, or null when no dependency-rule registry could be built. */
	private static BorderBandCaptureDriver borderCapture() {		var registry = RedstoneRuleGate.registry();
		var rules = RedstoneRuleGate.rules();
		if (registry == null || rules == null) return null;
		var topology = new BorderTopology(registry);
		// A chunk a unit of this server simulates is a seam this server cannot read: its band is not captured
		// here, so the graph must not read an untracked neighbour it owns as the edge of the tracked region. Every
		// revision also carries the generation the ledger holds the chunk at, because a band read while another owner
		// simulated it is not evidence about the state this server would read now. Both answers are one committed
		// ownership of one chunk, so they come from one place that also keeps the parsed dimension key.
		var committed = new CommittedOwnership(() -> ownership);
		topology.ownedElsewhere(committed::ownedElsewhere);
		topology.generation(committed::generation);
		var driver = new BorderBandCaptureDriver(topology, rules);
		// Ownership moves without a block changing, so the pass watches the ledger's own commit count and re-stamps the
		// chunks whose generation it moved, instead of waiting for something in the level to mark their boundaries.
		driver.commits(CoWorldServer::ownershipCommits);
		return driver;
	}

	/** How many times committed ownership has moved, which is zero for a server that never handed a chunk over. */
	private static long ownershipCommits() {
		var spine = ownership;
		return spine == null ? 0L : spine.ledger().commits();
	}

	/**
	 * The ledger's answer to the chain's two questions. Without a ledger - offloading disabled, or a sub-server process
	 * - no session owns a chunk, so every snapshot names the real server at generation zero.
	 */
	private static ServerChunkSnapshotChain.Ownership ownershipOf(OwnershipLedger ledger) {
		if (ledger == null) return ServerChunkSnapshotChain.NO_OWNERSHIP;
		return new ServerChunkSnapshotChain.Ownership() {
			@Override
			public Optional<UUID> ownerSessionOf(Identifier dimension, ChunkPos position) {
				var owned = ledger.ownership(dimension, position);
				return owned.owner() instanceof OwnershipLedger.SubServer session
					? Optional.of(session.sessionId()) : Optional.empty();
			}

			@Override
			public long generationOf(ChunkHashComparer.ChunkKey chunk) {
				return ledger.ownership(chunk.dimension(), chunk.position()).generation();
			}
		};
	}

	/** What a failure says about itself, which is its own class when it carries no message. */
	private static String reason(RuntimeException failed) {
		return failed.getMessage() == null ? failed.getClass().getName() : failed.getMessage();
	}

	/** The levels some session owned a chunk in at the last commit, and the commit count they were read at. */
	private static java.util.Set<Identifier> offloaded = java.util.Set.of();
	private static long offloadedVersion = -1;
	/** The completed tick a dimension's reconcile failure was last said out loud at. */
	private static final Map<Identifier, Long> lastReconcileFailure = new HashMap<>();
	/** How long a level's reconcile failure waits before it is said again: 30 seconds at 20 ticks. */
	private static final long RECONCILE_FAILURE_LOG_TICKS = 600;

	/**
	 * Reconcile entity authority for every level a session owns chunks in, at this completed tick
	 * ([entity handover](../../../../../docs/entity-handover.md)).
	 *
	 * <p>Only a level that some accepted session owns a chunk in can have a group whose lead chunk belongs to that
	 * session, so the others are skipped before the roster is read: the read is proportional to the entities in the
	 * level, and a level nobody offloads in has nothing to reconcile.
	 */
	private static void tickEntityTransfers(MinecraftServer server) {
		var coordinator = entityTransfers;
		if (coordinator == null) return;
		long tick = server.getTickCount();
		// A hold is expired here, not in the per-level reconcile below: a level that is gone, or a reconcile that
		// throws, must not keep its members frozen for as long as the server runs.
		coordinator.expire(tick);
		var spine = ownership;
		var owned = ownershipSessions;
		if (spine == null || owned == null || !offloadEnabled) return;
		// The levels some session owns a chunk in, read once per commit rather than once per tick: the committed map
		// keeps every chunk it has ever handed over, and only a commit can change a level's answer.
		long version = spine.ledger().commits();
		if (version != offloadedVersion) {
			offloaded = spine.ledger().offloadedDimensions();
			offloadedVersion = version;
		}
		// A hold in a level that stopped being offloaded has nothing left to answer for, so it ends here rather than
		// waiting for a reconcile that no longer runs for it.
		coordinator.releaseDimensionsNotIn(offloaded);
		for (Identifier dimension : offloaded) {
			ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, dimension));
			if (level == null) continue;
			try {
				coordinator.tick(dimension, tick, ServerEntityRoster.of(level),
					position -> spine.ledger().ownership(dimension, position), new ServerEntityStates(level));
			} catch (RuntimeException failed) {
				// A topology that cannot be reconciled is retried at the next completed tick, not fatal to the tick.
				// It is said at normal level, rate-limited, because one entity that cannot be described stops that
				// level's whole reconcile and would otherwise be invisible.
				long now = server.getTickCount();
				Long last = lastReconcileFailure.get(dimension);
				if (last == null || now - last >= RECONCILE_FAILURE_LOG_TICKS) {
					lastReconcileFailure.put(dimension, now);
					CoWorldLog.info("[entity] reconcile failed dimension={} reason={}", dimension, reason(failed));
					continue;
				}
				CoWorldLog.debug("[entity] reconcile failed dimension={} reason={}", dimension, reason(failed));
			}
		}
	}

	/** One tick of the chunk snapshot chain: every tracked version moves, then one snapshot per joined session. */
	private static void tickChunkSnapshots() {
		var chain = chunkSnapshots;
		var players = snapshotSessions;
		if (chain == null || players == null) return;
		try {
			chain.tick(new SessionSnapshots.Sends() {
				@Override
				public boolean ready(UUID session) {
					ServerPlayer player = players.player(session);
					var coordinator = sync;
					// A session still sending the parts of its last snapshot keeps its place in the plan: a second
					// snapshot would replace the unfinished set, and the receiver holds one assembly per session.
					// A session whose execution files are not admitted yet keeps its place too: the client has no
					// child to install a chunk into until then, so nothing is captured and no queue can grow.
					return player == null || coordinator == null
						|| (!coordinator.admissionPending(player) && !coordinator.snapshotBusy(player));
				}

				@Override
				public void send(UUID session, SnapshotPackets.Snapshot snapshot) {
					ServerPlayer player = players.player(session);
					if (player == null) {
						CoWorldLog.debug("[sync] chunk snapshot dropped session={} reason=no connection", session);
						return;
					}
					var coordinator = sync;
					if (coordinator == null || !coordinator.sendSnapshot(player, snapshot)) {
						CoWorldLog.debug("[sync] chunk snapshot not queued session={}", session);
						return;
					}
					CoWorldLog.debug("[sync] chunk snapshot queued session={} dimension={} chunk={},{} tick={} version={}",
						session, snapshot.dimension(), snapshot.x(), snapshot.z(), snapshot.completedTick(),
						snapshot.version());
				}
			});
		} catch (RuntimeException failed) {
			CoWorldLog.debug("[sync] chunk snapshots failed reason={}", failed.getMessage());
		}
		var relays = sourceRelays;
		if (relays == null) return;
		relays.tick(chain.completedTick(), (session, cycle) -> {
			ServerPlayer player = players == null ? null : players.player(session);
			if (player == null) return;
			ServerPlayNetworking.send(player, cycle);
		});
	}

	/** The session's connection ended: its sample, plan and tracked chunks go with it. */
	private static void leaveChunkSnapshots(UUID session) {
		if (session == null) return;
		var players = snapshotSessions;
		if (players != null) players.leave(session);
		var chain = chunkSnapshots;
		if (chain != null) chain.leave(session);
	}

	/**
	 * The players behind the sessions that receive chunk snapshots: the ownership radius the handshake accepted, the
	 * view distance their client asked for capped by this server's own, and the position sample the ordering reads.
	 *
	 * <p>Server thread only, like the chain it feeds.
	 */
	private static final class SnapshotSessions implements ServerChunkSnapshotChain.Sessions {
		private final MinecraftServer server;
		private final SessionManager sessions;
		private final java.util.function.BiFunction<UUID, Identifier, java.util.List<net.minecraft.world.level.ChunkPos>>
			preparing;
		private final Map<UUID, ServerPlayer> players = new java.util.HashMap<>();

		private SnapshotSessions(MinecraftServer server, SessionManager sessions,
				java.util.function.BiFunction<UUID, Identifier, java.util.List<net.minecraft.world.level.ChunkPos>>
					preparing) {
			this.server = server;
			this.sessions = sessions;
			this.preparing = preparing;
		}

		@Override
		public java.util.List<net.minecraft.world.level.ChunkPos> preparing(UUID session, Identifier dimension) {
			return preparing.apply(session, dimension);
		}

		@Override
		public java.util.List<? extends java.util.Collection<net.minecraft.world.level.ChunkPos>> preparingUnits(
				UUID session, Identifier dimension) {
			var coordinator = handovers;
			return coordinator == null ? java.util.List.of()
				: coordinator.preparingUnits(new OwnershipLedger.SubServer(session), dimension);
		}

		/**
		 * One chunk's entity identities as this server's level holds them now, which is what a snapshot names as its
		 * unit's members. A player is not part of a chunk's entity set, the same rule the capture and the install both
		 * apply, so it is left out here as well.
		 */
		@Override
		public java.util.List<UUID> identitiesOf(Identifier dimension, net.minecraft.world.level.ChunkPos chunk) {
			var level = server.getLevel(net.minecraft.resources.ResourceKey.create(
				net.minecraft.core.registries.Registries.DIMENSION, dimension));
			if (level == null) return java.util.List.of();
			// The chunk-scoped reader the capture already uses: a full-height box around the chunk, then exact chunk
			// membership, which is cheaper than a level-wide predicate scan and is the shape this codebase already
			// trusts for "the entities of this chunk".
			var identities = new java.util.ArrayList<UUID>();
			for (var entity : new gladiatorsarius.coworld.server.sync.ServerChunkEntities().entities(level, chunk)) {
				if (entity.isRemoved()) continue;
				identities.add(entity.getUUID());
			}
			return java.util.List.copyOf(identities);
		}

		private java.util.Set<UUID> sessions() {
			return java.util.Set.copyOf(players.keySet());
		}

		private void join(UUID session, ServerPlayer player) {
			players.put(session, player);
		}

		private void leave(UUID session) {
			players.remove(session);
		}

		private ServerPlayer player(UUID session) {
			return players.get(session);
		}

		@Override
		public int ownershipRadius(UUID session) {
			SessionManager.Session live = sessions.session(session);
			return live == null ? -1 : live.requestedRadius();
		}

		@Override
		public int viewDistance(UUID session) {
			ServerPlayer player = players.get(session);
			return player == null ? 0
				: Math.min(player.requestedViewDistance(), server.getPlayerList().getViewDistance());
		}

		@Override
		public BackgroundSyncQueue.PlayerSample sampleOf(UUID session, long completedTick) {
			ServerPlayer player = players.get(session);
			if (player == null) return null;
			ServerLevel level = (ServerLevel) player.level();
			return new BackgroundSyncQueue.PlayerSample(completedTick, level.dimension().identifier(),
				player.getX(), player.getZ(), false);
		}
	}

	/**
	 * Send one handshake result, with the peer facts it was produced with.
	 *
	 * <p>There is no overload without those facts: an accept carries the cache the client declared and the version it
	 * announced, and a result sent without them is an accept that offers no world manifest and starts a sync that
	 * declares nothing.
	 */
	private static void sendHandshakeResult(ServerPlayer player, PacketSender sender, HandshakeTick.Result result) {
		if (result == null) return;
		switch (result.payload()) {
			case CoWorldPackets.Accept accept -> sendAccepted(player, sender, accept, result);
			case CoWorldPackets.Decline decline -> sendDeclined(player, sender, decline);
			case Rejection rejection -> rejectPlayer(player, rejection);
			case ClientboundKeepAlivePacket keepAlive -> sendPacket(player, sender, keepAlive);
			default -> throw new IllegalStateException("invalid handshake result");
		}
	}

	private static void sendAccepted(ServerPlayer player, PacketSender sender, CoWorldPackets.Accept accept,
									 HandshakeTick.Result peerFacts) {
		CoWorldLog.info("[handshake] accepted player={} radius={}", player.getGameProfile().name(), accept.requestedRadius());
		var owned = ownershipSessions;
		if (owned != null) owned.bind(player.getUUID(), accept.sessionId());
		var snapshots = snapshotSessions;
		if (snapshots != null) snapshots.join(accept.sessionId(), player);
		var chain = chunkSnapshots;
		if (chain != null) chain.join(accept.sessionId());
		var exchange = rejoinHashes;
		var server = player.level().getServer();
		if (exchange != null && server != null) exchange.join(accept.sessionId(), server.getTickCount());
		sendPayload(player, sender, accept);
		// The world this session will stage before its child ticks, sent right after the accept so the client has it
		// while the execution files are still arriving. The world transfer is a V3 payload, so a peer that agreed an
		// older version is offered no manifest at all rather than a manifest whose parts it could not read.
		if (peerFacts.offersWorldManifest()) {
			sendWorldManifest(player, sender, accept.sessionId(), accept.syncSpeedLimit());
		} else {
			CoWorldLog.debug("[sync] no world manifest offered player={} peer_protocol={}",
				player.getGameProfile().name(), peerFacts.peerProtocolVersion());
		}
		if (player.level().getServer() != null) {
			sync.start(player.level().getServer(), player, accept.sessionId(), accept.syncSpeedLimit(),
				peerFacts.declared());
		}
	}

	/** What each live session was sent, so its have-list can be answered against that revision. */
	private static final WorldTransferHandoff worldTransfers = new WorldTransferHandoff();

	/**
	 * Builds the world manifests off the server thread: the capture hashes the world's metadata, datapacks and player
	 * data, and a tick that waits for that is a tick every player pays for.
	 */
	private static final java.util.concurrent.ExecutorService WORLD_MANIFESTS =
		java.util.concurrent.Executors.newSingleThreadExecutor(task -> {
			Thread thread = new Thread(task, "coworld-world-manifest");
			thread.setDaemon(true);
			return thread;
		});

	/**
	 * The most one answer may carry, whatever the session's limit pays. A whole world read into packets in one packet
	 * handler holds the server thread for as long as the world is large, so an answer is bounded and the client asks
	 * again for the rest.
	 *
	 * <p>What the answer may actually carry is what the session's {@code sync_speed_limit} has paid for, taken from the
	 * session's bucket before anything is read ({@link WorldTransferHandoff#takeAnswerAllowance}); this ceiling only
	 * caps that. The limit is what paces the transfer, so a client cannot be sent its world faster than the number its
	 * accept named.
	 */
	private static final int WORLD_TRANSFER_ANSWER_CEILING = 8 * 1024 * 1024;

	/**
	 * One session's world manifest. A server that cannot build it sends nothing: the client then stages nothing, its
	 * child runs the world it generates, and nothing of that world is ever declared or published.
	 *
	 * <p>The captured manifest is kept for the session, because the transfer that follows is planned from it rather
	 * than from a second build, and a have-list naming another revision is answered with nothing.
	 */
	private static void sendWorldManifest(ServerPlayer player, PacketSender sender, java.util.UUID sessionId,
										  long syncSpeedLimit) {
		MinecraftServer server = player.level().getServer();
		if (server == null) return;
		String name = player.getGameProfile().name();
		// The capture reads and hashes the save's metadata, datapacks and player data, so it runs on its own thread;
		// the session is remembered and the packet sent on the server thread, in that order, so an answer can never
		// name a revision this server has not recorded yet.
		WORLD_MANIFESTS.execute(() -> WorldManifestSend.send(
			() -> WorldManifestSource.capture(server, sessionId),
			captured -> {
				try {
					server.execute(() -> {
						// The capture runs on its own thread, so the player may be gone by the time it lands:
						// a session that has disconnected is remembered for nobody and sent nothing.
						if (player.hasDisconnected()) return;
						worldTransfers.remember(sessionId, captured.manifest(), captured.wire().revisionId(),
							syncSpeedLimit);
						sendPayload(player, sender, captured.wire());
					});
				} catch (java.util.concurrent.RejectedExecutionException stopping) {
					// The server is on its way down; a session that is closing needs no manifest.
					CoWorldLog.warn("[sync] world manifest unavailable player={} reason=server stopping", name);
				}
			},
			reason -> CoWorldLog.warn("[sync] world manifest unavailable player={} reason={}", name, reason)));
	}

	/**
	 * A client's answer to its world manifest: the entries it already holds, verified by hash. Only the rest travels,
	 * and the parts are read from the live save off the tick path.
	 *
	 * <p>The answer has to name the session's own revision. One that names another revision is a client that moved or
	 * an old message, and it is ignored rather than answered from a world the server has left behind. Each answer also
	 * reads and sends part of the save on the server thread, so a session is answered at most once per
	 * {@link WorldTransferHandoff#MIN_ANSWER_INTERVAL_MILLIS}: a client that asks faster than it can be served is
	 * asking for a stalled tick, not for its world sooner.
	 */
	private static void receiveWorldHave(ServerPlayer player, PacketSender sender, SyncPackets.SyncWorldHave have) {
		var owned = ownershipSessions;
		if (owned == null) return;
		java.util.UUID session = owned.session(player.getUUID());
		if (session == null || !session.equals(have.sessionId())) return;
		var held = worldTransfers.answer(session, have.revisionId());
		if (held.isEmpty()) {
			CoWorldLog.debug("[sync] world have-list ignored session={} reason=unknown revision", session);
			return;
		}
		if (!worldTransfers.allowAnswer(session, System.nanoTime() / 1_000_000L)) {
			CoWorldLog.debug("[sync] world have-list ignored session={} reason=answered too recently", session);
			return;
		}
		MinecraftServer server = player.level().getServer();
		if (server == null) return;
		// The session's limit pays for this answer before a byte of the save is read, so the transfer is paced by the
		// number its accept named rather than by what the save happens to hold.
		int allowance = worldTransfers.takeAnswerAllowance(session, WORLD_TRANSFER_ANSWER_CEILING);
		if (allowance <= 0) {
			CoWorldLog.debug("[sync] world have-list deferred session={} reason=no sync allowance", session);
			return;
		}
		// What this answer actually put on the wire, so an answer that stops part way gives back what it never spent.
		int[] carried = {0};
		try {
			// A save root is only meaningful absolute: a dedicated server started with a relative level name hands
			// back a relative path, and the root selection refuses one instead of resolving it against the process.
			var roots = WorldRoots.forSave(server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize());
			var sent = WorldPartSender.send(held.get().manifest(), held.get().revisionId(), session,
				have.have(), WorldPartSource.of(roots),
				part -> {
					sendPayload(player, sender, part);
					carried[0] += part.length();
				}, SyncPackets.MAX_PART_BYTES, allowance);
			CoWorldLog.debug("[sync] world parts sent session={} held={} parts={} bytes={} allowance={} remaining={}",
				session, have.have().count(), sent.parts(), sent.bytes(), allowance, sent.remaining());
			// Whatever the answer did not carry stays available: the bytes an answer left are not spent by asking.
			worldTransfers.returnUnspent(session, (int) (allowance - sent.bytes()));
		} catch (IOException | SyncFailure | RuntimeException stopped) {
			// The client keeps what arrived and asks again for the rest; nothing is declared from a partial staging.
			// A runtime failure is caught too: this runs on the server thread, and a have-list is a client's claim.
			// What the answer carried is spent, and the rest of its allowance goes back to the bucket rather than
			// waiting for the next second, which is what a transfer stopped by one unreadable file would otherwise do.
			worldTransfers.returnUnspent(session, (int) (allowance - carried[0]));
			CoWorldLog.warn("[sync] world transfer stopped session={} reason={}", session, stopped.getMessage());
		}
	}

	private static void sendDeclined(ServerPlayer player, PacketSender sender, CoWorldPackets.Decline decline) {
		CoWorldLog.info("[handshake] declined player={} reason={}", player.getGameProfile().name(), decline.reasonName());
		sendPayload(player, sender, decline);
	}

	private static void rejectPlayer(ServerPlayer player, Rejection rejection) {
		CoWorldLog.info("[handshake] rejected player={} reason={}", player.getGameProfile().name(), rejection.reason());
		player.connection.disconnect(Component.literal(rejection.message()));
	}

	private static void sendPacket(ServerPlayer player, PacketSender sender, Packet<?> packet) {
		if (sender == null) player.connection.send(packet);
		else sender.sendPacket(packet);
	}

	private static void sendPayload(ServerPlayer player, PacketSender sender, CustomPacketPayload payload) {
		if (sender == null) ServerPlayNetworking.send(player, payload);
		else sender.sendPacket(payload);
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
