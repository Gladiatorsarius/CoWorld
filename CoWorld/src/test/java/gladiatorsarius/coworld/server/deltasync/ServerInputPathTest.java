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
	void aPredictionStaysAnswerableForItsWholeWindow() {
		var lanes = new ServerInputLanes();
		lanes.joined(SESSION);
		var path = new ServerInputPath(ownerAt(Optional.of(scope())), lanes);
		path.tick(100);
		path.action(WORLD, PLACE, CAUSE, update());

		path.tick(100 + ServerInputPath.PREDICTED_TTL_TICKS);
		assertTrue(path.predicted(SESSION, WORLD, PLACE),
			"a prediction is still the answer its client is owed at the end of its window, not only inside it");

		path.tick(100 + ServerInputPath.PREDICTED_TTL_TICKS + 1);
		assertFalse(path.predicted(SESSION, WORLD, PLACE), "one tick later it is history");
	}

	@Test
	void theOldestPredictionIsForgottenAtTheBound() {
		var lanes = new ServerInputLanes();
		lanes.joined(SESSION);
		var path = new ServerInputPath(ownerAt(Optional.of(scope())), lanes);
		path.tick(0);
		for (int i = 0; i < ServerInputPath.MAX_PREDICTED; i++) {
			path.action(WORLD, PLACE.offset(i, 0, 0), CAUSE, update());
		}
		assertTrue(path.predicted(SESSION, WORLD, PLACE), "the queue holds its full bound");

		path.action(WORLD, PLACE.offset(ServerInputPath.MAX_PREDICTED, 0, 0), CAUSE, update());

		assertFalse(path.predicted(SESSION, WORLD, PLACE),
			"one more write drops the oldest, which is what keeps the bound a bound");
	}

	@Test
	void anActionHeldForAHandoverWaitsWithoutAging() {
		var lanes = new ServerInputLanes();
		lanes.joined(SESSION);
		var path = new ServerInputPath(ownerAt(Optional.of(scope())), lanes);
		path.tick(0);
		var first = InputRelay.delivery(path.action(WORLD, PLACE, CAUSE, update()).frame().orElseThrow());
		path.acknowledge(SESSION, new InputPackets.Watermark(
			new InputPackets.Scope(WORLD, POSITION.x(), POSITION.z(), SESSION, GENERATION), first.sequence()));
		var routing = lanes.routing(SESSION).orElseThrow();
		assertTrue(routing.pause(KEY, SESSION, GENERATION), "the target is paused for a handover");

		var held = path.action(WORLD, PLACE.offset(1, 0, 0), new UUID(0L, 2L), update());

		assertEquals(gladiatorsarius.coworld.server.deltasync.ServerInputForwarding.Decision.HELD,
			held.decision(), "an action during the hold is retained");
		path.tick(ServerInputPath.GIVE_UP_TICKS + 1);
		assertTrue(path.replay(SESSION).isEmpty(), "and nothing is delivered while the target is paused");
		assertTrue(path.takeGivenUp(SESSION).isEmpty(), "a held action is never given up for waiting");

		assertTrue(routing.resume(KEY, SESSION, GENERATION), "the attempt failed and the target resumes");
		var delivered = path.replay(SESSION);

		assertEquals(1, delivered.size(), "the held action is delivered once routing resumes, however long it waited");
	}

	@Test
	void anActionInFlightWhenItsTargetIsPausedDoesNotAgeOut() {
		var lanes = new ServerInputLanes();
		lanes.joined(SESSION);
		var path = new ServerInputPath(ownerAt(Optional.of(scope())), lanes);
		path.tick(0);
		path.action(WORLD, PLACE, CAUSE, update());
		assertTrue(lanes.pause(KEY, SESSION, GENERATION), "the target is paused for a handover");
		assertTrue(lanes.paused(SESSION, KEY), "and it reads as paused for the action waiting on it");

		path.tick(ServerInputPath.GIVE_UP_TICKS + 1);
		assertTrue(path.replay(SESSION).isEmpty(), "nothing is delivered while the target is paused");
		assertTrue(path.takeGivenUp(SESSION).isEmpty(),
			"an action already in flight when the pause began is not given up for waiting");

		assertTrue(lanes.resume(KEY, SESSION, GENERATION), "the attempt failed and the target resumes");
		assertFalse(lanes.paused(SESSION, KEY), "so it no longer reads as paused");
		assertTrue(path.replay(SESSION).isEmpty(), "the resumed action gets a whole window before it is sent again");
		path.tick(ServerInputPath.GIVE_UP_TICKS + 1 + ServerInputPath.RESEND_TIMEOUT_TICKS);

		assertEquals(1, path.replay(SESSION).size(), "and it is sent again once that window allows a resend");
		assertTrue(path.takeGivenUp(SESSION).isEmpty(), "so a long pause never costs the client its prediction");
	}

	@Test
	void anAcknowledgedActionStopsWaiting() {
		var lanes = new ServerInputLanes();
		lanes.joined(SESSION);
		var path = new ServerInputPath(ownerAt(Optional.of(scope())), lanes);
		path.tick(0);
		var sent = InputRelay.delivery(path.action(WORLD, PLACE, CAUSE, update()).frame().orElseThrow());
		assertEquals(1, path.pending(SESSION), "the action waits for an answer");
		assertTrue(path.tracked(SESSION), "a session with something waiting is tracked");

		assertTrue(path.acknowledge(SESSION, new InputPackets.Watermark(
			new InputPackets.Scope(WORLD, POSITION.x(), POSITION.z(), SESSION, GENERATION), sent.sequence())));

		assertEquals(0, path.pending(SESSION), "an acknowledged action stops waiting");
		assertFalse(path.tracked(SESSION), "and a session with nothing waiting keeps no map at all");
	}

	@Test
	void anAcknowledgementForAnotherTargetLeavesThisOneWaiting() {
		var lanes = new ServerInputLanes();
		lanes.joined(SESSION);
		var path = new ServerInputPath(ownerAt(Optional.of(scope())), lanes);
		path.tick(0);
		var sent = InputRelay.delivery(path.action(WORLD, PLACE, CAUSE, update()).frame().orElseThrow());

		path.acknowledge(SESSION, new InputPackets.Watermark(
			new InputPackets.Scope(WORLD, POSITION.x() + 1, POSITION.z(), SESSION, GENERATION), sent.sequence()));

		assertEquals(1, path.pending(SESSION), "another chunk's acknowledgement is not this chunk's answer");
	}

	@Test
	void anAcknowledgementBelowAnEarlierOneLeavesTheNewerActionWaiting() {
		var lanes = new ServerInputLanes();
		lanes.joined(SESSION);
		var path = new ServerInputPath(ownerAt(Optional.of(scope())), lanes);
		path.tick(0);
		var first = InputRelay.delivery(path.action(WORLD, PLACE, CAUSE, update()).frame().orElseThrow());
		var second = InputRelay.delivery(path.action(WORLD, PLACE.offset(1, 0, 0), new UUID(0L, 2L), update())
			.frame().orElseThrow());

		path.acknowledge(SESSION, new InputPackets.Watermark(
			new InputPackets.Scope(WORLD, POSITION.x(), POSITION.z(), SESSION, GENERATION), first.sequence()));

		assertEquals(1, path.pending(SESSION), "the second action is still above the acknowledged sequence");
		assertTrue(second.sequence() > first.sequence());
	}

	@Test
	void aGivenUpPredictionIsNeitherPredictedNorResentAgain() {
		var lanes = new ServerInputLanes();
		lanes.joined(SESSION);
		var path = new ServerInputPath(ownerAt(Optional.of(scope())), lanes);
		path.tick(0);
		path.action(WORLD, PLACE, CAUSE, update());
		for (long tick = 0; tick < ServerInputPath.GIVE_UP_TICKS; tick += ServerInputPath.RESEND_TIMEOUT_TICKS) {
			path.tick(tick);
			path.replay(SESSION);
		}

		path.tick(ServerInputPath.GIVE_UP_TICKS + 1);
		path.replay(SESSION);

		assertFalse(path.predicted(SESSION, WORLD, PLACE), "a given-up action no longer answers for its position");
		path.tick(ServerInputPath.GIVE_UP_TICKS + 1000);
		assertTrue(path.replay(SESSION).isEmpty(),
			"and it is never sent again, even once the resend it would have been due at has passed");
		assertTrue(path.takeGivenUp(SESSION).size() == 1);
		assertTrue(path.takeGivenUp(SESSION).isEmpty(), "the correction is handed over once");
	}

	@Test
	void anAcknowledgementFromAnotherSessionForgetsNothing() {
		var lanes = new ServerInputLanes();
		lanes.joined(SESSION);
		var path = new ServerInputPath(ownerAt(Optional.of(scope())), lanes);
		path.tick(0);
		var sent = InputRelay.delivery(path.action(WORLD, PLACE, CAUSE, update()).frame().orElseThrow());

		assertFalse(path.acknowledge(new UUID(0L, 0xDD), new InputPackets.Watermark(
			new InputPackets.Scope(WORLD, POSITION.x(), POSITION.z(), SESSION, GENERATION), sent.sequence())),
			"another session cannot acknowledge this route");
		path.tick(ServerInputPath.RESEND_TIMEOUT_TICKS);
		assertEquals(1, path.replay(SESSION).size(), "so the action is still waiting and still resent");
	}

	@Test
	void givesUpAnActionNoOwnerAnsweredAndNamesThePredictionItLeft() {
		var lanes = new ServerInputLanes();
		lanes.joined(SESSION);
		var path = new ServerInputPath(ownerAt(Optional.of(scope())), lanes);
		path.tick(0);
		path.action(WORLD, PLACE, CAUSE, update());

		for (long tick = 0; tick < ServerInputPath.GIVE_UP_TICKS; tick += ServerInputPath.RESEND_TIMEOUT_TICKS) {
			path.tick(tick);
			path.replay(SESSION);
			assertTrue(path.takeGivenUp(SESSION).isEmpty(), "an action still inside its window is not given up");
		}

		path.tick(ServerInputPath.GIVE_UP_TICKS + 1);
		path.replay(SESSION);
		var gone = path.takeGivenUp(SESSION);

		assertEquals(1, gone.size(), "an action the owner never answered is given up once its window passes");
		assertEquals(PLACE, gone.getFirst().position(), "the position it predicted is the one to correct");
		assertEquals(WORLD, gone.getFirst().dimension());
		assertTrue(path.takeGivenUp(SESSION).isEmpty(), "taking them clears them");
	}

	@Test
	void doesNotGiveUpAnActionTheOwnerAcknowledged() {
		var lanes = new ServerInputLanes();
		lanes.joined(SESSION);
		var path = new ServerInputPath(ownerAt(Optional.of(scope())), lanes);
		path.tick(0);
		var sent = InputRelay.delivery(path.action(WORLD, PLACE, CAUSE, update()).frame().orElseThrow());
		path.acknowledge(SESSION, new InputPackets.Watermark(
			new InputPackets.Scope(WORLD, POSITION.x(), POSITION.z(), SESSION, GENERATION), sent.sequence()));

		path.tick(ServerInputPath.GIVE_UP_TICKS + 1);
		path.replay(SESSION);

		assertTrue(path.takeGivenUp(SESSION).isEmpty(), "an acknowledged action has nothing to correct");
	}

	@Test
	void anUnacknowledgedActionIsResentOnlyAfterItsTimeout() {
		var lanes = new ServerInputLanes();
		lanes.joined(SESSION);
		var path = new ServerInputPath(ownerAt(Optional.of(scope())), lanes);
		path.tick(0);
		var sent = InputRelay.delivery(path.action(WORLD, PLACE, CAUSE, update()).frame().orElseThrow());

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

		assertTrue(path.action(WORLD, PLACE, CAUSE, update()).frame().isPresent());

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

		var forwarding = path.action(WORLD, PLACE, CAUSE, update());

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

		var forwarding = path.action(WORLD, PLACE, CAUSE, update());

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

		var forwarding = path.action(WORLD, PLACE, CAUSE, update());

		assertEquals(ServerInputForwarding.Decision.REFUSED, forwarding.decision(),
			"an owned chunk is never handed back to the real server to apply");
		assertTrue(forwarding.frame().isEmpty());
	}

	@Test
	void aForwardedActionBecomesTheFloorItsOwnerAcknowledges() {
		var lanes = new ServerInputLanes();
		lanes.joined(SESSION);
		var path = new ServerInputPath(ownerAt(Optional.of(scope())), lanes);

		var delivery = InputRelay.delivery(path.action(WORLD, PLACE, CAUSE, update()).frame().orElseThrow());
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
