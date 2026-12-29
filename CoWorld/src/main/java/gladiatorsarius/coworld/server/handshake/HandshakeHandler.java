package gladiatorsarius.coworld.server.handshake;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets;
import gladiatorsarius.coworld.server.sync.ModStateEvidence;

import java.util.Objects;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets.Accept;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets.CacheDeclaration;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets.Decline;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets.Hello;
import gladiatorsarius.coworld.common.protocol.ProtocolVersion;
import gladiatorsarius.coworld.common.config.CoWorldDefaults;
import gladiatorsarius.coworld.common.simdistance.SimulationDistanceUpdate;
import gladiatorsarius.coworld.common.hash.SnapshotAdapter;
import gladiatorsarius.coworld.server.config.CoWorldConfig;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import gladiatorsarius.coworld.server.playerborder.PlayerFreeze;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

import java.util.UUID;

public final class HandshakeHandler implements HandshakeTick.Peer {
	public enum State {
		WAITING_FOR_HELLO,
		PROBING,
		ACCEPTED,
		NORMAL_PLAY
	}

	private final CoWorldConfig config;
	private final SessionManager sessions;
	private final ServerGamePacketListenerImpl listener;
	private final PingProber prober;
	private PingMonitor pingMonitor;
	private final String player;
	private State state = State.WAITING_FOR_HELLO;
	private int helloSimulationDistance;
	/** The wire version the peer announced in its hello, which is what a version-gated payload must be checked against. */
	private int peerProtocolVersion = -1;
	private int requestedRadius;
	private final String releaseVersion;
	private final String schemaId;
	private final int schemaVersion;
	private long helloDeadlineTick = -1;
	private long pingDeadlineTick = -1;
	private long currentServerTick;
	private boolean sessionAccepted;
	private UUID activeSession;
	private long acceptedDiskAllowance;
	private CacheDeclaration declaredCache;
	/** The mod-state evidence this server holds for the session being negotiated. */
	private final ModStateEvidence modState;
	/** The gameplay settings every accept carries, so the child simulates the world it offloads from. */
	private final java.util.Map<String, String> settings;

	public HandshakeHandler(CoWorldConfig config, SessionManager sessions,
							ServerGamePacketListenerImpl listener, String schemaId, int schemaVersion) {
		this(config, sessions, listener, CoWorldDefaults.releaseVersion(), schemaId, schemaVersion);
	}

	public HandshakeHandler(CoWorldConfig config, SessionManager sessions,
							ServerGamePacketListenerImpl listener, String releaseVersion,
							String schemaId, int schemaVersion) {
		this(config, sessions, listener, releaseVersion, schemaId, schemaVersion, ModStateEvidence.NONE);
	}

	public HandshakeHandler(CoWorldConfig config, SessionManager sessions,
							ServerGamePacketListenerImpl listener, String releaseVersion,
							String schemaId, int schemaVersion, ModStateEvidence modState) {
		this(config, sessions, listener, releaseVersion, schemaId, schemaVersion, modState, java.util.Map.of());
	}

	public HandshakeHandler(CoWorldConfig config, SessionManager sessions,
							ServerGamePacketListenerImpl listener, String releaseVersion,
							String schemaId, int schemaVersion, ModStateEvidence modState,
							java.util.Map<String, String> settings) {
		this.config = config;
		this.sessions = sessions;
		this.listener = listener;
		this.prober = new PingProber(listener);
		this.player = listener.player.getGameProfile().name();
		this.releaseVersion = releaseVersion;
		this.schemaId = schemaId;
		this.schemaVersion = schemaVersion;
		this.modState = Objects.requireNonNull(modState, "mod state evidence");
		this.settings = gladiatorsarius.coworld.common.protocol.CarriedServerSettings.of(
			Objects.requireNonNull(settings, "carried settings"));
	}

	public State state() {
		return state;
	}

	public void start(long serverTick) {
		currentServerTick = serverTick;
		helloDeadlineTick = serverTick + config.helloTimeoutTicks();
	}

	@Override
	public void tick(long serverTick) {
		currentServerTick = serverTick;
		if (pingMonitor != null) pingMonitor.tick(serverTick);
	}

