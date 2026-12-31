package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.CoWorldCommon;
import gladiatorsarius.coworld.common.config.CoWorldDefaults;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets.Accept;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets.Decline;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets.Hello;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets.ManifestEntry;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets.ModStateVerdict;
import gladiatorsarius.coworld.common.protocol.ProtocolVersion;
import gladiatorsarius.coworld.server.config.CoWorldConfig;
import gladiatorsarius.coworld.server.handshake.HandshakeHandler;
import gladiatorsarius.coworld.server.handshake.PingProber;
import gladiatorsarius.coworld.server.handshake.Rejection;
import gladiatorsarius.coworld.server.handshake.SessionManager;
import gladiatorsarius.coworld.server.sync.ModStateEvidence;
import gladiatorsarius.coworld.server.sync.ModStateTable;
import gladiatorsarius.coworld.server.sync.TableModStateEvidence;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundKeepAlivePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

/**
 * The server's half of the handshake ([handshake.md](../docs/handshake.md)), decided over a real joined connection.
 *
 * <p>A unit test cannot reach this. Every handler is built on the connection the server itself created for a login, so
 * {@code PingProber} and {@code PingMonitor} are constructed the way production constructs them, the probes travel as
 * real {@code ClientboundKeepAlivePacket}s, and the echoes arrive through the same static hooks the connection mixins
 * call. The Hello each test decides on is decoded by {@code Hello.CODEC}, the codec the server's receiver uses, so the
 * bytes are the wire bytes. Only the socket is absent: the login's connection runs over an in-memory channel, which is
 * what a game test has instead of a client.
 *
 * <p>The accepting path end to end, with a real client process, is {@code HandshakeClientGameTest} in the client game
 * test job. These tests cover the branches one server cannot reach at once: a declined or malformed Hello, a probe that
 * never comes back, and a login that sends no Hello at all.
 */
public final class HandshakeServerGameTest {
	private static final long ALLOWANCE = 64L * 1024 * 1024;
	private static final int SIMULATION_DISTANCE = 6;
	/** One fixed identity, so the login's own stat and advancement files are written once rather than per test. */
	private static final UUID PLAYER_ID = UUID.fromString("00000000-0000-0000-0000-0000000000c0");

	/** One negotiation under test: the handler, the connection it speaks on, and the sessions it fills. */
	private record Negotiation(HandshakeHandler handler, ServerGamePacketListenerImpl listener,
							   SessionManager sessions) {
	}

	/**
	 * A server configuration that differs from the defaults only where a test says so. A record is copied in full, so
	 * every component the handshake reads is named here.
	 */
	private static CoWorldConfig config(boolean requireCoworld, int maxPing, int maxOwnershipRadius) {
		return config(requireCoworld, maxPing, maxOwnershipRadius, CoWorldDefaults.HANDSHAKE_HELLO_TIMEOUT_TICKS,
			CoWorldDefaults.PING_PROBE_TIMEOUT_TICKS);
	}

	/**
	 * The same, with the two handshake windows set, so a test can prove the handler decides on the configured window
	 * rather than on the default it happens to equal in every other test here.
	 */
	private static CoWorldConfig config(boolean requireCoworld, int maxPing, int maxOwnershipRadius,
			int helloTimeoutTicks, int pingProbeTimeoutTicks) {
		CoWorldConfig defaults = CoWorldConfig.defaults();
		return new CoWorldConfig(true, requireCoworld, defaults.maxSubServers(), maxPing, maxOwnershipRadius,
			defaults.syncSpeedLimit(), helloTimeoutTicks, pingProbeTimeoutTicks,
			defaults.highPingTicks(), defaults.logLevel(), defaults.vanillaPlayerHandoverReleaseDistance(),
			defaults.redstoneTakeoverMaxChunks(), defaults.handoverOfferTimeoutTicks(), defaults.disconnectGraceTicks(),
			defaults.resendHistoryTicks(), defaults.resendHistoryBytes(), defaults.disconnectTimeoutTicks(),
			defaults.minSubserverTps(), defaults.subserverTpsWindowTicks(), defaults.playerHandoverPredictionTicks(),
			defaults.handoverVerificationTicks(), defaults.redstoneClaimRadiusChunks(), defaults.forwardPlayerInput(),
			defaults.subserverPropertyCarry(), defaults.playerFreezeEnabled(),
			defaults.playerPositionCorrectionThreshold(), defaults.offloadLevel());
	}

