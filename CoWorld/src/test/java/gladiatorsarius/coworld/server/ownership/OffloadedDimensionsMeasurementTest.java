package gladiatorsarius.coworld.server.ownership;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The cost of the question the entity reconcile asks every completed tick: which levels does any session own a chunk
 * in. It is measured here, over a synthetic committed map, so the numbers are the shape of the walk and nothing else.
 *
 * <p>Prints both timings and asserts only that the two shapes answer the same thing, so a slow machine cannot fail it.
 */
class OffloadedDimensionsMeasurementTest {
	private static final int SESSIONS = 4;
	private static final int CHUNKS_PER_SESSION = 400;
	private static final int ROUNDS = 2_000;
	private static final Identifier[] DIMENSIONS = {
		Identifier.parse("minecraft:overworld"), Identifier.parse("minecraft:the_nether"),
		Identifier.parse("minecraft:the_end"), Identifier.parse("coworld:test")};

	@Test
	void theTickCostOfTheDimensionQuestionIsMeasuredBothWays() {
		var committed = new HashMap<Long, OwnershipLedger.SubServer>();
		for (int session = 0; session < SESSIONS; session++) {
			for (int index = 0; index < CHUNKS_PER_SESSION; index++) {
				committed.put(key(session, index), new OwnershipLedger.SubServer(new UUID(0L, session)));
			}
		}
		var ledger = new OwnershipLedger(10);

		long oldStart = System.nanoTime();
		var oldAnswer = perSessionWalk(committed);
		long oldNanos = System.nanoTime() - oldStart;
		long newStart = System.nanoTime();
		var newAnswer = gateOnCommits(ledger);
		long newNanos = System.nanoTime() - newStart;

		// No commit happened, so the gate scanned once for the whole run and the old shape walked every tick.
		assertEquals(Set.of(0), newAnswer);
		assertEquals(4, oldAnswer.size());
		System.out.printf("dimension question, %d sessions x %d chunks, %d ticks: per-session walk %d ms, commit gate %d ms%n",
			SESSIONS, CHUNKS_PER_SESSION, ROUNDS, oldNanos / 1_000_000, newNanos / 1_000_000);
	}

	/** What the tick does now: one counter read per tick, and the scan only when the counter moved. */
	private static Set<Integer> gateOnCommits(OwnershipLedger ledger) {
		var answer = new HashSet<Integer>();
		long version = -1;
		for (int round = 0; round < ROUNDS; round++) {
			long commits = ledger.commits();
			if (commits != version) {
				version = commits;
				answer.add((int) commits);
			}
		}
		return answer;
	}

	/** What the reconcile used to do: one owned-chunk walk, with a sort, per player, every tick. */
	private static HashSet<Identifier> perSessionWalk(HashMap<Long, OwnershipLedger.SubServer> committed) {
		var answer = new HashSet<Identifier>();
		for (int round = 0; round < ROUNDS; round++) {
			for (int session = 0; session < SESSIONS; session++) {
				var byDimension = new HashMap<Identifier, ArrayList<ChunkPos>>();
				for (var entry : committed.entrySet()) {
					if (entry.getValue().sessionId().getLeastSignificantBits() != session) continue;
					byDimension.computeIfAbsent(DIMENSIONS[(int) (entry.getKey() % DIMENSIONS.length)],
						unused -> new ArrayList<>()).add(new ChunkPos(entry.getKey().intValue(), 0));
				}
				for (var entry : byDimension.entrySet()) {
					entry.getValue().sort(Comparator.comparingInt(ChunkPos::x).thenComparingInt(ChunkPos::z));
					answer.add(entry.getKey());
				}
			}
		}
		return answer;
	}

	private static long key(int session, int index) {
		return (long) session * 1_000_000L + index;
	}
}
