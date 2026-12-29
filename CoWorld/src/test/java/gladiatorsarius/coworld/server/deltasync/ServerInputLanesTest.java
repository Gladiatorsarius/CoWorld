package gladiatorsarius.coworld.server.deltasync;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Boundary;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Frontier;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.common.protocol.InputPackets;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServerInputLanesTest {
	private static final Identifier WORLD = Identifier.withDefaultNamespace("overworld");
	private static final ChunkPos POSITION = new ChunkPos(1, 2);
	private static final ChunkHashComparer.ChunkKey KEY = new ChunkHashComparer.ChunkKey(WORLD, POSITION);
	private static final Chunk CHUNK = new Chunk(WORLD.toString(), 1, 2);
	private static final UUID SESSION = new UUID(0L, 0xAA);
	private static final UUID HISTORY = new UUID(0L, 7L);

	private static Map<History, Frontier> frontier(long generation, long appliedInput) {
		return Map.of(new History(WORLD.toString(), HISTORY),
			new Frontier(generation, 5, Map.of(CHUNK, new Boundary(3, appliedInput)), Set.of()));
	}

	private static InputPackets.Watermark watermark(long generation, long sequence) {
		return new InputPackets.Watermark(new InputPackets.Scope(WORLD, 1, 2, SESSION, generation), sequence);
	}

	private static InputPackets.BlockUpdate update() {
		return new InputPackets.BlockUpdate(17, 70, 34, "minecraft:andesite");
	}

	@Test
	void aChunkNothingWasEverSequencedForFloorsAtZero() {
		var lanes = new ServerInputLanes();
		lanes.joined(SESSION);

		assertEquals(Map.of(CHUNK, 0L), lanes.floors(SESSION, frontier(4, 0)));
	}

	@Test
	void anAcknowledgedSequenceBecomesTheFloorOfTheNextCycle() {
		var lanes = new ServerInputLanes();
		lanes.joined(SESSION);
		lanes.routing(SESSION).orElseThrow().forward(KEY, SESSION, 4, new UUID(0L, 1L), update());

		assertTrue(lanes.acknowledge(SESSION, watermark(4, 1)), "the owner's own route accepts its watermark");

		assertEquals(Map.of(CHUNK, 1L), lanes.floors(SESSION, frontier(4, 1)),
			"the next cycle has to carry the sequence the owner acknowledged");
	}

	@Test
	void aRouteAtAnotherGenerationLeavesTheChunkOutSoTheCycleIsRefused() {
		var lanes = new ServerInputLanes();
		lanes.joined(SESSION);
		lanes.routing(SESSION).orElseThrow().forward(KEY, SESSION, 4, new UUID(0L, 1L), update());

		assertTrue(lanes.floors(SESSION, frontier(5, 0)).isEmpty(),
			"a chunk routed to another generation has no floor this cycle may claim");
	}

	@Test
	void aWatermarkForARouteThisSessionDoesNotHaveIsRefused() {
		var lanes = new ServerInputLanes();
		lanes.joined(SESSION);

		assertFalse(lanes.acknowledge(SESSION, watermark(4, 1)));
		assertFalse(lanes.acknowledge(new UUID(0L, 0xBB), watermark(4, 1)));
	}

	@Test
	void aHandoverMovesTheTargetToTheSessionThatTookIt() {
		var lanes = new ServerInputLanes();
		var next = new UUID(0L, 0xBB);
		lanes.joined(SESSION);
		lanes.joined(next);
		lanes.routing(SESSION).orElseThrow().forward(KEY, SESSION, 4, new UUID(0L, 1L), update());

		assertTrue(lanes.handOver(KEY, SESSION, next, 5), "the target moves with the unit");

		assertTrue(lanes.routing(SESSION).orElseThrow().route(KEY).isEmpty(),
			"the session that handed the unit over no longer answers for its inputs");
		var moved = lanes.routing(next).orElseThrow().route(KEY).orElseThrow();
		assertEquals(next, moved.ownerSession());
		assertEquals(5, moved.generation(), "and the new owner's generation is the one the commit installed");
	}

	@Test
	void aPauseHoldsTheTargetOnlyForTheRouteThatOwnsIt() {
		var lanes = new ServerInputLanes();
		var other = new UUID(0L, 0xBB);
		lanes.joined(SESSION);
		lanes.joined(other);
		lanes.routing(SESSION).orElseThrow().forward(KEY, SESSION, 4, new UUID(0L, 1L), update());

		assertFalse(lanes.paused(SESSION, KEY), "a target nothing paused is not held");
		assertTrue(lanes.pause(KEY, SESSION, 4), "the owning route pauses its target");
		assertTrue(lanes.paused(SESSION, KEY), "and the action waiting on it can see that");
		assertFalse(lanes.paused(other, KEY), "another session's target is not held by this one");
		assertFalse(lanes.pause(KEY, SESSION, 5), "a target routed at another generation is not this pause");
		assertTrue(lanes.paused(SESSION, KEY), "and the target is still held at the generation it is routed to");
	}

	@Test
	void aResumeReleasesTheTargetAndOnlyItsOwnRouteCanDoIt() {
		var lanes = new ServerInputLanes();
		var other = new UUID(0L, 0xBB);
		lanes.joined(SESSION);
		lanes.joined(other);
		lanes.routing(SESSION).orElseThrow().forward(KEY, SESSION, 4, new UUID(0L, 1L), update());
		assertTrue(lanes.pause(KEY, SESSION, 4), "the target is held for an attempt");

		assertFalse(lanes.resume(KEY, SESSION, 5), "a release at another generation is not this target's");
		assertTrue(lanes.paused(SESSION, KEY), "so it is still held");
		assertTrue(lanes.resume(KEY, SESSION, 4), "the owning route releases it");
		assertFalse(lanes.paused(SESSION, KEY), "and the action waiting on it is free to go");
	}

	@Test
	void aHandoverAdoptsATargetForASessionThatHadNoRouteYet() {
		var lanes = new ServerInputLanes();
		var next = new UUID(0L, 0xBB);
		lanes.joined(SESSION);
		lanes.routing(SESSION).orElseThrow().forward(KEY, SESSION, 4, new UUID(0L, 1L), update());

		assertTrue(lanes.handOver(KEY, SESSION, next, 5), "the target moves to a session that had no route");

		var adopted = lanes.routing(next).orElseThrow().route(KEY).orElseThrow();
		assertEquals(next, adopted.ownerSession());
		assertEquals(5, adopted.generation());
	}

	@Test
	void aHandoverFromASessionWithNoRouteAtAllMovesNothing() {
		var lanes = new ServerInputLanes();

		assertFalse(lanes.handOver(KEY, SESSION, new UUID(0L, 0xBB), 5),
			"a session that never had a route has nothing to hand over");
	}

	@Test
	void aHandoverForATargetTheSourceNeverHeldMovesNothing() {
		var lanes = new ServerInputLanes();
		lanes.joined(SESSION);

		assertFalse(lanes.handOver(KEY, SESSION, new UUID(0L, 0xBB), 5),
			"nothing was sequenced for that target, so there is nothing to move");
	}

	@Test
	void aDisconnectDropsTheRoutes() {
		var lanes = new ServerInputLanes();
		lanes.joined(SESSION);
		lanes.routing(SESSION).orElseThrow().forward(KEY, SESSION, 4, new UUID(0L, 1L), update());

		lanes.disconnect(SESSION);

		assertTrue(lanes.routing(SESSION).isEmpty());
		assertFalse(lanes.acknowledge(SESSION, watermark(4, 1)));
	}
}
