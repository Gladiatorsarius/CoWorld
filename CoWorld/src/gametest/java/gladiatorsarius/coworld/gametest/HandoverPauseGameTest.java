package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.inputsync.InputScope;
import gladiatorsarius.coworld.common.protocol.InputPackets;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.deltasync.InputRouting;
import gladiatorsarius.coworld.server.deltasync.ServerInputLanes;
import gladiatorsarius.coworld.server.handover.HandoverCoordinator;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.ChunkPos;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * In-game check that a unit's inputs are held while its handover attempt is live.
 *
 * <p>An action that arrives between the offer and the outcome used to be forwarded to the owner that was already
 * stopping. This drives the real coordinator on a live server over a unit it owns: an action is forwarded before the
 * attempt, held during it, and forwarded again once the attempt fails and the source is resumed.
 */
public final class HandoverPauseGameTest {
	private static final long GENERATION = 1L;

	@GameTest
	public void aHandoverHoldsTheUnitsInputsUntilItFails(GameTestHelper helper) {
		var level = helper.getLevel();
		var dimension = level.dimension().identifier();
		var origin = helper.absolutePos(new BlockPos(3, 3, 3));
		var chunk = new ChunkPos(origin.getX() >> 4, origin.getZ() >> 4);
		var unit = new TransferUnit(dimension, Set.of(chunk));
		var from = new OwnershipLedger.SubServer(new UUID(0L, 0xD4L));
		var to = new OwnershipLedger.SubServer(new UUID(0L, 0xE5L));

		var ledger = new OwnershipLedger(100);
		var coordinator = new HandoverCoordinator(ledger, offer -> true, owner -> payload -> { });
		var inputs = new ServerInputLanes();
		inputs.joined(from.sessionId());
		inputs.joined(to.sessionId());
		coordinator.inputs(inputs);

		var key = new ChunkHashComparer.ChunkKey(dimension, chunk);
		var scope = new InputScope<>(key, from.sessionId(), GENERATION);
		var path = new gladiatorsarius.coworld.server.deltasync.ServerInputPath(
			ignored -> Optional.of(scope), inputs);
		path.tick(0);
		helper.assertTrue(path.action(dimension, origin, new UUID(0L, 1L), update(origin)).decision()
			== gladiatorsarius.coworld.server.deltasync.ServerInputForwarding.Decision.FORWARDED,
			"an owned chunk takes the action before any attempt");

		offer(helper, ledger, unit, OwnershipLedger.RealServer.INSTANCE, from, chunk);
		var attempt = coordinator.begin(unit, from, to, 10L).orElse(null);
		helper.assertTrue(attempt != null, "the ledger offers the unit it owns to the second session");

		var held = inputs.routing(from.sessionId()).orElseThrow()
			.forward(key, from.sessionId(), GENERATION, new UUID(0L, 2L), update(origin.offset(1, 0, 0)));
		helper.assertTrue(held.forwarded() == InputRouting.Forwarded.HELD,
			"an action during the attempt is held, got " + held.forwarded());

		helper.assertTrue(coordinator.abort(attempt.id(), 11L), "the attempt is aborted");

		var resumed = inputs.routing(from.sessionId()).orElseThrow()
			.forward(key, from.sessionId(), GENERATION, new UUID(0L, 3L), update(origin.offset(2, 0, 0)));
		helper.assertTrue(resumed.forwarded() == InputRouting.Forwarded.SENT,
			"a failed attempt resumes the target, so the owner receives its actions again, got " + resumed.forwarded());
		helper.succeed();
	}

	@GameTest
	public void aHeldActionIsSentOnceRoutingResumes(GameTestHelper helper) {
		var level = helper.getLevel();
		var dimension = level.dimension().identifier();
		var origin = helper.absolutePos(new BlockPos(3, 3, 3));
		var chunk = new ChunkPos(origin.getX() >> 4, origin.getZ() >> 4);
		var unit = new TransferUnit(dimension, Set.of(chunk));
		var from = new OwnershipLedger.SubServer(new UUID(0L, 0xF6L));
		var to = new OwnershipLedger.SubServer(new UUID(0L, 0x07L));

		var ledger = new OwnershipLedger(100);
		var coordinator = new HandoverCoordinator(ledger, offer -> true, owner -> payload -> { });
		var inputs = new ServerInputLanes();
		inputs.joined(from.sessionId());
		inputs.joined(to.sessionId());
		coordinator.inputs(inputs);
		offer(helper, ledger, unit, OwnershipLedger.RealServer.INSTANCE, from, chunk);

		var key = new ChunkHashComparer.ChunkKey(dimension, chunk);
		var scope = new InputScope<>(key, from.sessionId(), GENERATION);
		var path = new gladiatorsarius.coworld.server.deltasync.ServerInputPath(ignored -> Optional.of(scope), inputs);
		path.tick(0);
		var attempt = coordinator.begin(unit, from, to, 10L).orElse(null);
		helper.assertTrue(attempt != null, "the ledger offers the unit it owns to the second session");

		var held = path.action(dimension, origin, new UUID(0L, 1L), update(origin));
		helper.assertTrue(held.decision() == gladiatorsarius.coworld.server.deltasync.ServerInputForwarding.Decision.HELD,
			"an action during the attempt is held, got " + held.decision());
		path.tick(gladiatorsarius.coworld.server.deltasync.ServerInputPath.GIVE_UP_TICKS + 1);
		helper.assertTrue(path.replay(from.sessionId()).isEmpty(),
			"nothing is delivered while the target is paused, however long the hold lasts");
		helper.assertTrue(path.takeGivenUp(from.sessionId()).isEmpty(),
			"a held action is never given up for waiting");

		helper.assertTrue(coordinator.abort(attempt.id(), 11L), "the attempt is aborted");

		helper.assertTrue(path.replay(from.sessionId()).size() == 1,
			"the held action is delivered once routing resumes");
		helper.succeed();
	}

