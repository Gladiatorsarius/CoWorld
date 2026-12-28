package gladiatorsarius.coworld.gametest;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.handover.CrossingHandBacks;
import gladiatorsarius.coworld.server.handover.HandoverCoordinator;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.playerborder.PlayerBorderMoves;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.ChunkPos;

/**
 * A crossing hands back what the player left, and nothing else: the units the player walked out of start an attempt
 * for the session that owns them, and the unit the player walked into is left to the claim round.
 *
 * <p>Starting a hand-back for a unit the player is standing in would move it out from under them, so the rule matters
 * as much as the hand-back itself. It is proved here against a real level, with real units of real chunks, instead of
 * waiting for a player to walk over a live border in the right direction.
 */
public final class CrossingHandBackGameTest {
	@GameTest(maxTicks = 40)
	public void theUnitsAPlayerLeftGoBackAndTheOneItEnteredDoesNot(GameTestHelper helper) {
		var level = helper.getLevel();
		var origin = helper.absolutePos(new BlockPos(0, 2, 0));
		var here = new ChunkPos(origin.getX() >> 4, origin.getZ() >> 4);
		var there = new ChunkPos(here.x() + 1, here.z());
		var dimension = level.dimension().identifier();
		var left = new TransferUnit(dimension, Set.of(here));
		var entered = new TransferUnit(dimension, Set.of(there));
		var sessionId = new UUID(0, 51);
		var session = new OwnershipLedger.SubServer(sessionId);
		var ledger = new OwnershipLedger(10);
		// The offer travels to both peers as a payload, which is where a crossing's attempt shows up.
		var offered = new CopyOnWriteArrayList<TransferUnit>();
		var handovers = new HandoverCoordinator(ledger, offer -> true, owner -> payload -> {
			if (payload instanceof HandoverPackets.Offer offer) offered.add(offer.unit());
		});
		commit(ledger, left, session, level.getGameTime());
		commit(ledger, entered, session, level.getGameTime());
		var crossing = new PlayerBorderMoves.Crossing(7L, new UUID(0, 52), List.of(
			new PlayerBorderMoves.Move(left, PlayerBorderMoves.Direction.LEAVING),
			new PlayerBorderMoves.Move(entered, PlayerBorderMoves.Direction.ENTERING)));

		var started = CrossingHandBacks.start(handovers, session, crossing, 30L);

		helper.assertTrue(started.begun() == 1, "exactly the unit the player left starts an attempt: " + started);
		helper.assertTrue(started.entered() == 1, "the unit the player entered is left to the claim round: " + started);
		helper.assertTrue(offered.size() == 2 && offered.stream().allMatch(unit -> unit.equals(left)),
			"the unit the player left must be the only one offered, to both peers: " + offered);
	}

	/** Commits one unit to a session, from the real server at the given tick. */
	private static void commit(OwnershipLedger ledger, TransferUnit unit, OwnershipLedger.SubServer session,
			long tick) {
		var out = ledger.offer(unit, OwnershipLedger.RealServer.INSTANCE, session, tick).orElseThrow();
		var chunks = unit.chunks();
		var readyOnly = new OwnershipLedger.Boundary(chunks.stream().collect(
			Collectors.toMap(chunk -> chunk, chunk -> new OwnershipLedger.Frontier(0, 0))));
		var stoppedOnly = new OwnershipLedger.FinalState(chunks.stream().collect(
			Collectors.toMap(chunk -> chunk, chunk -> 1L)),
			new OwnershipLedger.Boundary(chunks.stream().collect(Collectors.toMap(chunk -> chunk,
				chunk -> new OwnershipLedger.Frontier(2, 1)))), new UUID(0, 3));
		if (!ledger.ready(out, session, readyOnly, tick)) throw new IllegalStateException("not ready");
		if (!ledger.requestStop(out, true, tick)) throw new IllegalStateException("no stop");
		if (!ledger.sourceStopped(out, OwnershipLedger.RealServer.INSTANCE, stoppedOnly, tick + 1)) {
			throw new IllegalStateException("source did not stop");
		}
		if (ledger.destinationInstalled(out, session, stoppedOnly, tick + 2).isEmpty()) {
			throw new IllegalStateException("destination did not install");
		}
	}
}
