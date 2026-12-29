package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.common.protocol.PlayerRelease;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ChildPlayerReleaseTest {
	private static final UUID SESSION = new UUID(0, 41);
	private static final UUID OTHER_SESSION = new UUID(0, 42);
	private static final UUID PLAYER = new UUID(0, 43);
	private static final UUID OTHER_PLAYER = new UUID(0, 44);

	@Test
	void aReleaseForThisChildsOwnPlayerReleases() {
		assertEquals(ChildPlayerRelease.Verdict.RELEASE,
			ChildPlayerRelease.decide(Optional.of(SESSION), Optional.of(PLAYER), new PlayerRelease(SESSION, PLAYER)));
	}

	@Test
	void aReleaseForAnotherSessionIsIgnored() {
		assertEquals(ChildPlayerRelease.Verdict.IGNORE_OTHER_SESSION,
			ChildPlayerRelease.decide(Optional.of(SESSION), Optional.of(PLAYER),
				new PlayerRelease(OTHER_SESSION, PLAYER)));
	}

	@Test
	void aReleaseForAnotherPlayerIsIgnored() {
		assertEquals(ChildPlayerRelease.Verdict.IGNORE_OTHER_PLAYER,
			ChildPlayerRelease.decide(Optional.of(SESSION), Optional.of(PLAYER),
				new PlayerRelease(SESSION, OTHER_PLAYER)));
	}

	@Test
	void aChildSimulatingNobodyHasNothingToRelease() {
		assertEquals(ChildPlayerRelease.Verdict.NOTHING_SIMULATED,
			ChildPlayerRelease.decide(Optional.empty(), Optional.empty(), new PlayerRelease(SESSION, PLAYER)));
	}

	@Test
	void aChildWhoseSessionMovedOnDoesNotReleaseTheNewOnesPlayer() {
		// The old session's release must not stop the player this child simulates for its current session.
		assertEquals(ChildPlayerRelease.Verdict.IGNORE_OTHER_SESSION,
			ChildPlayerRelease.decide(Optional.of(OTHER_SESSION), Optional.of(PLAYER),
				new PlayerRelease(SESSION, PLAYER)));
	}
}