	@GameTest
	public void anActionInFlightWhenTheAttemptBeginsIsNotGivenUp(GameTestHelper helper) {
		var level = helper.getLevel();
		var dimension = level.dimension().identifier();
		var origin = helper.absolutePos(new BlockPos(3, 3, 3));
		var chunk = new ChunkPos(origin.getX() >> 4, origin.getZ() >> 4);
		var unit = new TransferUnit(dimension, Set.of(chunk));
		var from = new OwnershipLedger.SubServer(new UUID(0L, 0x18L));
		var to = new OwnershipLedger.SubServer(new UUID(0L, 0x29L));

		var ledger = new OwnershipLedger(100);
		var coordinator = new HandoverCoordinator(ledger, offer -> true, owner -> payload -> { });
		var inputs = new ServerInputLanes();
		inputs.joined(from.sessionId());
		inputs.joined(to.sessionId());
		coordinator.inputs(inputs);
		offer(helper, ledger, unit, OwnershipLedger.RealServer.INSTANCE, from, chunk);

		var key = new ChunkHashComparer.ChunkKey(dimension, chunk);
		var scope = new InputScope<>(key, from.sessionId(), GENERATION);
		var path = new gladiatorsarius.coworld.server.deltasync.ServerInputPath(ignored -> Optional.of(scope), inputs);
		path.tick(0);
		var forwarded = path.action(dimension, origin, new UUID(0L, 1L), update(origin));
		helper.assertTrue(forwarded.frame().isPresent(), "the action is in flight before the attempt begins");

		var attempt = coordinator.begin(unit, from, to, 10L).orElse(null);
		helper.assertTrue(attempt != null, "the ledger offers the unit it owns to the second session");
		path.tick(gladiatorsarius.coworld.server.deltasync.ServerInputPath.GIVE_UP_TICKS + 1);
		helper.assertTrue(path.replay(from.sessionId()).isEmpty(),
			"nothing is delivered while the target is paused, however long the attempt lasts");
		helper.assertTrue(path.takeGivenUp(from.sessionId()).isEmpty(),
			"an action already in flight when the attempt began is not given up for waiting");

		helper.assertTrue(coordinator.abort(attempt.id(), 11L), "the attempt is aborted");
		helper.assertTrue(path.replay(from.sessionId()).isEmpty(),
			"the action in flight gets a whole window when the routing resumes, so nothing goes out on that tick");
		path.tick(gladiatorsarius.coworld.server.deltasync.ServerInputPath.GIVE_UP_TICKS + 1
			+ gladiatorsarius.coworld.server.deltasync.ServerInputPath.RESEND_TIMEOUT_TICKS);
		helper.assertTrue(path.replay(from.sessionId()).size() == 1,
			"the action in flight is sent again once that window allows a resend");
		helper.assertTrue(path.takeGivenUp(from.sessionId()).isEmpty(),
			"so a long attempt does not cost the client its prediction");
		helper.succeed();
	}

	private static InputPackets.BlockUpdate update(BlockPos position) {
		return new InputPackets.BlockUpdate(position.getX(), position.getY(), position.getZ(), "minecraft:andesite");
	}

	/** The real server hands the unit to the first session, which is the state a later attempt starts from. */
	private static void offer(GameTestHelper helper, OwnershipLedger ledger, TransferUnit unit,
			OwnershipLedger.Owner source, OwnershipLedger.SubServer destination, ChunkPos chunk) {
		var offer = ledger.offer(unit, source, destination, 0).orElse(null);
		helper.assertTrue(offer != null, "the ledger offers the unit");
		var boundary = new OwnershipLedger.Boundary(Map.of(chunk, new OwnershipLedger.Frontier(0, 1)));
		var finalBoundary = new OwnershipLedger.Boundary(Map.of(chunk, new OwnershipLedger.Frontier(1, 2)));
		var stopped = new OwnershipLedger.FinalState(Map.of(chunk, 0L), finalBoundary, new UUID(0L, 3L));
		helper.assertTrue(ledger.ready(offer, destination, boundary, 0), "the destination is ready");
		helper.assertTrue(ledger.requestStop(offer, true, 0), "the source is asked to stop");
		helper.assertTrue(ledger.sourceStopped(offer, source, stopped, 1), "the source reports its final state");
		helper.assertTrue(ledger.destinationInstalled(offer, destination, stopped, 2).isPresent(),
			"the destination installed, so the unit is the first session's");
	}
}
