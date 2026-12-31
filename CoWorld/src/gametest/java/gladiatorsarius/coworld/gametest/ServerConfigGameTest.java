package gladiatorsarius.coworld.gametest;

import net.fabricmc.loader.api.FabricLoader;
import gladiatorsarius.coworld.client.deltasync.ResendHistory;
import gladiatorsarius.coworld.common.config.OffloadLevel;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles;
import gladiatorsarius.coworld.common.cyclesync.UnitHistory;
import gladiatorsarius.coworld.common.protocol.CyclePackets.Cycle;
import gladiatorsarius.coworld.common.sync.TokenBucket;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter;
import gladiatorsarius.coworld.server.arbitration.TpsGuard;
import gladiatorsarius.coworld.server.config.CoWorldConfig;
import gladiatorsarius.coworld.server.deltasync.ServerChunkInstall;
import gladiatorsarius.coworld.server.deltasync.ServerCycleLanes;
import gladiatorsarius.coworld.server.disconnect.HandBackTracker;
import gladiatorsarius.coworld.server.disconnect.OwnershipReclaimer;
import gladiatorsarius.coworld.server.handover.HandoverCoordinator;
import gladiatorsarius.coworld.server.handshake.PingMonitor;
import gladiatorsarius.coworld.server.handshake.SessionManager;
import gladiatorsarius.coworld.server.handshake.SustainedPingCounter;
import gladiatorsarius.coworld.server.ownership.LiveClaimFacts;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.ownership.OwnershipSessions;
import gladiatorsarius.coworld.server.ownership.OwnershipSpine;
import gladiatorsarius.coworld.server.ownership.SessionReadiness;
import gladiatorsarius.coworld.server.playerborder.CrossingPredictor;
import gladiatorsarius.coworld.server.sync.ServerChunkVersions;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/**
 * The server settings of {@code docs/configs.md} at the values this server actually loaded.
 *
 * <p>Every other proof of a setting is a unit test with a number the test picked itself, which cannot show that the
 * running server reads the file's value and hands it to the component that acts on it. Each test here takes the
 * config the dedicated server loaded at start, builds the same object the server builds from it, and asserts the
 * documented behaviour at exactly the configured value: the inclusive squares, the equality boundaries, the one
 * second of sync allowance, the offer timeout, the grace, the retention age and the sustained-ping threshold.
 *
 * <p>A setting whose only consumer is the handshake (offload_enabled, require_coworld, max_ping,
 * max_ownership_radius' Hello cap, the Hello and probe deadlines) needs a live connection to reach, so it is not
 * asserted here.
 */
public final class ServerConfigGameTest {
	private static final Identifier OVERWORLD = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final ChunkPos ORIGIN = new ChunkPos(0, 0);
	/** The one unit the reclaim test hands to a child and then lets go silent. */
	private static final TransferUnit COMMITTED_UNIT = new TransferUnit(OVERWORLD, Set.of(ORIGIN));

	/** The block coordinate at the centre of a chunk column, used to stand a player exactly on a chunk. */
	private static double blockX(int chunkX) {
		return chunkX * 16.0 + 8.0;
	}

	@GameTest
	public void theOwnershipSpineTakesItsArbiterLimitsFromTheConfig(GameTestHelper helper) {
		CoWorldConfig config = CoWorldConfig.load(FabricLoader.getInstance().getConfigDir());
		ClaimArbiter arbiter = OwnershipSpine.from(config).arbiter();
		helper.assertTrue(arbiter.maxSetChunks() == config.redstoneTakeoverMaxChunks(),
			"the arbiter holds max_set_chunks=" + arbiter.maxSetChunks() + " but redstone_takeover_max_chunks="
				+ config.redstoneTakeoverMaxChunks());
		helper.assertTrue(arbiter.occupiedReleaseDistance() == config.vanillaPlayerHandoverReleaseDistance(),
			"the arbiter holds release_distance=" + arbiter.occupiedReleaseDistance()
				+ " but vanilla_player_handover_release_distance="
				+ config.vanillaPlayerHandoverReleaseDistance());
		helper.succeed();
	}

