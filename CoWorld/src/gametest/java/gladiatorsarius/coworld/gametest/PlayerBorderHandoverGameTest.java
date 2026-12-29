package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.config.CoWorldDefaults;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Boundary;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.FinalState;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Frontier;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Owner;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import gladiatorsarius.coworld.server.playerborder.PlayerAuthorityTracker.Transfer;
import gladiatorsarius.coworld.server.playerborder.PlayerBorderCoordinator;
import gladiatorsarius.coworld.server.playerborder.PlayerBorderCoordinator.Standing;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.ChunkPos;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/**
 * Player border handover on a running server, through the real coordinator the server ticks every tick.
 *
 * <p>{@code docs/player-border-handover.md} is the contract. The authority view here is built exactly as
 * {@code CoWorldServer} builds it: the real {@link OwnershipLedger}, the server's own dimension resolver, and
 * {@code player_handover_prediction_ticks} from the shipped defaults. Only the committed owners are the test's, and
 * they are committed through the ledger's real offer, readiness, stop and install phases rather than written into a
 * map, so every case reads the same committed generation the production path reads.
 *
 * <p>What a server game test cannot do is move a real player: a dedicated server in this job has no client connected,
 * so the standing player is a sample of a real position in a real level, which is the same value
 * {@code tickPlayerBorders} hands the coordinator.
 */
public final class PlayerBorderHandoverGameTest {
	private static final long TIMEOUT_TICKS = 30;

	/** "A player's authoritative simulator is the owner of the chunk containing their position." */
	@GameTest
	public void authorityFollowsTheChunkThePlayerStandsIn(GameTestHelper helper) {
		var level = helper.getLevel();
		var dimension = level.dimension().identifier();
		var chunk = chunkEast(helper, 1);
		var session = new SubServer(UUID.randomUUID());
		var ledger = new OwnershipLedger(TIMEOUT_TICKS);
		commit(ledger, dimension, chunk, session, 10);
		var coordinator = coordinator(ledger, level.getServer());
		var standingInside = standing(dimension, chunk.x() * 16 + 2.0, chunk.z() * 16 + 8.0);
		var standingWest = standing(dimension, chunk.x() * 16 - 1.0, chunk.z() * 16 + 8.0);

		coordinator.tick(20, List.of(standingInside, standingWest));

		helper.assertTrue(session.equals(coordinator.view(standingInside.playerId()).authority()),
			"the owner of the chunk the player stands in is authoritative, got "
				+ coordinator.view(standingInside.playerId()).authority());
		helper.assertTrue(RealServer.INSTANCE == coordinator.view(standingWest.playerId()).authority(),
			"a chunk no session owns is the real server's, got "
				+ coordinator.view(standingWest.playerId()).authority());
		helper.succeed();
	}

	/** "A position exactly at a boundary belongs to the chunk beginning there, not the one ending there." */
	@GameTest
	public void aPositionOnABorderBelongsToTheChunkBeginningThere(GameTestHelper helper) {
		var level = helper.getLevel();
		var dimension = level.dimension().identifier();
		var chunk = chunkEast(helper, 1);
		var session = new SubServer(UUID.randomUUID());
		var ledger = new OwnershipLedger(TIMEOUT_TICKS);
		commit(ledger, dimension, chunk, session, 10);
		var coordinator = coordinator(ledger, level.getServer());
		var onBorder = standing(dimension, chunk.x() * 16.0, chunk.z() * 16 + 8.0);
		var justWest = standing(dimension, chunk.x() * 16.0 - 0.001, chunk.z() * 16 + 8.0);

		coordinator.tick(20, List.of(onBorder, justWest));

		helper.assertTrue(session.equals(coordinator.view(onBorder.playerId()).authority()),
			"a player exactly on the border belongs to the chunk that begins there, got "
				+ coordinator.view(onBorder.playerId()).authority());
		helper.assertTrue(RealServer.INSTANCE == coordinator.view(justWest.playerId()).authority(),
			"a player just short of the border still belongs to the chunk ending there, got "
				+ coordinator.view(justWest.playerId()).authority());
		helper.succeed();
	}

