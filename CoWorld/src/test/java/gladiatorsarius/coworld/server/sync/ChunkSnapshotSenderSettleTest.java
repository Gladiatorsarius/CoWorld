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
		private final boolean verdict;

		private Declarations(boolean verdict) {
			this.verdict = verdict;
		}

		@Override
		public boolean reuse(UUID session, ChunkHashComparer.ChunkKey chunk, byte[] canonical) {
			return false;
		}

		@Override
		public boolean reuseDigest(UUID session, ChunkHashComparer.ChunkKey chunk, byte[] digest) {
			sessions.add(session);
			chunks.add(chunk);
			digests.add(Objects.requireNonNull(digest, "digest").clone());
			return verdict;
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

	@Test
	void aChunkThisSessionWasNeverStreamedIsNotSettled() {
		var declarations = new Declarations(true);
		var sender = sender(declarations);

		sender.settle(SESSION, DIMENSION, OWNED);
		assertEquals(0, declarations.settled(), "nothing was streamed to this session, so there is no digest to settle");

		sender.next(SESSION, null, SAMPLE, List.of(OWNED), List.of(), Map.of()).orElseThrow();
		sender.settle(SESSION, DIMENSION, VIEWED);

		assertEquals(0, declarations.settled(), "this session was streamed another chunk, not this one");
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
}