	@GameTest
	public void theOwnershipSpineTakesItsTpsGuardFromTheConfig(GameTestHelper helper) {
		CoWorldConfig config = CoWorldConfig.load(FabricLoader.getInstance().getConfigDir());
		TpsGuard guard = OwnershipSpine.from(config).tpsGuard();
		helper.assertTrue(guard.minimumTps() == config.minSubserverTps(),
			"the guard holds minimum_tps=" + guard.minimumTps() + " but min_subserver_tps="
				+ config.minSubserverTps());
		helper.assertTrue(guard.windowTicks() == config.subserverTpsWindowTicks(),
			"the guard holds window_ticks=" + guard.windowTicks() + " but subserver_tps_window_ticks="
				+ config.subserverTpsWindowTicks());
		helper.succeed();
	}

	@GameTest
	public void theClaimFactsTakeTheOffloadLevelFromTheConfig(GameTestHelper helper) {
		CoWorldConfig config = CoWorldConfig.load(FabricLoader.getInstance().getConfigDir());
		var sessions = new OwnershipSessions();
		var session = UUID.randomUUID();
		sessions.bind(UUID.randomUUID(), session);
		var unit = new TransferUnit(OVERWORLD, Set.of(ORIGIN));
		var configured = new LiveClaimFacts(List.of(), sessions, SessionReadiness.NONE, sessionId -> 8,
			sessionId -> true, config.offloadLevel(), sessionId -> true);
		var maximum = new LiveClaimFacts(List.of(), sessions, SessionReadiness.NONE, sessionId -> 8,
			sessionId -> true, OffloadLevel.MAXIMUM, sessionId -> true);

		helper.assertTrue(configured.awayFromEverySession(unit) == (config.offloadLevel() == OffloadLevel.MAXIMUM),
			"only offload_level=maximum asks whether a unit is away from every session, and the facts must carry the"
				+ " configured offload_level=" + config.offloadLevel().configName());
		helper.assertTrue(maximum.awayFromEverySession(unit), "no player stands near the unit");
		helper.assertTrue(configured.mayClaimAway(session) == (config.offloadLevel() == OffloadLevel.MAXIMUM),
			"the claim facts must carry the configured offload_level=" + config.offloadLevel().configName());
		helper.assertTrue(maximum.mayClaimAway(session),
			"offload_level=maximum with a clear ping and no failed window must allow an away claim");
		helper.succeed();
	}

	@GameTest
	public void aChunkExactlyAtTheReleaseDistanceStaysProtected(GameTestHelper helper) {
		int distance = CoWorldConfig.load(FabricLoader.getInstance().getConfigDir()).vanillaPlayerHandoverReleaseDistance();
		ClaimArbiter.Position atTheEdge = new ClaimArbiter.Position(OVERWORLD, blockX(distance), blockX(0));
		ClaimArbiter.Position oneFurther = new ClaimArbiter.Position(OVERWORLD, blockX(distance + 1), blockX(0));
		helper.assertFalse(ClaimArbiter.movedBeyond(ORIGIN, atTheEdge, distance),
			"a player exactly " + distance + " chunks away released the chunk it occupies");
		helper.assertTrue(ClaimArbiter.movedBeyond(ORIGIN, oneFurther, distance),
			"a player " + (distance + 1) + " chunks away did not release the chunk it occupies");
		helper.succeed();
	}

	@GameTest
	public void aMemberExactlyAtTheClaimRadiusIsRequested(GameTestHelper helper) {
		int radius = CoWorldConfig.load(FabricLoader.getInstance().getConfigDir()).redstoneClaimRadiusChunks();
		TransferUnit unit = new TransferUnit(OVERWORLD, Set.of(ORIGIN));
		ClaimArbiter.Position atTheEdge = new ClaimArbiter.Position(OVERWORLD, blockX(radius), blockX(0));
		ClaimArbiter.Position oneFurther = new ClaimArbiter.Position(OVERWORLD, blockX(radius + 1), blockX(0));
		helper.assertTrue(ClaimArbiter.requests(unit, atTheEdge, radius),
			"a member exactly " + radius + " chunks away was not requested");
		helper.assertFalse(ClaimArbiter.requests(unit, oneFurther, radius),
			"a member " + (radius + 1) + " chunks away was requested");
		helper.succeed();
	}

