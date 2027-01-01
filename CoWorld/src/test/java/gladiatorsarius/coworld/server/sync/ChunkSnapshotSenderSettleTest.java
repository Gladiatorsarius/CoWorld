package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.common.hash.CanonicalChunkHasher;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.syncorder.BackgroundSyncQueue;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The digest-settle machinery: the digest the sender remembers for each snapshot it streamed, and the declaration it
 * settles from that digest without taking a capture.
 *
 * <p>A full settle - the declaration reaching a real {@link gladiatorsarius.coworld.server.rejoin.RejoinHashExchange}
 * and its answer going out to a player - needs a live level and a session table, so it carries no unit test here. These
 * cover what the sender itself does with plain objects: which digest it keeps, for which session, for how long, and
 * that settling takes no capture.
 */
class ChunkSnapshotSenderSettleTest {
	private static final Identifier DIMENSION = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final Identifier NETHER = Identifier.fromNamespaceAndPath("minecraft", "the_nether");
	private static final UUID SESSION = new UUID(0L, 201L);
	private static final UUID OTHER_SESSION = new UUID(0L, 202L);
	private static final ChunkPos OWNED = new ChunkPos(1, 1);
	private static final ChunkPos VIEWED = new ChunkPos(9, 9);
	private static final BackgroundSyncQueue.PlayerSample SAMPLE =
		new BackgroundSyncQueue.PlayerSample(10L, DIMENSION, 0.0, 0.0, false);

	/** The bound the sender keeps per session, so a test can stream one digest past it. */
	private static final int REMEMBERED_DIGESTS = 8192;

	/** A clock that moves on with every read, so the next send is never refused the tick's capture. */
	private static final class Clock implements ServerChunkBoundaries.Ticks {
		private long tick = 10L;

		@Override
		public long completedTick() {
			return tick++;
		}
	}

	/**
	 * Records every declaration the sender settles. A null digest is refused rather than recorded, so a declaration
	 * settled for a chunk this server never streamed shows as a failure and not as an empty digest.
	 */
	private static final class Declarations implements ChunkSnapshotSender.Hashes {
		private final List<UUID> sessions = new ArrayList<>();
		private final List<ChunkHashComparer.ChunkKey> chunks = new ArrayList<>();
		private final List<byte[]> digests = new ArrayList<>();
		private final List<byte[]> canonicals = new ArrayList<>();
		private final List<UUID> comparedSessions = new ArrayList<>();
		private final List<ChunkHashComparer.ChunkKey> comparedChunks = new ArrayList<>();
		private final boolean verdict;

		private Declarations(boolean verdict) {
			this.verdict = verdict;
		}

		@Override
		public boolean reuse(UUID session, ChunkHashComparer.ChunkKey chunk, byte[] canonical) {
			// The send path asks this too, and it must never confirm a capture here: these tests are about what the
			// sender does with a declaration, so a capture handed over for comparison is recorded and answered false.
			comparedSessions.add(session);
			comparedChunks.add(chunk);
			canonicals.add(Objects.requireNonNull(canonical, "canonical").clone());
			pending.remove(chunk.position());
			return false;
		}

		@Override
		public boolean reuseDigest(UUID session, ChunkHashComparer.ChunkKey chunk, byte[] digest) {
			sessions.add(session);
			chunks.add(chunk);
			digests.add(Objects.requireNonNull(digest, "digest").clone());
			pending.remove(chunk.position());
			return verdict;
		}

		/** How many declarations were answered from a capture taken for them. */
		private int compared() {
			return canonicals.size();
		}

		/** The chunks this session declared and nothing has settled yet, as the exchange holds them. */
		private final List<ChunkPos> pending = new ArrayList<>();

		private void declare(ChunkPos... positions) {
			pending.addAll(List.of(positions));
		}

		@Override
		public java.util.List<ChunkPos> declared(UUID session, Identifier dimension) {
			return DIMENSION.equals(dimension) ? List.copyOf(pending) : List.of();
		}

		private int settled() {
			return digests.size();
		}
	}

	/** The same chunks as one square, in a collection the sender can hold on to. */
	private static List<ChunkPos> square(int count) {
		var positions = new ArrayList<ChunkPos>(count);
		for (int index = 0; index < count; index++) {
			positions.add(new ChunkPos(index % 128, index / 128));
		}
		return positions;
	}

