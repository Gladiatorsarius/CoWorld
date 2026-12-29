package gladiatorsarius.coworld.server.ownership;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.*;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer.INSTANCE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The cost of the question the entity reconcile asks every completed tick: which levels does any session own a chunk
 * in. It is measured on a real ledger, seeded through the ledger's own offer, stop and commit protocol, and both
 * timings are taken over the ledger's own methods - {@link OwnershipLedger#ownedChunks} per session, which is the walk
 * the reconcile used to make, and {@link OwnershipLedger#offloadedDimensions} behind {@link OwnershipLedger#commits},
 * which is what it makes now.
 *
 * <p>The one thing written here rather than called is the gate itself: it is three lines inside a static method that
 * needs a running server, so the loop below repeats exactly those three lines - read the counter, walk only when it
 * moved - against the ledger's own counter and walk.
 *
 * <p>Prints both timings and asserts that the two shapes answer the same thing, so a slow machine cannot fail it.
 */
class OffloadedDimensionsMeasurementTest {
	private static final int SESSIONS = 4;
	private static final int CHUNKS_PER_UNIT = 100;
	private static final int ROUNDS = 500;
	/** One more handover every this many ticks, so the commit gate has something to open for. */
	private static final int COMMIT_EVERY = 50;
	private static final Identifier[] DIMENSIONS = {
		Identifier.parse("minecraft:overworld"), Identifier.parse("minecraft:the_nether"),
		Identifier.parse("minecraft:the_end"), Identifier.parse("coworld:test")};

	@Test
	void theTickCostOfTheDimensionQuestionIsMeasuredBothWays() {
		var ledger = seeded();
		assertEquals(SESSIONS * DIMENSIONS.length * CHUNKS_PER_UNIT, committedChunks(ledger));

		long oldStart = System.nanoTime();
		var oldAnswer = perSessionWalk(ledger);
		long oldNanos = System.nanoTime() - oldStart;
		// A handover moves its chunks for good, so the gated side needs its own ledger, seeded the same way.
		var gated = seeded();
		long newStart = System.nanoTime();
		var walks = new int[1];
		var newAnswer = gateOnCommits(gated, walks);
		long newNanos = System.nanoTime() - newStart;

		assertEquals(Set.of(DIMENSIONS), oldAnswer);
		assertEquals(oldAnswer, newAnswer);
		assertEquals(ROUNDS / COMMIT_EVERY, walks[0],
			"the first tick walks, and then only the handovers do: one walk per commit, not one per tick");
		System.out.printf(
			"dimension question, %d sessions x %d dimensions x %d chunks plus one handover every %d ticks, "
				+ "%d ticks: ownedChunks per session %d ms (%d walks), offloadedDimensions behind commits %d ms "
				+ "(%d walks)%n",
			SESSIONS, DIMENSIONS.length, CHUNKS_PER_UNIT, COMMIT_EVERY, ROUNDS, oldNanos / 1_000_000,
			ROUNDS * SESSIONS, newNanos / 1_000_000, walks[0]);
	}

	@Test
	void aReclaimOpensTheGateWithoutAnyOtherCommit() {
		// The disconnect path hands a session's chunks back with no publish and no install behind it, so a reclaim that
		// moved ownership without moving the counter would leave the gate stale exactly there.
		var ledger = seeded();
		var session = new SubServer(new UUID(0L, 0));
		long before = ledger.commits();
		long version = before;
		int[] walks = {0};
		if (ledger.commits() != version) {
			version = ledger.commits();
			walks[0]++;
			ledger.offloadedDimensions();
		}

		assertFalse(ledger.reclaim(session).reclaimed().isEmpty());
		if (ledger.commits() != version) {
			walks[0]++;
			ledger.offloadedDimensions();
		}

		assertEquals(1, walks[0], "the reclaim moved committed ownership, so the next tick has to look again");
		assertTrue(ledger.commits() > before);
	}

	/** What the reconcile does now: one counter read per tick, and the walk only when the counter moved. */
	private static Set<Identifier> gateOnCommits(OwnershipLedger ledger, int[] walks) {
		Set<Identifier> answer = Set.of();
		long version = -1;
		long now = 1_000;
		for (int round = 0; round < ROUNDS; round++) {
			if (round % COMMIT_EVERY == 0) now = handOver(ledger, round, now);
			long commits = ledger.commits();
			if (commits != version) {
				version = commits;
				walks[0]++;
				// The production caller replaces the set it holds, it does not add to it.
				answer = ledger.offloadedDimensions();
			}
		}
		return answer;
	}

	/** What the reconcile used to do: one owned-chunk walk per session, with its sort, every tick. */
	private static Set<Identifier> perSessionWalk(OwnershipLedger ledger) {
		var answer = new HashSet<Identifier>();
		long now = 1_000;
		for (int round = 0; round < ROUNDS; round++) {
			if (round % COMMIT_EVERY == 0) now = handOver(ledger, round, now);
			answer = new HashSet<Identifier>();
			for (int session = 0; session < SESSIONS; session++) {
				answer.addAll(ledger.ownedChunks(new SubServer(new UUID(0L, session))).keySet());
			}
		}
		return answer;
	}

	/** One more handover of a fresh hundred chunks, through the same protocol the seeding uses. */
	private static long handOver(OwnershipLedger ledger, int index, long now) {
		var chunks = new HashSet<ChunkPos>();
		for (int chunk = 0; chunk < CHUNKS_PER_UNIT; chunk++) {
			chunks.add(new ChunkPos(chunk, 5_000 + index));
		}
		var unit = new TransferUnit(DIMENSIONS[index % DIMENSIONS.length], chunks);
		var offer = ledger.offer(unit, INSTANCE, new SubServer(new UUID(0L, index % SESSIONS)), now).orElseThrow();
		assertTrue(ledger.ready(offer, offer.destination(), ready(chunks, now), now + 1));
		assertTrue(ledger.requestStop(offer, true, now + 1));
		var stopped = stopped(chunks, now + 2, new UUID(0L, 100L + index));
		assertTrue(ledger.sourceStopped(offer, INSTANCE, stopped, now + 2));
		assertTrue(ledger.destinationInstalled(offer, offer.destination(), stopped, now + 3).isPresent());
		return now + 4;
	}

	/**
	 * A ledger that has handed every chunk of every unit to its session, through the protocol a real handover takes:
	 * the offer, the destination's ready, the stop request, the source's stop marker and the destination's install.
	 */
	private static OwnershipLedger seeded() {
		var ledger = new OwnershipLedger(10);
		long now = 100;
		long state = 1;
		for (int level = 0; level < DIMENSIONS.length; level++) {
			Identifier dimension = DIMENSIONS[level];
			for (int session = 0; session < SESSIONS; session++) {
				var chunks = new HashSet<ChunkPos>();
				for (int index = 0; index < CHUNKS_PER_UNIT; index++) {
					chunks.add(new ChunkPos(index, session * 1_000 + level));
				}
				var unit = new TransferUnit(dimension, chunks);
				var offer = ledger.offer(unit, INSTANCE, new SubServer(new UUID(0L, session)), now).orElseThrow();
				assertTrue(ledger.ready(offer, offer.destination(), ready(chunks, now), now + 1));
				assertTrue(ledger.requestStop(offer, true, now + 1));
				var stopped = stopped(chunks, now + 2, new UUID(0L, state++));
				assertTrue(ledger.sourceStopped(offer, INSTANCE, stopped, now + 2));
				assertTrue(ledger.destinationInstalled(offer, offer.destination(), stopped, now + 3).isPresent());
				now += 4;
			}
		}
		return ledger;
	}

	/** How many chunks the ledger committed to a session, counted through the ledger's own per-session walk. */
	private static int committedChunks(OwnershipLedger ledger) {
		int total = 0;
		for (int session = 0; session < SESSIONS; session++) {
			for (var chunks : ledger.ownedChunks(new SubServer(new UUID(0L, session))).values()) {
				total += chunks.size();
			}
		}
		return total;
	}

	private static Boundary ready(Set<ChunkPos> chunks, long completedTick) {
		var frontiers = new HashMap<ChunkPos, Frontier>();
		for (ChunkPos chunk : chunks) frontiers.put(chunk, new Frontier(completedTick, 11));
		return new Boundary(frontiers);
	}

	private static FinalState stopped(Set<ChunkPos> chunks, long stopTick, UUID stateId) {
		var atStop = new HashMap<ChunkPos, Long>();
		var frontiers = new HashMap<ChunkPos, Frontier>();
		for (ChunkPos chunk : chunks) {
			atStop.put(chunk, stopTick);
			frontiers.put(chunk, new Frontier(stopTick + 1, 14));
		}
		return new FinalState(atStop, new Boundary(frontiers), stateId);
	}
}