	/**
	 * The reach a claim round gives a session is {@code redstone_claim_radius_chunks} capped by the radius that session
	 * was accepted for, which is the rule {@code CoWorldServer} builds its claim facts from. Both sides are asserted on
	 * a session each: one accepted for more than the configured reach, which the setting has to cap, and one accepted
	 * for less, which the session has to cap. A factory that ignored the setting would answer the first with the
	 * session's own radius, and one that ignored the session would answer the second with the configured reach.
	 *
	 * <p>The round's own boundary at the configured reach is {@link #aMemberExactlyAtTheClaimRadiusIsRequested}.
	 */
	@GameTest
	public void theClaimReachIsTheConfiguredRadiusCappedByTheSession(GameTestHelper helper) {
		CoWorldConfig config = CoWorldConfig.load(FabricLoader.getInstance().getConfigDir());
		int configured = config.redstoneClaimRadiusChunks();
		int wideRadius = configured + 24;
		SessionManager sessions = new SessionManager(2);
		UUID wider = sessions.acceptSession(wideRadius, wideRadius);
		UUID narrower = sessions.acceptSession(3, 3);
		LiveClaimFacts.ClaimRadius reach = LiveClaimFacts.effective(sessions, configured);

		helper.assertTrue(reach.radiusOf(wider) == configured,
			"a session accepted for " + wideRadius + " chunks reaches " + reach.radiusOf(wider)
				+ " with redstone_claim_radius_chunks=" + configured + ", so the setting did not cap it");
		helper.assertTrue(reach.radiusOf(narrower) == Math.min(3, configured),
			"a session accepted for 3 chunks reaches " + reach.radiusOf(narrower)
				+ " with redstone_claim_radius_chunks=" + configured + ", so the session did not cap the setting");
		helper.assertTrue(reach.radiusOf(new UUID(0L, 99L)) == configured,
			"a session the manager does not know does not reach redstone_claim_radius_chunks=" + configured);
		helper.succeed();
	}

	/**
	 * {@code disconnect_timeout_ticks} is the window a vanished owner gets: the chunks are still its one tick before the
	 * configured count is reached and reclaimed at it. The first lane is the one the server builds, through
	 * {@link ServerCycleLanes#from}, which is the only way {@code CoWorldServer} builds one; the second is built 50 ticks
	 * longer through the constructor that factory calls, so a lane that ignored the number it was given fails. The count
	 * starts at the last valid advancing heartbeat, which is the tick both lanes are given.
	 */
	@GameTest
	public void aVanishedOwnerIsReclaimedAtTheConfiguredTimeout(GameTestHelper helper) {
		CoWorldConfig config = CoWorldConfig.load(FabricLoader.getInstance().getConfigDir());
		int configured = config.disconnectTimeoutTicks();
		Reclaim atConfigured = Reclaim.of(config);
		Reclaim longer = Reclaim.of(configured + 50);
		atConfigured.heartbeatAt(100);
		longer.heartbeatAt(100);

		atConfigured.tick(100 + configured - 1);
		helper.assertTrue(atConfigured.lanes().active(atConfigured.session()),
			"a lane was reclaimed one tick before disconnect_timeout_ticks=" + configured);

		atConfigured.tick(100 + configured);
		helper.assertTrue(!atConfigured.lanes().active(atConfigured.session()),
			"a lane survived disconnect_timeout_ticks=" + configured + " ticks after its last advancing heartbeat");
		helper.assertTrue(atConfigured.ledger().ownership(OVERWORLD, ORIGIN).owner()
				== OwnershipLedger.RealServer.INSTANCE,
			"the reclaimed lane's chunk did not go back to the real server");

		longer.tick(100 + configured + 49);
		helper.assertTrue(longer.lanes().active(longer.session()),
			"a lane whose own window is 50 ticks longer was reclaimed before its window closed");

		longer.tick(100 + configured + 50);
		helper.assertTrue(!longer.lanes().active(longer.session()),
			"a lane was not reclaimed at the window it was given, so it does not read the timeout it is built with");
		helper.succeed();
	}

	/**
	 * One session's committed unit on its own lane, at a timeout the test names. The commit is the ledger's own five
	 * steps, so the lane opens on a boundary the destination installed rather than on a hand-built one.
	 */
	private static final class Reclaim {
		private final OwnershipLedger ledger = new OwnershipLedger(10);
		private final ServerCycleLanes lanes;
		private final UUID session = new UUID(0L, 0xA1);
		private final long generation;

		/** How one fixture's lanes are built, so the two ways differ only in the line that names the window. */
		@FunctionalInterface
		private interface Build {
			ServerCycleLanes with(OwnershipLedger ledger, AtomicLong now);
		}

