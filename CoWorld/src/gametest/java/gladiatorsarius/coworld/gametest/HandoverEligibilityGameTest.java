package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.handover.HandBackEligibility;
import gladiatorsarius.coworld.server.handover.HandoverCoordinator;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The stop-time recheck of a server-started hand-back, on a live server.
 *
 * <p>{@code docs/handover.md} requires eligibility to be decided again before the source is told to stop, against the
 * facts at that moment: a member an unmodded player occupies pins the unit unless the old owner's player has moved
 * strictly farther than {@code vanilla_player_handover_release_distance} chunks from it, and a clean owner shutdown
 * may move it anyway. This drives the real {@link HandBackEligibility} against a real ledger whose committed owner
 * moved by a real transfer in this server's dimension, so the rule is answered from live ownership rather than a
 * hand-written ledger state. The facts are the caller's sample, which is the interface's contract: the coordinator
 * asks for them at the stop, not at the offer.
 */
public final class HandoverEligibilityGameTest {
	private static final long TIMEOUT_TICKS = 100L;
	private static final long RELEASE_DISTANCE = 12L;
	private static final UUID SESSION = new UUID(0L, 91L);
	private static final UUID STATE = new UUID(0L, 6L);
	private static final OwnershipLedger.Owner SERVER = OwnershipLedger.RealServer.INSTANCE;
	private static final OwnershipLedger.Owner CHILD = new OwnershipLedger.SubServer(SESSION);

	@GameTest
	public void anOccupiedMemberPinsTheUnitUntilTheOldOwnerIsFarEnoughAway(GameTestHelper helper) {
		var level = helper.getLevel();
		Identifier dimension = level.dimension().identifier();
		var position = helper.absolutePos(new BlockPos(8, 100, 8));
		var member = new ChunkPos(position.getX() >> 4, position.getZ() >> 4);
		var unit = new TransferUnit(dimension, Set.of(member));
		var ledger = new OwnershipLedger(TIMEOUT_TICKS);
		long now = level.getServer().getTickCount();

		// The real server hands the unit to the child, so the ledger holds a committed sub-server owner with the
		// generation the hand-back attempt will record.
		var transfer = handover(ledger, unit, SERVER, CHILD, now, 4L);
		helper.assertTrue(ledger.ownership(dimension, member).owner().equals(CHILD),
			"the transfer must leave the child as the committed owner, got "
				+ ledger.ownership(dimension, member));
		helper.assertTrue(transfer.sourceGenerations().get(member) == 0L,
			"the transfer must record the generation the source owned, got "
				+ transfer.sourceGenerations());

		var back = ledger.offer(unit, CHILD, SERVER, now + 10);
		helper.assertTrue(back.isPresent(), "the hand-back must reserve the unit");

		var facts = new SampledFacts(dimension, member, new ChunkPos(member.x() + 13, member.z()), true);
		var routine = new HandBackEligibility(ledger, facts, HandBackEligibility.Reason.ROUTINE,
			(int) RELEASE_DISTANCE);
		helper.assertTrue(routine.stillEligible(back.get()),
			"an occupied member 13 chunks from the old owner's player must be released, got refused");

		facts.owner = new ChunkPos(member.x() + (int) RELEASE_DISTANCE, member.z());
		helper.assertFalse(routine.stillEligible(back.get()),
			"an occupied member exactly " + RELEASE_DISTANCE + " chunks away must stay protected");

		facts.owner = new ChunkPos(member.x() + 40, member.z());
		helper.assertTrue(routine.stillEligible(back.get()),
			"an occupied member 40 chunks from the old owner's player must be released");

		facts.occupied = false;
		helper.assertTrue(routine.stillEligible(back.get()),
			"an unoccupied member must not pin the unit");

		facts.occupied = true;
		facts.owner = new ChunkPos(member.x() + (int) RELEASE_DISTANCE, member.z());
		var shutdown = new HandBackEligibility(ledger, facts, HandBackEligibility.Reason.CLEAN_SHUTDOWN,
			(int) RELEASE_DISTANCE);
		helper.assertTrue(shutdown.stillEligible(back.get()),
			"a clean owner shutdown may move an occupied member");
		helper.succeed();
	}

	@GameTest
	public void aHandBackIsRefusedWhenTheSourceNoLongerOwnsTheUnit(GameTestHelper helper) {
		var level = helper.getLevel();
		Identifier dimension = level.dimension().identifier();
		var position = helper.absolutePos(new BlockPos(12, 100, 12));
		var member = new ChunkPos(position.getX() >> 4, position.getZ() >> 4);
		var unit = new TransferUnit(dimension, Set.of(member));
		var ledger = new OwnershipLedger(TIMEOUT_TICKS);
		long now = level.getServer().getTickCount();
		handover(ledger, unit, SERVER, CHILD, now, 4L);
		handover(ledger, unit, CHILD, SERVER, now + 10, 5L);

		helper.assertTrue(ledger.ownership(dimension, member).owner().equals(SERVER),
			"the hand-back must leave the real server as the committed owner, got "
				+ ledger.ownership(dimension, member));
		var again = ledger.offer(unit, CHILD, SERVER, now + 20);
		helper.assertTrue(again.isEmpty(),
			"a hand-back must not be reserved for a source that no longer owns the unit, got " + again);
		var facts = new SampledFacts(dimension, member, new ChunkPos(member.x() + 40, member.z()), true);
		var routine = new HandBackEligibility(ledger, facts, HandBackEligibility.Reason.ROUTINE,
			(int) RELEASE_DISTANCE);
		helper.assertFalse(routine.stillEligible(null),
			"a missing attempt must never be eligible");
		helper.succeed();
	}