	/** "A predicted crossing at or within player_handover_prediction_ticks starts a warm standby." */
	@GameTest
	public void aPredictedCrossingWarmsTheDestinationOwner(GameTestHelper helper) {
		var level = helper.getLevel();
		var dimension = level.dimension().identifier();
		var chunk = chunkEast(helper, 1);
		var session = new SubServer(UUID.randomUUID());
		var ledger = new OwnershipLedger(TIMEOUT_TICKS);
		commit(ledger, dimension, chunk, session, 10);
		var coordinator = coordinator(ledger, level.getServer());
		var walking = standing(dimension, chunk.x() * 16 - 8.0, chunk.z() * 16 + 8.0);
		var slow = standing(dimension, chunk.x() * 16 - 8.0, chunk.z() * 16 + 8.0);

		coordinator.tick(20, List.of(walking, slow));
		// Walking reaches the border inside the horizon; the slow player covers four of the eight blocks to it.
		coordinator.tick(21, List.of(step(walking, 0.25), step(slow, 0.1)));

		var view = coordinator.view(walking.playerId());
		helper.assertTrue(session.equals(view.standby()),
			"a crossing inside the horizon must warm the destination owner, got " + view);
		helper.assertTrue(RealServer.INSTANCE == view.authority(),
			"only the current owner is authoritative while a standby warms, got " + view);
		helper.assertTrue(coordinator.view(slow.playerId()).standby() == null,
			"a player who does not reach the border inside the horizon gets no standby, got "
				+ coordinator.view(slow.playerId()));
		helper.succeed();
	}

	/** "If the player turns away, cancel the unused standby without changing authority." */
	@GameTest
	public void turningAwayCancelsTheStandbyWithoutChangingAuthority(GameTestHelper helper) {
		var level = helper.getLevel();
		var dimension = level.dimension().identifier();
		var chunk = chunkEast(helper, 1);
		var session = new SubServer(UUID.randomUUID());
		var ledger = new OwnershipLedger(TIMEOUT_TICKS);
		commit(ledger, dimension, chunk, session, 10);
		var coordinator = coordinator(ledger, level.getServer());
		var player = standing(dimension, chunk.x() * 16 - 8.0, chunk.z() * 16 + 8.0);

		coordinator.tick(20, List.of(player));
		coordinator.tick(21, List.of(step(player, 0.25)));
		coordinator.tick(22, List.of(step(step(player, 0.25), -0.25)));

		var view = coordinator.view(player.playerId());
		helper.assertTrue(view.standby() == null, "turning away must cancel the standby, got " + view);
		helper.assertTrue(RealServer.INSTANCE == view.authority(),
			"cancelling a standby changes no authority, got " + view);
		helper.succeed();
	}

	/** "The current owner finishes tick N... The destination begins with N+1." One ticket, at one tick. */
	@GameTest
	public void aCrossingTicketsTheDestinationOnceAtTheCompletedTick(GameTestHelper helper) {
		var level = helper.getLevel();
		var dimension = level.dimension().identifier();
		var chunk = chunkEast(helper, 1);
		var session = new SubServer(UUID.randomUUID());
		var ledger = new OwnershipLedger(TIMEOUT_TICKS);
		commit(ledger, dimension, chunk, session, 10);
		var coordinator = coordinator(ledger, level.getServer());
		var player = standing(dimension, chunk.x() * 16 - 0.1, chunk.z() * 16 + 8.0);
		// The same player one step further east: a crossing is one player moving, not two players standing.
		var across = step(player, 0.2);

		coordinator.tick(20, List.of(player));
		coordinator.tick(21, List.of(across));
		Transfer<Owner> ticket = coordinator.owedTransfer(player.playerId());
		// The same position again, at the tick the destination would start on: it must not produce a second ticket.
		coordinator.tick(22, List.of(across));
		Transfer<Owner> again = coordinator.owedTransfer(player.playerId());

		helper.assertTrue(ticket != null, "a crossing must ticket the destination owner");
		helper.assertTrue(RealServer.INSTANCE == ticket.source(),
			"the source of the ticket is the simulator that finished the tick, got " + ticket);
		helper.assertTrue(session.equals(ticket.destination()),
			"the destination of the ticket is the chunk's committed owner, got " + ticket);
		helper.assertTrue(ticket.completedTick() == 21,
			"the ticket names the tick the source finished, including the movement that crossed, got " + ticket);
		helper.assertFalse(ticket.teleport(), "a walk across a border is not a teleport, got " + ticket);
		helper.assertTrue(again == ticket,
			"the destination starting on tick 22 must not produce a second ticket, got " + again);
		helper.assertTrue(again.completedTick() == 21,
			"the second answer is the same ticket at the same tick, got " + again);
		helper.succeed();
	}