	private static CoWorldConfig config() {
		return config(false, CoWorldDefaults.MAX_PING, CoWorldDefaults.MAX_OWNERSHIP_RADIUS);
	}

	/**
	 * A negotiation on a fresh login, started at tick zero, filling the sessions it is given. The player and its
	 * connection are the server's own types, built the way a login builds them, over an in-memory channel: a game test
	 * has no client process to log in, and the handshake never touches the socket itself.
	 */
	private static Negotiation negotiation(GameTestHelper helper, CoWorldConfig config, ModStateEvidence evidence,
										   SessionManager sessions) {
		MinecraftServer server = helper.getLevel().getServer();
		ServerPlayer player = new ServerPlayer(server, helper.getLevel(),
			new GameProfile(PLAYER_ID, "coworld-handshake"), ClientInformation.createDefault());
		ServerGamePacketListenerImpl listener = new ServerGamePacketListenerImpl(server,
			new Connection(PacketFlow.SERVERBOUND), player,
			CommonListenerCookie.createInitial(player.getGameProfile(), false));
		HandshakeHandler handler = new HandshakeHandler(config, sessions, listener,
			CoWorldCommon.releaseVersion(), ProtocolVersion.V1_SCHEMA_ID, ProtocolVersion.V1_SCHEMA_VERSION,
			evidence);
		handler.start(0L);
		handler.tick(0L);
		return new Negotiation(handler, listener, sessions);
	}

	private static Negotiation negotiation(GameTestHelper helper, CoWorldConfig config, ModStateEvidence evidence) {
		return negotiation(helper, config, evidence, new SessionManager(1));
	}

	private static Negotiation negotiation(GameTestHelper helper) {
		return negotiation(helper, config(), ModStateEvidence.NONE);
	}

	private static Hello hello(boolean offloading, long diskAllowance, int simulationDistance) {
		return new Hello(CoWorldCommon.releaseVersion(), ProtocolVersion.ANNOUNCED, offloading, diskAllowance,
			simulationDistance, ProtocolVersion.V1_SCHEMA_ID, ProtocolVersion.V1_SCHEMA_VERSION, null);
	}

	/**
	 * A Hello written field by field in the documented encoding and decoded by the real codec. A value the record
	 * itself refuses (an unsupported protocol, a negative allowance) can still arrive on the wire, and this is how it
	 * arrives.
	 */
	private static Hello decoded(int protocolVersion, boolean offloading, long diskAllowance, int simulationDistance,
								 String schemaId, int schemaVersion) {
		FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
		try {
			byte[] release = CoWorldCommon.releaseVersion().getBytes(StandardCharsets.UTF_8);
			buffer.writeInt(release.length);
			buffer.writeBytes(release);
			buffer.writeInt(protocolVersion);
			buffer.writeBoolean(offloading);
			buffer.writeLong(diskAllowance);
			buffer.writeInt(simulationDistance);
			byte[] schema = schemaId.getBytes(StandardCharsets.UTF_8);
			buffer.writeByte(1);
			buffer.writeInt(schema.length);
			buffer.writeBytes(schema);
			buffer.writeInt(schemaVersion);
			buffer.writeByte(0);
			return Hello.CODEC.decode(buffer);
		} finally {
			buffer.release();
		}
	}

	/**
	 * One probe echo, through the two hooks the connection mixins call: the write that starts the measurement and the
	 * serverbound keepalive that ends it. Returns what the handler answers the echo with.
	 */
	private static Object answer(Negotiation negotiation, Object probe) {
		if (!(probe instanceof ClientboundKeepAlivePacket keepAlive)) {
			// Returning null lets the caller's own assertion report what it expected instead of a cast failing here.
			return null;
		}
		PingProber.onPacketSent(keepAlive);
		PingProber.onServerboundKeepAlive(negotiation.listener(), keepAlive.getId());
		return negotiation.handler().pollKeepAlive();
	}

