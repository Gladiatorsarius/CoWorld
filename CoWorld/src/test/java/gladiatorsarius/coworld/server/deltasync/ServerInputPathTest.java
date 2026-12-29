package gladiatorsarius.coworld.server.deltasync;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Boundary;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Frontier;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.common.inputsync.InputScope;
import gladiatorsarius.coworld.common.protocol.InputPackets;
import gladiatorsarius.coworld.common.protocol.InputRelay;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServerInputPathTest {
	private static final Identifier WORLD = Identifier.withDefaultNamespace("overworld");
	private static final ChunkPos POSITION = new ChunkPos(1, 2);
	private static final ChunkHashComparer.ChunkKey KEY = new ChunkHashComparer.ChunkKey(WORLD, POSITION);
	private static final Chunk CHUNK = new Chunk(WORLD.toString(), 1, 2);
	private static final UUID SESSION = new UUID(0L, 0xAA);
	private static final UUID HISTORY = new UUID(0L, 7L);
	private static final long GENERATION = 4;
	private static final BlockPos PLACE = new BlockPos(17, 70, 34);
	private static final UUID CAUSE = new UUID(0L, 1L);
	/** The player who made the prediction, which is not the session its action is forwarded to. */
	private static final UUID ACTOR = new UUID(0L, 0xBB);

	private static ServerInputForwarding.Owners ownerAt(Optional<InputScope<ChunkHashComparer.ChunkKey>> owner) {
		return chunk -> owner;
	}

	private static InputScope<ChunkHashComparer.ChunkKey> scope() {
		return new InputScope<>(KEY, SESSION, GENERATION);
	}

	private static InputPackets.BlockUpdate update() {
		return new InputPackets.BlockUpdate(17, 70, 34, "minecraft:andesite");
	}

	private static Map<History, Frontier> frontier(long appliedInput) {
		return Map.of(new History(WORLD.toString(), HISTORY),
			new Frontier(GENERATION, 5, Map.of(CHUNK, new Boundary(3, appliedInput)), Set.of()));
	}

	@Test
	void givesUpAnActionNoOwnerAnsweredAndNamesThePredictionItLeft() {
		var lanes = new ServerInputLanes();
		lanes.joined(SESSION);
		var path = new ServerInputPath(ownerAt(Optional.of(scope())), lanes);
		path.tick(0);
		path.action(WORLD, PLACE, CAUSE, ACTOR, update());

		for (long tick = 0; tick < ServerInputPath.GIVE_UP_TICKS; tick += ServerInputPath.RESEND_TIMEOUT_TICKS) {
			path.tick(tick);
			path.replay(SESSION);
			assertTrue(path.takeGivenUp().isEmpty(), "an action still inside its window is not given up");
		}

		path.tick(ServerInputPath.GIVE_UP_TICKS + 1);
		path.replay(SESSION);
		var gone = path.takeGivenUp().get(ACTOR);

		assertNotNull(gone, "an action the owner never answered is given up once its window passes");
		assertEquals(1, gone.size(), "and it is given up once");
		assertEquals(PLACE, gone.getFirst().position(), "the position it wrote is the one to correct");
		assertEquals(WORLD, gone.getFirst().dimension());
		assertTrue(path.takeGivenUp().isEmpty(), "taking them clears them");
	}

	@Test
	void correctsAPredictionTheRelayPathHasAlreadyForgotten() {
		var lanes = new ServerInputLanes();
		lanes.joined(SESSION);
		var path = new ServerInputPath(ownerAt(Optional.of(scope())), lanes);
		path.tick(0);
		path.action(WORLD, PLACE, CAUSE, ACTOR, update());

		path.tick(ServerInputPath.PREDICTED_TTL_TICKS + 1);
		path.replay(SESSION);
		assertFalse(path.predicted(SESSION, WORLD, PLACE),
			"the relay path stops treating this position as a prediction after its time to live");

		for (long tick = ServerInputPath.PREDICTED_TTL_TICKS + 2;
				tick <= ServerInputPath.GIVE_UP_TICKS + 1; tick++) {
			path.tick(tick);
			path.replay(SESSION);
		}
		var gone = path.takeGivenUp().get(ACTOR);

		assertNotNull(gone, "the correction is still owed after the prediction record itself is gone");
		assertEquals(1, gone.size(), "one action gave up on is one position to correct");
		assertEquals(PLACE, gone.getFirst().position(),
			"the write the given-up action carried is the position to correct");
	}

	@Test
	void namesThePlayerThatMadeThePredictionRatherThanTheOwnerSession() {
		var lanes = new ServerInputLanes();
		lanes.joined(SESSION);
		var path = new ServerInputPath(ownerAt(Optional.of(scope())), lanes);
		path.tick(0);
		path.action(WORLD, PLACE, CAUSE, ACTOR, update());
		for (long tick = 0; tick < ServerInputPath.GIVE_UP_TICKS; tick += ServerInputPath.RESEND_TIMEOUT_TICKS) {
			path.tick(tick);
			path.replay(SESSION);
		}
		path.tick(ServerInputPath.GIVE_UP_TICKS + 1);
		path.replay(SESSION);
		var gone = path.takeGivenUp();

		assertNull(gone.get(SESSION),
			"the owner session is the child simulating the chunk, and it drew no prediction to correct");
		assertNotNull(gone.get(ACTOR), "the correction belongs to the player whose action made the prediction");
		assertEquals(ACTOR, gone.get(ACTOR).getFirst().actor(), "the correction names that player");
	}

	@Test
	void sendsAnUnansweredActionItsAttemptsAndNoMore() {
		var lanes = new ServerInputLanes();
		lanes.joined(SESSION);
		var path = new ServerInputPath(ownerAt(Optional.of(scope())), lanes);
		path.tick(0);
		path.action(WORLD, PLACE, CAUSE, ACTOR, update());

		int sends = 1;
		for (long tick = 1; tick <= ServerInputPath.GIVE_UP_TICKS; tick++) {
			path.tick(tick);
			sends += path.replay(SESSION).size();
		}

		assertEquals(ServerInputPath.MAX_RESEND_ATTEMPTS, sends,
			"an action is sent its maximum number of times, not one time more");
	}

	@Test
	void doesNotGiveUpAnActionTheOwnerAcknowledged() {
		var lanes = new ServerInputLanes();
		lanes.joined(SESSION);
		var path = new ServerInputPath(ownerAt(Optional.of(scope())), lanes);
		path.tick(0);
		var sent = InputRelay.delivery(path.action(WORLD, PLACE, CAUSE, ACTOR, update()).frame().orElseThrow());
		path.acknowledge(SESSION, new InputPackets.Watermark(
			new InputPackets.Scope(WORLD, POSITION.x(), POSITION.z(), SESSION, GENERATION), sent.sequence()));

		path.tick(ServerInputPath.GIVE_UP_TICKS + 1);
		path.replay(SESSION);

		assertTrue(path.takeGivenUp().isEmpty(), "an acknowledged action has nothing to correct");
	}

	@Test
	void anUnacknowledgedActionIsResentOnlyAfterItsTimeout() {
		var lanes = new ServerInputLanes();
		lanes.joined(SESSION);
		var path = new ServerInputPath(ownerAt(Optional.of(scope())), lanes);
		path.tick(0);
		var sent = InputRelay.delivery(path.action(WORLD, PLACE, CAUSE, ACTOR, update()).frame().orElseThrow());

		assertTrue(path.replay(SESSION).isEmpty(), "a session that has not had time to answer is not sent it again");
		path.tick(ServerInputPath.RESEND_TIMEOUT_TICKS - 1);
		assertTrue(path.replay(SESSION).isEmpty(), "still inside the round trip the timeout allows for");

		path.tick(ServerInputPath.RESEND_TIMEOUT_TICKS);
		var resent = path.replay(SESSION);

		assertEquals(1, resent.size(), "an action the owner never answered is sent again once its timeout passes");
		assertEquals(sent.sequence(), resent.get(0).sequence(), "it goes out as the same sequence, not a new one");
		assertEquals(sent.cause(), resent.get(0).cause(), "and as the same action");
		assertTrue(path.replay(SESSION).isEmpty(), "the resend waits its own timeout before the next attempt");

		path.tick(10_000);
		assertTrue(path.acknowledge(SESSION, new InputPackets.Watermark(
			new InputPackets.Scope(WORLD, POSITION.x(), POSITION.z(), SESSION, GENERATION), sent.sequence())));
		assertTrue(path.replay(SESSION).isEmpty(), "an acknowledged action is never sent again");
	}

	@Test
	void aForwardedActionIsRememberedAsAPredictionUntilItsTimeout() {
		var lanes = new ServerInputLanes();
		lanes.joined(SESSION);
		var path = new ServerInputPath(ownerAt(Optional.of(scope())), lanes);
		path.tick(0);

		assertTrue(path.action(WORLD, PLACE, CAUSE, ACTOR, update()).frame().isPresent());

		assertTrue(path.predicted(SESSION, WORLD, PLACE),
			"the client drew this write itself and has not been told the answer");
		assertFalse(path.predicted(SESSION, WORLD, PLACE.above()), "another position is not the predicted one");
		assertFalse(path.predicted(new UUID(0L, 0xBB), WORLD, PLACE), "another session predicted nothing");

		path.tick(ServerInputPath.PREDICTED_TTL_TICKS + 1);
		assertFalse(path.predicted(SESSION, WORLD, PLACE), "a prediction is not remembered forever");
	}

	@Test
	void anActionOnAChunkNobodyOwnsIsLeftAlone() {
		var lanes = new ServerInputLanes();
		lanes.joined(SESSION);
		var path = new ServerInputPath(ownerAt(Optional.empty()), lanes);

		var forwarding = path.action(WORLD, PLACE, CAUSE, ACTOR, update());

		assertEquals(ServerInputForwarding.Decision.LEFT_ALONE, forwarding.decision());
		assertTrue(forwarding.frame().isEmpty(), "an unowned chunk sends nothing");
		assertTrue(lanes.routing(SESSION).orElseThrow().floors().isEmpty(),
			"an unowned chunk's action is not sequenced, retained or sent");
	}

	@Test
	void anActionOnAnOwnedChunkComesBackAsThatOwnersDelivery() {
		var lanes = new ServerInputLanes();
		lanes.joined(SESSION);
		var path = new ServerInputPath(ownerAt(Optional.of(scope())), lanes);

		var forwarding = path.action(WORLD, PLACE, CAUSE, ACTOR, update());

		assertEquals(ServerInputForwarding.Decision.FORWARDED, forwarding.decision());
		var delivery = InputRelay.delivery(forwarding.frame().orElseThrow());
		assertEquals(1, delivery.sequence(), "the owner's first sequenced action");
		assertEquals(SESSION, delivery.scope().ownerSession());
		assertEquals(GENERATION, delivery.scope().generation());
		assertEquals(CAUSE, delivery.cause());
	}

	@Test
	void anOwnedChunkWhoseSessionHasNoRouteIsRefused() {
		var path = new ServerInputPath(ownerAt(Optional.of(scope())), new ServerInputLanes());

		var forwarding = path.action(WORLD, PLACE, CAUSE, ACTOR, update());

		assertEquals(ServerInputForwarding.Decision.REFUSED, forwarding.decision(),
			"an owned chunk is never handed back to the real server to apply");
		assertTrue(forwarding.frame().isEmpty());
	}

	@Test
	void aForwardedActionBecomesTheFloorItsOwnerAcknowledges() {
		var lanes = new ServerInputLanes();
		lanes.joined(SESSION);
		var path = new ServerInputPath(ownerAt(Optional.of(scope())), lanes);

		var delivery = InputRelay.delivery(path.action(WORLD, PLACE, CAUSE, ACTOR, update()).frame().orElseThrow());
		assertEquals(Map.of(CHUNK, 0L), path.floors(SESSION, frontier(0)),
			"until the owner answers, the chunk's floor is zero");

		assertTrue(path.acknowledge(SESSION, new InputPackets.Watermark(
			new InputPackets.Scope(WORLD, POSITION.x(), POSITION.z(), SESSION, GENERATION),
			delivery.sequence())), "the owner's own route accepts the sequence it was sent");

		assertEquals(Map.of(CHUNK, 1L), path.floors(SESSION, frontier(1)),
			"the sequence the owner acknowledged is the floor its next cycle has to carry");
		assertFalse(path.acknowledge(SESSION, new InputPackets.Watermark(
			new InputPackets.Scope(WORLD, POSITION.x(), POSITION.z(), new UUID(0L, 0xBB), GENERATION), 1)),
			"another session cannot acknowledge this route");
	}
}