		/** The lane the server builds: the factory {@code CoWorldServer} calls with the config it loaded. */
		static Reclaim of(CoWorldConfig config) {
			return new Reclaim((ledger, now) -> ServerCycleLanes.from(ledger, handovers(ledger), install(), config,
				now::get));
		}

		/** A lane on a window this test picks, through the constructor the factory calls. */
		static Reclaim of(int timeoutTicks) {
			return new Reclaim((ledger, now) -> new ServerCycleLanes(ledger, handovers(ledger), install(), timeoutTicks,
				now::get));
		}

		/** The coordinator the lanes hand a stop through; this fixture never hands one over. */
		private static HandoverCoordinator handovers(OwnershipLedger ledger) {
			return new HandoverCoordinator(ledger, offer -> false, owner -> null);
		}

		/** The slots the lanes write through: every write lands and nothing is restored. */
		private static ServerChunkInstall install() {
			return new ServerChunkInstall(new ServerChunkInstall.Slots() {
				@Override
				public void write(ServerChunkInstall.Write write) {
				}

				@Override
				public void restore(ServerChunkInstall.Write write) {
				}
			}, new ServerChunkVersions());
		}

		private Reclaim(Build build) {
			AtomicLong now = new AtomicLong();
			lanes = build.with(ledger, now);
			OwnershipLedger.SubServer owner = new OwnershipLedger.SubServer(session);
			var offer = ledger.offer(COMMITTED_UNIT, OwnershipLedger.RealServer.INSTANCE, owner, 0).orElseThrow();
			var ready = new OwnershipLedger.Boundary(Map.of(ORIGIN, new OwnershipLedger.Frontier(0, 1)));
			var stoppedAt = new OwnershipLedger.Boundary(Map.of(ORIGIN, new OwnershipLedger.Frontier(1, 2)));
			var stopped = new OwnershipLedger.FinalState(Map.of(ORIGIN, 0L), stoppedAt, new UUID(0L, 3L));
			ledger.ready(offer, owner, ready, 0);
			ledger.requestStop(offer, true, 0);
			ledger.sourceStopped(offer, OwnershipLedger.RealServer.INSTANCE, stopped, 1);
			var commit = ledger.destinationInstalled(offer, owner, stopped, 2).orElseThrow();
			generation = commit.ownership().generation();
			lanes.committed(commit);
		}

		OwnershipLedger ledger() {
			return ledger;
		}

		ServerCycleLanes lanes() {
			return lanes;
		}

		UUID session() {
			return session;
		}

		/**
		 * One no-change cycle at the committed generation, which is the heartbeat the reclaim counter resets on. It
		 * advances the installed boundary by exactly one tick, which is the step the admission rules ask for: a cycle's
		 * frontier advances by the distance its sequence does. The arrival tick is the count the timer starts from.
		 */
		void heartbeatAt(long now) {
			var frontier = new CompletedCycles.Frontier(generation, 2,
				Map.of(new CompletedCycles.Chunk(OVERWORLD.toString(), ORIGIN.x(), ORIGIN.z()),
					new CompletedCycles.Boundary(2, 0)), Set.of());
			lanes.receive(session, new Cycle(1, Map.of(UnitHistory.of(COMMITTED_UNIT), frontier), Map.of()), now);
		}

		void tick(long tick) {
			lanes.tick(tick);
		}
	}
	@GameTest
	public void theSessionCapRefusesOneSessionMoreThanTheConfig(GameTestHelper helper) {
		CoWorldConfig config = CoWorldConfig.load(FabricLoader.getInstance().getConfigDir());
		SessionManager sessions = new SessionManager(config.maxSubServers());
		acceptSessions(sessions, config.maxSubServers());
		helper.assertTrue(sessions.reservedSlots() == config.maxSubServers(),
			"the session manager reserved " + sessions.reservedSlots() + " of max_sub_servers="
				+ config.maxSubServers());
		helper.assertTrue(sessions.acceptSession(8, 8) == null,
			"the server admitted a session past max_sub_servers=" + config.maxSubServers());
		helper.succeed();
	}

