package gladiatorsarius.coworld.client.rejoin;

import gladiatorsarius.coworld.common.protocol.RejoinPackets;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CachedChunkAnswersTest {
	private static final Identifier OVERWORLD = Identifier.withDefaultNamespace("overworld");
	private static final ChunkPos CHUNK = new ChunkPos(4, -7);

	private final CachedChunkDigests digests = new CachedChunkDigests();
	private final CachedChunkAnswers answers = new CachedChunkAnswers(digests);

	@Test
	void aReusedChunkKeepsItsDigestBecauseTheCopyStands() {
		declareAndInstall();

		var summary = answers.accept(OVERWORLD, List.of(
			new RejoinPackets.Answer(CHUNK.x(), CHUNK.z(), RejoinPackets.Decision.REUSE)));

		assertEquals(new CachedChunkAnswers.Summary(1, 0, 0), summary);
		assertEquals(1, digests.declarable(OVERWORLD, List.of(CHUNK), 512).size(),
			"a reused chunk is still a copy this client can stand behind");
	}

	@Test
	void aReplacedChunkDropsItsDigestBecauseTheServerIsSendingTheChunk() {
		declareAndInstall();

		var summary = answers.accept(OVERWORLD, List.of(
			new RejoinPackets.Answer(CHUNK.x(), CHUNK.z(), RejoinPackets.Decision.REPLACEMENT)));

		assertEquals(new CachedChunkAnswers.Summary(0, 1, 0), summary);
		assertTrue(digests.declarable(OVERWORLD, List.of(CHUNK), 512).isEmpty(),
			"the full chunk is on its way, so the old digest describes a copy that is no longer the server's state");
	}

	@Test
	void aMissingChunkDropsItsDigestBecauseItTakesTheInitialSyncPath() {
		declareAndInstall();

		var summary = answers.accept(OVERWORLD, List.of(
			new RejoinPackets.Answer(CHUNK.x(), CHUNK.z(), RejoinPackets.Decision.MISSING)));

		assertEquals(new CachedChunkAnswers.Summary(0, 0, 1), summary);
		assertTrue(digests.declarable(OVERWORLD, List.of(CHUNK), 512).isEmpty());
	}

	@Test
	void oneMessageSettlesEveryChunkItNamesAndCountsThemVerdictByVerdict() {
		declareAndInstall();
		ChunkPos second = new ChunkPos(5, -7);
		ChunkPos third = new ChunkPos(6, -7);
		digests.received(OVERWORLD, second, digest(2));
		digests.installed(OVERWORLD, second);
		digests.received(OVERWORLD, third, digest(3));
		digests.installed(OVERWORLD, third);

		var summary = answers.accept(OVERWORLD, List.of(
			new RejoinPackets.Answer(CHUNK.x(), CHUNK.z(), RejoinPackets.Decision.REUSE),
			new RejoinPackets.Answer(second.x(), second.z(), RejoinPackets.Decision.REPLACEMENT),
			new RejoinPackets.Answer(third.x(), third.z(), RejoinPackets.Decision.REUSE)));

		assertEquals(new CachedChunkAnswers.Summary(2, 1, 0), summary);
		assertEquals(3, summary.settled());
		assertEquals(2, digests.declarable(OVERWORLD, List.of(CHUNK, second, third), 512).size(),
			"the replaced chunk is the only one that stops being declarable");
	}

	private void declareAndInstall() {
		digests.received(OVERWORLD, CHUNK, digest(1));
		digests.installed(OVERWORLD, CHUNK);
	}

	private static byte[] digest(int seed) {
		byte[] digest = new byte[RejoinPackets.HASH_BYTES];
		for (int index = 0; index < digest.length; index++) digest[index] = (byte) (seed * 31 + index);
		return digest;
	}

	@Test
	void aSummaryCountsAllThreeKindsTogether() {
		// One of each, so the total is the sum and not any two of them: a settled count that dropped one kind
		// would still agree with a summary that only ever had two non-zero.
		assertEquals(3, new CachedChunkAnswers.Summary(1, 1, 1).settled());
	}
	/**
	 * A declared chunk the server never answers is kept and lazy, not a lost declaration: docs/rejoin.md keeps a cached
	 * chunk outside the active area lazy and hash-checks it when the player approaches, so the client has to be able to
	 * say which chunks those are.
	 */
	@Test
	void aDeclaredChunkTheServerNeverAnswersIsKeptAndLazy() {
		declareAndInstall();
		answers.declared(new RejoinPackets.ChunkHashes(session(), OVERWORLD,
			List.of(new RejoinPackets.Entry(CHUNK.x(), CHUNK.z(), digest(1)))));

		assertEquals(1, answers.keptLazy(OVERWORLD), "nothing answered it, and this client still holds the copy");
	}

	@Test
	void anAnsweredChunkIsNoLongerKeptLazy() {
		declareAndInstall();
		answers.declared(new RejoinPackets.ChunkHashes(session(), OVERWORLD,
			List.of(new RejoinPackets.Entry(CHUNK.x(), CHUNK.z(), digest(1)))));

		answers.accept(OVERWORLD, List.of(
			new RejoinPackets.Answer(CHUNK.x(), CHUNK.z(), RejoinPackets.Decision.REUSE)));

		assertEquals(0, answers.keptLazy(OVERWORLD), "the server answered it, so it is settled rather than lazy");
	}

	@Test
	void aDeclaredChunkWhoseDigestWentIsNotKeptLazy() {
		declareAndInstall();
		answers.declared(new RejoinPackets.ChunkHashes(session(), OVERWORLD,
			List.of(new RejoinPackets.Entry(CHUNK.x(), CHUNK.z(), digest(1)))));
		digests.changed(OVERWORLD, CHUNK);

		assertEquals(0, answers.keptLazy(OVERWORLD),
			"a chunk whose digest went is not a copy this client can stand behind, so it is not kept");
	}

	private static java.util.UUID session() {
		return new java.util.UUID(0L, 1L);
	}

	/**
	 * A declaration belongs to the session that sent it. A waiting set that outlived its session would count chunks this
	 * connection never declared, and a chunk that is neither answered nor held would slip through the accounting on the
	 * strength of an earlier join's leftovers.
	 */
	@Test
	void aNewSessionsDeclarationStartsTheWaitingSetAgain() {
		var other = new ChunkPos(CHUNK.x() + 1, CHUNK.z());
		digests.received(OVERWORLD, CHUNK, digest(1));
		digests.installed(OVERWORLD, CHUNK);
		digests.received(OVERWORLD, other, digest(2));
		digests.installed(OVERWORLD, other);
		answers.declared(new RejoinPackets.ChunkHashes(new java.util.UUID(0L, 1L), OVERWORLD,
			List.of(new RejoinPackets.Entry(CHUNK.x(), CHUNK.z(), digest(1)),
				new RejoinPackets.Entry(other.x(), other.z(), digest(2)))));
		assertEquals(2, answers.keptLazy(OVERWORLD), "both chunks of the first session's declaration are waiting");

		answers.declared(new RejoinPackets.ChunkHashes(new java.util.UUID(0L, 2L), OVERWORLD,
			List.of(new RejoinPackets.Entry(other.x(), other.z(), digest(2)))));

		assertEquals(1, answers.keptLazy(OVERWORLD),
			"the new session declared one chunk, so the earlier session's unanswered chunk is not counted");
	}

	@Test
	void theMessagesOfOneSessionAddToTheSameWaitingSet() {
		var other = new ChunkPos(CHUNK.x() + 1, CHUNK.z());
		digests.received(OVERWORLD, CHUNK, digest(1));
		digests.installed(OVERWORLD, CHUNK);
		digests.received(OVERWORLD, other, digest(2));
		digests.installed(OVERWORLD, other);
		var session = new java.util.UUID(0L, 7L);

		answers.declared(new RejoinPackets.ChunkHashes(session, OVERWORLD,
			List.of(new RejoinPackets.Entry(CHUNK.x(), CHUNK.z(), digest(1)))));
		answers.declared(new RejoinPackets.ChunkHashes(session, OVERWORLD,
			List.of(new RejoinPackets.Entry(other.x(), other.z(), digest(2)))));

		assertEquals(2, answers.keptLazy(OVERWORLD),
			"a wide view distance sends one declaration as several messages, and they belong to one set");
	}

}
