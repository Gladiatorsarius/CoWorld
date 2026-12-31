package gladiatorsarius.coworld.server.disconnect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;

import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

class ReclaimRetriesTest {
	private static final Identifier OVERWORLD = Identifier.withDefaultNamespace("overworld");
	private static final ChunkPos WEST = new ChunkPos(-1, 3);
	private static final OwnershipLedger.SubServer ALICE = new OwnershipLedger.SubServer(new UUID(0, 1));
	private static final OwnershipLedger.SubServer BOB = new OwnershipLedger.SubServer(new UUID(0, 2));

	private final ReclaimRetries retries = new ReclaimRetries();

	@Test
	void aReclaimThatKeptNothingIsNotRetried() {
		retries.retry(reclaimed(ALICE, List.of(), List.of()));

		assertEquals(0, retries.pending());
		assertTrue(retries.tick(session -> reclaimed(session, List.of(), List.of())).isEmpty());
	}

	@Test
	void aFencedMemberIsRetriedAndTheSessionFinishesOnceNothingIsKept() {
		retries.retry(reclaimed(ALICE, List.of(), List.of(WEST)));

		var finished = retries.tick(session -> reclaimed(session, List.of(WEST), List.of()));

		assertEquals(1, finished.size());
		assertEquals(ALICE, finished.getFirst().session());
		assertEquals(2, finished.getFirst().attempts(), "the report's own attempt counts, the retry is the second");
		assertEquals(1, finished.getFirst().reclaimed().reclaimed().size());
		assertEquals(0, retries.pending());
	}

	@Test
	void aMemberStillFencedKeepsTheSessionPending() {
		retries.retry(reclaimed(ALICE, List.of(), List.of(WEST)));

		var finished = retries.tick(session -> reclaimed(session, List.of(), List.of(WEST)));

		assertTrue(finished.isEmpty(), "a member a live attempt still fences is not a finished reclaim");
		assertEquals(1, retries.pending());
		assertEquals(2, retries.waiting().getFirst().attempts());
	}

	@Test
	void aSecondReportForTheSameSessionDoesNotRestartItsAttemptCount() {
		retries.retry(reclaimed(ALICE, List.of(), List.of(WEST)));
		retries.retry(reclaimed(ALICE, List.of(), List.of(WEST)));

		retries.tick(session -> reclaimed(session, List.of(), List.of(WEST)));

		assertEquals(1, retries.pending());
		assertEquals(2, retries.waiting().getFirst().attempts());
	}

	@Test
	void aSessionThisClassWasNeverToldAboutIsNotRetried() {
		retries.retry(reclaimed(ALICE, List.of(), List.of(WEST)));
		retries.tick(session -> reclaimed(session, List.of(), List.of()));
		var asked = new java.util.ArrayList<OwnershipLedger.SubServer>();

		retries.tick(session -> {
			asked.add(session);
			return reclaimed(session, List.of(), List.of());
		});

		assertTrue(asked.isEmpty(), "only a session whose reclaim kept a member is retried");
	}

	@Test
	void clearingForgetsEveryPendingSession() {
		retries.retry(reclaimed(ALICE, List.of(), List.of(WEST)));
		retries.retry(reclaimed(BOB, List.of(), List.of(WEST)));

		retries.clear();

		assertEquals(0, retries.pending());
		assertTrue(retries.tick(session -> reclaimed(session, List.of(), List.of())).isEmpty());
	}

	@Test
	void aFinishedRetryThatStillKeepsAMemberIsRefused() {
		assertThrows(IllegalArgumentException.class,
			() -> new ReclaimRetries.Finished(ALICE, reclaimed(ALICE, List.of(), List.of(WEST)), 2));
	}

	private static OwnershipLedger.Reclaimed reclaimed(OwnershipLedger.SubServer gone,
			List<ChunkPos> reclaimed, List<ChunkPos> kept) {
		return new OwnershipLedger.Reclaimed(gone, members(reclaimed), members(kept));
	}

	private static List<OwnershipLedger.ReclaimedMember> members(List<ChunkPos> positions) {
		return positions.stream().map(position -> new OwnershipLedger.ReclaimedMember(OVERWORLD, position, 2)).toList();
	}
}
