package gladiatorsarius.coworld.server.subserver;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Which refused installs end the attempt they belong to.
 *
 * <p>A refusal that leaves the unit uninstallable at this child ends it at once; a refusal that a later attempt can
 * clear must not, because the unit then stays offerable and the handover waits on exactly that second attempt. The
 * distinction is what a client game test caught: an unverified write was treated as terminal, the attempt ended, the
 * unit was never offered again, and the final marker the test waits for never arrived.
 */
class SubServerInstallRefusalScopeTest {
	@Test
	void aSnapshotThisChildCanNeverInstallEndsTheAttempt() {
		assertTrue(SubServerAgent.terminalRefusal(SubServerSnapshotInstall.Outcome.REFUSED_NOT_A_PLAIN_CHUNK));
		assertTrue(SubServerAgent.terminalRefusal(SubServerSnapshotInstall.Outcome.REFUSED_MALFORMED));
	}

	@Test
	void aStateTheAdapterCannotDescribeEndsTheAttempt() {
		assertTrue(SubServerAgent.terminalRefusal(SubServerSnapshotInstall.Outcome.REFUSED_UNREADABLE_STATE),
			"the mapping is a property of the adapter and the state, so a later attempt at another state meets it again");
	}

	@Test
	void aWriteThatCouldNotBeVerifiedDoesNotEndTheAttempt() {
		assertFalse(SubServerAgent.terminalRefusal(SubServerSnapshotInstall.Outcome.REFUSED_UNVERIFIED),
			"the chunk is dropped, but the unit has to stay offerable: a later state can install");
		assertFalse(SubServerAgent.terminalRefusal(SubServerSnapshotInstall.Outcome.FAILED));
	}

	@Test
	void anIdentityTheLevelKnowsButCannotFindDoesNotEndTheAttempt() {
		assertFalse(SubServerAgent.terminalRefusal(SubServerSnapshotInstall.Outcome.REFUSED_IDENTITY_UNREACHABLE),
			"the manager registers a move on a later tick, so a later attempt can relocate the copy; nothing was"
				+ " duplicated, because the level's own identity guard refused the second copy");
	}

	@Test
	void anOrdinaryRefusalDoesNotEndTheAttempt() {
		assertFalse(SubServerAgent.terminalRefusal(SubServerSnapshotInstall.Outcome.REFUSED_NOT_OWNED));
		assertFalse(SubServerAgent.terminalRefusal(SubServerSnapshotInstall.Outcome.REFUSED_SUPERSEDED));
		assertFalse(SubServerAgent.terminalRefusal(SubServerSnapshotInstall.Outcome.REFUSED_NOT_PAUSED));
		assertFalse(SubServerAgent.terminalRefusal(SubServerSnapshotInstall.Outcome.REFUSED_NOT_ONE_SLOT));
		assertFalse(SubServerAgent.terminalRefusal(SubServerSnapshotInstall.Outcome.REFUSED_UNSUPPORTED_PAIR));
	}

	@Test
	void anAnswerThatIsNotARefusalEndsNothing() {
		assertFalse(SubServerAgent.terminalRefusal(SubServerSnapshotInstall.Outcome.INSTALLED));
		assertFalse(SubServerAgent.terminalRefusal(SubServerSnapshotInstall.Outcome.PENDING_VERIFICATION));
	}
}