	/** A Hello the server accepts, carried through all three probes to the Accept it decides on. */
	private static Accept accept(Negotiation negotiation, Hello hello) {
		Object first = negotiation.handler().receiveHello(hello);
		Object second = answer(negotiation, first);
		Object third = answer(negotiation, second);
		Object fourth = answer(negotiation, third);
		if (!(fourth instanceof Accept accept)) {
			throw new IllegalStateException("expected an Accept, got " + fourth);
		}
		return accept;
	}

	/**
	 * The accept carries the version this server announces, which is the same for every peer, so a version-gated
	 * payload has to read the peer's own announcement instead. This pins that the handler keeps it: a peer that
	 * announced V2 is reported as V2 even though the accept says the server's version.
	 */
	@GameTest
	public void theHandlerReportsTheVersionThePeerAnnounced(GameTestHelper helper) {
		Negotiation negotiation = negotiation(helper);
		Hello older = new Hello(CoWorldCommon.releaseVersion(), ProtocolVersion.V2, true, ALLOWANCE,
			SIMULATION_DISTANCE, ProtocolVersion.V1_SCHEMA_ID, ProtocolVersion.V1_SCHEMA_VERSION, null);

		Accept accept = accept(negotiation, older);

		helper.assertTrue(negotiation.handler().peerProtocolVersion() == ProtocolVersion.V2,
			"the handler must report the peer's own version, not the one the server announces");
		helper.assertTrue(accept.protocolVersion() == ProtocolVersion.ANNOUNCED,
			"the accept still carries the server's announced version");
		helper.succeed();
	}

	@GameTest
	public void aHelloForAnotherSchemaDeclinesWithIncompatibleVersions(GameTestHelper helper) {
		Negotiation negotiation = negotiation(helper);
		Hello hello = new Hello(CoWorldCommon.releaseVersion(), ProtocolVersion.ANNOUNCED, true, ALLOWANCE,
			SIMULATION_DISTANCE, "coworld-v2", ProtocolVersion.V1_SCHEMA_VERSION, null);

		Object result = negotiation.handler().receiveHello(hello);

		helper.assertTrue(result instanceof Decline decline
			&& decline.reason() == Decline.INCOMPATIBLE_VERSIONS, "expected an incompatible-versions decline");
		helper.assertTrue(negotiation.sessions().reservedSlots() == 0, "a declined Hello reserves no session");
		helper.succeed();
	}

	@GameTest
	public void aHelloForAnotherSchemaVersionDeclinesWithIncompatibleVersions(GameTestHelper helper) {
		Negotiation negotiation = negotiation(helper);
		Hello hello = new Hello(CoWorldCommon.releaseVersion(), ProtocolVersion.ANNOUNCED, true, ALLOWANCE,
			SIMULATION_DISTANCE, ProtocolVersion.V1_SCHEMA_ID, ProtocolVersion.V1_SCHEMA_VERSION + 1, null);

		Object result = negotiation.handler().receiveHello(hello);

		helper.assertTrue(result instanceof Decline decline
			&& decline.reason() == Decline.INCOMPATIBLE_VERSIONS, "expected an incompatible-versions decline");
		helper.succeed();
	}

	@GameTest
	public void aHelloFromAnotherReleaseDeclinesWithIncompatibleVersions(GameTestHelper helper) {
		Negotiation negotiation = negotiation(helper);
		Hello hello = new Hello("0.0.1-other", ProtocolVersion.ANNOUNCED, true, ALLOWANCE, SIMULATION_DISTANCE,
			ProtocolVersion.V1_SCHEMA_ID, ProtocolVersion.V1_SCHEMA_VERSION, null);

		Object result = negotiation.handler().receiveHello(hello);

		helper.assertTrue(result instanceof Decline decline
			&& decline.reason() == Decline.INCOMPATIBLE_VERSIONS, "expected an incompatible-versions decline");
		helper.succeed();
	}

	@GameTest
	public void aHelloWithAnUnsupportedProtocolDeclinesWithoutStartingANegotiation(GameTestHelper helper) {
		Negotiation negotiation = negotiation(helper);
		Hello hello = decoded(ProtocolVersion.CURRENT + 1, true, ALLOWANCE, SIMULATION_DISTANCE,
			ProtocolVersion.V1_SCHEMA_ID, ProtocolVersion.V1_SCHEMA_VERSION);

		Object result = negotiation.handler().receiveHello(hello);

		helper.assertTrue(!hello.valid(), "the codec refuses an unsupported protocol instead of passing it on");
		helper.assertTrue(result instanceof Decline decline
			&& decline.reason() == Decline.FAILED_NEGOTIATION, "expected a failed-negotiation decline");
		helper.assertTrue(negotiation.handler().state() == HandshakeHandler.State.NORMAL_PLAY,
			"a refused Hello ends the handshake as normal play");
		helper.succeed();
	}

