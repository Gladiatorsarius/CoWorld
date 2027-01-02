package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.common.sync.WorldManifest;
import gladiatorsarius.coworld.common.sync.WorldManifestEntry;
import gladiatorsarius.coworld.common.sync.WorldRoot;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldTransferHandoffTest {
	private static final UUID SESSION = new UUID(0L, 21L);
	/** One second of allowance at the session's limit, which is what a bucket starts with. */
	private static final long LIMIT = 1_000_000L;

	private static byte[] revision(byte fill) {
		byte[] bytes = new byte[32];
		Arrays.fill(bytes, fill);
		return bytes;
	}

	private static WorldManifest manifest() throws Exception {
		byte[] data = "level".getBytes(StandardCharsets.UTF_8);
		return new WorldManifest(List.of(new WorldManifestEntry(WorldRoot.WORLD, "level.dat", data.length,
			MessageDigest.getInstance("SHA-256").digest(data))), List.of(), data.length);
	}

	@Test
	void anAnswerIsPaidFromTheSessionsLimitAndWhatItLeavesStaysAvailable() throws Exception {
		WorldTransferHandoff handoff = new WorldTransferHandoff();
		handoff.remember(SESSION, manifest(), revision((byte) 1), LIMIT);

		int paid = handoff.takeAnswerAllowance(SESSION, 4_096);
		assertEquals(4_096, paid, "an answer carries what the ceiling allows while the limit pays for it");
		handoff.returnUnspent(SESSION, paid - 1_000);

		int again = handoff.takeAnswerAllowance(SESSION, 4_096);
		assertTrue(again >= 1_000 && again <= 4_096, "what the answer did not carry is available again: " + again);
	}

	@Test
	void anAnswerIsLimitedToTheSessionsSecondOfAllowance() throws Exception {
		WorldTransferHandoff handoff = new WorldTransferHandoff();
		handoff.remember(SESSION, manifest(), revision((byte) 1), 64L);

		assertEquals(64, handoff.takeAnswerAllowance(SESSION, Integer.MAX_VALUE),
			"a limit below the ceiling is what an answer is paid, not the ceiling");
		assertTrue(handoff.takeAnswerAllowance(SESSION, Integer.MAX_VALUE) <= 16,
			"an answer that spends the second leaves nothing to spend until the bucket refills");
	}

	@Test
	void anAnswerIsCappedByTheCeilingAndNotByTheLimit() throws Exception {
		WorldTransferHandoff handoff = new WorldTransferHandoff();
		handoff.remember(SESSION, manifest(), revision((byte) 1), LIMIT);

		assertEquals(4_096, handoff.takeAnswerAllowance(SESSION, 4_096),
			"one answer may not read the whole save on the server thread");
	}

	@Test
	void aSessionWithNoManifestIsPaidNothing() {
		assertEquals(0, new WorldTransferHandoff().takeAnswerAllowance(SESSION, 4_096));
	}

	@Test
	void aSessionRemembersWhatItWasSent() throws Exception {
		WorldTransferHandoff handoff = new WorldTransferHandoff();
		WorldManifest manifest = manifest();

		handoff.remember(SESSION, manifest, revision((byte) 1), LIMIT);

		var held = handoff.answer(SESSION, revision((byte) 1));
		assertTrue(held.isPresent());
		assertSame(manifest, held.get().manifest());
		assertEquals(1, handoff.size());
	}

	@Test
	void anAnswerNamingAnotherRevisionIsNotAnswered() throws Exception {
		WorldTransferHandoff handoff = new WorldTransferHandoff();
		handoff.remember(SESSION, manifest(), revision((byte) 1), LIMIT);

		assertTrue(handoff.answer(SESSION, revision((byte) 2)).isEmpty(),
			"a client that moved revisions is answered with nothing, not with a world it no longer has");
	}

	@Test
	void aSessionThatWasNeverSentAManifestIsNotAnswered() throws Exception {
		WorldTransferHandoff handoff = new WorldTransferHandoff();

		assertTrue(handoff.answer(SESSION, revision((byte) 1)).isEmpty());
	}

	@Test
	void forgettingASessionStopsAnsweringIt() throws Exception {
		WorldTransferHandoff handoff = new WorldTransferHandoff();
		handoff.remember(SESSION, manifest(), revision((byte) 1), LIMIT);

		handoff.forget(SESSION);

		assertTrue(handoff.answer(SESSION, revision((byte) 1)).isEmpty());
		assertEquals(0, handoff.size());
	}

	@Test
	void aSecondAcceptReplacesWhatTheSessionHeld() throws Exception {
		WorldTransferHandoff handoff = new WorldTransferHandoff();
		WorldManifest first = manifest();
		WorldManifest second = manifest();
		handoff.remember(SESSION, first, revision((byte) 1), LIMIT);

		handoff.remember(SESSION, second, revision((byte) 2), LIMIT);

		assertSame(second, handoff.answer(SESSION, revision((byte) 2)).orElseThrow().manifest());
		assertTrue(handoff.answer(SESSION, revision((byte) 1)).isEmpty());
		assertEquals(1, handoff.size());
	}

	@Test
	void oneSessionIsAnsweredOncePerInterval() {
		// Answering a have-list reads and sends part of the save on the server thread, so a client that repeats its
		// answer in a burst is refused rather than served: the first answer passes, and so does one after the interval.
		WorldTransferHandoff handoff = new WorldTransferHandoff();

		assertTrue(handoff.allowAnswer(SESSION, 1_000L), "a session with no answer yet is answered");
		assertFalse(handoff.allowAnswer(SESSION, 1_000L + WorldTransferHandoff.MIN_ANSWER_INTERVAL_MILLIS - 1),
			"a second answer inside the interval is refused");
		assertTrue(handoff.allowAnswer(SESSION, 1_000L + WorldTransferHandoff.MIN_ANSWER_INTERVAL_MILLIS),
			"the interval is a floor, not a refusal of every later answer");
	}

	@Test
	void theIntervalIsPerSession() {
		WorldTransferHandoff handoff = new WorldTransferHandoff();
		UUID other = new UUID(0L, 22L);

		assertTrue(handoff.allowAnswer(SESSION, 1_000L));
		assertTrue(handoff.allowAnswer(other, 1_000L), "one session asking does not pace another");
	}

	@Test
	void forgettingASessionAlsoForgetsItsAnswerTime() {
		WorldTransferHandoff handoff = new WorldTransferHandoff();

		assertTrue(handoff.allowAnswer(SESSION, 1_000L));
		handoff.forget(SESSION);

		assertTrue(handoff.allowAnswer(SESSION, 1_000L), "a session that was forgotten starts over");
	}

	@Test
	void theRevisionIsHandedBackByValue() throws Exception {
		WorldTransferHandoff handoff = new WorldTransferHandoff();
		byte[] given = revision((byte) 3);
		handoff.remember(SESSION, manifest(), given, LIMIT);

		given[0] = 0;

		assertArrayEquals(revision((byte) 3), handoff.answer(SESSION, revision((byte) 3)).orElseThrow().revisionId(),
			"a caller's later change must not move the revision the session was told");
	}

	@Test
	void aNegativeReturnPutsNoAllowanceBack() throws Exception {
		WorldTransferHandoff handoff = new WorldTransferHandoff();
		handoff.remember(SESSION, manifest(), revision((byte) 1), 64L);
		assertEquals(64, handoff.takeAnswerAllowance(SESSION, Integer.MAX_VALUE));

		handoff.returnUnspent(SESSION, -1_000_000);

		assertTrue(handoff.takeAnswerAllowance(SESSION, Integer.MAX_VALUE) <= 16,
			"a negative return put allowance back that was never spent");
	}

	@Test
	void unspentBytesForASessionWithNoManifestAreDropped() {
		WorldTransferHandoff handoff = new WorldTransferHandoff();

		handoff.returnUnspent(SESSION, 1_000);
		handoff.returnUnspent(SESSION, 0);
		handoff.returnUnspent(SESSION, -1);
	}


	@Test
	void whatAnAnswerGivesBackIsAvailableOnTheVeryNextAnswer() throws Exception {
		WorldTransferHandoff handoff = new WorldTransferHandoff();
		handoff.remember(SESSION, manifest(), revision((byte) 1), 64L);
		assertEquals(64, handoff.takeAnswerAllowance(SESSION, Integer.MAX_VALUE));

		handoff.returnUnspent(SESSION, 64);

		assertTrue(handoff.takeAnswerAllowance(SESSION, Integer.MAX_VALUE) >= 32,
			"an answer that gave its allowance back did not get it back");
	}

}