	/**
	 * The result of an expired window: a {@link Decline} for a probe deadline, a {@link Rejection}
	 * for a login that sent no Hello while {@code require_coworld} is on, or null when nothing
	 * expired.
	 */
	@Override
	public Object expiredResult() {
		if (state == State.WAITING_FOR_HELLO && helloDeadlineTick >= 0
			&& currentServerTick >= helloDeadlineTick) {
			state = State.NORMAL_PLAY;
			Rejection rejection = RequiredClient.rejection(config.requireCoworld());
			if (rejection == null) return null;
			CoWorldLog.debug("[handshake] required client missing player={} deadline_tick={} tick={}",
				player, helloDeadlineTick, currentServerTick);
			return rejection;
		}
		if (state == State.PROBING && pingDeadlineTick >= 0
			&& currentServerTick >= pingDeadlineTick) {
			CoWorldLog.debug("[handshake] probe deadline expired player={} sequence={} tick={}",
				player, prober.expectedSequence(), currentServerTick);
			state = State.NORMAL_PLAY;
			prober.discard();
			return new Decline(Decline.FAILED_NEGOTIATION);
		}
		return null;
	}

	public Object receiveHello(Hello hello) {
		if (state != State.WAITING_FOR_HELLO) return null;
		if (!hello.valid()) return decline(Decline.FAILED_NEGOTIATION);
		if (!config.offloadEnabled()) return decline(Decline.OFFLOADING_DISABLED);
		if (!hello.offloading()) return decline(Decline.CLIENT_OPTED_OUT);
		if (SnapshotAdapter.load().isEmpty()) return decline(Decline.OFFLOADING_DISABLED);
		if (!ProtocolVersion.isSupported(hello.protocolVersion()) || hello.diskAllowance() <= 0) {
			return decline(ProtocolVersion.isSupported(hello.protocolVersion())
				? Decline.OFFLOADING_DISABLED : Decline.INCOMPATIBLE_VERSIONS);
		}
		if (!releaseVersion.equals(hello.releaseVersion())) return decline(Decline.INCOMPATIBLE_VERSIONS);
		if (schemaId != null || hello.schemaId() != null) {
			if (schemaId == null || hello.schemaId() == null
				|| !schemaId.equals(hello.schemaId()) || schemaVersion != hello.schemaVersion()) {
				return decline(Decline.INCOMPATIBLE_VERSIONS);
			}
		}
		peerProtocolVersion = hello.protocolVersion();
		acceptedDiskAllowance = hello.diskAllowance();
		declaredCache = hello.cache();
		helloSimulationDistance = hello.simulationDistance();
		requestedRadius = Math.min(hello.simulationDistance(), config.maxOwnershipRadius());
		if (requestedRadius <= 0) return decline(Decline.OFFLOADING_DISABLED);
		CoWorldLog.debug("[handshake] hello accepted player={} radius={} schema={}:{} protocol={}",
			player, requestedRadius, hello.schemaId(), hello.schemaVersion(), hello.protocolVersion());
		state = State.PROBING;
		pingDeadlineTick = currentServerTick + config.pingProbeTimeoutTicks();
		return prober.sendNext();
	}

	/**
	 * The wire version this peer announced, or -1 before a hello was accepted.
	 *
	 * <p>The accept carries the version this server announces, which is the same for every peer; a payload gated on a
	 * version has to read this instead, or a peer that announced an older version would be offered it anyway.
	 */
	@Override
	public int peerProtocolVersion() {
		return peerProtocolVersion;
	}

