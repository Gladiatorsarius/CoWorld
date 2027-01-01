package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.logcapture.CapturedLog;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Proves a lift tells the child to stop exactly when it still has to.
 *
 * <p>The case worth pinning is the replay: a frozen client can send back the transfer it was given, which installs and
 * lifts the freeze with no child having handed anything back. Skipping the release because the reason says returned
 * would then leave the child publishing a player this server has taken home, and two authorities over one inventory is
 * the failure the whole handover exists to avoid.
 */
class PlayerReleaseOnLiftTest {
	private static final UUID PLAYER = new UUID(0, 31);

	/** An ask record a test drives: what was asked, and what has been forgotten. */
	private static final class Asked implements PlayerReleaseOnLift.Asked {
		private final boolean asked;
		private final List<UUID> forgotten = new ArrayList<>();

		private Asked(boolean asked) {
			this.asked = asked;
		}

		@Override
		public boolean released(UUID playerId, UUID sessionId) {
			return asked;
		}

		@Override
		public void forget(UUID playerId) {
			forgotten.add(playerId);
		}
	}
	private static final UUID SESSION = new UUID(0, 32);
	private static final UUID OTHER_SESSION = new UUID(0, 33);

	@Test
	void aReleaseThatCannotBeSentIsReportedAndTheLiftStillHappens() {
		var asked = new Asked(false);
		var releases = new PlayerReleaseOnLift((playerId, sessionId) -> {
			throw new IllegalStateException("the link is gone");
		}, asked);
		CoWorldLog.configure("debug");
		try (var capture = CapturedLog.attach("CoWorldServer")) {
			assertFalse(releases.lifted(PLAYER, SESSION, PlayerFreeze.Reason.CHILD_GONE));
			assertEquals(1, capture.lines().size(), "one line about the failed release: " + capture.lines());
			assertTrue(capture.lines().getFirst().message().contains("release did not reach the child"));
			assertTrue(capture.lines().getFirst().message().contains("the link is gone"));
		} finally {
			CoWorldLog.configure("normal");
		}
		assertTrue(asked.forgotten.contains(PLAYER), "the ask outlived the freeze it belonged to");
	}

	@Test
	void aReplayedReturnStillAsksTheChildToStop() {
		var sent = new ArrayList<UUID>();
		var asked = new Asked(false);
		var releases = new PlayerReleaseOnLift((playerId, sessionId) -> sent.add(sessionId), asked);

		assertTrue(releases.lifted(PLAYER, SESSION, PlayerFreeze.Reason.RETURNED),
			"a returned state nobody asked for sent no release");
		assertEquals(List.of(SESSION), sent);
		assertEquals(List.of(PLAYER), asked.forgotten, "the ask outlived the freeze it belonged to");
	}

	@Test
	void aHandBackAlreadyAskedForIsNotAskedAgain() {
		var sent = new ArrayList<UUID>();
		var asked = new Asked(true);
		var releases = new PlayerReleaseOnLift((playerId, sessionId) -> sent.add(sessionId), asked);

		assertFalse(releases.lifted(PLAYER, SESSION, PlayerFreeze.Reason.RETURNED),
			"a hand-back that was already asked for was asked again");
		assertTrue(sent.isEmpty(), "a child that had already stopped was told to stop again");
		assertEquals(List.of(PLAYER), asked.forgotten, "the ask outlived the freeze it belonged to");
	}

	@Test
	void everyOtherEndAsksTheChildToStop() {
		for (PlayerFreeze.Reason reason : List.of(PlayerFreeze.Reason.CHILD_GONE, PlayerFreeze.Reason.TIMEOUT,
				PlayerFreeze.Reason.DISCONNECTED, PlayerFreeze.Reason.DIED, PlayerFreeze.Reason.RECLAIMED)) {
			var sent = new ArrayList<UUID>();
			var releases = new PlayerReleaseOnLift((playerId, sessionId) -> sent.add(sessionId), new Asked(true));

			assertTrue(releases.lifted(PLAYER, OTHER_SESSION, reason), "no release was sent for " + reason);
		}
	}

	@Test
	void aReleaseThatCannotBeSentIsNotFatal() {
		var releases = new PlayerReleaseOnLift((playerId, sessionId) -> {
			throw new IllegalStateException("connection closed");
		}, new Asked(false));

		assertFalse(releases.lifted(PLAYER, SESSION, PlayerFreeze.Reason.DISCONNECTED),
			"a release that threw was reported as sent");
	}
}
