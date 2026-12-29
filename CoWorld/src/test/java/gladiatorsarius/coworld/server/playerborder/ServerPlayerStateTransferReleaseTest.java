package gladiatorsarius.coworld.server.playerborder;

import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Proves the release record says what this server asked, and only for as long as the ask belongs to a freeze.
 *
 * <p>Nothing here sends: the player lookup finds nobody, which is what a disconnected player looks like, and the record
 * is what the lift reads. The forgetting matters as much as the asking - a record left behind by one freeze lets a
 * later replayed return for the same session skip the release, and two authorities over one inventory is the failure
 * the handover exists to avoid.
 */
class ServerPlayerStateTransferReleaseTest {
	private static final UUID PLAYER = new UUID(0, 41);
	private static final UUID SESSION = new UUID(0, 42);
	private static final UUID OTHER_SESSION = new UUID(0, 43);

	private final ServerPlayerStateTransfer transfers = new ServerPlayerStateTransfer(playerId -> Optional.empty(),
		() -> 7L);

	@Test
	void aReleaseIsRememberedForTheSessionItNames() {
		assertFalse(transfers.released(PLAYER, SESSION), "a release nobody sent was remembered");

		transfers.release(PLAYER, SESSION);

		assertTrue(transfers.released(PLAYER, SESSION), "the release was not remembered");
		assertFalse(transfers.released(PLAYER, OTHER_SESSION), "a release for one session answered for another");
	}

	@Test
	void forgettingAReleaseStartsAgain() {
		transfers.release(PLAYER, SESSION);

		transfers.forgetRelease(PLAYER);

		assertFalse(transfers.released(PLAYER, SESSION), "a forgotten release was still remembered");
	}

	@Test
	void forgettingEverythingDropsTheReleaseToo() {
		transfers.release(PLAYER, SESSION);

		transfers.forget(PLAYER);

		assertFalse(transfers.released(PLAYER, SESSION), "a forgotten player's release was still remembered");
	}
}
