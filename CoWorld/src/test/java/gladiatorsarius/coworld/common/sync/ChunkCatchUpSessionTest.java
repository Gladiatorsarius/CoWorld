package gladiatorsarius.coworld.common.sync;

import java.util.UUID;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChunkCatchUpSessionTest {
	private static final UUID ATTEMPT = new UUID(0, 1);
	private static final Identifier WORLD = Identifier.withDefaultNamespace("overworld");
	private static final ChunkPos CHUNK = new ChunkPos(-1, 2);
	private static final ChunkCatchUp.Scope FIRST = new ChunkCatchUp.Scope(new UUID(0, 2), WORLD, CHUNK, 3);
	private static final ChunkCatchUp.Scope SECOND = new ChunkCatchUp.Scope(new UUID(0, 3), WORLD, CHUNK, 4);
	private static final ChunkCatchUp.Boundary SNAPSHOT = new ChunkCatchUp.Boundary(20, 4);
	private static final ChunkCatchUp.Boundary REPLACEMENT = new ChunkCatchUp.Boundary(40, 9);

	@Test
	void noReceiverExistsBeforeASnapshotIsInstalled() {
		var session = new ChunkCatchUpSession(ATTEMPT);

		assertEquals(ChunkCatchUpSession.State.AWAITING_SNAPSHOT, session.state());
		assertTrue(session.receiver().isEmpty());
		assertTrue(session.installed().isEmpty());
	}

	@Test
	void installingOpensAReceiverAtThatBoundary() {
		var session = new ChunkCatchUpSession(ATTEMPT);

		assertTrue(session.noteInstalled(FIRST, SNAPSHOT));
		assertEquals(ChunkCatchUpSession.State.INSTALLED, session.state());
		assertEquals(SNAPSHOT, session.installed().orElseThrow());
		assertEquals(SNAPSHOT, session.receiver().orElseThrow().applied());
	}

	@Test
	void aFirstInstallCannotBeRepeated() {
		var session = new ChunkCatchUpSession(ATTEMPT);
		assertTrue(session.noteInstalled(FIRST, SNAPSHOT));

		assertFalse(session.noteInstalled(FIRST, REPLACEMENT));
		assertEquals(SNAPSHOT, session.installed().orElseThrow());
	}

	@Test
	void aReplacementNeedsAFreshBaselineAndTheSameChunk() {
		var session = new ChunkCatchUpSession(ATTEMPT);
		assertTrue(session.noteInstalled(FIRST, SNAPSHOT));

		assertThrows(IllegalArgumentException.class, () -> session.noteReplacementInstalled(FIRST, REPLACEMENT));
		assertThrows(IllegalArgumentException.class, () -> session.noteReplacementInstalled(
			new ChunkCatchUp.Scope(new UUID(0, 4), WORLD, new ChunkPos(0, 0), 4), REPLACEMENT));
		assertEquals(SNAPSHOT, session.installed().orElseThrow());
	}

	@Test
	void aReplacementDropsTheOldReceiverAndOpensAFreshOne() {
		var session = new ChunkCatchUpSession(ATTEMPT);
		assertTrue(session.noteInstalled(FIRST, SNAPSHOT));
		var old = session.receiver().orElseThrow();
		assertEquals(ChunkDeltaReceiver.Kind.BUFFERED,
			old.offer(new ChunkCatchUp.Delta(FIRST, 5, new ChunkCatchUp.Boundary(22, 6)), 10).kind());
		assertEquals(1, old.retainedRecords());

		assertTrue(session.noteReplacementInstalled(SECOND, REPLACEMENT));
		var fresh = session.receiver().orElseThrow();
		assertNotSame(old, fresh);
		assertEquals(REPLACEMENT, fresh.applied());
		assertEquals(REPLACEMENT, session.installed().orElseThrow());
		assertEquals(0, fresh.retainedRecords());
	}

	@Test
	void aReplacementCannotBeInstalledBeforeTheFirstSnapshot() {
		var session = new ChunkCatchUpSession(ATTEMPT);
		assertFalse(session.noteReplacementInstalled(SECOND, REPLACEMENT));
		assertEquals(ChunkCatchUpSession.State.AWAITING_SNAPSHOT, session.state());
	}

	@Test
	void retiringClosesTheSession() {
		var session = new ChunkCatchUpSession(ATTEMPT);
		assertTrue(session.noteInstalled(FIRST, SNAPSHOT));

		assertTrue(session.retire());
		assertFalse(session.retire());
		assertEquals(ChunkCatchUpSession.State.RETIRED, session.state());
		assertTrue(session.receiver().isEmpty());
		assertTrue(session.installed().isEmpty());
		assertFalse(session.noteInstalled(FIRST, SNAPSHOT));
		assertFalse(session.noteReplacementInstalled(SECOND, REPLACEMENT));
	}

	@Test
	void snapshotBaselineDoesNotMoveWithAppliedDeltas() {
		var session = new ChunkCatchUpSession(ATTEMPT);
		assertTrue(session.noteInstalled(FIRST, SNAPSHOT));
		var receiver = session.receiver().orElseThrow();
		var next = receiver.offer(new ChunkCatchUp.Delta(FIRST, 4, new ChunkCatchUp.Boundary(21, 5)), 10);

		assertTrue(receiver.noteApplied(next.receipt()));
		assertEquals(new ChunkCatchUp.Boundary(21, 5), receiver.applied());
		assertEquals(SNAPSHOT, session.installed().orElseThrow());
	}

	@Test
	void callerConfirmedRecoveryMayUseAnEarlierBoundary() {
		var session = new ChunkCatchUpSession(ATTEMPT);
		assertTrue(session.noteInstalled(FIRST, SNAPSHOT));
		var confirmed = new ChunkCatchUp.Boundary(19, 3);

		assertTrue(session.noteReplacementInstalled(SECOND, confirmed));
		assertEquals(confirmed, session.installed().orElseThrow());
		assertEquals(confirmed, session.receiver().orElseThrow().applied());
	}

	@Test
	void theAttemptIdentifiesTheSession() {
		var session = new ChunkCatchUpSession(ATTEMPT);
		assertEquals(ATTEMPT, session.attempt());
		assertThrows(NullPointerException.class, () -> new ChunkCatchUpSession(null));
	}

	@Test
	void installArgumentsAreRequired() {
		var session = new ChunkCatchUpSession(ATTEMPT);
		assertThrows(NullPointerException.class, () -> session.noteInstalled(null, SNAPSHOT));
		assertThrows(NullPointerException.class, () -> session.noteInstalled(FIRST, null));
	}
}