	@GameTest
	public void everyOccupiedMemberOfASetMustBeFarEnoughToReleaseIt(GameTestHelper helper) {
		var level = helper.getLevel();
		Identifier dimension = level.dimension().identifier();
		var position = helper.absolutePos(new BlockPos(16, 100, 16));
		var member = new ChunkPos(position.getX() >> 4, position.getZ() >> 4);
		var neighbour = new ChunkPos(member.x() + 1, member.z());
		var unit = new TransferUnit(dimension, Set.of(member, neighbour));
		var ledger = new OwnershipLedger(TIMEOUT_TICKS);
		long now = level.getServer().getTickCount();
		handover(ledger, unit, SERVER, CHILD, now, 4L);

		var back = ledger.offer(unit, CHILD, SERVER, now + 10);
		helper.assertTrue(back.isPresent(), "the hand-back must reserve the set");
		var facts = new SetFacts(dimension, Set.of(member, neighbour),
			new ChunkPos(member.x() + 13, member.z()));
		var routine = new HandBackEligibility(ledger, facts, HandBackEligibility.Reason.ROUTINE,
			(int) RELEASE_DISTANCE);
		helper.assertFalse(routine.stillEligible(back.get()),
			"one occupied member inside the release distance must pin the whole set");

		facts.owner = new ChunkPos(member.x() + (int) RELEASE_DISTANCE, member.z());
		helper.assertFalse(routine.stillEligible(back.get()),
			"a set whose nearest occupied member is exactly " + RELEASE_DISTANCE + " chunks away must stay protected");

		facts.owner = new ChunkPos(member.x() + 40, member.z());
		helper.assertTrue(routine.stillEligible(back.get()),
			"a set whose every occupied member is farther than the release distance must be released");
		helper.succeed();
	}

	/** One complete transfer through the real coordinator, returning the offer it committed. */
	private static OwnershipLedger.Offer handover(OwnershipLedger ledger, TransferUnit unit,
			OwnershipLedger.Owner source, OwnershipLedger.Owner destination, long now, long completedTick) {
		var delivered = new HashMap<OwnershipLedger.Owner, List<CustomPacketPayload>>();
		delivered.put(source, new ArrayList<>());
		delivered.put(destination, new ArrayList<>());
		var coordinator = new HandoverCoordinator(ledger, offer -> true, owner -> {
			var sink = delivered.get(owner);
			return sink == null ? null : payload -> sink.add(payload);
		});
		var started = coordinator.begin(unit, source, destination, now);
		if (started.isEmpty()) throw new IllegalStateException("the transfer was refused");
		var offer = started.get();
		var frontiers = new HashMap<ChunkPos, HandoverPackets.Frontier>();
		var stoppedTicks = new HashMap<ChunkPos, Long>();
		var stoppedFrontiers = new HashMap<ChunkPos, HandoverPackets.Frontier>();
		for (var member : unit.chunks()) {
			frontiers.put(member, new HandoverPackets.Frontier(completedTick, 2));
			stoppedTicks.put(member, completedTick);
			stoppedFrontiers.put(member, new HandoverPackets.Frontier(completedTick + 1, 2));
		}
		coordinator.receive(destination, new HandoverPackets.Ready(offer.id(),
			new HandoverPackets.Boundary(frontiers)), now + 1);
		var stopped = new HandoverPackets.FinalState(stoppedTicks, new HandoverPackets.Boundary(stoppedFrontiers),
			STATE);
		coordinator.receive(source, new HandoverPackets.FinalMarker(offer.id(), stopped), now + 2);
		coordinator.receive(destination, new HandoverPackets.Installed(offer.id(), stopped), now + 3);
		if (delivered.get(destination).stream().noneMatch(HandoverPackets.Commit.class::isInstance)) {
			throw new IllegalStateException("the transfer did not commit");
		}
		return offer;
	}

	/** The facts for a set: which of its members an unmodded player occupies, and where the old owner's player is. */
	private static final class SetFacts implements HandBackEligibility.Facts {
		private final Identifier dimension;
		private final Set<ChunkPos> occupied;
		private ChunkPos owner;

		private SetFacts(Identifier dimension, Set<ChunkPos> occupied, ChunkPos owner) {
			this.dimension = dimension;
			this.occupied = occupied;
			this.owner = owner;
		}

		@Override
		public ChunkPos ownerChunk(UUID sessionId, Identifier asked) {
			return dimension.equals(asked) ? owner : null;
		}

		@Override
		public boolean unmoddedPlayerAt(Identifier asked, ChunkPos chunk) {
			return dimension.equals(asked) && occupied.contains(chunk);
		}
	}

	/** The facts the stop samples: which chunk the old owner's player stands in, and whether a member is occupied. */
	private static final class SampledFacts implements HandBackEligibility.Facts {
		private final Identifier dimension;
		private final ChunkPos member;
		private ChunkPos owner;
		private boolean occupied;

		private SampledFacts(Identifier dimension, ChunkPos member, ChunkPos owner, boolean occupied) {
			this.dimension = dimension;
			this.member = member;
			this.owner = owner;
			this.occupied = occupied;
		}

		@Override
		public ChunkPos ownerChunk(UUID sessionId, Identifier asked) {
			return dimension.equals(asked) ? owner : null;
		}

		@Override
		public boolean unmoddedPlayerAt(Identifier asked, ChunkPos chunk) {
			return occupied && dimension.equals(asked) && member.equals(chunk);
		}
	}
}
