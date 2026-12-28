package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.inputsync.InputScope;
import gladiatorsarius.coworld.common.protocol.InputPackets;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.handover.HandoverCoordinator;
import gladiatorsarius.coworld.server.deltasync.ServerChunkInstall;
import gladiatorsarius.coworld.server.sync.ServerChunkVersions;
import gladiatorsarius.coworld.server.deltasync.ServerCycleLanes;
import gladiatorsarius.coworld.server.deltasync.ServerInputLanes;
import gladiatorsarius.coworld.server.deltasync.ServerInputPath;
import gladiatorsarius.coworld.common.cyclesync.UnitHistory;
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
import java.util.concurrent.atomic.AtomicLong;

/**
 * In-game check that a unit changing hands takes its input route and its baseline floor with it.
 *
 * <p>The two pieces this covers are wired only through the ledger's commit, so a unit test can prove each of them
 * alone but not that the live commit path reaches them. This runs that path on a real server, over chunks the server
 * actually holds, with the same {@link ServerCycleLanes} the server builds.
 */
public final class HandoverInputRouteGameTest {
	private static final int TIMEOUT_TICKS = 600;

	@GameTest
	public void aHandoverMovesTheInputRouteAndTheBaselineFloor(GameTestHelper helper) {
		var level = helper.getLevel();
		var dimension = level.dimension().identifier();
		var origin = helper.absolutePos(new BlockPos(2, 2, 2));
		var west = new ChunkPos(origin.getX() >> 4, origin.getZ() >> 4);
		var east = new ChunkPos(west.x() + 1, west.z());
		var unit = new TransferUnit(dimension, Set.of(west, east));
		var from = new OwnershipLedger.SubServer(new UUID(0L, 0xA1L));
		var to = new OwnershipLedger.SubServer(new UUID(0L, 0xB2L));

		var ledger = new OwnershipLedger(10);
		var inputs = new ServerInputLanes();
		inputs.joined(from.sessionId());
		inputs.joined(to.sessionId());
		var lanes = serverLanes(ledger, inputs);

		var first = transfer(helper, ledger, unit, OwnershipLedger.RealServer.INSTANCE, from, west, east, 0, 1, 1, 2, 2);
		lanes.committed(first);
		var key = new ChunkHashComparer.ChunkKey(dimension, west);
		var generation = first.ownership().generation();
		helper.assertTrue(inputs.routing(from.sessionId()).orElseThrow()
				.forward(key, from.sessionId(), generation, new UUID(0L, 1L),
					new InputPackets.BlockUpdate(origin.getX(), origin.getY(), origin.getZ(), "minecraft:andesite"))
				.delivery().isPresent(),
			"the owning session's route accepts an action for a chunk it holds");
		helper.assertTrue(inputs.acknowledge(from.sessionId(), new InputPackets.Watermark(
				new InputPackets.Scope(dimension, west.x(), west.z(), from.sessionId(), generation), 1)),
			"the owner's own watermark is accepted");

		var second = transfer(helper, ledger, unit, from, to, west, east, 2, 2, 2, 3, 3);
		lanes.committed(second);

		helper.assertTrue(inputs.routing(from.sessionId()).orElseThrow().route(key).isEmpty(),
			"the session that gave the unit up no longer answers for its inputs");
		var moved = inputs.routing(to.sessionId()).orElseThrow().route(key).orElse(null);
		helper.assertTrue(moved != null, "the session that took the unit routes its inputs");
		helper.assertTrue(moved.ownerSession().equals(to.sessionId())
				&& moved.generation() == second.ownership().generation(),
			"the route names the taking session at the generation the commit installed, got " + moved);
		var frontier = lanes.baseline(to.sessionId()).get(UnitHistory.of(unit));
		helper.assertTrue(frontier != null, "the taking session has a baseline for the unit it now owns");
		helper.assertTrue(frontier.chunks().get(new Chunk(dimension.toString(), west.x(), west.z()))
				.lastAppliedInput() == 1,
			"the baseline starts at the sequence the handing session acknowledged");
		helper.assertTrue(frontier.chunks().get(new Chunk(dimension.toString(), east.x(), east.z()))
				.lastAppliedInput() == 0,
			"a member nothing was sequenced for floors at zero");
		helper.succeed();
	}

