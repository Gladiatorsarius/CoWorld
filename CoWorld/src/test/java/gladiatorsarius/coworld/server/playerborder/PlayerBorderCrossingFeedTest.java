package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import gladiatorsarius.coworld.logcapture.CapturedLog;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerBorderCrossingFeedTest {
	private static final Identifier OVERWORLD = Identifier.withDefaultNamespace("overworld");
	private static final UUID PLAYER = new UUID(0, 71);
	private static final ChunkPos FROM = new ChunkPos(0, 0);
	private static final ChunkPos TO = new ChunkPos(1, 0);

	private final Map<UUID, PlayerBorderCoordinator.Crossing> decided = new HashMap<>();
	private final Map<ChunkPos, TransferUnit> units = new HashMap<>();
	private final List<PlayerBorderMoves.Crossing> handedOn = new ArrayList<>();
	private final PlayerBorderCrossingFeed feed = new PlayerBorderCrossingFeed();

	@Test
	void theCoordinatorSeamAnswersThatCoordinatorsCrossing() {
		var ledger = new OwnershipLedger(30);
		var coordinator = new PlayerBorderCoordinator(ledger, Map.of("minecraft:overworld", OVERWORLD)::get, 40);

		var crossings = PlayerBorderCrossingFeed.crossingsOf(coordinator);

		assertNotNull(crossings);
		assertEquals(coordinator.crossing(PLAYER), crossings.crossing(PLAYER));
	}

	@Test
	void clearingForgetsEveryPlayerSoTheirNextCrossingIsHandedOnAgain() {
		decided.put(PLAYER, crossing(1L));
		units.put(FROM, unit(0, 0));
		units.put(TO, unit(1, 0));
		assertEquals(1, feed.tick(List.of(PLAYER), decided::get, this::unitAt, handedOn::add));

		feed.clear();

		assertEquals(0, feed.remembered(), "a cleared feed still remembers a player");
		assertEquals(1, feed.tick(List.of(PLAYER), decided::get, this::unitAt, handedOn::add),
			"the same crossing was not handed on again after a clear");
	}

	@Test
	void aCrossingThatMovesNothingSaysSo() {
		decided.put(PLAYER, crossing(1L));
		CoWorldLog.configure("debug");
		try (var capture = CapturedLog.attach("CoWorldServer")) {
			assertEquals(0, feed.tick(List.of(PLAYER), decided::get, this::unitAt, handedOn::add));
			assertEquals(1, capture.lines().size(), "one line about the crossing that moved nothing: " + capture.lines());
			assertTrue(capture.lines().getFirst().message().contains("crossing moves nothing"));
		} finally {
			CoWorldLog.configure("normal");
		}
	}

	@Test
	void aCrossingIsHandedOnOnce() {
		decided.put(PLAYER, crossing(1L));
		units.put(FROM, unit(0, 0));
		units.put(TO, unit(1, 0));

		assertEquals(1, feed.tick(List.of(PLAYER), decided::get, this::unitAt, handedOn::add));
		assertEquals(0, feed.tick(List.of(PLAYER), decided::get, this::unitAt, handedOn::add),
			"the same crossing is not handed on again");

		assertEquals(1, handedOn.size());
		assertEquals(1L, handedOn.getFirst().id());
		assertEquals(2, handedOn.getFirst().moves().size());
	}

	@Test
	void aNewerCrossingForTheSamePlayerIsHandedOn() {
		decided.put(PLAYER, crossing(1L));
		units.put(TO, unit(1, 0));
		feed.tick(List.of(PLAYER), decided::get, this::unitAt, handedOn::add);

		decided.put(PLAYER, crossing(2L));

		assertEquals(1, feed.tick(List.of(PLAYER), decided::get, this::unitAt, handedOn::add));
		assertEquals(2, handedOn.size());
		assertEquals(2L, handedOn.getLast().id());
	}

	@Test
	void aCrossingThatMovesNoUnitIsNotHandedOnButIsRemembered() {
		decided.put(PLAYER, crossing(1L));

		assertEquals(0, feed.tick(List.of(PLAYER), decided::get, this::unitAt, handedOn::add));
		assertTrue(handedOn.isEmpty());
		assertEquals(1, feed.remembered(), "the crossing is not reconsidered on every later tick");
	}

	@Test
	void aPlayerWithNoCrossingIsSkipped() {
		assertEquals(0, feed.tick(List.of(PLAYER), decided::get, this::unitAt, handedOn::add));
		assertEquals(0, feed.remembered());
	}

	@Test
	void aPlayerWhoseConnectionEndedStartsAfresh() {
		decided.put(PLAYER, crossing(1L));
		units.put(TO, unit(1, 0));
		feed.tick(List.of(PLAYER), decided::get, this::unitAt, handedOn::add);

		feed.forget(PLAYER);

		assertEquals(1, feed.tick(List.of(PLAYER), decided::get, this::unitAt, handedOn::add),
			"the next connection's crossing is handed on even at the same id");
	}

	private Optional<TransferUnit> unitAt(Identifier dimension, ChunkPos position) {
		return Optional.ofNullable(units.get(position));
	}

	private static PlayerBorderCoordinator.Crossing crossing(long id) {
		return new PlayerBorderCoordinator.Crossing(id, PLAYER, OVERWORLD, FROM, OVERWORLD, TO,
			OwnershipLedger.RealServer.INSTANCE, new OwnershipLedger.SubServer(new UUID(0, 72)), 3L, 40L);
	}

	private static TransferUnit unit(int x, int z) {
		return new TransferUnit(OVERWORLD, Set.of(new ChunkPos(x, z)));
	}
}