	@GameTest
	public void aHelloAtTheCurrentProtocolReachesTheProbesAndAccepts(GameTestHelper helper) {
		// The accepted set is a range, so the newest accepted version has to walk the same path the oldest does: a
		// valid Hello at CURRENT must reach the probes and end in an Accept that carries the version the server writes.
		Negotiation negotiation = negotiation(helper);
		Hello hello = decoded(ProtocolVersion.CURRENT, true, ALLOWANCE, SIMULATION_DISTANCE,
			ProtocolVersion.V1_SCHEMA_ID, ProtocolVersion.V1_SCHEMA_VERSION);

		Object first = negotiation.handler().receiveHello(hello);
		Object second = answer(negotiation, first);
		Object third = answer(negotiation, second);
		Object fourth = answer(negotiation, third);

		helper.assertTrue(hello.valid(), "the codec accepts a Hello at the current protocol version");
		helper.assertTrue(first instanceof ClientboundKeepAlivePacket, "a current-version Hello starts the probes");
		helper.assertTrue(second instanceof ClientboundKeepAlivePacket, "a second probe follows the first echo");
		helper.assertTrue(fourth instanceof Accept, "the third echo accepts a current-version Hello");
		helper.assertTrue(((Accept) fourth).protocolVersion() == ProtocolVersion.ANNOUNCED,
			"the server answers with the version it writes, ANNOUNCED");
		helper.succeed();
	}

	@GameTest
	public void aZeroDiskAllowanceDeclinesOffloading(GameTestHelper helper) {
		Negotiation negotiation = negotiation(helper);

		Object result = negotiation.handler().receiveHello(hello(true, 0L, SIMULATION_DISTANCE));

		helper.assertTrue(result instanceof Decline decline
			&& decline.reason() == Decline.OFFLOADING_DISABLED, "expected an offloading-disabled decline");
		helper.succeed();
	}

	@GameTest
	public void aNegativeDiskAllowanceOnTheWireDeclinesInsteadOfThrowing(GameTestHelper helper) {
		Negotiation negotiation = negotiation(helper);
		Hello hello = decoded(ProtocolVersion.V1, true, -1L, SIMULATION_DISTANCE, ProtocolVersion.V1_SCHEMA_ID,
			ProtocolVersion.V1_SCHEMA_VERSION);

		Object result = negotiation.handler().receiveHello(hello);

		helper.assertTrue(!hello.valid(), "the codec refuses a negative allowance instead of passing it on");
		helper.assertTrue(result instanceof Decline decline
			&& decline.reason() == Decline.FAILED_NEGOTIATION, "expected a failed-negotiation decline");
		helper.succeed();
	}

	@GameTest
	public void aHelloThatOptedOutDeclinesWithClientOptedOut(GameTestHelper helper) {
		Negotiation negotiation = negotiation(helper);

		Object result = negotiation.handler().receiveHello(hello(false, ALLOWANCE, SIMULATION_DISTANCE));

		helper.assertTrue(result instanceof Decline decline
			&& decline.reason() == Decline.CLIENT_OPTED_OUT, "expected a client-opted-out decline");
		helper.succeed();
	}

