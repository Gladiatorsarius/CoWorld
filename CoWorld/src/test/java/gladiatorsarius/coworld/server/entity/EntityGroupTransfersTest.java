package gladiatorsarius.coworld.server.entity;

import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Group;
import gladiatorsarius.coworld.server.entity.EntityGroupInstalls.GroupKey;
import gladiatorsarius.coworld.server.entity.EntityOwnershipTracker.TransferCandidate;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Ownership;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EntityGroupTransfersTest {
	private static final Identifier OVERWORLD = Identifier.parse("minecraft:overworld");
	private static final Identifier NETHER = Identifier.parse("minecraft:the_nether");
	private static final UUID LEAD = new UUID(0L, 0x11);
	private static final UUID PASSENGER = new UUID(0L, 0x22);
	private static final UUID TRAILING = new UUID(0L, 0x33);
	private static final UUID SESSION = new UUID(0L, 0xAA);
	private static final Ownership DESTINATION = new Ownership(new SubServer(SESSION), 7);
	private static final GroupKey GROUP = new GroupKey(OVERWORLD, LEAD);

	private static TransferCandidate candidate(Ownership destination) {
		var group = new Group(LEAD, new ChunkPos(4, 4), Set.of(LEAD, PASSENGER, TRAILING));
		return new TransferCandidate(group, destination, Map.of(LEAD, RealServer.INSTANCE,
			PASSENGER, RealServer.INSTANCE, TRAILING, RealServer.INSTANCE), Set.of(LEAD));
	}

	@Test
	void beginningATransferHoldsEveryMemberAndRecordsWhereItGoes() {
		var installs = new EntityGroupInstalls();
		var transfers = new EntityGroupTransfers(installs);

		transfers.begin(OVERWORLD, 100L, 1L, candidate(DESTINATION));

		assertFalse(installs.mayTick(LEAD));
		assertFalse(installs.mayTick(PASSENGER));
		assertFalse(installs.mayTick(TRAILING), "a trailing member is held even though it is in another chunk");
		var transfer = transfers.pending(GROUP).orElseThrow();
		assertEquals(DESTINATION.owner(), transfer.destination());
		assertEquals(7L, transfer.generation());
		assertEquals(100L, transfer.tick());
		assertEquals(Set.of(LEAD, PASSENGER, TRAILING), transfer.members());
		assertEquals(1, transfers.pending().size());
	}

	@Test
	void aNewerAttemptReplacesTheOlderOne() {
		var installs = new EntityGroupInstalls();
		var transfers = new EntityGroupTransfers(installs);
		transfers.begin(OVERWORLD, 100L, 1L, candidate(DESTINATION));
		var other = new Ownership(new SubServer(new UUID(0L, 0xBB)), 9);

		transfers.begin(OVERWORLD, 140L, 2L, candidate(other));

		assertEquals(9L, transfers.pending(GROUP).orElseThrow().generation());
		assertFalse(transfers.release(GROUP, 7L, 100L), "the superseded attempt can no longer release the group");
		assertFalse(installs.mayTick(LEAD));
		assertEquals(1, transfers.pending().size());
	}

	@Test
	void releasingTheAttemptThatHoldsTheGroupFreesItsMembers() {
		var installs = new EntityGroupInstalls();
		var transfers = new EntityGroupTransfers(installs);
		transfers.begin(OVERWORLD, 100L, 1L, candidate(DESTINATION));

		assertTrue(transfers.release(GROUP, 7L, 100L));

		assertTrue(installs.mayTick(LEAD));
		assertTrue(installs.mayTick(PASSENGER));
		assertTrue(installs.mayTick(TRAILING));
		assertEquals(0, transfers.pending().size());
		assertTrue(transfers.pending(GROUP).isEmpty());
	}

	@Test
	void aReleaseNamingAnotherAttemptIsRefused() {
		var installs = new EntityGroupInstalls();
		var transfers = new EntityGroupTransfers(installs);
		transfers.begin(OVERWORLD, 100L, 1L, candidate(DESTINATION));

		assertFalse(transfers.release(GROUP, 6L, 100L), "another generation");
		assertFalse(transfers.release(GROUP, 7L, 99L), "another tick");
		assertFalse(installs.mayTick(PASSENGER));
		assertEquals(1, transfers.pending().size());
	}

	@Test
	void aReleaseIsOnlyTrueWhenTheHoldWasStillThere() {
		var installs = new EntityGroupInstalls();
		var transfers = new EntityGroupTransfers(installs);
		transfers.begin(OVERWORLD, 100L, 1L, candidate(DESTINATION));
		assertTrue(installs.release(GROUP, 7L, 100L), "the hold ended somewhere else first");

		assertFalse(transfers.release(GROUP, 7L, 100L),
			"the coordinator does not report a release the hold itself refused");
	}

	@Test
	void releasingAGroupThatIsNotTravellingIsFalse() {
		assertFalse(new EntityGroupTransfers(new EntityGroupInstalls()).release(GROUP, 7L, 100L));
	}

	@Test
	void theSameLeadInAnotherDimensionIsAnotherTransfer() {
		var installs = new EntityGroupInstalls();
		var transfers = new EntityGroupTransfers(installs);
		transfers.begin(OVERWORLD, 100L, 1L, candidate(DESTINATION));

		assertTrue(transfers.pending(new GroupKey(NETHER, LEAD)).isEmpty());
		assertFalse(transfers.release(new GroupKey(NETHER, LEAD), 7L, 100L));
		assertFalse(installs.mayTick(LEAD), "the overworld transfer still holds it");
	}

	@Test
	void anEntityInNoGroupMayTick() {
		var installs = new EntityGroupInstalls();
		var transfers = new EntityGroupTransfers(installs);
		transfers.begin(OVERWORLD, 100L, 1L, candidate(DESTINATION));

		assertTrue(installs.mayTick(new UUID(0L, 0x99)));
	}

	@Test
	void onlyTheAnswerThatNamesTheAttemptItsBoundaryAndItsDestinationEndsTheTransfer() {
		var installs = new EntityGroupInstalls();
		var transfers = new EntityGroupTransfers(installs);
		transfers.begin(OVERWORLD, 100L, 1L, candidate(DESTINATION));
		var other = new Ownership(new SubServer(new UUID(0L, 0xBB)), 9);
		var transfer = transfers.pending(GROUP).orElseThrow();

		assertTrue(transfer.answers(1L, 7L, 100L, DESTINATION.owner()));
		assertFalse(transfer.answers(2L, 7L, 100L, DESTINATION.owner()), "another attempt id");
		assertFalse(transfer.answers(1L, 7L, 140L, DESTINATION.owner()), "another boundary");
		assertFalse(transfer.answers(1L, 7L, 100L, other.owner()), "another destination");
	}

	@Test
	void clearingForgetsEveryTransferSoTheSameGroupCanBeginAgain() {
		var installs = new EntityGroupInstalls();
		var transfers = new EntityGroupTransfers(installs);
		transfers.begin(OVERWORLD, 100L, 1L, candidate(DESTINATION));

		transfers.clear();

		assertTrue(transfers.pending(GROUP).isEmpty(), "a cleared transfer is still reported as pending");
		assertTrue(installs.pending(GROUP).isPresent(),
			"clearing the transfers must not release the install holds, which have their own clear");
		transfers.begin(OVERWORLD, 140L, 2L, candidate(DESTINATION));
		assertTrue(transfers.pending(GROUP).isPresent(), "the same group could not begin again after a clear");
	}
}
