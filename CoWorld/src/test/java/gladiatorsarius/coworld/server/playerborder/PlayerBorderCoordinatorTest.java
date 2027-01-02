package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Boundary;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.FinalState;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Frontier;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Owner;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import gladiatorsarius.coworld.logcapture.CapturedLog;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerBorderCoordinatorTest {
	private static final String OVERWORLD = "minecraft:overworld";
	private static final Identifier OVERWORLD_ID = Identifier.withDefaultNamespace("overworld");
	private static final Owner SERVER = RealServer.INSTANCE;
	private static final Owner DESTINATION = new SubServer(new UUID(0, 1));
	private static final UUID PLAYER = new UUID(0, 9);

	private final OwnershipLedger ledger = new OwnershipLedger(30);
	private final PlayerBorderCoordinator coordinator = new PlayerBorderCoordinator(ledger,
		Map.of(OVERWORLD, OVERWORLD_ID)::get, 40);

	@Test
	void authorityIsTheOwnerOfTheChunkThePlayerStandsIn() {
		commit(new ChunkPos(1, 0), 10);

		coordinator.tick(20, List.of(sample(16.5, 8)));

		var view = coordinator.view(PLAYER);
		assertNotNull(view);
		assertEquals(DESTINATION, view.authority());
		assertNull(view.standby());
		assertNull(coordinator.owedTransfer(PLAYER));
	}

	@Test
	void predictedCrossingStartsAStandbyOnTheDestinationOwner() {
		commit(new ChunkPos(1, 0), 10);
		coordinator.tick(20, List.of(sample(14.0, 8)));

		coordinator.tick(21, List.of(sample(15.5, 8)));

		assertEquals(SERVER, coordinator.view(PLAYER).authority());
		assertEquals(DESTINATION, coordinator.view(PLAYER).standby());
		assertNull(coordinator.owedTransfer(PLAYER));
	}

	@Test
	void crossingRecordsTheOwedTransferAtTheTickThatProducedThePosition() {
		commit(new ChunkPos(1, 0), 10);
		coordinator.tick(20, List.of(sample(14.0, 8)));
		coordinator.tick(21, List.of(sample(15.5, 8)));

		coordinator.tick(22, List.of(sample(16.2, 8)));

		var transfer = coordinator.owedTransfer(PLAYER);
		assertNotNull(transfer);
		assertEquals(SERVER, transfer.source());
		assertEquals(DESTINATION, transfer.destination());
		assertEquals(1, transfer.destinationGeneration());
		assertEquals(22, transfer.completedTick());
		assertEquals(16.2, transfer.position().x());
		assertFalse(transfer.teleport());
		// The destination is committed and the state transfer is owed, so the view follows the ledger and keeps going.
		assertEquals(DESTINATION, coordinator.view(PLAYER).authority());
		assertNull(coordinator.view(PLAYER).standby());
		coordinator.tick(23, List.of(sample(16.9, 8)));
		assertEquals(DESTINATION, coordinator.view(PLAYER).authority());
	}

	@Test
	void aCommitUnderAPlayerWhoNeverLeavesIsReadAgainInsteadOfFreezingTheView() {
		// The tracker reads the ledger when it opens and keeps that assignment while the ledger says nothing moved, so a
		// commit under a player who stands still reaches the next tick as a blocked start that carries the transfer.
		// The view has to keep that ticket and follow the ledger, or every later tick is blocked at the same guard.
		coordinator.tick(20, List.of(sample(8.0, 8)));
		assertEquals(SERVER, coordinator.view(PLAYER).authority());

		commit(new ChunkPos(0, 0), 21);

		coordinator.tick(21, List.of(sample(8.0, 8)));

		var transfer = coordinator.owedTransfer(PLAYER);
		assertNotNull(transfer, "the transfer the blocked tick carried was dropped");
		assertEquals(DESTINATION, transfer.destination());
		assertEquals(DESTINATION, coordinator.view(PLAYER).authority());

		// The replacement starts at the next tick, so the tick after the resync is not blocked again.
		coordinator.tick(22, List.of(sample(8.0, 8)));
		assertEquals(DESTINATION, coordinator.view(PLAYER).authority());
		assertNotNull(coordinator.owedTransfer(PLAYER));
	}

	@Test
	void teleportCompletesAsATeleportAndCancelsTheStandby() {
		commit(new ChunkPos(2, 0), 10);
		coordinator.tick(20, List.of(sample(8.0, 8)));
		coordinator.tick(21, List.of(sample(15.5, 8)));
		assertEquals(DESTINATION, coordinator.view(PLAYER).standby());

		coordinator.tick(22, List.of(sample(40.0, 8)));

		var transfer = coordinator.owedTransfer(PLAYER);
		assertNotNull(transfer);
		assertTrue(transfer.teleport());
		assertEquals(DESTINATION, transfer.destination());
		assertNull(coordinator.view(PLAYER).standby());
	}

	@Test
	void turningAwayCancelsTheStandbyWithoutChangingAuthority() {
		commit(new ChunkPos(1, 0), 10);
		coordinator.tick(20, List.of(sample(14.0, 8)));
		coordinator.tick(21, List.of(sample(15.5, 8)));

		coordinator.tick(22, List.of(sample(15.0, 8)));

		assertEquals(SERVER, coordinator.view(PLAYER).authority());
		assertNull(coordinator.view(PLAYER).standby());
		assertNull(coordinator.owedTransfer(PLAYER));
	}

	@Test
	void aPlayerThatStopsBeingSampledIsNoLongerTracked() {
		commit(new ChunkPos(1, 0), 10);
		coordinator.tick(20, List.of(sample(14.0, 8)));
		assertEquals(1, coordinator.trackedPlayers());

		coordinator.tick(21, List.of());

		assertEquals(0, coordinator.trackedPlayers());
		assertNull(coordinator.view(PLAYER));
	}

	@Test
	void forgetDropsEverythingAboutOnePlayer() {
		commit(new ChunkPos(1, 0), 10);
		coordinator.tick(20, List.of(sample(14.0, 8)));

		coordinator.forget(PLAYER);

		assertNull(coordinator.view(PLAYER));
		assertNull(coordinator.owedTransfer(PLAYER));
		assertEquals(0, coordinator.trackedPlayers());
	}



	@Test
	void aCrossingRecordsTheChunksTheOwnersAndAidThatCountsUp() {
		commit(new ChunkPos(1, 0), 10);
		coordinator.tick(20, List.of(sample(14.0, 8)));
		coordinator.tick(21, List.of(sample(15.5, 8)));

		coordinator.tick(22, List.of(sample(16.2, 8)));

		var crossing = coordinator.crossing(PLAYER);
		assertNotNull(crossing, "the crossing that produced the owed transfer was never recorded");
		assertEquals(1L, crossing.id());
		assertEquals(PLAYER, crossing.playerId());
		assertEquals(new ChunkPos(0, 0), crossing.from());
		assertEquals(new ChunkPos(1, 0), crossing.to());
		assertEquals(OVERWORLD_ID, crossing.fromDimension());
		assertEquals(OVERWORLD_ID, crossing.toDimension());
		assertEquals(SERVER, crossing.source());
		assertEquals(DESTINATION, crossing.destination());
		assertEquals(1L, crossing.destinationGeneration());
		assertEquals(22L, crossing.completedTick());
	}

	@Test
	void aZeroPredictionHorizonIsAllowedAndANegativeOneIsNot() {
		assertNotNull(new PlayerBorderCoordinator(ledger, Map.of(OVERWORLD, OVERWORLD_ID)::get, 0));
		assertThrows(IllegalArgumentException.class,
			() -> new PlayerBorderCoordinator(ledger, Map.of(OVERWORLD, OVERWORLD_ID)::get, -1));
	}

	@Test
	void aCrossingLineNamesBothOwners() {
		commit(new ChunkPos(1, 0), 10);
		coordinator.tick(20, List.of(sample(14.0, 8)));
		coordinator.tick(21, List.of(sample(15.5, 8)));
		CoWorldLog.configure("debug");
		try (var capture = CapturedLog.attach("CoWorldServer")) {
			coordinator.tick(22, List.of(sample(16.2, 8)));

			String line = capture.lines().stream().map(logLine -> logLine.message())
				.filter(message -> message.contains("crossing player=")).findFirst().orElseThrow();
			assertTrue(line.contains("from=server"), "the source did not render as the real server: " + line);
			assertTrue(line.contains("to=session:" + ((SubServer) DESTINATION).sessionId()),
				"the destination did not render as its session: " + line);
		} finally {
			CoWorldLog.configure("normal");
		}
	}

	@Test
	void aStandbyLineNamesTheDestinationAndNoPrevious() {
		commit(new ChunkPos(1, 0), 10);
		coordinator.tick(20, List.of(sample(14.0, 8)));
		CoWorldLog.configure("debug");
		try (var capture = CapturedLog.attach("CoWorldServer")) {
			coordinator.tick(21, List.of(sample(15.5, 8)));

			String line = capture.lines().stream().map(logLine -> logLine.message())
				.filter(message -> message.contains("standby player=")).findFirst().orElseThrow();
			assertTrue(line.contains("previous=none"), "a standby with nothing before it did not say so: " + line);
			assertTrue(line.contains("destination=session:" + ((SubServer) DESTINATION).sessionId()),
				"the predicted destination did not render as its session: " + line);
		} finally {
			CoWorldLog.configure("normal");
		}
	}

	@Test
	void aCrossingSaysTheAuthorityFollowedTheLedger() {
		commit(new ChunkPos(1, 0), 10);
		coordinator.tick(20, List.of(sample(14.0, 8)));
		coordinator.tick(21, List.of(sample(15.5, 8)));
		CoWorldLog.configure("debug");
		try (var capture = CapturedLog.attach("CoWorldServer")) {
			coordinator.tick(22, List.of(sample(16.2, 8)));

			assertTrue(capture.lines().stream()
					.anyMatch(logLine -> logLine.message().contains("authority follows ledger")),
				"the crossing did not report the authority following the ledger: " + capture.lines());
		} finally {
			CoWorldLog.configure("normal");
		}
	}

	@Test
	void aJumpOnTheOtherAxisIsRecordedAsATeleport() {
		commit(new ChunkPos(0, -2), 10);
		coordinator.tick(20, List.of(sample(8.0, 20)));
		CoWorldLog.configure("debug");
		try (var capture = CapturedLog.attach("CoWorldServer")) {
			coordinator.tick(21, List.of(sample(8.0, -20)));

			String line = capture.lines().stream().map(logLine -> logLine.message())
				.filter(message -> message.contains("crossing player=")).findFirst().orElseThrow();
			assertTrue(line.contains("teleport=true"),
				"a jump of forty blocks along z was not recorded as a teleport: " + line);
		} finally {
			CoWorldLog.configure("normal");
		}
	}

	@Test
	void aStepOfExactlyTheTeleportLimitStillPredictsAlongThatAxis() {
		commit(new ChunkPos(1, 0), 10);
		commit(new ChunkPos(0, 1), 10);
		coordinator.tick(20, List.of(sample(-8.0, 8)));
		coordinator.tick(21, List.of(sample(8.0, 8)));

		assertEquals(DESTINATION, coordinator.view(PLAYER).standby(),
			"a step of exactly the teleport limit on x was read as a jump");

		coordinator.tick(30, List.of(sample(8.0, -8)));
		coordinator.tick(31, List.of(sample(8.0, 8)));

		assertEquals(DESTINATION, coordinator.view(PLAYER).standby(),
			"a step of exactly the teleport limit on z was read as a jump");
	}

	@Test
	void aTickThatCrossesNoBorderRecordsNoCrossing() {
		commit(new ChunkPos(1, 0), 10);
		coordinator.tick(20, List.of(sample(14.0, 8)));

		coordinator.tick(21, List.of(sample(15.0, 8)));

		assertNull(coordinator.crossing(PLAYER), "a player standing in one chunk produced a crossing");
	}

	@Test
	void aDimensionChangeIsRecordedAsATeleportAcrossBothDimensions() {
		commit(new ChunkPos(1, 0), 10);
		var nether = Identifier.withDefaultNamespace("the_nether");
		var coordinator = new PlayerBorderCoordinator(ledger,
			Map.of(OVERWORLD, OVERWORLD_ID, "minecraft:the_nether", nether)::get, 40);
		coordinator.tick(20, List.of(sample(16.5, 8)));

		coordinator.tick(21, List.of(new PlayerBorderCoordinator.Standing(PLAYER, nether, 16.5, 8)));

		var crossing = coordinator.crossing(PLAYER);
		assertNotNull(crossing, "a dimension change is a crossing, and it was not recorded");
		assertEquals(OVERWORLD_ID, crossing.fromDimension());
		assertEquals(nether, crossing.toDimension());
		assertTrue(coordinator.owedTransfer(PLAYER).teleport(), "a dimension change was not completed as a teleport");
	}

	@Test
	void aPlayerNobodyTrackedHasNoCrossing() {
		assertNull(coordinator.crossing(PLAYER));
	}


	private static PlayerBorderCoordinator.Sample sample(double x, double z) {
		return new PlayerBorderCoordinator.Standing(PLAYER, OVERWORLD_ID, x, z);
	}

	private void commit(ChunkPos chunk, long tick) {
		var unit = new TransferUnit(OVERWORLD_ID, Set.of(chunk));
		var offer = ledger.offer(unit, SERVER, DESTINATION, tick).orElseThrow();
		var ready = new Boundary(Map.of(chunk, new Frontier(tick, 0)));
		var stopped = new FinalState(Map.of(chunk, tick),
			new Boundary(Map.of(chunk, new Frontier(tick + 1, 0))), new UUID(1, tick));
		assertTrue(ledger.ready(offer, offer.destination(), ready, tick));
		assertTrue(ledger.requestStop(offer, true, tick));
		assertTrue(ledger.sourceStopped(offer, offer.source(), stopped, tick));
		ledger.destinationInstalled(offer, DESTINATION, stopped, tick).orElseThrow();
	}
}