	@GameTest
	public void threeProbesAreRequiredAndEachCarriesANegativeId(GameTestHelper helper) {
		Negotiation negotiation = negotiation(helper);

		Object first = negotiation.handler().receiveHello(hello(true, ALLOWANCE, SIMULATION_DISTANCE));
		Object second = answer(negotiation, first);
		Object third = answer(negotiation, second);
		Object fourth = answer(negotiation, third);

		helper.assertTrue(first instanceof ClientboundKeepAlivePacket, "a Hello the server takes starts the probes");
		helper.assertTrue(second instanceof ClientboundKeepAlivePacket, "a second probe follows the first echo");
		helper.assertTrue(third instanceof ClientboundKeepAlivePacket, "a third probe follows the second echo");
		helper.assertTrue(fourth instanceof Accept, "the third echo completes the negotiation");
		helper.assertTrue(((ClientboundKeepAlivePacket) first).getId() < 0
			&& ((ClientboundKeepAlivePacket) second).getId() < 0
			&& ((ClientboundKeepAlivePacket) third).getId() < 0,
			"every probe id is negative, so it cannot equal a pending vanilla challenge");
		helper.assertTrue(((ClientboundKeepAlivePacket) first).getId() != ((ClientboundKeepAlivePacket) second).getId()
			&& ((ClientboundKeepAlivePacket) second).getId() != ((ClientboundKeepAlivePacket) third).getId(),
			"each probe carries its own id");
		helper.succeed();
	}

	@GameTest
	public void anEchoOfAProbeAlreadyAnsweredDeclinesTheNegotiation(GameTestHelper helper) {
		Negotiation negotiation = negotiation(helper);
		Object first = negotiation.handler().receiveHello(hello(true, ALLOWANCE, SIMULATION_DISTANCE));
		ClientboundKeepAlivePacket probe = (ClientboundKeepAlivePacket) first;
		PingProber.onPacketSent(probe);
		PingProber.onServerboundKeepAlive(negotiation.listener(), probe.getId());
		negotiation.handler().pollKeepAlive();

		PingProber.onServerboundKeepAlive(negotiation.listener(), probe.getId());
		Object result = negotiation.handler().pollKeepAlive();

		helper.assertTrue(result instanceof Decline decline
			&& decline.reason() == Decline.FAILED_NEGOTIATION, "a stale echo declines instead of counting twice");
		helper.succeed();
	}

	@GameTest
	public void aMedianAtThePingCapIsAccepted(GameTestHelper helper) {
		Negotiation negotiation = negotiation(helper, config(false, 0, CoWorldDefaults.MAX_OWNERSHIP_RADIUS),
			ModStateEvidence.NONE);

		Accept accept = accept(negotiation, hello(true, ALLOWANCE, SIMULATION_DISTANCE));

		helper.assertTrue(accept.requestedRadius() == Math.min(SIMULATION_DISTANCE, CoWorldDefaults.MAX_OWNERSHIP_RADIUS),
			"a median equal to the cap passes");
		helper.succeed();
	}

	@GameTest
	public void anExpiredProbeDeadlineDeclinesTheNegotiation(GameTestHelper helper) {
		Negotiation negotiation = negotiation(helper);
		negotiation.handler().receiveHello(hello(true, ALLOWANCE, SIMULATION_DISTANCE));

		negotiation.handler().tick(CoWorldDefaults.PING_PROBE_TIMEOUT_TICKS);
		Object result = negotiation.handler().expiredResult();

		helper.assertTrue(result instanceof Decline decline
			&& decline.reason() == Decline.FAILED_NEGOTIATION, "an unanswered probe declines the negotiation");
		helper.assertTrue(negotiation.sessions().reservedSlots() == 0, "a failed negotiation reserves no session");
		helper.succeed();
	}

	/**
	 * {@code handshake_hello_timeout_ticks} is the window, not a default the handler hard-codes: one tick before the
	 * configured value the login is untouched, at it the window is decided.
	 */
	@GameTest
	public void aConfiguredHelloWindowEndsTheWaitAtItsOwnTick(GameTestHelper helper) {
		int window = 5;
		Negotiation required = negotiation(helper, config(true, CoWorldDefaults.MAX_PING,
			CoWorldDefaults.MAX_OWNERSHIP_RADIUS, window, CoWorldDefaults.PING_PROBE_TIMEOUT_TICKS),
			ModStateEvidence.NONE);
		Negotiation optional = negotiation(helper, config(false, CoWorldDefaults.MAX_PING,
			CoWorldDefaults.MAX_OWNERSHIP_RADIUS, window, CoWorldDefaults.PING_PROBE_TIMEOUT_TICKS),
			ModStateEvidence.NONE);

		required.handler().tick(window - 1L);
		optional.handler().tick(window - 1L);

		helper.assertTrue(required.handler().expiredResult() == null,
			"require_coworld refused a login before the configured Hello window of " + window + " ticks closed");
		helper.assertTrue(optional.handler().state() == HandshakeHandler.State.WAITING_FOR_HELLO,
			"a login that may play unmodded left the Hello wait before the configured window of " + window
				+ " ticks closed");

		required.handler().tick(window);
		optional.handler().tick(window);

		helper.assertTrue(required.handler().expiredResult() instanceof Rejection,
			"require_coworld did not refuse the login at handshake_hello_timeout_ticks=" + window);
		// Without require_coworld the window ends the same way and the answer is null, so the state is what shows
		// the login was decided rather than left waiting.
		helper.assertTrue(optional.handler().expiredResult() == null,
			"without require_coworld the login at handshake_hello_timeout_ticks=" + window + " was refused");
		helper.assertTrue(optional.handler().state() == HandshakeHandler.State.NORMAL_PLAY,
			"without require_coworld the login was still waiting for a Hello at handshake_hello_timeout_ticks="
				+ window + ", so the configured window did not end it");
		helper.succeed();
	}