	@GameTest
	public void theAcceptRadiusCapIsTheConfiguredOne(GameTestHelper helper) {
		CoWorldConfig config = CoWorldConfig.load(FabricLoader.getInstance().getConfigDir());
		SessionManager sessions = new SessionManager(1);
		UUID sessionId = sessions.acceptSession(32, 32);
		sessions.applySimulationDistance(sessionId, 32, 1, config.maxOwnershipRadius());
		helper.assertTrue(sessions.session(sessionId).nominalRadius() == Math.min(32, config.maxOwnershipRadius()),
			"a client at simulation distance 32 was given radius " + sessions.session(sessionId).nominalRadius()
				+ " under max_ownership_radius=" + config.maxOwnershipRadius());
		helper.succeed();
	}

	@GameTest
	public void aWindowAtTheMinimumTpsKeepsTheRadius(GameTestHelper helper) {
		CoWorldConfig config = CoWorldConfig.load(FabricLoader.getInstance().getConfigDir());
		TpsGuard guard = new TpsGuard(config.minSubserverTps(), config.subserverTpsWindowTicks());
		int window = config.subserverTpsWindowTicks();
		helper.assertTrue(guard.reductionAfterSample(0, window, elapsedNanos(window), completedAtMinimum(config, window)) == 0,
			"a window at exactly min_subserver_tps=" + config.minSubserverTps() + " reduced the radius");
		helper.assertTrue(TpsGuard.effectiveRadius(32, config.maxOwnershipRadius(), 1)
				== Math.max(0, Math.min(32, config.maxOwnershipRadius()) - 1),
			"one chunk of reduction did not lower the effective radius by one");
		helper.succeed();
	}

	@GameTest
	public void aWindowBelowTheMinimumTpsReducesOneChunk(GameTestHelper helper) {
		CoWorldConfig config = CoWorldConfig.load(FabricLoader.getInstance().getConfigDir());
		TpsGuard guard = new TpsGuard(config.minSubserverTps(), config.subserverTpsWindowTicks());
		int window = config.subserverTpsWindowTicks();
		long short_ = Math.max(0, completedAtMinimum(config, window) - 1);
		helper.assertTrue(guard.reductionAfterSample(0, window, elapsedNanos(window), short_)
				== reductionBelowMinimum(config),
			"a window below min_subserver_tps=" + config.minSubserverTps() + " gave reduction "
				+ guard.reductionAfterSample(0, window, elapsedNanos(window), short_));
		helper.assertTrue(guard.reductionAfterSample(3, window, elapsedNanos(window), short_)
				== 3 + reductionBelowMinimum(config),
			"a failed window did not add to the reduction the session already carried");
		helper.succeed();
	}

	@GameTest
	public void theSyncBucketHoldsOneSecondOfAllowance(GameTestHelper helper) {
		CoWorldConfig config = CoWorldConfig.load(FabricLoader.getInstance().getConfigDir());
		long[] clock = {0L};
		TokenBucket bucket = new TokenBucket(config.syncSpeedLimit(), () -> clock[0]);
		helper.assertTrue(bucket.credit() == (double) config.syncSpeedLimit(),
			"the bucket started with " + bucket.credit() + " bytes of credit, not sync_speed_limit="
				+ config.syncSpeedLimit());
		helper.assertTrue(bucket.tryTake(oneAllowance(config)),
			"the bucket could not pay one second of allowance in a single request");
		clock[0] += 1_000_000_000L;
		// credit() reports the balance without refilling, so the refill has to be asked for through a take.
		helper.assertTrue(bucket.tryTake(oneAllowance(config)),
			"one elapsed second did not refill the bucket to sync_speed_limit=" + config.syncSpeedLimit());
		helper.assertTrue(bucket.credit() == 0.0,
			"the bucket held " + bucket.credit() + " bytes after spending its whole one-second allowance");
		helper.succeed();
	}

	@GameTest
	public void anOfferExpiresAtItsConfiguredTimeout(GameTestHelper helper) {
		CoWorldConfig config = CoWorldConfig.load(FabricLoader.getInstance().getConfigDir());
		OwnershipSpine spine = OwnershipSpine.from(config);
		OwnershipLedger ledger = spine.ledger();
		int timeout = config.handoverOfferTimeoutTicks();
		TransferUnit unit = new TransferUnit(OVERWORLD, Set.of(ORIGIN));
		var destination = new OwnershipLedger.SubServer(UUID.randomUUID());
		ledger.offer(unit, OwnershipLedger.RealServer.INSTANCE, destination, 0L).orElseThrow();
		helper.assertTrue(reservationStatus(ledger, unit, timeout - 1)
				== OwnershipLedger.ReservationStatus.ACTIVE,
			"the offer was not active one tick before handover_offer_timeout_ticks=" + timeout);
		helper.assertTrue(reservationStatus(ledger, unit, timeout)
				== OwnershipLedger.ReservationStatus.EXPIRED_PENDING_RETIREMENT,
			"the offer was still active at handover_offer_timeout_ticks=" + timeout);
		spine.tick(timeout);
		helper.assertTrue(reservationStatus(ledger, unit, timeout) == null,
			"the expired attempt still held its reservation after the tick that retires it");
		helper.assertTrue(ledger.ownership(OVERWORLD, ORIGIN).owner().equals(OwnershipLedger.RealServer.INSTANCE),
			"an expired offer moved the chunk to " + ledger.ownership(OVERWORLD, ORIGIN).owner());
		helper.succeed();
	}