	/** "A teleport is a synchronization point, not a predictable continuous crossing." */
	@GameTest
	public void aTeleportTicketsTheDestinationAtTheNextBoundary(GameTestHelper helper) {
		var level = helper.getLevel();
		var dimension = level.dimension().identifier();
		var chunk = chunkEast(helper, 3);
		var session = new SubServer(UUID.randomUUID());
		var ledger = new OwnershipLedger(TIMEOUT_TICKS);
		commit(ledger, dimension, chunk, session, 10);
		var coordinator = coordinator(ledger, level.getServer());
		var player = standing(dimension, chunk.x() * 16 - 8.0, chunk.z() * 16 + 8.0);
		// The approach: walking toward the border warms the destination's standby, which the jump then cancels.
		var approaching = step(player, 0.25);
		// The same player, landed inside the chunk: a teleport is one player jumping, not two players standing. The jump
		// has to be longer than the coordinator's own teleport step (16 blocks) or it reads as a walk.
		var landed = new Standing(player.playerId(), dimension, chunk.x() * 16 + 15.0, chunk.z() * 16 + 8.0);

		coordinator.tick(30, List.of(player));
		coordinator.tick(31, List.of(approaching));
		helper.assertTrue(session.equals(coordinator.view(player.playerId()).standby()),
			"the approach must warm the destination owner before the jump, got "
				+ coordinator.view(player.playerId()));
		coordinator.tick(32, List.of(landed));

		Transfer<Owner> ticket = coordinator.owedTransfer(player.playerId());
		helper.assertTrue(ticket != null, "a teleport into another owner's chunk must ticket that owner");
		helper.assertTrue(ticket.teleport(), "a step no player could walk completes as a teleport, got " + ticket);
		helper.assertTrue(session.equals(ticket.destination()),
			"a teleport needs no warmup distance, only the destination's ownership, got " + ticket);
		helper.assertTrue(ticket.completedTick() == 32,
			"the teleport's authority changes at the boundary it completed on, got " + ticket);
		helper.assertTrue(coordinator.view(player.playerId()).standby() == null,
			"a teleport is not a direction to predict along, got " + coordinator.view(player.playerId()));
		helper.succeed();
	}

	/** The coordinator {@code CoWorldServer} builds: the real ledger, the server's resolver, the shipped horizon. */
	private static PlayerBorderCoordinator coordinator(OwnershipLedger ledger, MinecraftServer server) {
		Function<String, Identifier> dimensions = key -> {
			var dimension = Identifier.tryParse(key);
			if (dimension == null) return null;
			return server.getLevel(ResourceKey.create(Registries.DIMENSION, dimension)) == null ? null : dimension;
		};
		return new PlayerBorderCoordinator(ledger, dimensions, CoWorldDefaults.PLAYER_HANDOVER_PREDICTION_TICKS);
	}

	/** One chunk east of the test structure, so a case never leans on the chunk the fixture stands in. */
	private static ChunkPos chunkEast(GameTestHelper helper, int offset) {
		var origin = helper.absolutePos(new BlockPos(2, 2, 2));
		return new ChunkPos((origin.getX() >> 4) + offset, origin.getZ() >> 4);
	}

	private static Standing standing(Identifier dimension, double x, double z) {
		return new Standing(UUID.randomUUID(), dimension, x, z);
	}

	private static Standing step(Standing from, double velocityX) {
		return new Standing(from.playerId(), from.dimension(), from.x() + velocityX, from.z());
	}

	/**
	 * Commit one chunk to a session through the ledger's real phases: the destination reports the snapshot installed,
	 * the source is stopped and reports its final state, and the destination's install confirmation commits it.
	 */
	private static void commit(OwnershipLedger ledger, Identifier dimension, ChunkPos chunk, SubServer destination,
			long tick) {
		var unit = new TransferUnit(dimension, Set.of(chunk));
		var offer = ledger.offer(unit, RealServer.INSTANCE, destination, tick)
			.orElseThrow(() -> new IllegalStateException("the ledger refused to offer " + chunk));
		var ready = new Boundary(Map.of(chunk, new Frontier(tick, 0)));
		var stopped = new FinalState(Map.of(chunk, tick), new Boundary(Map.of(chunk, new Frontier(tick + 1, 0))),
			UUID.randomUUID());
		if (!ledger.ready(offer, destination, ready, tick)) {
			throw new IllegalStateException("the ledger refused the destination's readiness for " + chunk);
		}
		if (!ledger.requestStop(offer, true, tick)) {
			throw new IllegalStateException("the ledger refused to stop the source for " + chunk);
		}
		if (!ledger.sourceStopped(offer, RealServer.INSTANCE, stopped, tick)) {
			throw new IllegalStateException("the ledger refused the source's final state for " + chunk);
		}
		ledger.destinationInstalled(offer, destination, stopped, tick)
			.orElseThrow(() -> new IllegalStateException("the ledger refused the destination's install for " + chunk));
	}
}