	/**
	 * {@code ping_probe_timeout_ticks} is the window for each probe: an unanswered probe is still pending one tick
	 * before the configured value and declines the negotiation at it.
	 */
	@GameTest
	public void aConfiguredProbeWindowExpiresAtItsOwnTick(GameTestHelper helper) {
		int window = 3;
		Negotiation negotiation = negotiation(helper, config(false, CoWorldDefaults.MAX_PING,
			CoWorldDefaults.MAX_OWNERSHIP_RADIUS, CoWorldDefaults.HANDSHAKE_HELLO_TIMEOUT_TICKS, window),
			ModStateEvidence.NONE);
		Object first = negotiation.handler().receiveHello(hello(true, ALLOWANCE, SIMULATION_DISTANCE));

		negotiation.handler().tick(window - 1L);

		helper.assertTrue(first instanceof ClientboundKeepAlivePacket, "an accepted Hello did not start the probes");
		helper.assertTrue(negotiation.handler().expiredResult() == null,
			"an unanswered probe expired before the configured window of " + window + " ticks closed");

		negotiation.handler().tick(window);

		helper.assertTrue(negotiation.handler().expiredResult() instanceof Decline decline
			&& decline.reason() == Decline.FAILED_NEGOTIATION,
			"an unanswered probe did not decline at ping_probe_timeout_ticks=" + window);
		helper.succeed();
	}

	@GameTest
	public void aMissingHelloRejectsTheLoginOnlyWhenTheServerRequiresTheMod(GameTestHelper helper) {
		Negotiation required = negotiation(helper, config(true, CoWorldDefaults.MAX_PING,
			CoWorldDefaults.MAX_OWNERSHIP_RADIUS), ModStateEvidence.NONE);
		Negotiation optional = negotiation(helper, config(false, CoWorldDefaults.MAX_PING,
			CoWorldDefaults.MAX_OWNERSHIP_RADIUS), ModStateEvidence.NONE);

		required.handler().tick(CoWorldDefaults.HANDSHAKE_HELLO_TIMEOUT_TICKS);
		optional.handler().tick(CoWorldDefaults.HANDSHAKE_HELLO_TIMEOUT_TICKS);

		helper.assertTrue(required.handler().expiredResult() instanceof Rejection rejection
			&& rejection.message().equals("This server requires the CoWorld mod. Install CoWorld and reconnect."),
			"require_coworld refuses a login that sent no Hello");
		helper.assertTrue(optional.handler().expiredResult() == null,
			"without require_coworld the same login continues as normal play");
		helper.succeed();
	}

	@GameTest
	public void acceptCarriesTheCappedRadiusTheSyncLimitAndAnUnverifiedVerdict(GameTestHelper helper) {
		Negotiation negotiation = negotiation(helper, config(false, CoWorldDefaults.MAX_PING, 3),
			ModStateEvidence.NONE);

		Accept accept = accept(negotiation, hello(true, ALLOWANCE, SIMULATION_DISTANCE));

		helper.assertTrue(accept.protocolVersion() == ProtocolVersion.ANNOUNCED,
			"the accepted protocol is the one the server writes");
		helper.assertTrue(accept.requestedRadius() == 3, "the radius is the client's distance capped by the server");
		helper.assertTrue(accept.syncSpeedLimit() == CoWorldConfig.defaults().syncSpeedLimit(),
			"the accept carries the server's sync speed limit");
		helper.assertTrue(negotiation.sessions().session(accept.sessionId()) != null,
			"the accept names a session the server now holds");
		helper.assertTrue(accept.modState() == ModStateVerdict.UNVERIFIED && !accept.modState().permitsLaunch(),
			"no evidence is unverified, which permits no launch");
		helper.succeed();
	}