	@GameTest
	public void theGraceRunsBeforeAnyChunkIsReturned(GameTestHelper helper) {
		int grace = CoWorldConfig.load(FabricLoader.getInstance().getConfigDir()).disconnectGraceTicks();
		OwnershipReclaimer reclaimer = new OwnershipReclaimer(grace);
		var session = new OwnershipLedger.SubServer(UUID.randomUUID());
		reclaimer.begin(session, 0L);
		helper.assertTrue(reclaimer.phase(session.sessionId()) == HandBackTracker.Phase.GRACE,
			"a disconnect started in phase " + reclaimer.phase(session.sessionId()) + ", not the grace");
		helper.assertTrue(reclaimer.tick(grace - 1, owned -> Map.of()).isEmpty(),
			"the hand-back started one tick before disconnect_grace_ticks=" + grace);
		helper.assertTrue(reclaimer.tick(grace, owned -> Map.of()).size() == 1,
			"the hand-back did not start at disconnect_grace_ticks=" + grace);
		helper.succeed();
	}

	@GameTest
	public void aRetainedBatchIsDroppedWhenItsAgeReachesTheConfiguredLimit(GameTestHelper helper) {
		CoWorldConfig config = CoWorldConfig.load(FabricLoader.getInstance().getConfigDir());
		ResendHistory history = new ResendHistory(config.resendHistoryTicks(), config.resendHistoryBytes());
		var chunk = new CompletedCycles.Chunk(OVERWORLD.toString(), 0, 0);
		helper.assertTrue(history.retain(1L, Map.of(chunk, 1L), new byte[] {1, 2, 3}, 3L, 0L),
			"the history refused a three-byte batch inside resend_history_bytes=" + config.resendHistoryBytes());
		helper.assertTrue(history.resend(chunk, 0L, 1L, config.resendHistoryTicks() - 1).isPresent(),
			"the batch was dropped before resend_history_ticks=" + config.resendHistoryTicks());
		helper.assertTrue(history.resend(chunk, 0L, 1L, config.resendHistoryTicks()).isEmpty(),
			"the batch survived resend_history_ticks=" + config.resendHistoryTicks());
		helper.succeed();
	}

	@GameTest
	public void aBatchOverTheByteBoundIsRefusedAndTheOldestGoesFirst(GameTestHelper helper) {
		CoWorldConfig config = CoWorldConfig.load(FabricLoader.getInstance().getConfigDir());
		long bound = config.resendHistoryBytes();
		ResendHistory history = new ResendHistory(config.resendHistoryTicks(), bound);
		var oldest = new CompletedCycles.Chunk(OVERWORLD.toString(), 0, 0);
		var newest = new CompletedCycles.Chunk(OVERWORLD.toString(), 1, 0);
		helper.assertTrue(history.retain(1L, Map.of(oldest, 1L), new byte[] {1}, Math.max(1L, bound - 1), 0L),
			"the history refused a batch inside resend_history_bytes=" + bound);
		helper.assertFalse(history.retain(2L, Map.of(newest, 1L), new byte[] {1}, bound + 1, 0L),
			"the history retained a batch larger than resend_history_bytes=" + bound);
		helper.assertTrue(history.retain(3L, Map.of(newest, 1L), new byte[] {1}, 2L, 0L),
			"the history refused a batch that fits once the oldest is evicted");
		helper.assertTrue(history.resend(oldest, 0L, 1L, 0L).isEmpty(),
			"the oldest batch survived the resend_history_bytes=" + bound + " bound");
		helper.assertTrue(history.resend(newest, 0L, 1L, 0L).isPresent(),
			"the newest batch did not survive the resend_history_bytes=" + bound + " bound");
		helper.succeed();
	}

