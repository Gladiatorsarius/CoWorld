package gladiatorsarius.coworld.server.syncorder;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BackgroundSyncQueueTest {
	private static final Identifier HERE = dimension("minecraft", "overworld");
	private static final Identifier FIRST = dimension("a", "z");
	private static final Identifier SECOND = dimension("b", "a");

	@Test
	void promotesDuplicatesAndFinishesCurrentDimensionBeforeOtherDimensions() {
		var queue = new BackgroundSyncQueue();
		var required = pos(5, 4);
		var view = pos(1, 0);
		var background = pos(0, 0);
		queue.replan(null, sample(7, HERE, 0, 0, false), List.of(required, required),
			List.of(view, required), Map.of(SECOND, List.of(background),
				HERE, List.of(background, view, required), FIRST, List.of(pos(-2, 3), pos(-2, -1))));

		assertEquals(List.of(chunk(HERE, required), chunk(HERE, view), chunk(HERE, background),
			chunk(FIRST, pos(-2, -1)), chunk(FIRST, pos(-2, 3)), chunk(SECOND, background)), drain(queue));
	}

	@Test
	void prependsAUnitBeingPreparedAheadOfTheWholePlan() {
		var queue = new BackgroundSyncQueue();
		var view = pos(1, 0);
		var background = pos(0, 0);
		queue.replan(null, sample(7, HERE, 0, 0, false), List.of(), List.of(view),
			Map.of(HERE, List.of(background)));
		var offered = pos(9, -9);

		assertEquals(1, queue.prepend(HERE, List.of(offered)));
		assertEquals(chunk(HERE, offered), queue.beginNext().orElseThrow(),
			"the unit being prepared is the next snapshot, not the nearest view chunk");
	}

	@Test
	void aPrependedChunkAlreadyPendingMovesRatherThanDuplicating() {
		var queue = new BackgroundSyncQueue();
		var view = pos(1, 0);
		var background = pos(0, 0);
		queue.replan(null, sample(7, HERE, 0, 0, false), List.of(), List.of(view),
			Map.of(HERE, List.of(background)));

		assertEquals(1, queue.prepend(HERE, List.of(background, background)));
		assertEquals(List.of(chunk(HERE, background), chunk(HERE, view)), drain(queue),
			"the background chunk moves to the front and appears once");
	}

	@Test
	void aPrependedChunkInFlightIsLeftAlone() {
		var queue = new BackgroundSyncQueue();
		var view = pos(1, 0);
		queue.replan(null, sample(7, HERE, 0, 0, false), List.of(), List.of(view), Map.of());
		var inFlight = queue.beginNext().orElseThrow();

		assertEquals(0, queue.prepend(HERE, List.of(inFlight.position())),
			"a snapshot already going out is not reordered");
	}

	@Test
	void ordersNearestRingThenUnnormalizedDiagonalMotionThenSignedCoordinates() {
		var queue = new BackgroundSyncQueue();
		var center = pos(-1, -1);
		var east = pos(0, -1);
		var south = pos(-1, 0);
		var diagonal = pos(0, 0);
		var further = pos(1, 1);
		queue.replan(sample(7, HERE, -2, -5, false), sample(8, HERE, -1, -3, false),
			List.of(further, east, center, south, diagonal), List.of(), Map.of());

		assertEquals(List.of(chunk(HERE, center), chunk(HERE, diagonal), chunk(HERE, south),
			chunk(HERE, east), chunk(HERE, further)), drain(queue));
	}

	@Test
	void aMovingTieUsesSignedXBeforeZ() {
		var prior = sample(7, HERE, -1, -1, false);
		var current = sample(8, HERE, 0, 0, false);

		assertEquals(List.of(chunk(HERE, pos(0, 1)), chunk(HERE, pos(1, 0))),
			ordered(prior, current, List.of(pos(1, 0), pos(0, 1))));
	}

	@Test
	void missingSkippedOrDiscontinuousSamplesDoNotSupplyDirection() {
		var current = sample(8, HERE, 0, 0, false);
		var candidates = List.of(pos(1, 0), pos(-1, 0), pos(-1, -1));
		var expected = List.of(chunk(HERE, pos(-1, -1)), chunk(HERE, pos(-1, 0)), chunk(HERE, pos(1, 0)));
		assertEquals(expected, ordered(null, current, candidates));
		assertEquals(expected, ordered(sample(6, HERE, -2, 0, false), current, candidates));
		assertEquals(expected, ordered(sample(7, FIRST, -2, 0, false), current, candidates));
		assertEquals(expected, ordered(sample(7, HERE, -2, 0, true), current, candidates));
		assertEquals(expected, ordered(sample(7, HERE, -2, 0, false), sample(8, HERE, 0, 0, true), candidates));
		assertEquals(expected, ordered(sample(7, HERE, 0, 0, false), current, candidates));
	}

	@Test
	void replanningOnlyReplacesPendingWorkAndAnOldCompletionCannotEndANewSend() {
		var queue = new BackgroundSyncQueue();
		var first = pos(0, 0);
		var removed = pos(0, 1);
		var promoted = pos(1, 0);
		var initial = sample(8, HERE, 0, 0, false);
		queue.replan(null, initial, List.of(first, removed), List.of(), Map.of());
		var inFlight = queue.beginNext().orElseThrow();
		assertEquals(chunk(HERE, first), inFlight);

		queue.replan(initial, sample(9, HERE, 17, 0, false), List.of(promoted, first), List.of(), Map.of());

		assertEquals(Optional.empty(), queue.beginNext());
		assertFalse(queue.finish(chunk(HERE, first)));
		assertTrue(queue.finish(inFlight));
		assertEquals(List.of(chunk(HERE, promoted)), drain(queue));

		queue.replan(null, initial, List.of(first), List.of(), Map.of());
		var retried = queue.beginNext().orElseThrow();
		assertFalse(queue.finish(inFlight));
		assertTrue(queue.finish(retried));
	}

	@Test
	void aChunkPutBackKeepsItsTurnAndNothingElseCan() {
		var queue = new BackgroundSyncQueue();
		var first = pos(0, 0);
		var second = pos(1, 0);
		queue.replan(null, sample(7, HERE, 0, 0, false), List.of(first, second), List.of(), Map.of());
		var deferred = queue.beginNext().orElseThrow();

		assertTrue(queue.requeueFront(deferred));
		assertFalse(queue.requeueFront(deferred));
		assertFalse(queue.requeueFront(null));

		assertEquals(deferred, queue.beginNext().orElseThrow());
	}

	@Test
	void aPromotedChunkTakesTheTurnAndTheChunkItDisplacedTakesItsPlace() {
		var queue = new BackgroundSyncQueue();
		var first = pos(0, 0);
		var second = pos(1, 0);
		var third = pos(2, 0);
		queue.replan(null, sample(7, HERE, 0, 0, false), List.of(first, second, third), List.of(), Map.of());
		var held = queue.beginNext().orElseThrow();
		assertEquals(chunk(HERE, first), held);
		var promoted = chunk(HERE, third);

		assertTrue(queue.promote(promoted));
		assertFalse(queue.promote(promoted), "the chunk already in flight cannot take its own turn");
		assertFalse(queue.promote(chunk(HERE, pos(9, 9))), "a chunk the plan does not hold cannot take a turn");
		assertFalse(queue.promote(null));
		assertEquals(List.of(chunk(HERE, second), held), queue.waiting(),
			"the held chunk takes the promoted chunk's place, and every other chunk keeps its place");

		assertTrue(queue.finish(promoted));
		assertEquals(List.of(chunk(HERE, second), held), drain(queue));
	}

	@Test
	void negativePositionImmediatelyBelowZeroIsInTheNegativeChunk() {
		var current = sample(1, HERE, -Double.MIN_VALUE, 0, false);

		assertEquals(List.of(chunk(HERE, pos(-1, 0)), chunk(HERE, pos(0, 0))),
			ordered(null, current, List.of(pos(0, 0), pos(-1, 0))));
	}

	@Test
	void signedChunkOffsetsCannotWrapAcrossTheIntegerRange() {
		var queue = new BackgroundSyncQueue();
		var far = pos(Integer.MAX_VALUE, 0);
		var adjacent = pos(Integer.MIN_VALUE + 1, 0);
		queue.replan(null, sample(1, HERE, 16.0 * Integer.MIN_VALUE, 0, false),
			List.of(far, adjacent), List.of(), Map.of());

		assertEquals(List.of(chunk(HERE, adjacent), chunk(HERE, far)), drain(queue));
	}

	private static List<BackgroundSyncQueue.Chunk> ordered(BackgroundSyncQueue.PlayerSample previous,
			BackgroundSyncQueue.PlayerSample current, List<ChunkPos> candidates) {
		var queue = new BackgroundSyncQueue();
		queue.replan(previous, current, candidates, List.of(), Map.of());
		return drain(queue);
	}

	private static List<BackgroundSyncQueue.Chunk> drain(BackgroundSyncQueue queue) {
		var ordered = new ArrayList<BackgroundSyncQueue.Chunk>();
		for (var next = queue.beginNext(); next.isPresent(); next = queue.beginNext()) {
			var chunk = next.orElseThrow();
			ordered.add(chunk);
			assertTrue(queue.finish(chunk));
		}
		return ordered;
	}

	private static BackgroundSyncQueue.PlayerSample sample(long tick, Identifier dimension, double x, double z,
			boolean discontinuous) {
		return new BackgroundSyncQueue.PlayerSample(tick, dimension, x, z, discontinuous);
	}

	private static BackgroundSyncQueue.Chunk chunk(Identifier dimension, ChunkPos position) {
		return new BackgroundSyncQueue.Chunk(dimension, position);
	}

	private static ChunkPos pos(int x, int z) {
		return new ChunkPos(x, z);
	}

	private static Identifier dimension(String namespace, String path) {
		return Identifier.fromNamespaceAndPath(namespace, path);
	}

	@Test
	void anotherDimensionsStoredBackgroundComesAfterThisDimensionsView() {
		// The player's own dimension is left out of the trailing pass, so its chunks are not queued twice and the other
		// dimension's stored work still follows.
		var queue = new BackgroundSyncQueue();
		var here = pos(0, 0);
		var there = pos(5, 5);
		var nether = dimension("minecraft", "the_nether");
		var end = dimension("minecraft", "the_end");

		queue.replan(null, sample(1, HERE, 0, 0, false), List.of(here), List.of(),
			Map.of(HERE, List.of(here), nether, List.of(there), end, List.of(there)));

		// Two other dimensions, so the dimension comparator actually runs, and they are ordered by name.
		assertEquals(List.of(chunk(HERE, here), chunk(end, there), chunk(nether, there)), drain(queue));
	}

	@Test
	void otherDimensionsAreOrderedByNameWhateverOrderTheMapGives() {
		var queue = new BackgroundSyncQueue();
		var there = pos(5, 5);
		var aaa = dimension("aaa", "z");
		var mmm = dimension("mmm", "a");
		var zzz = dimension("zzz", "a");
		var stored = new java.util.LinkedHashMap<Identifier, java.util.List<ChunkPos>>();
		stored.put(zzz, List.of(there));
		stored.put(aaa, List.of(there));
		stored.put(mmm, List.of(there));

		queue.replan(null, sample(1, HERE, 0, 0, false), List.of(), List.of(), stored);

		assertEquals(List.of(chunk(aaa, there), chunk(mmm, there), chunk(zzz, there)), drain(queue),
			"the other dimensions are drained in name order, not in the order the map happened to hold them");
	}

	@Test
	void aPlayerExactlyAtTheLowestChunkCoordinateIsAccepted() {
		var queue = new BackgroundSyncQueue();
		double lowest = 16.0 * Integer.MIN_VALUE;

		queue.replan(null, sample(1, HERE, lowest, lowest, false), List.of(pos(0, 0)), List.of(), Map.of());

		assertEquals(List.of(chunk(HERE, pos(0, 0))), drain(queue));
	}

	@Test
	void aPlayerExactlyAtTheHighestChunkCoordinateIsAccepted() {
		var queue = new BackgroundSyncQueue();
		double highest = 16.0 * Integer.MAX_VALUE;

		queue.replan(null, sample(1, HERE, highest, highest, false), List.of(pos(0, 0)), List.of(), Map.of());

		assertEquals(List.of(chunk(HERE, pos(0, 0))), drain(queue));
	}

	@Test
	void aMovingPlayerIsOfferedTheChunksAheadFirst() {
		// Same distance on both sides, so only the direction of travel decides: the chunk the player is heading for
		// comes before the one behind.
		var ahead = pos(12, 0);
		var behind = pos(10, 0);

		var order = ordered(sample(7, HERE, 160.0, 0, false), sample(8, HERE, 176.0, 0, false),
			List.of(behind, ahead));

		assertEquals(List.of(chunk(HERE, ahead), chunk(HERE, behind)), order);
	}

	@Test
	void theFacingKeyProjectsTheChunkOntoTheDirectionOfTravel() {
		// The plan only ever compares these keys, so a constant added to all of them would order the same plan. The key
		// is therefore pinned by value: ahead of a player heading +x is negative, behind is positive, and a chunk level
		// with the player is exactly zero.
		assertEquals(-2.0, BackgroundSyncQueue.facingPriority(pos(12, 4), 10, 4, 1.0, 0.0), 0.0);
		assertEquals(2.0, BackgroundSyncQueue.facingPriority(pos(8, 4), 10, 4, 1.0, 0.0), 0.0);
		assertEquals(-3.0, BackgroundSyncQueue.facingPriority(pos(10, 7), 10, 4, 0.0, 1.0), 0.0);
		assertEquals(3.0, BackgroundSyncQueue.facingPriority(pos(10, 1), 10, 4, 0.0, 1.0), 0.0);
		assertEquals(0.0, BackgroundSyncQueue.facingPriority(pos(10, 4), 10, 4, 1.0, 0.0), 0.0);
	}

	@Test
	void aPlayerSampleAtTickZeroIsAccepted() {
		var queue = new BackgroundSyncQueue();

		queue.replan(null, sample(0, HERE, 0, 0, false), List.of(pos(0, 0)), List.of(), Map.of());

		assertEquals(List.of(chunk(HERE, pos(0, 0))), drain(queue));
	}
}
