package gladiatorsarius.coworld.server;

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
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import net.minecraft.resources.Identifier;
import gladiatorsarius.coworld.common.hash.SnapshotAdapter;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets;
import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.protocol.ProtocolVersion;
import gladiatorsarius.coworld.common.config.CoWorldDefaults;
import gladiatorsarius.coworld.server.config.CoWorldConfig;
import gladiatorsarius.coworld.server.handshake.HandshakeHandler;
import java.io.IOException;
import gladiatorsarius.coworld.common.sync.ExecutionRoot;
import gladiatorsarius.coworld.common.sync.ManifestBuilder;
import gladiatorsarius.coworld.common.sync.SyncFailure;
import gladiatorsarius.coworld.server.sync.ModStateEvidence;
import gladiatorsarius.coworld.server.sync.TableModStateEvidence;
import gladiatorsarius.coworld.server.sync.ModStateTable;
import gladiatorsarius.coworld.server.handshake.Rejection;
import gladiatorsarius.coworld.server.handshake.SessionManager;
import gladiatorsarius.coworld.server.handover.HandoverCoordinator;
import gladiatorsarius.coworld.server.handover.HandoverPeers;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.ownership.OwnershipSessions;
import gladiatorsarius.coworld.server.ownership.OwnershipSpine;
import gladiatorsarius.coworld.server.ownership.SessionReadiness;
import gladiatorsarius.coworld.server.ownership.LiveClaimFacts;
import gladiatorsarius.coworld.server.ownership.ClaimEligibility;
import gladiatorsarius.coworld.server.ownership.ClaimRounds;
import gladiatorsarius.coworld.server.redstone.BorderTopology;
import gladiatorsarius.coworld.server.redstone.RedstoneRuleGate;
import gladiatorsarius.coworld.server.redstone.capture.BandChangeTrigger;
import gladiatorsarius.coworld.server.redstone.capture.BorderBandCaptureDriver;
import gladiatorsarius.coworld.server.redstone.capture.BandFactCanary;
import gladiatorsarius.coworld.server.sync.ServerSyncCoordinator;
import gladiatorsarius.coworld.common.protocol.SyncPackets;
import gladiatorsarius.coworld.common.simdistance.SimulationDistanceUpdate;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import gladiatorsarius.coworld.server.subserver.SubServerAgent;

import java.util.List;
import java.util.Map;

import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
import java.util.concurrent.ConcurrentHashMap;

public class CoWorldServer implements DedicatedServerModInitializer {
	public static final String MOD_ID = "coworld";