	@GameTest
	public void theHighPingCounterAsksOncePerStretch(GameTestHelper helper) {
		CoWorldConfig config = CoWorldConfig.load(FabricLoader.getInstance().getConfigDir());
		int interval = PingMonitor.SAMPLE_INTERVAL_TICKS;
		SustainedPingCounter counter = new SustainedPingCounter(config.maxPing(), config.highPingTicks(), interval);
		int samplesToThreshold = (config.highPingTicks() + interval - 1) / interval;
		helper.assertTrue(highSamples(counter, samplesToThreshold, config.maxPing()) == 1,
			"reaching high_ping_ticks=" + config.highPingTicks() + " over " + samplesToThreshold
				+ " samples did not raise exactly one request");
		helper.assertTrue(highSamples(counter, 1, config.maxPing()) == 0,
			"a later sample in the same stretch raised a second request");
		helper.assertFalse(counter.record(config.maxPing()), "a sample at max_ping did not end the stretch");
		helper.assertTrue(highSamples(counter, samplesToThreshold, config.maxPing()) == 1,
			"a new stretch of high ping did not raise its own request");
		helper.succeed();
	}

	@GameTest
	public void theCrossingHorizonIsTheConfiguredPrediction(GameTestHelper helper) {
		CoWorldConfig config = CoWorldConfig.load(FabricLoader.getInstance().getConfigDir());
		var start = new CrossingPredictor.Position(OVERWORLD.toString(), blockX(0) + 7.5, blockX(0));
		var owners = new CrossingPredictor.OwnerLookup<String>() {
			@Override
			public CrossingPredictor.Assignment<String> assignmentAt(String dimension, int chunkX, int chunkZ) {
				return new CrossingPredictor.Assignment<>(chunkX >= 1 ? "child" : "server", 1L);
			}
		};
		String crossed = CrossingPredictor.destination(start, 1.0, 0.0, config.playerHandoverPredictionTicks(),
			"server", owners);
		helper.assertTrue("child".equals(crossed),
			"a crossing inside player_handover_prediction_ticks=" + config.playerHandoverPredictionTicks()
				+ " was not predicted: " + crossed);
		helper.assertTrue(CrossingPredictor.destination(start, 1.0e-9, 0.0,
				config.playerHandoverPredictionTicks(), "server", owners) == null,
			"a path that stays inside its chunk was predicted to cross");
		helper.succeed();
	}

	/** Fill the manager to its cap, so the next accept is the one the cap has to refuse. */
	private static void acceptSessions(SessionManager sessions, int cap) {
		for (int i = 0; i < cap; i++) {
			sessions.acceptSession(8, 8);
		}
	}

	/** One completed window at twenty real-server ticks per second, as the doc measures it. */
	private static long elapsedNanos(int windowTicks) {
		return windowTicks * 50_000_000L;
	}

	/** The completed ticks that are exactly the configured minimum over that window, rounded up so it is never below. */
	private static long completedAtMinimum(CoWorldConfig config, int windowTicks) {
		return ((long) config.minSubserverTps() * windowTicks + 19L) / 20L;
	}

	/** A minimum of zero has nothing below it, so a failed window is only possible above zero. */
	private static int reductionBelowMinimum(CoWorldConfig config) {
		return config.minSubserverTps() == 0 ? 0 : 1;
	}

	/** The largest single request the bucket can carry, which is one second of allowance. */
	private static int oneAllowance(CoWorldConfig config) {
		return (int) Math.min(Integer.MAX_VALUE, Math.max(1L, config.syncSpeedLimit()));
	}

	private static OwnershipLedger.ReservationStatus reservationStatus(OwnershipLedger ledger, TransferUnit unit,
			long now) {
		OwnershipLedger.ReservationView reservation = ledger.view(unit, now).members().get(ORIGIN)
			.reservation().orElse(null);
		return reservation instanceof OwnershipLedger.Reservation offer ? offer.status() : null;
	}

	/** Feed high samples and count how many of them raised a hand-back request. */
	private static int highSamples(SustainedPingCounter counter, int samples, int maxPing) {
		int requests = 0;
		for (int i = 0; i < samples; i++) {
			if (counter.record(maxPing + 1L)) requests++;
		}
		return requests;
	}
}
