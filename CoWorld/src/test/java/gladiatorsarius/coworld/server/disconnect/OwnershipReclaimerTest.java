package gladiatorsarius.coworld.server.disconnect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

class OwnershipReclaimerTest {
	private static final Identifier OVERWORLD = Identifier.withDefaultNamespace("overworld");
	private static final Identifier NETHER = Identifier.withDefaultNamespace("the_nether");
	private static final ChunkPos WEST = new ChunkPos(-1, 3);
	private static final ChunkPos EAST = new ChunkPos(0, 3);
	private static final OwnershipLedger.SubServer ALICE = new OwnershipLedger.SubServer(new UUID(0, 1));
	private static final OwnershipLedger.SubServer BOB = new OwnershipLedger.SubServer(new UUID(0, 2));

	private final OwnershipReclaimer backs = new OwnershipReclaimer(20);

	@Test
	void nothingIsReturnedBeforeTheGraceIsOver() {
		backs.begin(ALICE, 100);

		assertTrue(backs.tick(119, session -> Map.of(OVERWORLD, List.of(WEST))).isEmpty());
		assertEquals(HandBackTracker.Phase.GRACE, backs.phase(ALICE.sessionId()));
	}

	@Test
	void theChunksTheSessionStillOwnsAreReturnedOnceTheGraceIsOver() {
		backs.begin(ALICE, 100);

		var returned = backs.tick(120, session -> Map.of(OVERWORLD, List.of(WEST, EAST), NETHER, List.of(WEST)));

		assertEquals(1, returned.size());
		assertEquals(ALICE, returned.getFirst().session());
		assertEquals(Set.of(new TransferUnit(OVERWORLD, Set.of(WEST)), new TransferUnit(OVERWORLD, Set.of(EAST)),
			new TransferUnit(NETHER, Set.of(WEST))), returned.getFirst().units());
		assertFalse(returned.getFirst().ownsNothing());
		assertEquals(HandBackTracker.Phase.RETURNING, backs.phase(ALICE.sessionId()));
	}

	@Test
	void aSessionThatOwnsNothingIsCompleteAsSoonAsTheGraceIsOver() {
		backs.begin(ALICE, 100);

		var returned = backs.tick(120, session -> Map.of());

		assertEquals(1, returned.size());
		assertTrue(returned.getFirst().ownsNothing());
		assertEquals(HandBackTracker.Phase.COMPLETE, backs.phase(ALICE.sessionId()));
	}

	@Test
	void aRepeatedDisconnectSignalDoesNotRestartTheGrace() {
		backs.begin(ALICE, 100);
		backs.begin(ALICE, 118);

		assertEquals(1, backs.tick(120, session -> Map.of(OVERWORLD, List.of(WEST))).size());
	}

	@Test
	void onlyTheSessionThatDisconnectedIsAged() {
		backs.begin(ALICE, 100);

		var returned = backs.tick(120, session -> Map.of(OVERWORLD, List.of(WEST)));

		assertEquals(ALICE, returned.getFirst().session());
		assertFalse(backs.tracked(BOB.sessionId()));
		assertNull(backs.phase(BOB.sessionId()));
	}

	@Test
	void aReturnedSessionIsAskedAgainUntilItIsEnded() {
		backs.begin(ALICE, 100);

		assertEquals(1, backs.tick(120, session -> Map.of(OVERWORLD, List.of(WEST))).size());
		assertEquals(1, backs.tick(121, session -> Map.of()).size(), "nothing was returned yet, so it is asked again");

		backs.end(ALICE);

		assertFalse(backs.tracked(ALICE.sessionId()));
		assertTrue(backs.tick(122, session -> Map.of()).isEmpty());
		assertEquals(0, backs.trackedSessions());
	}

	@Test
	void clearingForgetsEveryTrackedSession() {
		backs.begin(ALICE, 100);
		backs.begin(BOB, 100);

		backs.clear();

		assertEquals(0, backs.trackedSessions());
		assertTrue(backs.tick(120, session -> Map.of(OVERWORLD, List.of(WEST))).isEmpty());
	}
}