	private static final Map<ServerPlayer, HandshakeHandler> HANDSHAKES = new ConcurrentHashMap<>();
	private static SessionManager sessions;
	private static ServerSyncCoordinator sync;
	private static BorderBandCaptureDriver borders;
	private static OwnershipSpine ownership;
	private static OwnershipSessions ownershipSessions;
	private static HandoverCoordinator handovers;
	private static ClaimRounds claimRounds;
	private static ClaimEligibility claimEligibility;
	/** The facts of the last ranked round, so an eligibility check can ask what is true now. */
	private static volatile ClaimRounds.Facts lastClaimFacts;
	/** Whether a won claim may be handed over, from the server config. */
	private static boolean offloadEnabled;
	/** The launch verdict this server's selected mod files and the curated table support. */
	private static ModStateEvidence modStateEvidence = ModStateEvidence.NONE;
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
		CoWorldConfig config = CoWorldConfig.load();
		CoWorldLog.configure(config.logLevel());
		SnapshotAdapter.load();
		ServerLifecycleEvents.SERVER_STARTING.register(server -> {
			BandFactCanary.verify();
			RedstoneRuleGate.start(server);
			borders = borderCapture();
			if (borders != null) BandChangeTrigger.install(borders);
			ownership = SubServerAgent.isSubServerRole() ? null : OwnershipSpine.from(config);
			ownershipSessions = ownership == null ? null : new OwnershipSessions();
			claimRounds = ownership == null || borders == null ? null
				: new ClaimRounds(ownership.ledger(), ownership.arbiter(), borders.topology());
			claimEligibility = claimRounds == null ? null
				: new ClaimEligibility(borders.topology(), ownership.ledger(), ownership.arbiter(),
					() -> lastClaimFacts);
			claimRadiusChunks = config.redstoneClaimRadiusChunks();
			offloadEnabled = config.offloadEnabled();
			modStateEvidence = tableEvidence(server);
			var eligibility = claimEligibility;
			handovers = ownership == null ? null : new HandoverCoordinator(ownership.ledger(),
					eligibility == null ? offer -> false : eligibility,
					new HandoverPeers<ServerPlayer>(ownershipSessions,
							id -> server.getPlayerList().getPlayer(id),
							payload -> receiveHandover(OwnershipLedger.RealServer.INSTANCE, payload, server),
							ServerPlayNetworking::send));
			if (ownership != null) {
				CoWorldLog.debug("[ownership] spine ready max_set_chunks={} release_distance={} offer_timeout_ticks={}",
						config.redstoneTakeoverMaxChunks(), config.vanillaPlayerHandoverReleaseDistance(),
						config.handoverOfferTimeoutTicks());
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			BandChangeTrigger.clear();
			borders = null;
			ownership = null;
			ownershipSessions = null;
			handovers = null;
			claimRounds = null;
			claimEligibility = null;
			lastClaimFacts = null;
			modStateEvidence = ModStateEvidence.NONE;
			RedstoneRuleGate.stop();
		});
		if (SubServerAgent.isSubServerRole()) {
			SubServerAgent.start(config);
			return;
		}
		sessions = new SessionManager(config.maxSubServers());
		sync = new ServerSyncCoordinator();
		ServerPlayConnectionEvents.JOIN.register((listener, sender, server) -> {
			HandshakeHandler handler = new HandshakeHandler(config, sessions, listener,
				CoWorldDefaults.releaseVersion(), ProtocolVersion.V1_SCHEMA_ID, ProtocolVersion.V1_SCHEMA_VERSION,
				modStateEvidence);
			handler.start(server.getTickCount());
			HANDSHAKES.put(listener.player, handler);
		});
		ServerPlayConnectionEvents.DISCONNECT.register((listener, server) -> {
			HandshakeHandler handler = HANDSHAKES.remove(listener.player);
			if (handler != null) handler.disconnect();
			var owned = ownershipSessions;
			if (owned != null) {
				var session = owned.unbind(listener.player.getUUID());
				var coordinator = handovers;
				if (session != null && coordinator != null) coordinator.abandon(session);
			}
			sync.disconnect(listener.player);
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			long tick = server.getTickCount();
			sync.tick();
			HANDSHAKES.forEach((player, handler) -> {
				if (handler.state() == HandshakeHandler.State.NORMAL_PLAY) return;
				handler.tick(tick);
				sendHandshakeResult(player, null, handler.pollKeepAlive());
				Object expired = handler.expiredResult();
				if (expired != null) sendHandshakeResult(player, null, expired);
			});
		});
		ServerPlayNetworking.registerGlobalReceiver(SyncPackets.SyncCacheStatus.TYPE,
			(payload, context) -> sync.onCacheStatus(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(SyncPackets.SyncAdmissionResult.TYPE,
			(payload, context) -> sync.onResult(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(CoWorldPackets.Hello.TYPE, (payload, context) -> {
			HandshakeHandler handler = HANDSHAKES.computeIfAbsent(context.player(),
				player -> new HandshakeHandler(config, sessions, player.connection,
					CoWorldDefaults.releaseVersion(), ProtocolVersion.V1_SCHEMA_ID, ProtocolVersion.V1_SCHEMA_VERSION,
					modStateEvidence));
			Object result = handler.receiveHello(payload);
		sendHandshakeResult(context.player(), context.responseSender(), result,
			handler.declaredCache());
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
			var spine = ownership;
			if (spine != null) spine.tick(server.getTickCount());
			var coordinator = handovers;
			if (coordinator != null) coordinator.expire(server.getTickCount());
			var driver = borders;
			if (driver != null) driver.tick(server);
			rankClaims(server, server.getTickCount());
		});
		ServerPlayNetworking.registerGlobalReceiver(HandoverPackets.Ready.TYPE,
			(payload, context) -> receiveHandover(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(HandoverPackets.FinalMarker.TYPE,
			(payload, context) -> receiveHandover(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(HandoverPackets.Installed.TYPE,
			(payload, context) -> receiveHandover(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(HandoverPackets.AbortApplied.TYPE,
			(payload, context) -> receiveHandover(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(CoWorldPackets.SubServerFailed.TYPE,
			(payload, context) -> receiveChildFailure(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(SimulationDistanceUpdate.TYPE, (payload, context) -> {
			HandshakeHandler handler = HANDSHAKES.get(context.player());
			if (handler != null) handler.receiveSimulationDistance(payload);
		});
	}

	/**
	 * Whether this tick ranks a round. On the cadence and with no band still queued: a queued boundary is a join
	 * the round has not seen, and the sample could not be attested complete.
	 */
	static boolean claimRoundDue(long tick, int queued) {
		return queued == 0 && tick % CLAIM_ROUND_INTERVAL_TICKS == 0;
	}

	/**
	 * Ranks one claim round over everything this server captured this tick. It reserves only: no offer is sent,
	 * no phase advances and no chunk changes hands, so a server that never adopts a won offer is unaffected by
	 * this running. The round is attested complete only when the capture queue has drained, because a boundary
	 * still queued is a join the round has not seen.
	 */
	private static void rankClaims(MinecraftServer server, long tick) {
		var rounds = claimRounds;
		var driver = borders;
		var sessions = ownershipSessions;
		if (rounds == null || driver == null || sessions == null || !claimRoundDue(tick, driver.queued())) {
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
			claimRadiusChunks);
		lastClaimFacts = facts;
		var eligibility = claimEligibility;
		var coordinator = handovers;
		boolean complete = driver.queued() == 0;
		var topology = driver.topology();
		int seeds = 0;
		int offers = 0;
		for (var dimensionId : topology.dimensions()) {
			var dimension = net.minecraft.resources.Identifier.parse(dimensionId);
			var dimensionSeeds = ClaimRounds.seeds(topology, dimension);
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
				continue;
			}
			for (var win : wins) {
				if (eligibility.stillEligible(win.offer())) {
					coordinator.adopt(win.offer(), tick);
					CoWorldLog.debug("[ownership] claim adopted offer={} unit={}", win.offer().id(),
						win.offer().unit());
				}
			}
		}
		if (seeds > 0) {
			CoWorldLog.debug("[ownership] claim round tick={} seeds={} offers={} complete={}",
				tick, seeds, offers, complete);
		}
	}

	/**
	 * One inbound handover message, attributed to the owner that holds the session behind this connection. A
	 * connection without an accepted session has no owner here, so its message is dropped rather than attributed
	 * to the real server.
	 */
	private static void receiveHandover(OwnershipLedger.Owner reporter, CustomPacketPayload payload,
										MinecraftServer server) {
		var coordinator = handovers;
		if (coordinator != null) coordinator.receive(reporter, payload, server.getTickCount());
	}

	private static void receiveHandover(ServerPlayer player, CustomPacketPayload payload) {
		var owned = ownershipSessions;
		var server = player.level().getServer();
		if (owned == null || server == null) return;
		var session = owned.session(player.getUUID());
		if (session == null) return;
		receiveHandover(new OwnershipLedger.SubServer(session), payload, server);
	}

	/**
	 * A client's child reported a sub-server-only failure. The session comes from the connection that sent it, so a
	 * message cannot name somebody else's session, and a connection without an accepted session is dropped. The
	 * session's in-flight attempts are abandoned first, because a member a live attempt still fences is not
	 * reclaimed, and only then does the ledger take its chunks back for the real server. The session is unbound
	 * last, so a later handover message from this connection finds no session instead of a dead one.
	 */
	private static void receiveChildFailure(ServerPlayer player, CoWorldPackets.SubServerFailed failure) {
		var owned = ownershipSessions;
		var ledger = ownership;
		var server = player.level().getServer();
		if (owned == null || ledger == null || server == null) return;
		var session = owned.session(player.getUUID());
		if (session == null) return;
		var gone = new OwnershipLedger.SubServer(session);
		var coordinator = handovers;
		if (coordinator != null) coordinator.abandon(gone);
		var reclaimed = ledger.ledger().reclaim(gone);
		owned.unbind(player.getUUID());
		CoWorldLog.debug("[disconnect] child failed session={} reason={} reclaimed={} kept={}",
			session, failure.reason(), reclaimed.reclaimed().size(), reclaimed.kept().size());
	}

	/**
	 * The launch verdict from this server's selected mod files and the curated table shipped with the mod. A mods
	 * root that cannot be hashed, a table that does not parse, and a table that does not know a file all end in a
	 * verdict that refuses the launch, because the gate must not open by accident.
	 */
	private static ModStateEvidence tableEvidence(MinecraftServer server) {
		try (var stream = CoWorldServer.class.getResourceAsStream("/coworld-modstate.json")) {
			var table = stream == null ? ModStateTable.empty()
				: ModStateTable.parse(new String(stream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
			var modsRoot = ServerSyncCoordinator.selectedRoots(server).root(ExecutionRoot.MODS);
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

	/** The border capture of this server, or null when no dependency-rule registry could be built. */
	private static BorderBandCaptureDriver borderCapture() {
		var registry = RedstoneRuleGate.registry();
		var rules = RedstoneRuleGate.rules();
		return registry == null || rules == null ? null : new BorderBandCaptureDriver(new BorderTopology(registry), rules);
	}

	private static void sendHandshakeResult(ServerPlayer player, PacketSender sender, Object result) {
		sendHandshakeResult(player, sender, result, null);
	}

	private static void sendHandshakeResult(ServerPlayer player, PacketSender sender, Object result,
											CoWorldPackets.CacheDeclaration declared) {
		switch (result) {
			case null -> { }
			case CoWorldPackets.Accept accept -> sendAccepted(player, sender, accept, declared);
			case CoWorldPackets.Decline decline -> sendDeclined(player, sender, decline);
			case Rejection rejection -> rejectPlayer(player, rejection);
			case ClientboundKeepAlivePacket keepAlive -> sendPacket(player, sender, keepAlive);
			default -> throw new IllegalStateException("invalid handshake result");
		}
	}

	private static void sendAccepted(ServerPlayer player, PacketSender sender, CoWorldPackets.Accept accept,
									 CoWorldPackets.CacheDeclaration declared) {
		CoWorldLog.info("[handshake] accepted player={} radius={}", player.getGameProfile().name(), accept.requestedRadius());
		var owned = ownershipSessions;
		if (owned != null) owned.bind(player.getUUID(), accept.sessionId());
		sendPayload(player, sender, accept);
		if (player.level().getServer() != null) {
			sync.start(player.level().getServer(), player, accept.sessionId(), accept.syncSpeedLimit(),
				declared);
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