	/**
	 * In-game check that a given-up action stays given up when the chunk changes hands.
	 *
	 * <p>A give-up is the real server's own decision about one action, and the action stays retained in the target's
	 * sequence history, which a handover moves to the session that took the chunk over. This runs the live commit path
	 * for that move on a real server and then ends the session that gave the action up: the retained copy must not
	 * reach the new owner, which would apply a write the first owner was told never happened.
	 */
	@GameTest
	public void aGivenUpActionIsNeverDeliveredToTheSessionThatTookTheChunkOver(GameTestHelper helper) {
		var level = helper.getLevel();
		var dimension = level.dimension().identifier();
		var origin = helper.absolutePos(new BlockPos(2, 2, 2));
		var west = new ChunkPos(origin.getX() >> 4, origin.getZ() >> 4);
		var east = new ChunkPos(west.x() + 1, west.z());
		var unit = new TransferUnit(dimension, Set.of(west, east));
		var from = new OwnershipLedger.SubServer(new UUID(0L, 0xC1L));
		var to = new OwnershipLedger.SubServer(new UUID(0L, 0xD2L));
		var ledger = new OwnershipLedger(10);
		var inputs = new ServerInputLanes();
		inputs.joined(from.sessionId());
		inputs.joined(to.sessionId());
		var lanes = serverLanes(ledger, inputs);

		var first = transfer(helper, ledger, unit, OwnershipLedger.RealServer.INSTANCE, from, west, east, 0, 1, 1, 2, 2);
		lanes.committed(first);
		var key = new ChunkHashComparer.ChunkKey(dimension, west);
		var scope = new InputScope<>(key, from.sessionId(), first.ownership().generation());
		var path = new ServerInputPath(ignored -> Optional.of(scope), inputs);
		path.tick(0);
		var forwarded = path.action(dimension, origin, new UUID(0L, 1L),
			new InputPackets.BlockUpdate(origin.getX(), origin.getY(), origin.getZ(), "minecraft:andesite"));
		helper.assertTrue(forwarded.frame().isPresent(), "the owning session's route takes the action");
		for (long tick = 0; tick < ServerInputPath.GIVE_UP_TICKS; tick += ServerInputPath.RESEND_TIMEOUT_TICKS) {
			path.tick(tick);
			path.replay(from.sessionId());
		}
		path.tick(ServerInputPath.GIVE_UP_TICKS + 1);
		path.replay(from.sessionId());
		helper.assertTrue(path.takeGivenUp(from.sessionId()).size() == 1,
			"an action the owner never answered is given up once its window passes");

		var second = transfer(helper, ledger, unit, from, to, west, east, 2, 2, 2, 3, 3);
		lanes.committed(second);
		path.forget(from.sessionId());
		path.tick(ServerInputPath.GIVE_UP_TICKS + 1000);

		helper.assertTrue(path.replay(to.sessionId()).isEmpty(),
			"the given-up action is not delivered to the session that took the chunk over");
		helper.succeed();
	}

	/** The server's own lanes and install, with an install that refuses rather than touching a level. */
	private static ServerCycleLanes serverLanes(OwnershipLedger ledger, ServerInputLanes inputs) {
		var ticks = new AtomicLong();
		var lanes = new ServerCycleLanes(ledger,
			new HandoverCoordinator(ledger, offer -> false, owner -> null),
			new ServerChunkInstall(new ServerChunkInstall.Slots() {
				@Override
				public void write(ServerChunkInstall.Write write) {
					throw new ServerChunkInstall.Refused(ServerChunkInstall.Refusal.NO_LEVEL,
						"this game test proves routing, not installation");
				}

				@Override
				public void restore(ServerChunkInstall.Write write) {
				}
			}, new ServerChunkVersions()), TIMEOUT_TICKS, ticks::get);
		lanes.inputs(inputs);
		return lanes;
	}

	/** One handover through the ledger's own steps: readiness, stop, the source's final state, the install. */
	private static OwnershipLedger.Commit transfer(GameTestHelper helper, OwnershipLedger ledger, TransferUnit unit,
			OwnershipLedger.Owner source, OwnershipLedger.SubServer destination, ChunkPos west, ChunkPos east,
			long readyTick, long readyVersion, long stopTick, long finalTick, long finalVersion) {
		var offer = ledger.offer(unit, source, destination, 0).orElse(null);
		helper.assertTrue(offer != null, "the ledger offers the unit to the destination");
		var boundary = new OwnershipLedger.Boundary(Map.of(
			west, new OwnershipLedger.Frontier(readyTick, readyVersion),
			east, new OwnershipLedger.Frontier(readyTick, readyVersion)));
		var finalBoundary = new OwnershipLedger.Boundary(Map.of(
			west, new OwnershipLedger.Frontier(finalTick, finalVersion),
			east, new OwnershipLedger.Frontier(finalTick, finalVersion)));
		var stopped = new OwnershipLedger.FinalState(Map.of(west, stopTick, east, stopTick), finalBoundary,
			new UUID(0L, 3L));
		helper.assertTrue(ledger.ready(offer, destination, boundary, 0), "the destination is ready");
		helper.assertTrue(ledger.requestStop(offer, true, 0), "the source is asked to stop");
		helper.assertTrue(ledger.sourceStopped(offer, source, stopped, 1), "the source reports its final state");
		var commit = ledger.destinationInstalled(offer, destination, stopped, 2).orElse(null);
		helper.assertTrue(commit != null, "the destination installed, so the ledger commits");
		return commit;
	}
}
