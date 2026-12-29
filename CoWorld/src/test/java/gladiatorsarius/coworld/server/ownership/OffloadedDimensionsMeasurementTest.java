package gladiatorsarius.coworld.server.ownership;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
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
	void theDimensionWalkIsMeasuredBothWays() {
		var committed = new HashMap<Long, OwnershipLedger.SubServer>();
		for (int session = 0; session < SESSIONS; session++) {
			for (int index = 0; index < CHUNKS_PER_SESSION; index++) {
				committed.put(key(session, index), new OwnershipLedger.SubServer(new UUID(0L, session)));
			}
		}

		long oldStart = System.nanoTime();
		var oldAnswer = perSessionWalk(committed);
		long oldNanos = System.nanoTime() - oldStart;
		long newStart = System.nanoTime();
		var newAnswer = onePass(committed);
		long newNanos = System.nanoTime() - newStart;

		assertEquals(oldAnswer, newAnswer);
		System.out.printf("dimension walk, %d sessions x %d chunks, %d ticks: per-session %d ms, one pass %d ms%n",
			SESSIONS, CHUNKS_PER_SESSION, ROUNDS, oldNanos / 1_000_000, newNanos / 1_000_000);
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

	/** What it does now: one pass over the committed map for the whole tick. */
	private static HashSet<Identifier> onePass(HashMap<Long, OwnershipLedger.SubServer> committed) {
		var answer = new HashSet<Identifier>();
		for (int round = 0; round < ROUNDS; round++) {
			for (var entry : committed.entrySet()) {
				answer.add(DIMENSIONS[(int) (entry.getKey() % DIMENSIONS.length)]);
			}
		}
		return answer;
	}

	private static long key(int session, int index) {
		return (long) session * 1_000_000L + index;
	}
}
