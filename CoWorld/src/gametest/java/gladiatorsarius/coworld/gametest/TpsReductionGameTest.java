package gladiatorsarius.coworld.gametest;

import java.util.Set;
import java.util.UUID;

import gladiatorsarius.coworld.common.config.CoWorldDefaults;
import gladiatorsarius.coworld.server.arbitration.SessionTpsWindows;
import gladiatorsarius.coworld.server.arbitration.TpsGuard;
import gladiatorsarius.coworld.server.handshake.SessionManager;
import gladiatorsarius.coworld.server.ownership.LiveClaimFacts;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/**
 * The TPS guard's reduction really shrinks what a session may claim next.
 *
 * <p>It is the whole server-side chain, not a piece of it: {@link SessionTpsWindows} measures how far a session's
 * completed sub-server tick advanced over its own window, {@link TpsGuard} turns a failed window into a reduction, the
 * reduction is applied to the accepted session the way the server tick applies it, and
 * {@link LiveClaimFacts#effective} is what the claim round reads. A window at the minimum rate must not reduce
 * anything, and a session reduced to zero must claim nothing.
 */
public final class TpsReductionGameTest {
	/** configs.md defaults: {@code min_subserver_tps} and {@code subserver_tps_window_ticks}. */
	private static final int MIN_TPS = CoWorldDefaults.MIN_SUBSERVER_TPS;
	private static final int WINDOW_TICKS = CoWorldDefaults.SUBSERVER_TPS_WINDOW_TICKS;
	private static final long FIVE_SECONDS = 5_000_000_000L;

	@GameTest(maxTicks = 20)
	public void aStalledSubServerLosesClaimReach(GameTestHelper helper) {
		var sessions = new SessionManager(4);
		var sessionId = sessions.acceptSession(8, 8);
		helper.assertTrue(sessionId != null, "the session was not accepted");
		var windows = new SessionTpsWindows(new TpsGuard(MIN_TPS, WINDOW_TICKS));

		// The session holds its lane but installs no completed tick at all over a whole window.
		var closed = close(windows, sessionId, 0L, 0L, 0L, FIVE_SECONDS, 0L);
		helper.assertTrue(closed.failed(), "a stalled sub-server must fail its window: " + closed);

		var session = sessions.session(sessionId);
		session.applyReduction(closed.reduction());
		var claimRadius = LiveClaimFacts.effective(sessions, CoWorldDefaults.REDSTONE_CLAIM_RADIUS_CHUNKS);
		helper.assertTrue(session.requestedRadius() < 8,
			"the accepted radius was not reduced: " + session.requestedRadius());
		helper.assertTrue(claimRadius.radiusOf(sessionId) == session.requestedRadius(),
			"the claim path does not read the reduced radius: " + claimRadius.radiusOf(sessionId)
				+ " against " + session.requestedRadius());
		helper.succeed();
	}

	@GameTest(maxTicks = 20)
	public void aSubServerThatKeepsUpKeepsItsReach(GameTestHelper helper) {
		var sessions = new SessionManager(4);
		var sessionId = sessions.acceptSession(8, 8);
		var windows = new SessionTpsWindows(new TpsGuard(MIN_TPS, WINDOW_TICKS));

		// A whole window of exactly the minimum rate: MIN_TPS completed ticks per second of window time.
		var advanced = (long) MIN_TPS * (WINDOW_TICKS / 20);
		var closed = close(windows, sessionId, 0L, 0L, 0L, FIVE_SECONDS, advanced);
		helper.assertTrue(!closed.failed(), "a sub-server at the minimum rate must not be reduced: " + closed);

		var session = sessions.session(sessionId);
		session.applyReduction(closed.reduction());
		helper.assertTrue(session.requestedRadius() == 8, "the radius moved without a failed window: "
			+ session.requestedRadius());
		helper.succeed();
	}

	@GameTest(maxTicks = 20)
	public void aSessionReducedToZeroClaimsNothing(GameTestHelper helper) {
		var sessions = new SessionManager(4);
		var sessionId = sessions.acceptSession(8, 2);
		var windows = new SessionTpsWindows(new TpsGuard(MIN_TPS, WINDOW_TICKS));
		var session = sessions.session(sessionId);
		// Windows that keep failing until the accepted radius is gone; each window runs on its own real time.
		for (int window = 0; window < 4 && session.requestedRadius() > 0; window++) {
			var closed = close(windows, sessionId, window * (long) WINDOW_TICKS, window * FIVE_SECONDS, 0L,
				(window + 1L) * FIVE_SECONDS, 0L);
			session.applyReduction(closed.reduction());
		}

		helper.assertTrue(session.requestedRadius() == 0,
			"the reduction did not reach zero: " + session.requestedRadius());
		var claimRadius = LiveClaimFacts.effective(sessions, CoWorldDefaults.REDSTONE_CLAIM_RADIUS_CHUNKS);
		helper.assertTrue(claimRadius.radiusOf(sessionId) == 0, "a reduced-to-zero session still has reach: "
			+ claimRadius.radiusOf(sessionId));
		helper.succeed();
	}

	/**
	 * One whole window for one session, the way the server tick drives it: the window opens on the first tick the
	 * session is seen and closes exactly {@code windowTicks} later, with the completed sub-server tick it advanced to.
	 */
	private static SessionTpsWindows.Window close(SessionTpsWindows windows, UUID sessionId, long openTick,
			long openNanos, long openCompleted, long closeNanos, long closeCompleted) {
		windows.tick(openTick, openNanos, Set.of(sessionId), id -> openCompleted);
		var closed = windows.tick(openTick + WINDOW_TICKS, closeNanos, Set.of(sessionId), id -> closeCompleted);
		if (closed.isEmpty()) throw new IllegalStateException("the window did not close");
		return closed.getFirst();
	}
}
