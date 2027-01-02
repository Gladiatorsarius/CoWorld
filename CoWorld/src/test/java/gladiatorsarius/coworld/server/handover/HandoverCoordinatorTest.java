package gladiatorsarius.coworld.server.handover;

import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HandoverCoordinatorTest {
	private static final Identifier OVERWORLD = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final Identifier NETHER = Identifier.fromNamespaceAndPath("minecraft", "nether");
	private static final ChunkPos CHUNK = new ChunkPos(2, 3);
	private static final TransferUnit UNIT = new TransferUnit(OVERWORLD, Set.of(CHUNK));
	private static final ChunkPos OTHER_CHUNK = new ChunkPos(9, 9);
	private static final TransferUnit OTHER_UNIT = new TransferUnit(OVERWORLD, Set.of(OTHER_CHUNK));
	private static final UUID SESSION = new UUID(0L, 9L);
	private static final UUID STATE = new UUID(0L, 5L);
	private static final UUID OTHER_STATE = new UUID(0L, 6L);
	private static final OwnershipLedger.Owner SERVER = OwnershipLedger.RealServer.INSTANCE;
	private static final OwnershipLedger.Owner CLIENT = new OwnershipLedger.SubServer(SESSION);
	private static final long TIMEOUT = 100L;

	private final OwnershipLedger ledger = new OwnershipLedger(TIMEOUT);
	private final Map<OwnershipLedger.Owner, List<CustomPacketPayload>> sent = new HashMap<>();
	private final Map<OwnershipLedger.Owner, HandoverCoordinator.Peer> peers = new HashMap<>();
	private final AtomicBoolean eligible = new AtomicBoolean(true);
	private final HandoverCoordinator coordinator = new HandoverCoordinator(ledger, offer -> eligible.get(), peers::get);

	@Test
	void beginSendsTheOfferToBothRolesAndReservesTheUnit() {
		connect(SERVER);
		connect(CLIENT);

		OwnershipLedger.Offer offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();

		assertEquals(1, received(SERVER).size());
		assertEquals(1, received(CLIENT).size());
		HandoverPackets.Offer payload = (HandoverPackets.Offer) received(CLIENT).getFirst();
		assertEquals(offer.id(), payload.attemptId());
		assertEquals(UNIT, payload.unit());
		assertSame(HandoverPackets.OwnerRef.REAL_SERVER, payload.source());
		assertEquals(new HandoverPackets.OwnerRef(SESSION), payload.destination());
		assertEquals(Map.of(CHUNK, 0L), payload.sourceGenerations());
		assertEquals(OwnershipLedger.ReservationStatus.ACTIVE, reservationStatus(0L));
	}

	/**
	 * A destination that answered that it cannot install this unit is not offered it again. Without this the unit came
	 * back on every round, was refused again, and burned the offer timeout until the caller's deadline ran out - while
	 * the real server already held the state and could have gone on simulating it.
	 */
	@Test
	void aUnitTheDestinationRefusedIsNotOfferedThereAgain() {
		connect(SERVER);
		connect(CLIENT);
		var offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();

		coordinator.receive(CLIENT, new HandoverPackets.InstallRefused(offer.id(), OVERWORLD, CHUNK.x(), CHUNK.z(),
			0L, "install REFUSED_ENTITIES"), 1L);

		assertTrue(reservation(offer.id()).isEmpty(), "the attempt ended on the refusal instead of at its timeout");
		assertTrue(coordinator.begin(UNIT, SERVER, CLIENT, 2L).isEmpty(),
			"and the unit is not offered to that destination again");
		assertTrue(coordinator.begin(OTHER_UNIT, SERVER, CLIENT, 3L).isPresent(),
			"while another unit still is: one refused chunk does not bar the destination");
	}

	@Test
	void aRefusalFromARoleTheAttemptDoesNotNameEndsNothing() {
		connect(SERVER);
		connect(CLIENT);
		var offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();

		coordinator.receive(SERVER, new HandoverPackets.InstallRefused(offer.id(), OVERWORLD, CHUNK.x(), CHUNK.z(),
			0L, "install REFUSED_ENTITIES"), 1L);

		assertEquals(OwnershipLedger.ReservationStatus.ACTIVE, reservationStatus(offer.id()),
			"the reporter comes from the connection, and the source is not the destination this attempt names");
		coordinator.abort(offer.id(), 2L);
		assertTrue(coordinator.begin(UNIT, SERVER, CLIENT, 3L).isPresent(),
			"and nothing was remembered against the unit, so it is offered again once the attempt ends");
	}

	@Test
	void beginRefusesARoleWithoutAPeer() {
		connect(SERVER);

		assertTrue(coordinator.begin(UNIT, SERVER, CLIENT, 0L).isEmpty());
		assertTrue(reservation(0L).isEmpty());
	}

	@Test
	void beginRefusesAUnitTheSourceDoesNotOwn() {
		connect(SERVER);
		connect(CLIENT);

		assertTrue(coordinator.begin(UNIT, CLIENT, SERVER, 0L).isEmpty());
		assertTrue(reservation(0L).isEmpty());
	}

	@Test
	void readinessSendsTheStopToTheSourceOnly() {
		connect(SERVER);
		connect(CLIENT);
		OwnershipLedger.Offer offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();

		coordinator.receive(CLIENT, new HandoverPackets.Ready(offer.id(), boundary(4, 2)), 1L);

		assertEquals(2, received(SERVER).size());
		HandoverPackets.Stop stop = (HandoverPackets.Stop) received(SERVER).get(1);
		assertEquals(offer.id(), stop.attemptId());
		assertEquals(UNIT, stop.unit());
		assertEquals(1, received(CLIENT).size());
	}

	/** The chunks a destination is preparing are the ones its live offer carries, for the asked dimension only. */
	@Test
	void preparingNamesTheChunksADestinationIsPreparing() {
		connect(SERVER);
		connect(CLIENT);
		coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();

		assertEquals(List.of(CHUNK), coordinator.preparing(CLIENT, OVERWORLD));
		assertTrue(coordinator.preparing(SERVER, OVERWORLD).isEmpty(), "the source is not the destination");
		assertTrue(coordinator.preparing(CLIENT, NETHER).isEmpty(), "another dimension prepares nothing");
		assertTrue(coordinator.preparing(null, OVERWORLD).isEmpty());
		assertTrue(coordinator.preparing(CLIENT, null).isEmpty());
	}

	/** The attempt a chunk belongs to is the one whose unit holds it, not merely the first one the destination prepares. */
	@Test
	void preparingOfferNamesTheAttemptAChunkBelongsTo() {
		connect(SERVER);
		connect(CLIENT);
		var offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();

		assertSame(offer, coordinator.preparingOffer(CLIENT, OVERWORLD, CHUNK).orElseThrow());
		assertTrue(coordinator.preparingOffer(CLIENT, OVERWORLD, OTHER_CHUNK).isEmpty(), "a chunk no unit holds");
		assertTrue(coordinator.preparingOffer(SERVER, OVERWORLD, CHUNK).isEmpty(), "the source is not the destination");
		assertTrue(coordinator.preparingOffer(CLIENT, NETHER, CHUNK).isEmpty());
		assertTrue(coordinator.preparingOffer(null, OVERWORLD, CHUNK).isEmpty());
		assertTrue(coordinator.preparingOffer(CLIENT, null, CHUNK).isEmpty());
		assertTrue(coordinator.preparingOffer(CLIENT, OVERWORLD, null).isEmpty());
	}

	/** How many attempts a destination is preparing, and none for a role that is not a destination. */
	@Test
	void inFlightCountsTheAttemptsADestinationIsPreparing() {
		connect(SERVER);
		connect(CLIENT);
		coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();

		assertEquals(1, coordinator.inFlight(CLIENT));
		assertEquals(0, coordinator.inFlight(SERVER));
		assertEquals(0, coordinator.inFlight(null));
	}

	/** The final marker and the commit that follows it are both announced, and the listener sees the commit. */
	@Test
	void theCommitPathIsAnnounced() {
		connect(SERVER);
		connect(CLIENT);
		var offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		coordinator.receive(CLIENT, new HandoverPackets.Ready(offer.id(), boundary(4, 2)), 1L);
		var committed = new ArrayList<OwnershipLedger.Commit>();
		coordinator.onCommit(committed::add);

		try (var log = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldServer")) {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");
			coordinator.receive(SERVER, new HandoverPackets.FinalMarker(offer.id(), stoppedState(4, STATE)), 2L);
			coordinator.receive(CLIENT, new HandoverPackets.Installed(offer.id(), stoppedState(4, STATE)), 3L);

			assertEquals("INFO", log.only("[handover] final marker attempt=" + offer.id() + " tick=2 destination="),
				"the final marker is announced with the role it goes to");
			assertEquals("INFO", log.only("[handover] commit attempt=" + offer.id() + " owner="),
				"the commit is announced with its owner and generation");
			assertEquals(1, committed.size(), "the commit listener is told");
		} finally {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
		}
	}

	/** A commit whose listener throws is announced, and the commit still reaches both roles. */
	@Test
	void aCommitListenerThatThrowsIsAnnounced() {
		connect(SERVER);
		connect(CLIENT);
		var offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		coordinator.receive(CLIENT, new HandoverPackets.Ready(offer.id(), boundary(4, 2)), 1L);
		coordinator.onCommit(commit -> {
			throw new IllegalStateException("listener failed");
		});

		try (var log = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldServer")) {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");
			coordinator.receive(SERVER, new HandoverPackets.FinalMarker(offer.id(), stoppedState(4, STATE)), 2L);
			coordinator.receive(CLIENT, new HandoverPackets.Installed(offer.id(), stoppedState(4, STATE)), 3L);

			assertEquals("INFO", log.only("[handover] commit listener failed attempt=" + offer.id()),
				"a listener that throws is said out loud");
			assertTrue(received(SERVER).stream().anyMatch(HandoverPackets.Commit.class::isInstance),
				"the commit still reaches the source");
		} finally {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
		}
	}

	/** An installation the ledger will not commit is refused, and the line says so. */
	@Test
	void aRefusedInstallationSaysSo() {
		connect(SERVER);
		connect(CLIENT);
		var offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		coordinator.receive(CLIENT, new HandoverPackets.Ready(offer.id(), boundary(4, 2)), 1L);
		coordinator.receive(SERVER, new HandoverPackets.FinalMarker(offer.id(), stoppedState(4, STATE)), 2L);

		try (var log = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldServer")) {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");
			coordinator.receive(CLIENT, new HandoverPackets.Installed(offer.id(), stoppedState(9, OTHER_STATE)), 3L);

			assertEquals("INFO", log.only("[handover] refused attempt=" + offer.id()
				+ " reason=installation refused"), "the refusal names the attempt and the reason");
		} finally {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
		}
	}

	/** An offer that goes out is announced with the unit it carries, the roles it goes between and the tick. */
	@Test
	void aSentOfferIsAnnounced() {
		connect(SERVER);
		connect(CLIENT);

		try (var log = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldServer")) {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");
			var offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();

			assertEquals("INFO", log.only("[handover] offer attempt=" + offer.id()
				+ " dimension=minecraft:overworld chunks=1 source=INSTANCE destination="),
				"the offer line names the attempt and unit");
		} finally {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
		}
	}

	/** A refusal from a role the attempt does not name is announced and does not end the attempt. */
	@Test
	void aRefusalFromTheWrongRoleSaysSo() {
		connect(SERVER);
		connect(CLIENT);
		var offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();

		try (var log = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldServer")) {
			coordinator.receive(SERVER, new HandoverPackets.InstallRefused(offer.id(), OVERWORLD, CHUNK.x(),
				CHUNK.z(), 0L, "install REFUSED_ENTITIES"), 1L);

			assertEquals("INFO", log.only("[handover] install refusal from a role the attempt does not name attempt="
				+ offer.id()));
			assertFalse(reservation(1L).isEmpty(), "another role's refusal does not end the attempt");
		} finally {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
		}
	}

	/** The destination's refusal is announced with the unit and the reason it gave. */
	@Test
	void aDestinationRefusalIsAnnounced() {
		connect(SERVER);
		connect(CLIENT);
		var offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();

		try (var log = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldServer")) {
			coordinator.receive(CLIENT, new HandoverPackets.InstallRefused(offer.id(), OVERWORLD, CHUNK.x(),
				CHUNK.z(), 0L, "install REFUSED_ENTITIES"), 1L);

			assertTrue(log.has("INFO", "[handover] install refused attempt=" + offer.id()
				+ " unit=" + UNIT + " reason=install REFUSED_ENTITIES"), "the line carries the unit and the reason");
		} finally {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
		}
	}

	/** An abort that is dispatched is announced with the attempt, whether it cancels a stop and the tick. */
	@Test
	void aDispatchedAbortIsAnnounced() {
		connect(SERVER);
		connect(CLIENT);
		var offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();

		try (var log = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldServer")) {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");
			coordinator.abandon(CLIENT, 1L);

			assertEquals("INFO", log.only("[handover] abort attempt=" + offer.id() + " cancel_stop="),
				"the abort line names the attempt");
		} finally {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
		}
	}

	/** A readiness for an attempt the coordinator does not hold is announced, not dropped in silence. */
	@Test
	void aReadinessForAnUnknownAttemptSaysSo() {
		try (var log = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldServer")) {
			coordinator.receive(CLIENT, new HandoverPackets.Ready(99L, boundary(4, 2)), 1L);

			assertEquals("INFO", log.only("[handover] ready for an attempt this coordinator does not hold attempt=99"));
		} finally {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
		}
	}

	/** A readiness the ledger refuses is announced with the reporter it came from. */
	@Test
	void aRefusedReadinessSaysWhy() {
		connect(SERVER);
		connect(CLIENT);
		var offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();

		try (var log = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldServer")) {
			coordinator.receive(SERVER, new HandoverPackets.Ready(offer.id(), boundary(4, 2)), 1L);

			assertEquals("INFO", log.only("[handover] readiness refused attempt=" + offer.id() + " reporter="));
		} finally {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
		}
	}

	/** A stop the eligibility recheck will not take yet is announced as not a failure, and says which clause answered no. */
	@Test
	void aStopTheEligibilityRefusesIsAnnounced() {
		connect(SERVER);
		connect(CLIENT);
		var offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		eligible.set(false);

		try (var log = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldServer")) {
			coordinator.receive(CLIENT, new HandoverPackets.Ready(offer.id(), boundary(4, 2)), 1L);

			assertEquals("INFO", log.only("[handover] stop not requested yet attempt=" + offer.id()
				+ " awaiting the eligibility recheck reason=the rule refused it"),
				"the line names the clause that answered no");
		} finally {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
		}
	}

	/** A marker the ledger will not take yet is refused and not passed on. */
	@Test
	void aFinalMarkerTheLedgerWillNotTakeIsRefused() {
		connect(SERVER);
		connect(CLIENT);
		var offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		int sentToDestination = received(CLIENT).size();

		try (var log = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldServer")) {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");
			coordinator.receive(SERVER, new HandoverPackets.FinalMarker(offer.id(), stoppedState(4, STATE)), 2L);

			assertEquals("INFO", log.only("[handover] refused attempt=" + offer.id()
				+ " reason=final marker refused"), "the marker is refused and says by whom");
			assertEquals(sentToDestination, received(CLIENT).size(), "a refused marker never reaches the destination");
		} finally {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
		}
	}

	/** An end listener that throws is announced, and the attempt still ends. */
	@Test
	void anEndListenerThatThrowsIsAnnounced() {
		connect(SERVER);
		connect(CLIENT);
		var offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		coordinator.onEnd(attemptId -> {
			throw new IllegalStateException("listener failed");
		});
		coordinator.receive(CLIENT, new HandoverPackets.Ready(offer.id(), boundary(4, 2)), 1L);
		coordinator.receive(SERVER, new HandoverPackets.FinalMarker(offer.id(), stoppedState(4, STATE)), 2L);

		try (var log = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldServer")) {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");
			coordinator.receive(CLIENT, new HandoverPackets.Installed(offer.id(), stoppedState(4, STATE)), 3L);

			assertEquals("INFO", log.only("[handover] end listener failed attempt=" + offer.id()
				+ " reason=listener failed"), "an end listener that throws is said out loud");
			assertTrue(coordinator.pendingAborts().isEmpty(), "the attempt ended regardless");
		} finally {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
		}
	}

	/** A refusal for an attempt this coordinator does not hold is announced rather than swallowed. */
	@Test
	void anInstallRefusalForAnUnknownAttemptIsAnnounced() {
		connect(SERVER);
		connect(CLIENT);

		try (var log = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldServer")) {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");
			coordinator.receive(CLIENT, new HandoverPackets.InstallRefused(4242L, OVERWORLD, CHUNK.x(), CHUNK.z(), 0L,
				"install REFUSED_ENTITIES"), 1L);

			assertEquals("INFO", log.only("[handover] install refusal for an attempt this coordinator does not hold"
				+ " attempt=4242"), "the refusal names the attempt nobody holds");
		} finally {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
		}
	}

	/**
	 * An attempt begun here is stopped on the hand-back rule's word, not on the caller's claim rule, and the hand-back
	 * rule drops its evidence when the attempt ends.
	 */
	@Test
	void theHandBackRuleAnswersForAnAttemptBegunHere() {
		var asked = new ArrayList<Long>();
		var forgotten = new ArrayList<Long>();
		var handBack = new HandoverCoordinator.StopEligibility() {
			@Override
			public boolean stillEligible(OwnershipLedger.Offer offer) {
				asked.add(offer.id());
				return true;
			}

			@Override
			public void forget(long attemptId) {
				forgotten.add(attemptId);
			}
		};
		var claimRuleAsked = new ArrayList<Long>();
		var claimRule = new HandoverCoordinator.StopEligibility() {
			@Override
			public boolean stillEligible(OwnershipLedger.Offer offer) {
				claimRuleAsked.add(offer.id());
				return true;
			}
		};
		var rule = new HandoverCoordinator(ledger, claimRule, peers::get);
		rule.handBackEligibility(handBack);
		connect(SERVER);
		connect(CLIENT);

		var offer = rule.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		rule.receive(CLIENT, new HandoverPackets.Ready(offer.id(), boundary(4, 2)), 1L);

		assertEquals(List.of(offer.id()), asked, "an attempt begun here is stopped on the hand-back rule's word");
		assertTrue(claimRuleAsked.isEmpty(), "the caller's claim rule does not answer for an attempt it never reserved");

		rule.receive(SERVER, new HandoverPackets.FinalMarker(offer.id(), stoppedState(4, STATE)), 2L);
		rule.receive(CLIENT, new HandoverPackets.Installed(offer.id(), stoppedState(4, STATE)), 3L);

		assertEquals(List.of(offer.id()), forgotten, "the hand-back rule drops its evidence when the attempt ends");
	}

	/** A destination's refusal is remembered for its unit, and the oldest is only dropped past the cap. */
	@Test
	void aRefusalIsRememberedUpToTheCap() {
		connect(SERVER);
		connect(CLIENT);
		for (int i = 0; i < 512; i++) {
			var unit = new TransferUnit(OVERWORLD, Set.of(new ChunkPos(i, 0)));
			var offer = coordinator.begin(unit, SERVER, CLIENT, i).orElseThrow();
			coordinator.receive(CLIENT, new HandoverPackets.InstallRefused(offer.id(), OVERWORLD, i, 0, 0L,
				"install REFUSED_ENTITIES"), i);
		}

		var first = new TransferUnit(OVERWORLD, Set.of(new ChunkPos(0, 0)));
		assertTrue(coordinator.begin(first, SERVER, CLIENT, 1000L).isEmpty(),
			"the first refusal is still remembered with the map at the cap");

		var extra = new TransferUnit(OVERWORLD, Set.of(new ChunkPos(0, 1)));
		var offer = coordinator.begin(extra, SERVER, CLIENT, 1001L).orElseThrow();
		coordinator.receive(CLIENT, new HandoverPackets.InstallRefused(offer.id(), OVERWORLD, 0, 1, 0L,
			"install REFUSED_ENTITIES"), 1001L);

		assertFalse(coordinator.begin(first, SERVER, CLIENT, 1002L).isEmpty(),
			"one refusal past the cap drops the oldest, so that unit is offered again");
	}

	/** An attempt whose stop has gone out is not asked about on a later tick. */
	@Test
	void aStoppedAttemptIsNotAskedAboutAgain() {
		var asked = new ArrayList<Long>();
		var refusal = new String[] {"the destination's child is still running"};
		var rule = new HandoverCoordinator.StopEligibility() {
			@Override
			public boolean stillEligible(OwnershipLedger.Offer offer) {
				asked.add(offer.id());
				return refusal[0] == null;
			}

			@Override
			public String refusal(OwnershipLedger.Offer offer) {
				asked.add(offer.id());
				return refusal[0];
			}
		};
		var coordinator2 = new HandoverCoordinator(ledger, rule, peers::get);
		connect(SERVER);
		connect(CLIENT);
		var offer = coordinator2.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		coordinator2.receive(CLIENT, new HandoverPackets.Ready(offer.id(), boundary(4, 2)), 1L);
		refusal[0] = null;

		coordinator2.expire(50L);
		assertEquals(2, received(SERVER).size(), "the stop goes out once the recheck allows it");
		int askedAtStop = asked.size();

		coordinator2.expire(60L);
		assertEquals(askedAtStop, asked.size(), "an attempt already stopped is not asked about again");
	}

	/** A recheck that keeps refusing says why once per distinct reason, and sends the stop when it stops refusing. */
	@Test
	void aRecheckThatKeepsRefusingSaysWhyOncePerReason() {
		var refusal = new String[] {"the destination's child is still running"};
		var rule = new HandoverCoordinator.StopEligibility() {
			@Override
			public boolean stillEligible(OwnershipLedger.Offer offer) {
				return refusal[0] == null;
			}

			@Override
			public String refusal(OwnershipLedger.Offer offer) {
				return refusal[0];
			}
		};
		var coordinator2 = new HandoverCoordinator(ledger, rule, peers::get);
		connect(SERVER);
		connect(CLIENT);
		var offer = coordinator2.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		coordinator2.receive(CLIENT, new HandoverPackets.Ready(offer.id(), boundary(4, 2)), 1L);
		assertEquals(1, received(SERVER).size(), "the stop waits on the recheck");

		try (var log = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldServer")) {
			coordinator2.expire(50L);
			assertFalse(log.has("INFO", "[handover] stop still not requested attempt=" + offer.id()
				+ " reason=the destination's child is still running"), "the same reason is not repeated on every tick");

			refusal[0] = "the topology lost the dimension";
			coordinator2.expire(60L);
			assertTrue(log.has("INFO", "[handover] stop still not requested attempt=" + offer.id()
				+ " reason=the topology lost the dimension"), "a new reason is said out loud");

			refusal[0] = null;
			coordinator2.expire(70L);
			assertEquals(2, received(SERVER).size(), "the stop goes out once the recheck allows it");
			assertEquals(offer.id(), ((HandoverPackets.Stop) received(SERVER).get(1)).attemptId());
		}
	}

	/** An abort still waiting for a source that then goes away is dropped and said out loud. */
	@Test
	void anAbandonedAbortIsSaidOutLoud() {
		connect(SERVER);
		connect(CLIENT);
		var offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		coordinator.receive(CLIENT, new HandoverPackets.Ready(offer.id(), boundary(4, 2)), 1L);
		coordinator.expire(TIMEOUT);
		assertEquals(1, coordinator.pendingAborts().size());

		try (var log = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldServer")) {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");
			coordinator.abandon(SERVER, TIMEOUT + 1L);

			assertEquals("INFO", log.only("[handover] abort abandoned attempt=" + offer.id() + " source="),
				"the abandoned confirmation is said out loud");
			assertTrue(coordinator.pendingAborts().isEmpty(), "and it is no longer retried");
		} finally {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
		}
	}

	/** An attempt whose destination session is gone is announced with the role that went away. */
	@Test
	void anAbandonedDestinationIsSaidOutLoud() {
		connect(SERVER);
		connect(CLIENT);
		var offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		coordinator.receive(CLIENT, new HandoverPackets.Ready(offer.id(), boundary(4, 2)), 1L);

		try (var log = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldServer")) {
			coordinator.abandon(CLIENT, 2L);

			assertEquals("INFO", log.only("[handover] attempt abandoned because its destination session is gone"
				+ " attempt=" + offer.id() + " destination="), "the abandonment names the attempt and the role");
		} finally {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
		}
	}

	/** A confirmed abort is said out loud and stops being retried. */
	@Test
	void aConfirmedAbortIsSaidOutLoud() {
		connect(SERVER);
		connect(CLIENT);
		var offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		coordinator.receive(CLIENT, new HandoverPackets.Ready(offer.id(), boundary(4, 2)), 1L);
		coordinator.expire(TIMEOUT);
		assertEquals(1, coordinator.pendingAborts().size());

		try (var log = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldServer")) {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");
			coordinator.receive(SERVER, new HandoverPackets.AbortApplied(offer.id()), TIMEOUT + 1L);

			assertTrue(log.has("INFO", "[handover] abort applied attempt=" + offer.id() + " tick=" + (TIMEOUT + 1L)),
				"the confirmation is said out loud");
			assertTrue(coordinator.pendingAborts().isEmpty(), "and nothing is retried any more");
		} finally {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
		}
	}

	/** A confirmation that never comes is retried and, after enough tries, reported once with its cause. */
	@Test
	void anAbortThatNeverConfirmsIsReportedOnce() {
		connect(SERVER);
		connect(CLIENT);
		var offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		coordinator.receive(CLIENT, new HandoverPackets.Ready(offer.id(), boundary(4, 2)), 1L);
		coordinator.expire(TIMEOUT);

		try (var log = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldServer")) {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");
			long now = TIMEOUT;
			for (int i = 0; i < HandoverCoordinator.ABORT_REPORT_AFTER_RETRIES; i++) {
				now += HandoverCoordinator.ABORT_RETRY_TICKS;
				coordinator.expire(now);
			}

			assertFalse(log.has("INFO", "[handover] abort unconfirmed attempt=" + offer.id()),
				"nothing is reported before enough tries have failed");
			assertTrue(log.has("INFO", "[handover] abort retry attempt=" + offer.id() + " tick=" + now),
				"every try is said at debug");

			now += HandoverCoordinator.ABORT_RETRY_TICKS;
			coordinator.expire(now);

			assertEquals("INFO", log.only("[handover] abort unconfirmed attempt=" + offer.id()),
				"the retry is reported once it has failed enough times");

			now += HandoverCoordinator.ABORT_RETRY_TICKS;
			coordinator.expire(now);
			assertEquals("INFO", log.only("[handover] abort unconfirmed attempt=" + offer.id()),
				"and it is not reported again on the next tick");
		} finally {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
		}
	}

	/** What a destination is preparing is named per unit, and nothing is named without a destination or dimension. */
	@Test
	void preparingUnitsNamesWhatTheDestinationIsPreparing() {
		connect(SERVER);
		connect(CLIENT);
		coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();

		assertEquals(List.of(Set.of(CHUNK)), coordinator.preparingUnits(CLIENT, OVERWORLD),
			"the unit on its way to the destination is named");
		assertTrue(coordinator.preparingUnits(SERVER, OVERWORLD).isEmpty(), "the source is not preparing it");
		assertTrue(coordinator.preparingUnits(CLIENT, Identifier.fromNamespaceAndPath("minecraft", "the_nether")).isEmpty(),
			"another dimension is not this one");
		assertTrue(coordinator.preparingUnits(null, OVERWORLD).isEmpty(), "no destination names nothing");
		assertTrue(coordinator.preparingUnits(CLIENT, null).isEmpty(), "no dimension names nothing");
	}

	/** An abort listener that throws is announced, and the abort still ends the attempt. */
	@Test
	void anAbortListenerThatThrowsIsAnnounced() {
		connect(SERVER);
		connect(CLIENT);
		var offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		coordinator.onAbort(aborted -> {
			throw new IllegalStateException("listener failed");
		});

		try (var log = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldServer")) {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");
			assertTrue(coordinator.abort(offer.id(), 2L), "the abort still happens");

			assertEquals("INFO", log.only("[handover] abort listener failed attempt=" + offer.id()
				+ " reason=listener failed"), "an abort listener that throws is said out loud");
		} finally {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
		}
	}

	/** An aborted attempt tells the rules it is over, and its confirmation is not retried before the deadline. */
	@Test
	void anAbortedAttemptDropsItsRulesEvidenceAndWaitsBeforeRetrying() {
		var forgotten = new ArrayList<Long>();
		var recording = new HandoverCoordinator.StopEligibility() {
			@Override
			public boolean stillEligible(OwnershipLedger.Offer offer) {
				return true;
			}

			@Override
			public void forget(long attemptId) {
				forgotten.add(attemptId);
			}
		};
		var rule = new HandoverCoordinator(ledger, recording, peers::get);
		connect(SERVER);
		connect(CLIENT);
		var offer = rule.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		rule.receive(CLIENT, new HandoverPackets.Ready(offer.id(), boundary(4, 2)), 1L);

		assertTrue(rule.abort(offer.id(), 2L), "the abort happens");
		assertEquals(List.of(offer.id()), forgotten, "an aborted attempt drops the rule's evidence");

		rule.expire(TIMEOUT);
		assertEquals(1, rule.pendingAborts().size(), "a stopped attempt waits for its confirmation");
		int sent = received(SERVER).size();

		rule.expire(TIMEOUT + HandoverCoordinator.ABORT_RETRY_TICKS - 1);
		assertEquals(sent, received(SERVER).size(), "the retry waits for its deadline");

		rule.expire(TIMEOUT + HandoverCoordinator.ABORT_RETRY_TICKS);
		assertEquals(sent + 1, received(SERVER).size(), "and goes out once the deadline passes");
	}

	/** A confirmation the ledger will not take is refused and stays pending. */
	@Test
	void aRefusedConfirmationIsSaidOutLoudAndStaysPending() {
		connect(SERVER);
		connect(CLIENT);
		var offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		coordinator.receive(CLIENT, new HandoverPackets.Ready(offer.id(), boundary(4, 2)), 1L);
		coordinator.expire(TIMEOUT);
		assertEquals(1, coordinator.pendingAborts().size());

		try (var log = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldServer")) {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");
			coordinator.receive(CLIENT, new HandoverPackets.AbortApplied(offer.id()), TIMEOUT + 1L);

			assertEquals("INFO", log.only("[handover] refused attempt=" + offer.id()
				+ " reason=abort confirmation refused"), "the refusal says which confirmation was not taken");
			assertEquals(1, coordinator.pendingAborts().size(), "and the abort is still waiting");
		} finally {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
		}
	}

	/** An attempt that expires waits for its confirmation deadline before the abort is retried. */
	@Test
	void anExpiringAttemptWaitsForItsConfirmationDeadline() {
		connect(SERVER);
		connect(CLIENT);
		var offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		coordinator.receive(CLIENT, new HandoverPackets.Ready(offer.id(), boundary(4, 2)), 1L);

		int before = received(SERVER).size();
		coordinator.expire(TIMEOUT);
		assertEquals(1, coordinator.pendingAborts().size(), "the expired attempt waits for its confirmation");
		assertEquals(before + 1, received(SERVER).size(),
			"the abort is dispatched once and not retried in the tick that created it");
		int sent = received(SERVER).size();

		coordinator.expire(TIMEOUT + HandoverCoordinator.ABORT_RETRY_TICKS - 1);
		assertEquals(sent, received(SERVER).size(), "nothing is retried one tick before the deadline");

		coordinator.expire(TIMEOUT + HandoverCoordinator.ABORT_RETRY_TICKS);
		assertEquals(sent + 1, received(SERVER).size(), "the retry goes out on the deadline");
	}

	/** An abort asked for on request waits for the same deadline, and its silence is reported once. */
	@Test
	void anAbortOnRequestWaitsForItsDeadlineAndIsReportedOnce() {
		connect(SERVER);
		connect(CLIENT);
		var offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		coordinator.receive(CLIENT, new HandoverPackets.Ready(offer.id(), boundary(4, 2)), 1L);

		assertTrue(coordinator.abort(offer.id(), 2L), "the abort is dispatched");
		assertEquals(1, coordinator.pendingAborts().size(), "and it waits for its confirmation");
		int sent = received(SERVER).size();

		coordinator.expire(2L + HandoverCoordinator.ABORT_RETRY_TICKS - 1);
		assertEquals(sent, received(SERVER).size(), "nothing is retried one tick before the deadline");

		try (var log = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldServer")) {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");
			long now = 2L;
			for (int i = 0; i < HandoverCoordinator.ABORT_REPORT_AFTER_RETRIES; i++) {
				now += HandoverCoordinator.ABORT_RETRY_TICKS;
				coordinator.expire(now);
			}

			assertFalse(log.has("INFO", "[handover] abort unconfirmed attempt=" + offer.id()),
				"nothing is reported before enough tries have failed");

			now += HandoverCoordinator.ABORT_RETRY_TICKS;
			coordinator.expire(now);
			assertEquals("INFO", log.only("[handover] abort unconfirmed attempt=" + offer.id()),
				"the silence is reported once enough tries have failed");

			now += HandoverCoordinator.ABORT_RETRY_TICKS;
			coordinator.expire(now);
			assertEquals("INFO", log.only("[handover] abort unconfirmed attempt=" + offer.id()),
				"and it is not reported again");
		} finally {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
		}
	}

	/** A stop that is sent is announced with the role it went to and the tick it went at. */
	@Test
	void aSentStopIsAnnounced() {
		connect(SERVER);
		connect(CLIENT);
		var offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();

		try (var log = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldServer")) {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");
			coordinator.receive(CLIENT, new HandoverPackets.Ready(offer.id(), boundary(4, 2)), 1L);

			assertEquals("INFO", log.only("[handover] stop sent attempt=" + offer.id() + " source=INSTANCE tick=1"));
			assertEquals("INFO", log.only("[handover] stop attempt=" + offer.id() + " tick="),
				"the stop itself is announced");
		} finally {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
		}
	}

	/** A delivery that finds no peer says so, and the line names the role it could not reach. */
	@Test
	void aDeliveryWithNoPeerSaysWhy() {
		connect(SERVER);
		connect(CLIENT);
		var offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		peers.remove(SERVER);

		try (var log = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldServer")) {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");
			coordinator.receive(CLIENT, new HandoverPackets.Ready(offer.id(), boundary(4, 2)), 1L);

			assertTrue(log.has("INFO", "[handover] refused attempt=" + offer.id()
				+ " reason=no peer for the target role target=INSTANCE"), "the line names the role it could not reach");
		} finally {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
		}
	}

	/** A peer that throws on delivery says so too, rather than the failure passing silently. */
	@Test
	void aPeerThatThrowsSaysWhy() {
		connect(SERVER);
		connect(CLIENT);
		var offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		peers.put(SERVER, payload -> {
			throw new IllegalStateException("peer failed");
		});

		try (var log = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldServer")) {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");
			coordinator.receive(CLIENT, new HandoverPackets.Ready(offer.id(), boundary(4, 2)), 1L);

			assertTrue(log.has("INFO", "[handover] refused attempt=" + offer.id() + " reason=delivery failed"),
				"the failure is said out loud, not swallowed");
		} finally {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
		}
	}

	/** An offer that is skipped because the destination already refused the unit says so, and says why. */
	@Test
	void aSkippedOfferSaysWhy() {
		connect(SERVER);
		connect(CLIENT);
		var offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		coordinator.receive(CLIENT, new HandoverPackets.InstallRefused(offer.id(), OVERWORLD, CHUNK.x(), CHUNK.z(),
			0L, "install REFUSED_ENTITIES"), 1L);

		try (var log = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldServer")) {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");
			assertTrue(coordinator.begin(UNIT, SERVER, CLIENT, 2L).isEmpty());

			assertEquals("INFO", log.only("[handover] offer skipped unit="));
		} finally {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
		}
	}

	/** An attempt abandoned because its destination is gone is announced, so an operator sees why it stopped. */
	@Test
	void anAbandonedAttemptSaysWhy() {
		connect(SERVER);
		connect(CLIENT);
		coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();

		try (var log = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldServer")) {
			coordinator.abandon(CLIENT, 1L);

			assertEquals("INFO", log.only("[handover] attempt abandoned because its destination session is gone"));
		} finally {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
		}
	}

	/** A delivery with no peer for the role it must reach ends the attempt instead of waiting for a stop it cannot send. */
	@Test
	void aDeliveryWithNoPeerEndsTheAttempt() {
		connect(SERVER);
		connect(CLIENT);
		var ends = new ArrayList<Long>();
		coordinator.onEnd(ends::add);
		var offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		peers.remove(SERVER);

		coordinator.receive(CLIENT, new HandoverPackets.Ready(offer.id(), boundary(4, 2)), 1L);

		assertEquals(List.of(offer.id()), ends, "the attempt ended rather than waiting for a stop it cannot send");
		assertTrue(received(CLIENT).getLast() instanceof HandoverPackets.Abort, "the destination is told it was aborted");
	}

	/** A peer that throws on delivery ends the attempt rather than letting the failure reach the caller. */
	@Test
	void aPeerThatThrowsOnDeliveryEndsTheAttempt() {
		connect(SERVER);
		connect(CLIENT);
		var ends = new ArrayList<Long>();
		coordinator.onEnd(ends::add);
		var offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		peers.put(SERVER, payload -> {
			throw new IllegalStateException("peer failed");
		});

		coordinator.receive(CLIENT, new HandoverPackets.Ready(offer.id(), boundary(4, 2)), 1L);

		assertEquals(List.of(offer.id()), ends, "the attempt ended rather than leaving the failure unhandled");
		assertTrue(received(CLIENT).getLast() instanceof HandoverPackets.Abort, "the destination is told it was aborted");
	}

	@Test
	void readinessFromTheSourceIsRefused() {
		connect(SERVER);
		connect(CLIENT);
		OwnershipLedger.Offer offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();

		coordinator.receive(SERVER, new HandoverPackets.Ready(offer.id(), boundary(4, 2)), 1L);

		assertEquals(1, received(SERVER).size());
	}

	@Test
	void readinessBehindTheCommittedFrontierIsRefused() {
		transferToClient();
		sent.clear();
		connect(SERVER);
		OwnershipLedger.Offer offer = coordinator.begin(UNIT, CLIENT, SERVER, 10L).orElseThrow();

		coordinator.receive(SERVER, new HandoverPackets.Ready(offer.id(), boundary(4, 2)), 11L);

		assertEquals(1, received(SERVER).size());
	}

	@Test
	void stopIsNotSentWhenEligibilityIsGone() {
		connect(SERVER);
		connect(CLIENT);
		OwnershipLedger.Offer offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		eligible.set(false);

		coordinator.receive(CLIENT, new HandoverPackets.Ready(offer.id(), boundary(4, 2)), 1L);

		assertEquals(1, received(SERVER).size());
		coordinator.expire(TIMEOUT);
		assertEquals(2, received(SERVER).size());
		assertFalse(((HandoverPackets.Abort) received(SERVER).get(1)).cancelStop());
	}

	@Test
	void finalMarkerIsRelayedToTheDestination() {
		connect(SERVER);
		connect(CLIENT);
		OwnershipLedger.Offer offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		coordinator.receive(CLIENT, new HandoverPackets.Ready(offer.id(), boundary(4, 2)), 1L);
		HandoverPackets.FinalMarker marker = new HandoverPackets.FinalMarker(offer.id(), stoppedState(4, STATE));

		coordinator.receive(SERVER, marker, 2L);

		assertEquals(2, received(CLIENT).size());
		assertEquals(marker, received(CLIENT).get(1));
	}

	@Test
	void aMarkerThatCarriesBookkeepingStillCommits() {
		connect(SERVER);
		connect(CLIENT);
		OwnershipLedger.Offer offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		coordinator.receive(CLIENT, new HandoverPackets.Ready(offer.id(), boundary(4, 2)), 1L);
		var carried = new HandoverPackets.FinalState(Map.of(CHUNK, 4L), boundary(5, 3), STATE,
			Map.of(CHUNK, new HandoverPackets.InputBookkeeping(new byte[] {9, 8, 7})));

		coordinator.receive(SERVER, new HandoverPackets.FinalMarker(offer.id(), carried), 2L);
		// The destination attests the numbers it installed and nothing else, which is what the coordinator compares.
		var echoed = new HandoverPackets.FinalState(carried.lastCompletedTicksAtStop(), carried.boundary(),
			carried.stateId());
		coordinator.receive(CLIENT, new HandoverPackets.Installed(offer.id(), echoed), 3L);

		assertEquals(CLIENT, ledger.ownership(OVERWORLD, CHUNK).owner(),
			"a marker carrying bookkeeping commits on its numbers, because the echo never carries the bookkeeping back");
	}

	@Test
	void finalMarkerWithAMismatchedStopIsRefused() {
		connect(SERVER);
		connect(CLIENT);
		OwnershipLedger.Offer offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		coordinator.receive(CLIENT, new HandoverPackets.Ready(offer.id(), boundary(4, 2)), 1L);

		coordinator.receive(SERVER, new HandoverPackets.FinalMarker(offer.id(),
			new HandoverPackets.FinalState(Map.of(CHUNK, 6L), boundary(6, 4), STATE)), 2L);

		assertEquals(1, received(CLIENT).size());
	}

	@Test
	void finalMarkerFromTheDestinationIsRefused() {
		connect(SERVER);
		connect(CLIENT);
		OwnershipLedger.Offer offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		coordinator.receive(CLIENT, new HandoverPackets.Ready(offer.id(), boundary(4, 2)), 1L);

		coordinator.receive(CLIENT, new HandoverPackets.FinalMarker(offer.id(), stoppedState(4, STATE)), 2L);

		assertEquals(1, received(CLIENT).size());
	}

	@Test
	void installationCommitsTheNewGenerationForBothRoles() {
		long attemptId = transferToClient();

		assertEquals(3, received(SERVER).size());
		assertEquals(3, received(CLIENT).size());
		HandoverPackets.Commit commit = (HandoverPackets.Commit) received(CLIENT).get(2);
		assertEquals(attemptId, commit.attemptId());
		assertEquals(new HandoverPackets.OwnerRef(SESSION), commit.owner());
		assertEquals(1L, commit.generation());
		assertEquals(commit, received(SERVER).get(2));
		assertEquals(CLIENT, ledger.ownership(OVERWORLD, CHUNK).owner());
		assertEquals(1L, ledger.ownership(OVERWORLD, CHUNK).generation());
	}

	@Test
	void installationOfADifferentStateIsRefused() {
		connect(SERVER);
		connect(CLIENT);
		OwnershipLedger.Offer offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		coordinator.receive(CLIENT, new HandoverPackets.Ready(offer.id(), boundary(4, 2)), 1L);
		coordinator.receive(SERVER, new HandoverPackets.FinalMarker(offer.id(), stoppedState(4, STATE)), 2L);

		coordinator.receive(CLIENT, new HandoverPackets.Installed(offer.id(), stoppedState(4, OTHER_STATE)), 3L);

		assertEquals(2, received(CLIENT).size());
		assertEquals(SERVER, ledger.ownership(OVERWORLD, CHUNK).owner());
	}

	@Test
	void installationFromTheSourceIsRefused() {
		connect(SERVER);
		connect(CLIENT);
		OwnershipLedger.Offer offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		coordinator.receive(CLIENT, new HandoverPackets.Ready(offer.id(), boundary(4, 2)), 1L);
		coordinator.receive(SERVER, new HandoverPackets.FinalMarker(offer.id(), stoppedState(4, STATE)), 2L);

		coordinator.receive(SERVER, new HandoverPackets.Installed(offer.id(), stoppedState(4, STATE)), 3L);

		assertEquals(2, received(CLIENT).size());
		assertEquals(SERVER, ledger.ownership(OVERWORLD, CHUNK).owner());
	}

	@Test
	void commitAndAbortCannotBothSucceed() {
		long attemptId = transferToClient();

		assertFalse(coordinator.abort(attemptId, 20L));
		assertEquals(3, received(SERVER).size());
		assertEquals(3, received(CLIENT).size());
	}

	@Test
	void lateReadinessAfterCommitIsIgnored() {
		long attemptId = transferToClient();

		coordinator.receive(CLIENT, new HandoverPackets.Ready(attemptId, boundary(6, 4)), 5L);

		assertEquals(3, received(CLIENT).size());
	}

	@Test
	void everyEndedAttemptIsReportedToTheEndListener() {
		connect(SERVER);
		connect(CLIENT);
		var ended = new ArrayList<Long>();
		coordinator.onEnd(ended::add);

		long committed = transferToClient();
		long aborted = coordinator.begin(OTHER_UNIT, SERVER, CLIENT, 0L).orElseThrow().id();
		coordinator.expire(TIMEOUT);

		assertEquals(List.of(committed, aborted), ended,
			"a producer's evidence for an attempt lives until that attempt ends, committed or aborted");
	}

	@Test
	void expiryAbortsAnUncommittedAttemptAndKeepsTheOldOwner() {
		connect(SERVER);
		connect(CLIENT);
		coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();

		coordinator.expire(TIMEOUT);

		HandoverPackets.Abort abort = (HandoverPackets.Abort) received(CLIENT).get(1);
		assertFalse(abort.cancelStop());
		assertNull(abort.stopped());
		assertEquals(abort, received(SERVER).get(1));
		assertTrue(reservation(TIMEOUT).isEmpty());
		assertEquals(SERVER, ledger.ownership(OVERWORLD, CHUNK).owner());
	}

	@Test
	void expiryAfterAStopWaitsForTheSourceConfirmation() {
		connect(SERVER);
		connect(CLIENT);
		OwnershipLedger.Offer offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		coordinator.receive(CLIENT, new HandoverPackets.Ready(offer.id(), boundary(4, 2)), 1L);

		coordinator.expire(TIMEOUT);

		HandoverPackets.Abort abort = (HandoverPackets.Abort) received(SERVER).get(2);
		assertTrue(abort.cancelStop());
		assertNull(abort.stopped());
		assertEquals(OwnershipLedger.ReservationStatus.CANCELING, reservationStatus(TIMEOUT));

		coordinator.receive(SERVER, new HandoverPackets.AbortApplied(offer.id()), TIMEOUT + 1L);

		assertTrue(reservation(TIMEOUT + 1L).isEmpty());
	}

	@Test
	void anAbortTellsTheListenerTheAttemptEndedWithoutANewOwner() {
		connect(SERVER);
		connect(CLIENT);
		var aborted = new ArrayList<OwnershipLedger.Offer>();
		coordinator.onAbort(aborted::add);
		OwnershipLedger.Offer offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();

		assertTrue(coordinator.abort(offer.id(), 5L));

		assertEquals(List.of(offer), aborted,
			"work started for the attempt - the source's catch-up relay - is told to stop when the attempt is abandoned");
	}

	@Test
	void anExpiredAttemptTellsTheListenerToo() {
		connect(SERVER);
		connect(CLIENT);
		var aborted = new ArrayList<OwnershipLedger.Offer>();
		coordinator.onAbort(aborted::add);
		OwnershipLedger.Offer offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();

		coordinator.expire(TIMEOUT);

		assertEquals(List.of(offer), aborted, "an attempt that expired without a new owner ends the same way");
	}

	@Test
	void abortConfirmationFromTheDestinationIsRefused() {
		connect(SERVER);
		connect(CLIENT);
		OwnershipLedger.Offer offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		coordinator.receive(CLIENT, new HandoverPackets.Ready(offer.id(), boundary(4, 2)), 1L);
		coordinator.expire(TIMEOUT);

		coordinator.receive(CLIENT, new HandoverPackets.AbortApplied(offer.id()), TIMEOUT + 1L);

		assertEquals(OwnershipLedger.ReservationStatus.CANCELING, reservationStatus(TIMEOUT + 1L));
	}

	@Test
	void abortRequestRetiresTheAttemptAndReleasesTheReservation() {
		connect(SERVER);
		connect(CLIENT);
		OwnershipLedger.Offer offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();

		assertTrue(coordinator.abort(offer.id(), 5L));
		assertFalse(((HandoverPackets.Abort) received(CLIENT).get(1)).cancelStop());
		assertTrue(reservation(5L).isEmpty());
		assertFalse(coordinator.abort(offer.id(), 6L));
	}

	@Test
	void messagesForAnUnknownAttemptAreIgnored() {
		connect(SERVER);
		connect(CLIENT);

		coordinator.receive(CLIENT, new HandoverPackets.Ready(99L, boundary(4, 2)), 1L);
		coordinator.receive(SERVER, new HandoverPackets.AbortApplied(99L), 1L);

		assertTrue(sent.isEmpty());
	}

	@Test
	void deliveryFailureAbortsTheFreshAttempt() {
		connect(SERVER);
		peers.put(CLIENT, payload -> {
			throw new IllegalStateException("session gone");
		});

		assertTrue(coordinator.begin(UNIT, SERVER, CLIENT, 0L).isEmpty());

		assertEquals(2, received(SERVER).size());
		assertFalse(((HandoverPackets.Abort) received(SERVER).get(1)).cancelStop());
		assertTrue(reservation(0L).isEmpty());
	}

	@Test
	void localDestinationCompletesTheHandBackWithoutAddressingAPacket() {
		transferToClient();
		sent.clear();
		peers.put(SERVER, payload -> {
			switch (payload) {
				case HandoverPackets.Offer offer -> coordinator.receive(SERVER,
					new HandoverPackets.Ready(offer.attemptId(), boundary(6, 4)), 11L);
				case HandoverPackets.FinalMarker marker -> coordinator.receive(SERVER,
					new HandoverPackets.Installed(marker.attemptId(), marker.state()), 12L);
				default -> { }
			}
		});

		OwnershipLedger.Offer handBack = coordinator.begin(UNIT, CLIENT, SERVER, 10L).orElseThrow();
		coordinator.receive(CLIENT, new HandoverPackets.FinalMarker(handBack.id(), stoppedState(6, STATE)), 13L);

		assertEquals(3, received(CLIENT).size());
		assertEquals(Map.of(CHUNK, 1L), ((HandoverPackets.Offer) received(CLIENT).getFirst()).sourceGenerations());
		assertEquals(SERVER, ledger.ownership(OVERWORLD, CHUNK).owner());
		assertEquals(2L, ledger.ownership(OVERWORLD, CHUNK).generation());
	}

	@Test
	void anAdoptedOfferIsDrivenLikeABegunOne() {
		connect(SERVER);
		connect(CLIENT);
		OwnershipLedger.Offer offer = ledger.offer(UNIT, SERVER, CLIENT, 0L).orElseThrow();

		assertEquals(offer, coordinator.adopt(offer, 0L).orElseThrow());
		coordinator.receive(CLIENT, new HandoverPackets.Ready(offer.id(), boundary(4, 2)), 1L);
		coordinator.receive(SERVER, new HandoverPackets.FinalMarker(offer.id(), stoppedState(4, STATE)), 2L);
		coordinator.receive(CLIENT, new HandoverPackets.Installed(offer.id(), stoppedState(4, STATE)), 3L);

		assertEquals(3, received(SERVER).size());
		assertEquals(3, received(CLIENT).size());
		assertEquals(CLIENT, ledger.ownership(OVERWORLD, CHUNK).owner());
	}

	@Test
	void anAttemptThatEndsDropsTheRulesEvidenceForIt() {
		var forgotten = new ArrayList<Long>();
		var recording = new HandoverCoordinator.StopEligibility() {
			@Override
			public boolean stillEligible(OwnershipLedger.Offer offer) {
				return true;
			}

			@Override
			public void forget(long attemptId) {
				forgotten.add(attemptId);
			}
		};
		var rule = new HandoverCoordinator(ledger, recording, peers::get);
		connect(SERVER);
		connect(CLIENT);

		var committed = rule.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		rule.receive(CLIENT, new HandoverPackets.Ready(committed.id(), boundary(4, 2)), 1L);
		rule.receive(SERVER, new HandoverPackets.FinalMarker(committed.id(), stoppedState(4, STATE)), 2L);
		rule.receive(CLIENT, new HandoverPackets.Installed(committed.id(), stoppedState(4, STATE)), 3L);

		assertEquals(List.of(committed.id()), forgotten, "a committed attempt drops the evidence it was judged on");
	}

	@Test
	void anExpiredAttemptDropsTheRulesEvidenceForIt() {
		var forgotten = new ArrayList<Long>();
		var recording = new HandoverCoordinator.StopEligibility() {
			@Override
			public boolean stillEligible(OwnershipLedger.Offer offer) {
				return true;
			}

			@Override
			public void forget(long attemptId) {
				forgotten.add(attemptId);
			}
		};
		var rule = new HandoverCoordinator(ledger, recording, peers::get);
		connect(SERVER);
		connect(CLIENT);

		var expired = rule.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		rule.expire(TIMEOUT);

		assertEquals(List.of(expired.id()), forgotten, "an expired attempt drops the evidence it was judged on");
	}

	@Test
	void adoptRefusesAnActiveOrMissingOffer() {
		connect(SERVER);
		connect(CLIENT);
		OwnershipLedger.Offer offer = ledger.offer(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		coordinator.adopt(offer, 0L).orElseThrow();

		assertTrue(coordinator.adopt(offer, 0L).isEmpty());
		assertTrue(coordinator.adopt(null, 0L).isEmpty());
	}

	@Test
	void adoptWithoutAPeerAbortsTheReservation() {
		connect(SERVER);
		OwnershipLedger.Offer offer = ledger.offer(UNIT, SERVER, CLIENT, 0L).orElseThrow();

		assertTrue(coordinator.adopt(offer, 0L).isEmpty());

		assertEquals(1, received(SERVER).size());
		assertFalse(((HandoverPackets.Abort) received(SERVER).getFirst()).cancelStop());
		assertTrue(reservation(0L).isEmpty());
	}

	@Test
	void beginCompletesWhenBothPeersAnswerSynchronously() {
		peers.put(SERVER, payload -> {
			if (payload instanceof HandoverPackets.Stop stop) {
				coordinator.receive(SERVER,
					new HandoverPackets.FinalMarker(stop.attemptId(), stoppedState(4, STATE)), 2L);
			}
		});
		peers.put(CLIENT, payload -> {
			switch (payload) {
				case HandoverPackets.Offer offer -> coordinator.receive(CLIENT,
					new HandoverPackets.Ready(offer.attemptId(), boundary(4, 2)), 1L);
				case HandoverPackets.FinalMarker marker -> coordinator.receive(CLIENT,
					new HandoverPackets.Installed(marker.attemptId(), marker.state()), 3L);
				default -> { }
			}
		});

		var offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L);

		assertTrue(offer.isPresent());
		assertEquals(CLIENT, ledger.ownership(OVERWORLD, CHUNK).owner());
	}

	@Test
	void abortAfterAStopCarriesTheStoppedStateAndWaitsForTheConfirmation() {
		connect(SERVER);
		connect(CLIENT);
		OwnershipLedger.Offer offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		coordinator.receive(CLIENT, new HandoverPackets.Ready(offer.id(), boundary(4, 2)), 1L);
		coordinator.receive(SERVER, new HandoverPackets.FinalMarker(offer.id(), stoppedState(4, STATE)), 2L);

		assertTrue(coordinator.abort(offer.id(), 3L));

		HandoverPackets.Abort abort = (HandoverPackets.Abort) received(SERVER).get(2);
		assertTrue(abort.cancelStop());
		assertEquals(stoppedState(4, STATE), abort.stopped());
		assertEquals(OwnershipLedger.ReservationStatus.CANCELING, reservationStatus(3L));
		HandoverCoordinator.PendingAbort pending = coordinator.pendingAborts().getFirst();
		assertEquals(abort, pending.payload());
		assertEquals(SERVER, pending.source());
		assertEquals(CLIENT, pending.destination());

		coordinator.receive(SERVER, new HandoverPackets.AbortApplied(offer.id()), 4L);

		assertTrue(reservation(4L).isEmpty());
		assertTrue(coordinator.pendingAborts().isEmpty());
	}

	@Test
	void installationBeforeReadinessIsRefused() {
		connect(SERVER);
		connect(CLIENT);
		OwnershipLedger.Offer offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();

		coordinator.receive(CLIENT, new HandoverPackets.Installed(offer.id(), stoppedState(4, STATE)), 1L);

		assertEquals(1, received(CLIENT).size());
		assertEquals(SERVER, ledger.ownership(OVERWORLD, CHUNK).owner());
	}

	@Test
	void repeatedFinalMarkerIsRelayedOnce() {
		connect(SERVER);
		connect(CLIENT);
		OwnershipLedger.Offer offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		coordinator.receive(CLIENT, new HandoverPackets.Ready(offer.id(), boundary(4, 2)), 1L);

		coordinator.receive(SERVER, new HandoverPackets.FinalMarker(offer.id(), stoppedState(4, STATE)), 2L);
		coordinator.receive(SERVER, new HandoverPackets.FinalMarker(offer.id(), stoppedState(4, STATE)), 3L);

		assertEquals(2, received(CLIENT).size());
	}

	@Test
	void twoAttemptsOnDisjointUnitsAreIndependent() {
		connect(SERVER);
		connect(CLIENT);
		OwnershipLedger.Offer first = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		OwnershipLedger.Offer second = coordinator.begin(OTHER_UNIT, SERVER, CLIENT, 0L).orElseThrow();

		coordinator.receive(CLIENT, new HandoverPackets.Ready(first.id(), boundary(4, 2)), 1L);
		coordinator.receive(SERVER, new HandoverPackets.FinalMarker(first.id(), stoppedState(4, STATE)), 2L);
		coordinator.receive(CLIENT, new HandoverPackets.Installed(first.id(), stoppedState(4, STATE)), 3L);
		coordinator.receive(CLIENT, new HandoverPackets.Ready(second.id(), boundary(4, 2)), 4L);

		assertEquals(CLIENT, ledger.ownership(OVERWORLD, CHUNK).owner());
		assertEquals(SERVER, ledger.ownership(OVERWORLD, OTHER_CHUNK).owner());
		assertEquals(4, received(SERVER).size());
	}

	@Test
	void aFailedRecheckRetriesTheStopOnALaterTick() {
		connect(SERVER);
		connect(CLIENT);
		OwnershipLedger.Offer offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		eligible.set(false);
		coordinator.receive(CLIENT, new HandoverPackets.Ready(offer.id(), boundary(4, 2)), 1L);
		assertEquals(1, received(SERVER).size());

		eligible.set(true);
		coordinator.expire(50L);

		assertEquals(2, received(SERVER).size());
		assertEquals(offer.id(), ((HandoverPackets.Stop) received(SERVER).get(1)).attemptId());
	}

	@Test
	void anAttemptWhoseDestinationSessionIsGoneIsAbortedAtTheSource() {
		connect(SERVER);
		connect(CLIENT);
		OwnershipLedger.Offer offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		coordinator.receive(CLIENT, new HandoverPackets.Ready(offer.id(), boundary(4, 2)), 1L);
		int before = received(SERVER).size();

		coordinator.abandon(CLIENT, 2L);

		var aborts = received(SERVER).subList(before, received(SERVER).size()).stream()
			.filter(HandoverPackets.Abort.class::isInstance).toList();
		assertEquals(1, aborts.size(),
			"a destination session that is gone can never install, so the source is told to abort");
		assertEquals(offer.id(), ((HandoverPackets.Abort) aborts.getFirst()).attemptId());
		int sent = received(SERVER).size();
		coordinator.receive(CLIENT, new HandoverPackets.Ready(offer.id(), boundary(4, 2)), 3L);
		assertEquals(sent, received(SERVER).size(),
			"the coordinator holds no attempt for it any more, so a late readiness cannot earn a stop");
	}

	@Test
	void anUnconfirmedAbortIsRetriedAndCanBeAbandoned() {
		connect(SERVER);
		connect(CLIENT);
		OwnershipLedger.Offer offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		coordinator.receive(CLIENT, new HandoverPackets.Ready(offer.id(), boundary(4, 2)), 1L);
		coordinator.expire(TIMEOUT);
		assertEquals(1, coordinator.pendingAborts().size());
		int dispatched = received(CLIENT).size();

		coordinator.expire(TIMEOUT + HandoverCoordinator.ABORT_RETRY_TICKS);

		assertEquals(dispatched + 1, received(CLIENT).size());
		coordinator.abandon(SERVER, TIMEOUT);
		assertTrue(coordinator.pendingAborts().isEmpty());
		coordinator.expire(TIMEOUT + 2 * HandoverCoordinator.ABORT_RETRY_TICKS);
		assertEquals(dispatched + 1, received(CLIENT).size());
	}

	@Test
	void anAbortNobodyConfirmsKeepsBeingRetriedAfterTheBudget() {
		connect(SERVER);
		connect(CLIENT);
		OwnershipLedger.Offer offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		coordinator.receive(CLIENT, new HandoverPackets.Ready(offer.id(), boundary(4, 2)), 1L);
		coordinator.expire(TIMEOUT);
		assertEquals(1, coordinator.pendingAborts().size());
		// The destination session is gone, so half of every dispatch has nowhere to go; the source is the role that has
		// to confirm, and here it does not. This is the abort run 53297367253 re-sent 5,553 times in silence.
		peers.remove(CLIENT);
		long now = TIMEOUT;
		for (int retry = 0; retry <= HandoverCoordinator.ABORT_REPORT_AFTER_RETRIES; retry++) {
			now += HandoverCoordinator.ABORT_RETRY_TICKS;
			coordinator.expire(now);
		}

		assertEquals(1, coordinator.pendingAborts().size(),
			"the abort is never dropped: the ledger keeps the attempt canceling and its fences reserved until it is applied");
		int beforeRetry = received(SERVER).size();
		now += HandoverCoordinator.ABORT_RETRY_TICKS;
		coordinator.expire(now);
		assertEquals(beforeRetry + 1, received(SERVER).size(), "the retry continues past the point the operator was told");
	}

	/**
	 * The retry budget covers an abort that is waiting for a confirmation. An abort that is not - nothing had stopped, so
	 * there is nothing to confirm - still has to reach the role it can when the other role's session is gone, and the
	 * reporting must not turn that into a pending abort nobody will ever confirm.
	 */
	@Test
	void anAbortThatIsNotAwaitingAConfirmationDoesNotBecomeOneWhenARoleIsGone() {
		connect(SERVER);
		connect(CLIENT);
		OwnershipLedger.Offer offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		peers.remove(CLIENT);

		assertTrue(coordinator.abort(offer.id(), 5L));

		assertTrue(received(SERVER).stream().anyMatch(HandoverPackets.Abort.class::isInstance),
			"the role that is still there is told about the abort");
		assertTrue(coordinator.pendingAborts().isEmpty());
		assertTrue(reservation(5L).isEmpty());
	}

	private long transferToClient() {
		connect(SERVER);
		connect(CLIENT);
		OwnershipLedger.Offer offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		coordinator.receive(CLIENT, new HandoverPackets.Ready(offer.id(), boundary(4, 2)), 1L);
		coordinator.receive(SERVER, new HandoverPackets.FinalMarker(offer.id(), stoppedState(4, STATE)), 2L);
		coordinator.receive(CLIENT, new HandoverPackets.Installed(offer.id(), stoppedState(4, STATE)), 3L);
		return offer.id();
	}

	private void connect(OwnershipLedger.Owner owner) {
		peers.put(owner, payload -> sent.computeIfAbsent(owner, key -> new ArrayList<>()).add(payload));
	}

	private List<CustomPacketPayload> received(OwnershipLedger.Owner owner) {
		return sent.getOrDefault(owner, List.of());
	}

	private java.util.Optional<OwnershipLedger.ReservationView> reservation(long now) {
		return ledger.view(UNIT, now).members().get(CHUNK).reservation();
	}

	private OwnershipLedger.ReservationStatus reservationStatus(long now) {
		return ((OwnershipLedger.Reservation) reservation(now).orElseThrow()).status();
	}

	private static HandoverPackets.Boundary boundary(long completedTick, long version) {
		return new HandoverPackets.Boundary(Map.of(CHUNK, new HandoverPackets.Frontier(completedTick, version)));
	}

	private static HandoverPackets.FinalState stoppedState(long stopTick, UUID stateId) {
		return new HandoverPackets.FinalState(Map.of(CHUNK, stopTick),
			new HandoverPackets.Boundary(Map.of(CHUNK,
				new HandoverPackets.Frontier(stopTick + 1, stopTick - 1))), stateId);
	}
}