	private static ChunkSnapshotSender sender(ChunkSnapshotSender.Hashes hashes, ChunkSnapshotSender.Captures captures) {
		return new ChunkSnapshotSender(chunk -> Optional.of(new ChunkSnapshotSender.Boundary(10L, 3L, 0L)),
			captures, new ServerCaptureBudget(), new Clock(), hashes);
	}

	private static ChunkSnapshotSender sender(ChunkSnapshotSender.Hashes hashes) {
		return sender(hashes, (chunk, at) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{1, 2, 3}));
	}

	@Test
	void aDeclarationsVerdictDefaultsToNotReusing() {
		ChunkSnapshotSender.Hashes capturesOnly = (session, chunk, canonical) -> false;

		assertFalse(capturesOnly.reuseDigest(SESSION, new ChunkHashComparer.ChunkKey(DIMENSION, OWNED),
			new byte[]{1, 2, 3}), "an implementation that only compares captures cannot confirm a declaration");
		assertFalse(ChunkSnapshotSender.Hashes.NEVER.reuseDigest(SESSION,
			new ChunkHashComparer.ChunkKey(DIMENSION, OWNED), new byte[]{1, 2, 3}),
			"the never-reusing sender confirms nothing from a digest either");
	}

	/**
	 * A declaration is the client saying what it kept, and a chunk this session was never streamed is the case that used
	 * to produce nothing at all: no comparison, no line, no answer, and a client that waited out its whole window (run
	 * 53091391774: `declared=31 kept=31` and 27 answers). The capture taken here is the answer, and it is one capture per
	 * declared chunk rather than a capture per declaration of the same chunk.
	 */
	@Test
	void aChunkThisSessionWasNeverStreamedIsSettledFromACapture() {
		var declarations = new Declarations(true);
		var captures = new int[1];
		var sender = sender(declarations, (chunk, at) -> {
			captures[0]++;
			return ChunkSnapshotSender.Captures.Captured.of(new byte[]{9, 9});
		});

		assertTrue(sender.settle(SESSION, DIMENSION, VIEWED),
			"a declared chunk the plan has not reached is answered from a capture, not left to the plan");

		assertEquals(1, captures[0], "one capture was taken for the declared chunk");
		assertEquals(1, declarations.compared(), "the capture was compared against what the client declared");
		assertEquals(SESSION, declarations.comparedSessions.getFirst());
		assertEquals(new ChunkHashComparer.ChunkKey(DIMENSION, VIEWED), declarations.comparedChunks.getFirst());
		assertArrayEquals(new byte[]{9, 9}, declarations.canonicals.getFirst());
		assertEquals(0, declarations.settled(), "the capture path is not the digest path");
	}

	@Test
	void aSecondDeclarationOfTheSameUnstreamedChunkSettlesFromTheCaptureItRemembered() {
		var declarations = new Declarations(true);
		var captures = new int[1];
		var sender = sender(declarations, (chunk, at) -> {
			captures[0]++;
			return ChunkSnapshotSender.Captures.Captured.of(new byte[]{9, 9});
		});

		assertTrue(sender.settle(SESSION, DIMENSION, VIEWED));
		assertTrue(sender.settle(SESSION, DIMENSION, VIEWED));

		assertEquals(1, captures[0], "the second declaration is settled from the capture the first one remembered");
		assertEquals(1, declarations.settled(), "the second is settled from a digest, not a second capture");
	}

	@Test
	void aDeclarationWhoseCaptureDeclinesIsLeftToThePlanAndSaysWhy() {
		var budget = new ServerCaptureBudget();
		var declarations = new Declarations(true);
		var sender = new ChunkSnapshotSender(chunk -> Optional.of(new ChunkSnapshotSender.Boundary(10L, 3L, 0L)),
			(chunk, at) -> ChunkSnapshotSender.Captures.Captured.declined(false, "not loaded"), budget, new Clock(), declarations);
		gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");

		try (var capture = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldServer")) {
			assertFalse(sender.settle(SESSION, DIMENSION, VIEWED),
				"a chunk this server cannot capture waits for the plan, which is the residue the line names");

			assertEquals(0, declarations.compared(), "nothing was compared, so the client is told nothing");
			assertEquals(1, capture.lines().size(), "one line names the chunk and why: " + capture.lines());
			var message = capture.lines().getFirst().message();
			assertTrue(message.startsWith("[rejoin] declaration unanswered"), message);
			assertTrue(message.contains("reason=not-captured"), message);
			assertFalse(budget.spent(10L), "an attempt that read nothing gives the tick's capture back");
		} finally {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("normal");
		}
	}

	@Test
	void aDeclarationWhoseCaptureIsBudgetedOutIsLeftToThePlanAndSaysWhy() {
		var budget = new ServerCaptureBudget();
		var declarations = new Declarations(true);
		var sender = new ChunkSnapshotSender(chunk -> Optional.of(new ChunkSnapshotSender.Boundary(10L, 3L, 0L)),
			(chunk, at) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{1}), budget, new Clock(), declarations);
		budget.tryTake(10L);
		gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");

		try (var capture = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldServer")) {
			assertFalse(sender.settle(SESSION, DIMENSION, VIEWED),
				"the tick's capture is spent, so the declaration waits for the plan");

			assertEquals(0, declarations.compared());
			assertEquals(1, capture.lines().size(), "one line names the chunk and why: " + capture.lines());
			assertTrue(capture.lines().getFirst().message().contains("reason=budget"),
				capture.lines().toString());
		} finally {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("normal");
		}
	}

	@Test
	void aStreamedChunkIsSettledFromTheDigestOfWhatWasSent() {
		var declarations = new Declarations(true);
		var sender = sender(declarations, (chunk, at) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{5, 6, 7}));
		var snapshot = sender.next(SESSION, null, SAMPLE, List.of(OWNED), List.of(), Map.of()).orElseThrow();

		sender.settle(SESSION, DIMENSION, OWNED);

		assertEquals(1, declarations.settled(), "the chunk this session was streamed is settled from its digest");
		assertEquals(SESSION, declarations.sessions.getFirst());
		assertEquals(new ChunkHashComparer.ChunkKey(DIMENSION, OWNED), declarations.chunks.getFirst());
		assertArrayEquals(CanonicalChunkHasher.hash(snapshot.canonical()), declarations.digests.getFirst(),
			"the declaration is compared against the digest of the bytes that went out, not the bytes themselves");
	}

	@Test
	void eachSessionIsSettledFromItsOwnDigest() {
		var declarations = new Declarations(true);
		var streamedBytes = new int[]{0};
		var sender = sender(declarations, (chunk, at) -> ChunkSnapshotSender.Captures.Captured.of(
			new byte[]{(byte) ++streamedBytes[0]}));
		var mine = sender.next(SESSION, null, SAMPLE, List.of(OWNED), List.of(), Map.of()).orElseThrow();
		var theirs = sender.next(OTHER_SESSION, null, SAMPLE, List.of(OWNED), List.of(), Map.of()).orElseThrow();

		sender.settle(SESSION, DIMENSION, OWNED);
		sender.settle(OTHER_SESSION, DIMENSION, OWNED);

		assertEquals(2, declarations.settled(), "both sessions streamed the chunk, so both declarations settle");
		assertEquals(List.of(SESSION, OTHER_SESSION), declarations.sessions);
		assertArrayEquals(CanonicalChunkHasher.hash(mine.canonical()), declarations.digests.get(0),
			"one session is not settled from another session's snapshot");
		assertArrayEquals(CanonicalChunkHasher.hash(theirs.canonical()), declarations.digests.get(1));
	}

	@Test
	void aDeclarationInAnotherDimensionIsNotSettled() {
		var declarations = new Declarations(true);
		var sender = sender(declarations);
		sender.next(SESSION, null, SAMPLE, List.of(OWNED), List.of(), Map.of()).orElseThrow();

		sender.settle(SESSION, NETHER, OWNED);

		assertEquals(0, declarations.settled(), "the digest belongs to the chunk in the dimension it was streamed in");
	}

	@Test
	void retiringASessionDropsTheDigestsItWasStreamed() {
		var declarations = new Declarations(true);
		var sender = sender(declarations);
		sender.next(SESSION, null, SAMPLE, List.of(OWNED), List.of(), Map.of()).orElseThrow();

		sender.retire(SESSION);
		sender.settle(SESSION, DIMENSION, OWNED);

		assertEquals(0, declarations.settled(), "a retired session is settled by nothing");
	}

	@Test
	void theRememberedDigestsAreBoundedPerSession() {
		var declarations = new Declarations(true);
		var sender = sender(declarations);
		var owned = square(REMEMBERED_DIGESTS + 1);
		var streamed = new ArrayList<ChunkPos>(REMEMBERED_DIGESTS);
		for (int send = 0; send < REMEMBERED_DIGESTS; send++) {
			var snapshot = sender.next(SESSION, null, SAMPLE, owned, List.of(), Map.of()).orElseThrow();
			streamed.add(new ChunkPos(snapshot.x(), snapshot.z()));
		}

		sender.settle(SESSION, DIMENSION, streamed.getFirst());
		assertEquals(1, declarations.settled(), "at the bound the session still settles the first chunk it was sent");

		var past = sender.next(SESSION, null, SAMPLE, owned, List.of(), Map.of()).orElseThrow();
		var newest = new ChunkPos(past.x(), past.z());
		assertFalse(streamed.contains(newest), "the send past the bound is a chunk this session was not sent yet");

		sender.settle(SESSION, DIMENSION, streamed.getFirst());
		assertEquals(1, declarations.settled(), "one digest past the bound drops what the session remembered");

		sender.settle(SESSION, DIMENSION, newest);
		assertEquals(2, declarations.settled(), "the newest digest is the one the session keeps");
	}

	@Test
	void settlingTakesNoCaptureAndSpendsNoBudget() {
		var budget = new ServerCaptureBudget();
		var captures = new int[1];
		var declarations = new Declarations(true);
		var sender = new ChunkSnapshotSender(chunk -> Optional.of(new ChunkSnapshotSender.Boundary(10L, 3L, 0L)),
			(chunk, at) -> {
				captures[0]++;
				return ChunkSnapshotSender.Captures.Captured.of(new byte[]{1});
			}, budget, new Clock(), declarations);
		sender.next(SESSION, null, SAMPLE, List.of(OWNED), List.of(), Map.of()).orElseThrow();
		assertTrue(budget.spent(10L), "the send took the tick's capture");

		sender.settle(SESSION, DIMENSION, OWNED);

		assertEquals(1, declarations.settled(), "the declaration was answered from the remembered digest");
		assertEquals(1, captures[0], "settling a declaration takes no capture of its own");
		assertTrue(budget.spent(10L), "settling leaves the capture budget untouched");
	}
	/**
	 * A declared chunk the plan cannot reach is settled by the sender before the plan takes the tick. The plan only ever
	 * offers the chunks inside the session's view square, and the client that declared them is holding still for an
	 * answer: the four chunks that produced no line at all in run 53091391774 are this case.
	 */
	@Test
	void aDeclaredChunkThePlanCannotReachIsSettledBeforeThePlanTakesTheTick() {
		var declarations = new Declarations(true);
		declarations.declare(VIEWED);
		var captures = new int[1];
		var sender = sender(declarations, (chunk, at) -> {
			captures[0]++;
			return ChunkSnapshotSender.Captures.Captured.of(new byte[]{7, 7});
		});

		assertTrue(sender.next(SESSION, null, SAMPLE, List.of(OWNED), List.of(), Map.of()).isEmpty(),
			"the tick went to the declaration, so the plan sends nothing this tick");

		assertEquals(1, captures[0], "the declared chunk was captured and compared");
		assertEquals(1, declarations.compared(), "the declaration was answered from that capture");
		assertTrue(declarations.declared(SESSION, DIMENSION).isEmpty(), "nothing is left pending for this session");

		assertTrue(sender.next(SESSION, null, SAMPLE, List.of(OWNED), List.of(), Map.of()).isPresent(),
			"with the declaration settled the plan takes the next tick");
	}

	/**
	 * Every line the sender emits about an unanswered declaration is one the catalog lists, and this pins the shape the
	 * operator reads: the chunk, and a reason token that says which of the three it was.
	 */
	@Test
	void aDeclarationWithNoBoundarySaysSo() {
		var declarations = new Declarations(true);
		var sender = new ChunkSnapshotSender(chunk -> Optional.empty(),
			(chunk, at) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{1}), new ServerCaptureBudget(),
			new Clock(), declarations);
		gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");

		try (var capture = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldServer")) {
			assertFalse(sender.settle(SESSION, DIMENSION, VIEWED));

			assertEquals(1, capture.lines().size(), "one line names the chunk and why: " + capture.lines());
			assertTrue(capture.lines().getFirst().message().contains("reason=no-boundary"),
				capture.lines().toString());
		} finally {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("normal");
		}
	}
}
