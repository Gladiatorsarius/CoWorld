package gladiatorsarius.coworld.server.handover;

import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.protocol.HandoverShadowPackets;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HandoverShadowRecoveryTest {
	private static final Identifier OVERWORLD = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final ChunkPos WEST = new ChunkPos(1, 2);
	private static final ChunkPos EAST = new ChunkPos(2, 2);
	private static final TransferUnit UNIT = new TransferUnit(OVERWORLD, Set.of(WEST, EAST));
	private static final UUID SESSION = new UUID(0L, 0x71);
	private static final OwnershipLedger.SubServer CHILD = new OwnershipLedger.SubServer(SESSION);
	private static final OwnershipLedger.Owner SERVER = OwnershipLedger.RealServer.INSTANCE;
	private static final long ATTEMPT = 9L;
	private static final byte[] STATE = new byte[] {1, 2, 3};

	private final OwnershipLedger ledger = new OwnershipLedger(10);
	private final HandoverShadowRecovery recovery = new HandoverShadowRecovery();

	@Test
	void aMismatchWithEveryMemberKeptSelectsTheRecoveryAndTellsTheOwner() {
		var told = new ArrayList<HandoverShadowPackets.ShadowRecovery>();

		var selected = recovery.selected(shadow(stateForBothMembers()), 4L,
			(owner, message) -> told.add(message));

		assertTrue(selected.isPresent());
		assertEquals(1, told.size(), "the owner is told its generation is revoked before anything is installed");
		assertEquals(ATTEMPT, told.getFirst().attemptId());
		assertEquals(UNIT, told.getFirst().unit());
		assertEquals(4L, told.getFirst().revokedGeneration());
		assertEquals(1, recovery.pending());
	}

	@Test
	void aMismatchWithoutACompleteKeptStateSelectsNothing() {
		var told = new ArrayList<HandoverShadowPackets.ShadowRecovery>();
		var partial = new HashMap<ChunkPos, byte[]>();
		partial.put(WEST, STATE);

		var selected = recovery.selected(shadow(partial), 4L, (owner, message) -> told.add(message));

		assertTrue(selected.isEmpty(), "a partial restore would mix two ticks, which the doc forbids");
		assertTrue(told.isEmpty(), "nothing is revoked for a recovery that cannot run");
		assertEquals(0, recovery.pending());
	}

	@Test
	void aMemberThatDoesNotInstallKeepsTheUnitWhereItIs() {
		var committed = commitUnit();
		recovery.selected(shadow(stateForBothMembers()), committed.ownership().generation(), (owner, message) -> { });

		var finished = recovery.tick((attempt, dimension, member, tick, version, generation, state) -> false,
			(dimension, member) -> 1L, ledger);

		assertTrue(finished.isEmpty(), "the ownership does not move before every member landed");
		assertEquals(1, recovery.pending());
		assertEquals(CHILD, ledger.ownership(OVERWORLD, WEST).owner());
	}

	@Test
	void everyMemberInstalledMovesTheOwnershipBackAtANewerGeneration() {
		var committed = commitUnit();
		recovery.selected(shadow(stateForBothMembers()), committed.ownership().generation(), (owner, message) -> { });
		var installed = new ArrayList<String>();

		var finished = recovery.tick((attempt, dimension, member, tick, version, generation, state) -> {
			installed.add(member.x() + "," + member.z() + "@" + tick + "/" + version + "/" + generation);
			return true;
		}, (dimension, member) -> 7L, ledger);

		assertEquals(1, finished.size());
		assertEquals(2, finished.getFirst().installed());
		assertEquals(SERVER, ledger.ownership(OVERWORLD, WEST).owner(), "the unit is the real server's again");
		assertEquals(SERVER, ledger.ownership(OVERWORLD, EAST).owner());
		assertEquals(committed.ownership().generation() + 1, ledger.ownership(OVERWORLD, WEST).generation(),
			"the generation moves past the revoked one, so the owner's later results are refused");
		assertEquals(2, installed.size());
		assertEquals("1,2@8/7/" + committed.ownership().generation(), installed.getFirst(),
			"a member is installed at the tick past the compared boundary, at the fresh version and the revoked generation");
		assertEquals(0, recovery.pending());
	}

	@Test
	void aRecoveryThatInstalledNothingKeepsTheMessageForTheNextTail() {
		var committed = commitUnit();
		var selected = recovery.selected(shadow(stateForBothMembers()), committed.ownership().generation(), (owner, message) -> { })
			.orElseThrow();
		var versions = new ArrayList<Long>();

		recovery.tick((attempt, dimension, member, tick, version, generation, state) -> {
			versions.add(version);
			return false;
		}, (dimension, member) -> 5L, ledger);
		recovery.tick((attempt, dimension, member, tick, version, generation, state) -> {
			versions.add(version);
			return false;
		}, (dimension, member) -> 99L, ledger);

		assertEquals(List.of(5L, 5L, 5L, 5L), versions,
			"a version is chosen once per member and reused, so a retried tail does not move it again");
		assertEquals(selected.attemptId(), ATTEMPT);
	}

	@Test
	void clearingForgetsEveryPendingRecovery() {
		recovery.selected(shadow(stateForBothMembers()), 4L, (owner, message) -> { });

		recovery.clear();

		assertEquals(0, recovery.pending());
		assertTrue(recovery.tick((attempt, dimension, member, tick, version, generation, state) -> true,
			(dimension, member) -> 1L, ledger).isEmpty());
	}

	/** A shadow that kept both members' state at the boundary the recovery installs from. */
	private HandoverShadowVerification.Shadow shadow(Map<ChunkPos, byte[]> state) {
		var boundary = new HashMap<ChunkPos, HandoverPackets.Frontier>();
		boundary.put(WEST, new HandoverPackets.Frontier(7, 2));
		boundary.put(EAST, new HandoverPackets.Frontier(7, 2));
		return new HandoverShadowVerification.Shadow(ATTEMPT, UNIT, SERVER, CHILD, boundary, Map.of(), state, 100L);
	}

	private static Map<ChunkPos, byte[]> stateForBothMembers() {
		var state = new HashMap<ChunkPos, byte[]>();
		state.put(WEST, STATE);
		state.put(EAST, STATE);
		return state;
	}

	/** The unit the real server handed to the child, at the generation the recovery revokes. */
	private OwnershipLedger.Commit commitUnit() {
		var offer = ledger.offer(UNIT, SERVER, CHILD, 0).orElseThrow();
		var ready = new HashMap<ChunkPos, OwnershipLedger.Frontier>();
		ready.put(WEST, new OwnershipLedger.Frontier(2, 2));
		ready.put(EAST, new OwnershipLedger.Frontier(2, 2));
		var finalBoundary = new HashMap<ChunkPos, OwnershipLedger.Frontier>();
		finalBoundary.put(WEST, new OwnershipLedger.Frontier(7, 2));
		finalBoundary.put(EAST, new OwnershipLedger.Frontier(7, 2));
		var stopped = new OwnershipLedger.FinalState(Map.of(WEST, 6L, EAST, 6L),
			new OwnershipLedger.Boundary(finalBoundary), new UUID(0L, 5L));
		assertTrue(ledger.ready(offer, CHILD, new OwnershipLedger.Boundary(ready), 0));
		assertTrue(ledger.requestStop(offer, true, 0));
		assertTrue(ledger.sourceStopped(offer, SERVER, stopped, 1));
		var commit = ledger.destinationInstalled(offer, CHILD, stopped, 2).orElseThrow();
		assertFalse(commit.ownership().generation() == 0, "the commit names a real generation");
		return commit;
	}
}