	/**
	 * The mod-state table the mod ships, read the way the server reads it. A test that built its own table would prove
	 * the classifier and not the verdict a real server hands out.
	 */
	private static ModStateTable shippedTable() {
		try (InputStream stream = HandshakeServerGameTest.class.getResourceAsStream("/coworld-modstate.json")) {
			if (stream == null) throw new AssertionError("the shipped mod-state table is not on the classpath");
			return ModStateTable.parse(new String(stream.readAllBytes(), StandardCharsets.UTF_8));
		} catch (IOException exception) {
			throw new AssertionError("could not read the shipped mod-state table: " + exception.getMessage(), exception);
		}
	}

	@GameTest
	public void aClassifiedModsRootPermitsTheLaunch(GameTestHelper helper) {
		ManifestEntry coworld = new ManifestEntry(1, "coworld-" + CoWorldCommon.releaseVersion() + ".jar", 1L,
			new byte[32]);
		TableModStateEvidence evidence = TableModStateEvidence.of(shippedTable(), List.of(coworld));
		Negotiation negotiation = negotiation(helper, config(), evidence);

		Accept accept = accept(negotiation, hello(true, ALLOWANCE, SIMULATION_DISTANCE));

		helper.assertTrue(accept.modState() == ModStateVerdict.COMPATIBLE && accept.modState().permitsLaunch(),
			"the shipped table classifies this mod's own jar, which permits the launch");
		helper.succeed();
	}

	@GameTest
	public void aDeclinedModStateVerdictTravelsInTheAccept(GameTestHelper helper) {
		ManifestEntry unknown = new ManifestEntry(1, "mods/unknown.jar", 1L, new byte[32]);
		TableModStateEvidence evidence = TableModStateEvidence.of(ModStateTable.empty(), List.of(unknown));
		Negotiation negotiation = negotiation(helper, config(), evidence);

		Accept accept = accept(negotiation, hello(true, ALLOWANCE, SIMULATION_DISTANCE));

		helper.assertTrue(accept.modState() == ModStateVerdict.VETOED && !accept.modState().permitsLaunch(),
			"a mod the server cannot classify vetoes the launch");
		helper.succeed();
	}

	@GameTest
	public void aHelloWithoutACacheDeclarationIsAcceptedAndDeclaresNone(GameTestHelper helper) {
		Negotiation negotiation = negotiation(helper);

		accept(negotiation, hello(true, ALLOWANCE, SIMULATION_DISTANCE));

		helper.assertTrue(negotiation.handler().declaredCache() == null,
			"a Hello that declared no cache leaves the session with none");
		helper.succeed();
	}

	@GameTest
	public void everyJoinGetsItsOwnSessionAndADisconnectReleasesIt(GameTestHelper helper) {
		SessionManager sessions = new SessionManager(2);
		Negotiation first = negotiation(helper, config(), ModStateEvidence.NONE, sessions);
		Negotiation second = negotiation(helper, config(), ModStateEvidence.NONE, sessions);
		Accept firstAccept = accept(first, hello(true, ALLOWANCE, SIMULATION_DISTANCE));
		Accept secondAccept = accept(second, hello(true, ALLOWANCE, SIMULATION_DISTANCE));

		helper.assertTrue(!firstAccept.sessionId().equals(secondAccept.sessionId()),
			"two joins never share a session");
		first.handler().disconnect();

		UUID ended = firstAccept.sessionId();
		helper.assertTrue(sessions.session(ended) == null, "a disconnect ends the session it accepted");
		helper.assertTrue(sessions.reservedSlots() == 1, "a disconnect releases that session's capacity slot");
		helper.assertTrue(sessions.session(secondAccept.sessionId()) != null,
			"the other connection's session is untouched");
		helper.succeed();
	}
}
