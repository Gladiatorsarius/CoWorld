package gladiatorsarius.coworld.server.rejoin;

import gladiatorsarius.coworld.common.protocol.RejoinPackets;
import gladiatorsarius.coworld.common.protocol.RejoinPackets.ChunkHashes;
import gladiatorsarius.coworld.common.protocol.RejoinPackets.Decision;
import gladiatorsarius.coworld.common.protocol.RejoinPackets.Entry;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RejoinHashExchangeTest {
	private static final Identifier OVERWORLD = Identifier.withDefaultNamespace("overworld");
	private static final UUID SESSION = new UUID(0, 3);
	private static final long JOIN_TICK = 100;
	private static final ChunkPos CHUNK = new ChunkPos(1, 2);

	private final RejoinHashExchange exchange = new RejoinHashExchange();

	@Test
	void aMatchingCaptureIsReusedAndConsumesTheDeclaration() {
		byte[] digest = digest(1);
		declare(new Entry(CHUNK.x(), CHUNK.z(), digest));

		assertEquals(Decision.REUSE, exchange.settle(SESSION, OVERWORLD, CHUNK, digest, true).orElseThrow());
		assertEquals(0, exchange.pending(SESSION));
	}

	@Test
	void aDifferingCaptureIsReplacedAndTheSameCaptureIsStillSent() {
		declare(new Entry(CHUNK.x(), CHUNK.z(), digest(1)));

		assertEquals(Decision.REPLACEMENT, exchange.settle(SESSION, OVERWORLD, CHUNK, digest(2), true).orElseThrow());
	}

	@Test
	void aChunkNothingWasDeclaredForIsAnsweredNothing() {
		declare(new Entry(CHUNK.x(), CHUNK.z(), digest(1)));

		assertTrue(exchange.settle(SESSION, OVERWORLD, new ChunkPos(9, 9), digest(1), true).isEmpty());
	}

	@Test
	void theDeclaredChunksAreTheOnesStillWaitingForACapture() {
		var second = new ChunkPos(3, 4);
		exchange.join(SESSION, JOIN_TICK);
		assertEquals(2, exchange.accept(SESSION, hashes(List.of(new Entry(CHUNK.x(), CHUNK.z(), digest(1)),
			new Entry(second.x(), second.z(), digest(2)))), JOIN_TICK));

		assertEquals(java.util.Set.of(CHUNK, second), java.util.Set.copyOf(exchange.declared(SESSION, OVERWORLD)));
		assertTrue(exchange.declared(SESSION, Identifier.withDefaultNamespace("the_nether")).isEmpty(),
			"a chunk declared in another dimension is not this dimension's pending work");

		assertEquals(Decision.REPLACEMENT, exchange.settle(SESSION, OVERWORLD, CHUNK, digest(9), true).orElseThrow());

		assertEquals(List.of(second), exchange.declared(SESSION, OVERWORLD),
			"a settled chunk stops being work the plan owes the session");
		assertTrue(exchange.declared(new UUID(0, 9), OVERWORLD).isEmpty(),
			"a session that declared nothing has nothing pending");
	}

	@Test
	void aChunkASubServerOwnsIsNeverReusedFromThisServersCopy() {
		byte[] digest = digest(1);
		declare(new Entry(CHUNK.x(), CHUNK.z(), digest));

		assertEquals(Decision.REPLACEMENT,
			exchange.settle(SESSION, OVERWORLD, CHUNK, digest, false).orElseThrow());
		assertEquals(0, exchange.pending(SESSION));
	}

	@Test
	void aSecondCaptureForTheSameChunkIsAnsweredNothing() {
		byte[] digest = digest(1);
		declare(new Entry(CHUNK.x(), CHUNK.z(), digest));
		exchange.settle(SESSION, OVERWORLD, CHUNK, digest, true).orElseThrow();

		assertTrue(exchange.settle(SESSION, OVERWORLD, CHUNK, digest, true).isEmpty());
	}

	@Test
	void anotherDimensionsChunkIsADifferentKey() {
		declare(new Entry(CHUNK.x(), CHUNK.z(), digest(1)));

		assertTrue(exchange.settle(SESSION, Identifier.withDefaultNamespace("the_nether"), CHUNK, digest(1), true)
			.isEmpty());
	}

	@Test
	void aDeclarationAfterTheWindowIsIgnored() {
		exchange.join(SESSION, JOIN_TICK);

		assertEquals(0, exchange.accept(SESSION, hashes(List.of(new Entry(0, 0, digest(1)))),
			JOIN_TICK + RejoinHashExchange.DECLARATION_WINDOW_TICKS + 1));
		assertEquals(0, exchange.pending(SESSION));
	}

	@Test
	void aDeclarationAfterTheChildHadTimeToLaunchStillCounts() {
		exchange.join(SESSION, JOIN_TICK);

		// A launch that takes half a minute is well inside the window: the child has to exist before it can name a
		// chunk, and the saving is worthless if the window closed while it was starting.
		assertEquals(1, exchange.accept(SESSION, hashes(List.of(new Entry(0, 0, digest(1)))),
			JOIN_TICK + 600));
	}

	@Test
	void aDeclarationForAnotherSessionIsIgnored() {
		exchange.join(SESSION, JOIN_TICK);

		assertEquals(0, exchange.accept(SESSION,
			new ChunkHashes(new UUID(0, 4), OVERWORLD, List.of(new Entry(0, 0, digest(1)))), JOIN_TICK));
	}

	@Test
	void aWholeViewSquareIsHeld() {
		exchange.join(SESSION, JOIN_TICK);

		assertEquals(VIEW_SQUARE, fill(VIEW_SQUARE));
		assertEquals(VIEW_SQUARE, exchange.pending(SESSION));
	}

	@Test
	void aDeclarationBeyondTheHeldLimitKeepsWhatFits() {
		exchange.join(SESSION, JOIN_TICK);
		fill(VIEW_SQUARE - RejoinPackets.MAX_CHUNKS);

		assertEquals(RejoinPackets.MAX_CHUNKS, exchange.accept(SESSION,
			hashes(fresh(VIEW_SQUARE - RejoinPackets.MAX_CHUNKS, RejoinPackets.MAX_CHUNKS)), JOIN_TICK));
		assertEquals(VIEW_SQUARE, exchange.pending(SESSION));
	}

	@Test
	void aDeclarationForAChunkAlreadyHeldKeepsItsRoom() {
		exchange.join(SESSION, JOIN_TICK);
		exchange.accept(SESSION, hashes(List.of(new Entry(0, 0, digest(1)))), JOIN_TICK);

		assertEquals(0, exchange.accept(SESSION, hashes(List.of(new Entry(0, 0, digest(2)))), JOIN_TICK));
		assertEquals(1, exchange.pending(SESSION));
	}

	@Test
	void aDeclarationBeyondTheHeldLimitIsRefusedWhole() {
		exchange.join(SESSION, JOIN_TICK);
		int accepted = 0;
		while (accepted < RejoinHashExchange.MAX_PENDING) {
			// A full batch only reaches a held count that is a multiple of MAX_CHUNKS, and MAX_PENDING is not one, so
			// the last batch is sized to what the limit still has room for.
			int batch = Math.min(RejoinPackets.MAX_CHUNKS, RejoinHashExchange.MAX_PENDING - accepted);
			var entries = new ArrayList<Entry>(batch);
			for (int index = 0; index < batch; index++) {
				entries.add(new Entry(accepted + index, 0, digest(1)));
			}
			accepted += exchange.accept(SESSION, hashes(entries), JOIN_TICK);
		}
		var entries = new ArrayList<Entry>(RejoinPackets.MAX_CHUNKS);
		for (int index = 0; index < RejoinPackets.MAX_CHUNKS; index++) {
			entries.add(new Entry(accepted + index, 0, digest(1)));
		}

		assertEquals(RejoinHashExchange.MAX_PENDING, accepted);
		assertEquals(0, exchange.accept(SESSION, hashes(entries), JOIN_TICK));
	}

	@Test
	void aForgottenSessionAnswersNothing() {
		declare(new Entry(CHUNK.x(), CHUNK.z(), digest(1)));

		exchange.forget(SESSION);

		assertTrue(exchange.settle(SESSION, OVERWORLD, CHUNK, digest(1), true).isEmpty());
		assertEquals(0, exchange.pending(SESSION));
	}

	@Test
	void aCaptureDigestThatIsNotOneHashIsRefused() {
		declare(new Entry(CHUNK.x(), CHUNK.z(), digest(1)));

		assertTrue(throwsOnBadDigest(new byte[31]));
		assertTrue(throwsOnBadDigest(new byte[33]));
		assertTrue(throwsOnBadDigest(null));
	}

	private boolean throwsOnBadDigest(byte[] digest) {
		try {
			exchange.settle(SESSION, OVERWORLD, CHUNK, digest, true);
			return false;
		} catch (IllegalArgumentException expected) {
			return true;
		}
	}

	private void declare(Entry entry) {
		exchange.join(SESSION, JOIN_TICK);
		assertEquals(1, exchange.accept(SESSION, hashes(List.of(entry)), JOIN_TICK));
	}

	private static ChunkHashes hashes(List<Entry> entries) {
		return new ChunkHashes(SESSION, OVERWORLD, entries);
	}

	/** The chunks a whole view square holds at the widest supported view distance, 32 chunks. */
	private static final int VIEW_SQUARE = (2 * 32 + 1) * (2 * 32 + 1);

	/** Declares in whole messages until {@code count} chunks are held, and answers how many were kept. */
	private int fill(int count) {
		int accepted = 0;
		for (int message = 0; message < 16 && accepted < count; message++) {
			int size = Math.min(RejoinPackets.MAX_CHUNKS, count - accepted);
			accepted += exchange.accept(SESSION, hashes(fresh(accepted, size)), JOIN_TICK);
		}
		return accepted;
	}

	private static List<Entry> fresh(int first, int count) {
		var entries = new ArrayList<Entry>(count);
		for (int index = 0; index < count; index++) {
			entries.add(new Entry(first + index, 0, digest(1)));
		}
		return entries;
	}

	private static byte[] digest(int seed) {
		byte[] digest = new byte[RejoinPackets.HASH_BYTES];
		for (int index = 0; index < digest.length; index++) digest[index] = (byte) (seed * 31 + index);
		return digest;
	}

	@Test
	void aDeclarationOnTheLastTickOfTheWindowStillCounts() {
		exchange.join(SESSION, JOIN_TICK);

		assertEquals(1, exchange.accept(SESSION, hashes(List.of(new Entry(0, 0, digest(1)))),
			JOIN_TICK + RejoinHashExchange.DECLARATION_WINDOW_TICKS));
	}

	@Test
	void aTrimmedDeclarationIsReported() {
		exchange.join(SESSION, JOIN_TICK);
		fill(VIEW_SQUARE - 1);
		gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");

		try (var capture = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldServer")) {
			exchange.accept(SESSION, hashes(fresh(VIEW_SQUARE - RejoinPackets.MAX_CHUNKS, RejoinPackets.MAX_CHUNKS)),
				JOIN_TICK);

			assertEquals(1, capture.lines().size(), "one line about the trim: " + capture.lines());
			assertTrue(capture.lines().getFirst().message().startsWith("[rejoin] declared hashes trimmed"));
		} finally {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("normal");
		}
	}

	@Test
	void aDeclarationThatFitsIsNotReportedAsTrimmed() {
		exchange.join(SESSION, JOIN_TICK);
		gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");

		try (var capture = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldServer")) {
			assertEquals(2, exchange.accept(SESSION, hashes(List.of(new Entry(0, 0, digest(1)), new Entry(1, 0, digest(2)))),
				JOIN_TICK));

			assertEquals(0, capture.lines().size(), "nothing was trimmed, so nothing is reported: " + capture.lines());
		} finally {
			gladiatorsarius.coworld.server.log.CoWorldLog.configure("normal");
		}
	}
}
