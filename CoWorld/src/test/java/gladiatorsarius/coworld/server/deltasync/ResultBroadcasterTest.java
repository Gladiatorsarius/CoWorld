package gladiatorsarius.coworld.server.deltasync;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Boundary;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Change;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Frontier;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Header;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Target;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResultBroadcasterTest {
	private static final UUID PRODUCER = new UUID(0, 1);
	private static final UUID VIEWER = new UUID(0, 2);
	private static final History HISTORY = new History("minecraft:overworld", new UUID(0, 3));
	private static final Chunk A = new Chunk("minecraft:overworld", 0, 0);
	private static final Chunk B = new Chunk("minecraft:overworld", 1, 0);
	private static final byte[] PAYLOAD = {9, 9};

	private static Header header(long version) {
		return new Header(2, Map.of(HISTORY, new Frontier(7, 5,
			Map.of(A, new Boundary(version, 0), B, new Boundary(3, 0)), Set.of())), Set.of(A), 100);
	}

	private static Map<Target, Change> records() {
		return Map.of(A, new Change(A, 7, 5, 0, PAYLOAD));
	}

	private static ResultBroadcaster.Subscriber viewer(Chunk... chunks) {
		return new ResultBroadcaster.Subscriber(VIEWER, Set.of(chunks));
	}

	@Test
	void routesAChangedChunkToASubscriberThatHasIt() {
		var plan = new ResultBroadcaster().plan(header(1), records(), PRODUCER, List.of(viewer(A)));
		assertEquals(Map.of(VIEWER, Set.of(A)), plan.deliveries());
		assertTrue(plan.unrouted().isEmpty());
	}

	@Test
	void neverRoutesBackToTheProducingSession() {
		var producer = new ResultBroadcaster.Subscriber(PRODUCER, Set.of(A));
		var plan = new ResultBroadcaster().plan(header(1), records(), PRODUCER, List.of(producer));
		assertTrue(plan.deliveries().isEmpty());
		assertEquals(Set.of(A), plan.unrouted());
	}

	@Test
	void reportsAChangedChunkNobodyHasAsUnrouted() {
		var plan = new ResultBroadcaster().plan(header(1), records(), PRODUCER, List.of(viewer(B)));
		assertTrue(plan.deliveries().isEmpty());
		assertEquals(Set.of(A), plan.unrouted());
	}

	@Test
	void skipsAVersionTheSubscriberAlreadyReceived() {
		var broadcaster = new ResultBroadcaster();
		broadcaster.plan(header(1), records(), PRODUCER, List.of(viewer(A)));
		var repeat = broadcaster.plan(header(1), records(), PRODUCER, List.of(viewer(A)));
		assertTrue(repeat.deliveries().isEmpty());
		assertEquals(Set.of(A), repeat.unrouted());
	}

	@Test
	void deliversANewerVersionOfTheSameChunk() {
		var broadcaster = new ResultBroadcaster();
		broadcaster.plan(header(1), records(), PRODUCER, List.of(viewer(A)));
		assertEquals(Map.of(VIEWER, Set.of(A)), broadcaster.plan(header(2), records(), PRODUCER, List.of(viewer(A))).deliveries());
	}

	@Test
	void rejectsADuplicateSubscriberSession() {
		var broadcaster = new ResultBroadcaster();
		assertThrows(IllegalArgumentException.class,
			() -> broadcaster.plan(header(1), records(), PRODUCER, List.of(viewer(A), viewer(A))));
	}

	@Test
	void rejectsRecordsThatDoNotMatchTheInventory() {
		var broadcaster = new ResultBroadcaster();
		assertThrows(IllegalArgumentException.class,
			() -> broadcaster.plan(header(1), Map.of(), PRODUCER, List.of(viewer(A))));
	}
}