	@Override
	public Object pollKeepAlive() {
		if (state != State.PROBING) return null;
		PingProber.Echo echo = prober.pollEcho();
		if (echo == null) return null;
		CoWorldLog.debug("[handshake] probe echoed player={} sequence={} id={} echo_ns={}",
			player, echo.sequence(), echo.id(), echo.echoedAtNanos());
		if (echo.sequence() != prober.expectedSequence()) {
			CoWorldLog.debug("[handshake] probe rejected player={} sequence={} reason=unexpected sequence",
				player, echo.sequence());
			return decline(Decline.FAILED_NEGOTIATION);
		}
		if (prober.accept(echo) < 0) {
			return decline(Decline.FAILED_NEGOTIATION);
		}
		if (!prober.complete()) {
			pingDeadlineTick = currentServerTick + config.pingProbeTimeoutTicks();
			return prober.sendNext();
		}
		long median = prober.medianRttMillis();
		CoWorldLog.debug("[handshake] decision player={} samples_ms={} median_ms={} max_ping_ms={} result={}",
			player, prober.rttSamples(), median, config.maxPing(), median > config.maxPing() ? "decline" : "accept");
		if (median > config.maxPing()) {
			return decline(Decline.PING_ABOVE_CAP);
		}
		UUID sessionId = sessions.acceptSession(helloSimulationDistance, requestedRadius);
		if (sessionId == null) {
			return decline(Decline.CAPACITY_REACHED);
		}
		sessionAccepted = true;
		activeSession = sessionId;
		state = State.ACCEPTED;
		prober.discard();
		pingMonitor = new PingMonitor(listener, sessionId, config.maxPing(), config.highPingTicks(),
			currentServerTick + PingMonitor.SAMPLE_INTERVAL_TICKS);
		// A launch is permitted only on positive evidence, never by the absence of a veto, so a server that has
		// established no mod-state evidence sends UNVERIFIED and the client launches no child.
		return new Accept(ProtocolVersion.ANNOUNCED, requestedRadius, config.syncSpeedLimit(), sessionId,
			modState.verdict(sessionId), settings);
	}

	/**
	 * Applies one post-Accept simulation-distance update. A wrong-session, malformed, stale or
	 * out-of-order update is ignored: it has no terminal result and changes nothing.
	 */
	public void receiveSimulationDistance(SimulationDistanceUpdate update) {
		if (state != State.ACCEPTED || activeSession == null) return;
		if (!update.valid()) {
			CoWorldLog.debug("[simdistance] ignored player={} reason=malformed", player);
			return;
		}
		if (!activeSession.equals(update.sessionId())) {
			CoWorldLog.debug("[simdistance] ignored player={} reason=wrong session sequence={}",
				player, update.sequence());
			return;
		}
		SessionManager.UpdateResult result = sessions.applySimulationDistance(activeSession,
			update.simulationDistance(), update.sequence(), config.maxOwnershipRadius());
		if (result == SessionManager.UpdateResult.ACCEPTED) {
			SessionManager.Session session = sessions.session(activeSession);
			CoWorldLog.debug("[simdistance] accepted player={} distance={} radius={} sequence={}",
				player, update.simulationDistance(), session.requestedRadius(), update.sequence());
			return;
		}
		CoWorldLog.debug("[simdistance] ignored player={} reason={} distance={} sequence={}",
			player, result.name().toLowerCase(java.util.Locale.ROOT), update.simulationDistance(), update.sequence());
	}

	public void disconnect() {
		CoWorldLog.debug("[handshake] discarded player={} reason=disconnect", player);
		if (sessionAccepted) {
			// A child that ends its session returns nothing: whoever was frozen for it is unfrozen here, from the real
			// server's own last state, rather than waiting for a return that will never come.
			PlayerFreeze.server().unfreezeSession(activeSession, PlayerFreeze.Reason.CHILD_GONE);
			sessions.endSession(activeSession);
		}
		if (pingMonitor != null) {
			pingMonitor.close();
			pingMonitor = null;
		}
		sessionAccepted = false;
		activeSession = null;
		prober.close();
		state = State.NORMAL_PLAY;
	}

	public UUID activeSession() {
		return activeSession;
	}

	public long acceptedDiskAllowance() {
		return acceptedDiskAllowance;
	}

	/** The cache the client reported in Hello, if it reported one. Compared by the sync coordinator. */
	@Override
	public CacheDeclaration declaredCache() {
		return declaredCache;
	}

	@Override
	public boolean negotiating() {
		return state != State.NORMAL_PLAY;
	}

	private Decline decline(int reason) {
		Decline decline = new Decline(reason);
		CoWorldLog.debug("[handshake] decline player={} reason={}", player, decline.reasonName());
		state = State.NORMAL_PLAY;
		prober.discard();
		return decline;
	}
}
