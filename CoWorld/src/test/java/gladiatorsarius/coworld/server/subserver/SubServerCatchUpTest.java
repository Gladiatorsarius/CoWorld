package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.client.deltasync.RelayedCycleApplier;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Boundary;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Change;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Frontier;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Group;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Target;
import gladiatorsarius.coworld.common.hash.PlainSlotState;
import gladiatorsarius.coworld.common.hash.ResidentChangeRecord;
import gladiatorsarius.coworld.common.protocol.CyclePackets.Cycle;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SubServerCatchUpTest {
	private static final String OVERWORLD = "minecraft:overworld";
	private static final Identifier DIMENSION = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final Chunk CHUNK = new Chunk(OVERWORLD, 2, 3);
	private static final Chunk OTHER = new Chunk(OVERWORLD, 3, 3);
	private static final ChunkPos POSITION = new ChunkPos(2, 3);
	private static final ChunkPos OTHER_POSITION = new ChunkPos(3, 3);
	private static final UUID HISTORY = new UUID(0L, 5L);
	private static final UUID GROUP = new UUID(0L, 9L);
	private static final BlockPos SLOT = new BlockPos(2 * 16 + 1, 70, 3 * 16 + 2);
	private static final String DIGEST = "a".repeat(64);

	private static byte[] payload() {
		return ResidentChangeRecord.encode(new ResidentChangeRecord.Payload(SLOT,
			new PlainSlotState("minecraft:stone"), new PlainSlotState("minecraft:andesite"), DIGEST));
	}

	private static Cycle cycle(long sequence, long tick, Map<Chunk, Boundary> chunks, Map<Target, Change> records) {
		return new Cycle(sequence, Map.of(new History(OVERWORLD, HISTORY), new Frontier(0, tick, chunks, Set.of())),
			records);
	}

	private static Cycle cycle(long sequence, long tick, long version, Map<Target, Change> records) {
		return cycle(sequence, tick, Map.of(CHUNK, new Boundary(version, 0)), records);
	}

	private static Change change(Chunk chunk, long tick, long baseVersion) {
		return new Change(chunk, 0, tick, baseVersion, payload());
	}

	private static final class Slots implements RelayedCycleApplier.Slots {
		private int writes;
		private boolean refuse;

		@Override
		public boolean write(Chunk chunk, BlockPos position, PlainSlotState from, PlainSlotState to) {
			if (refuse) return false;
			writes++;
			return true;
		}
	}

	@Test
	void aCycleThatAppliesMovesTheFrontierOfEveryChunkItNames() {
		var catchUp = new SubServerCatchUp();
		var slots = new Slots();

		var applied = catchUp.apply(cycle(1, 5, 3, Map.of(CHUNK, change(CHUNK, 5, 2))), slots);

		assertEquals(new SubServerCatchUp.Applied(1, 0, 1), applied);
		assertEquals(Optional.of(new SubServerCatchUp.Reached(5, 3)), catchUp.reached(DIMENSION, POSITION));
	}

	@Test
	void twoChunksKeepTheirOwnFrontiers() {
		var catchUp = new SubServerCatchUp();
		var slots = new Slots();
		var chunks = Map.of(CHUNK, new Boundary(3, 0), OTHER, new Boundary(7, 0));

		var applied = catchUp.apply(cycle(1, 5, chunks, Map.of(CHUNK, change(CHUNK, 5, 2),
			OTHER, change(OTHER, 5, 6))), slots);

		assertEquals(new SubServerCatchUp.Applied(2, 0, 2), applied);
		assertEquals(Optional.of(new SubServerCatchUp.Reached(5, 3)), catchUp.reached(DIMENSION, POSITION));
		assertEquals(Optional.of(new SubServerCatchUp.Reached(5, 7)), catchUp.reached(DIMENSION, OTHER_POSITION));
	}

	@Test
	void aCycleThatDroppedARecordMovesNothing() {
		var catchUp = new SubServerCatchUp();
		var slots = new Slots();
		slots.refuse = true;

		var applied = catchUp.apply(cycle(1, 5, 3, Map.of(CHUNK, change(CHUNK, 5, 2))), slots);

		assertEquals(new SubServerCatchUp.Applied(0, 1, 0), applied);
		assertTrue(catchUp.reached(DIMENSION, POSITION).isEmpty());
	}

	@Test
	void aGroupRecordIsDroppedAndMovesNothing() {
		var catchUp = new SubServerCatchUp();
		var slots = new Slots();
		var group = new Group(OVERWORLD, GROUP);
		var cycle = new Cycle(1, Map.of(new History(OVERWORLD, HISTORY),
			new Frontier(0, 5, Map.of(CHUNK, new Boundary(3, 0)), Set.of(GROUP))),
			Map.of(group, new Change(group, 1, 5, java.util.OptionalLong.empty(), payload())));

		var applied = catchUp.apply(cycle, slots);

		assertEquals(new SubServerCatchUp.Applied(0, 1, 0), applied);
		assertTrue(catchUp.reached(DIMENSION, POSITION).isEmpty());
	}

	@Test
	void aFrontierThatWouldMoveAChunkBackIsRefused() {
		var catchUp = new SubServerCatchUp();
		var slots = new Slots();
		catchUp.apply(cycle(1, 5, 3, Map.of(CHUNK, change(CHUNK, 5, 2))), slots);

		var applied = catchUp.apply(cycle(2, 4, 3, Map.of()), slots);

		assertEquals(0, applied.advanced());
		assertEquals(Optional.of(new SubServerCatchUp.Reached(5, 3)), catchUp.reached(DIMENSION, POSITION));
	}

	@Test
	void aTickThatChangedNothingStillMovesTheCompletedTick() {
		var catchUp = new SubServerCatchUp();
		var slots = new Slots();
		catchUp.apply(cycle(1, 5, 3, Map.of(CHUNK, change(CHUNK, 5, 2))), slots);

		var applied = catchUp.apply(cycle(2, 6, 3, Map.of()), slots);

		assertEquals(0, applied.records(), "an unchanged tick carries no record");
		assertEquals(1, applied.advanced());
		assertEquals(Optional.of(new SubServerCatchUp.Reached(6, 3)), catchUp.reached(DIMENSION, POSITION));
	}

	@Test
	void dropForgetsOneChunk() {
		var catchUp = new SubServerCatchUp();
		var slots = new Slots();
		catchUp.apply(cycle(1, 5, 3, Map.of(CHUNK, change(CHUNK, 5, 2))), slots);

		assertTrue(catchUp.drop(DIMENSION, POSITION));

		assertFalse(catchUp.drop(DIMENSION, POSITION));
		assertTrue(catchUp.reached(DIMENSION, POSITION).isEmpty());
		assertEquals(0, catchUp.followedChunks());
	}

	@Test
	void theSameFrontierAgainAdvancesNothing() {
		var catchUp = new SubServerCatchUp();
		var slots = new Slots();
		catchUp.apply(cycle(1, 5, 3, Map.of(CHUNK, change(CHUNK, 5, 2))), slots);

		// No records at all: the frontier is the same one, and nothing can be dropped on the way to it.
		var again = catchUp.apply(cycle(2, 5, 3, Map.of()), slots);

		assertEquals(0, again.advanced(), "a frontier that did not move was counted as advanced");
	}

	@Test
	void aChunkThisChildNeverFollowedDropsNothingAndTheCountFollowsWhatItHas() {
		var catchUp = new SubServerCatchUp();

		assertFalse(catchUp.drop(DIMENSION, POSITION), "dropping a chunk it never followed dropped something");
		assertFalse(catchUp.drop(null, POSITION), "dropping with no dimension dropped something");
		assertFalse(catchUp.drop(DIMENSION, null), "dropping with no position dropped something");
		assertEquals(0, catchUp.followedChunks(), "nothing followed yet");
		catchUp.apply(cycle(1, 5, 3, Map.of(CHUNK, change(CHUNK, 5, 2))), new Slots());
		assertEquals(1, catchUp.followedChunks(), "the count of followed chunks did not follow the cycle");
	}

	@Test
	void aFrontierAtTheFirstTickIsAllowed() {
		var reached = new SubServerCatchUp.Reached(0, 0);

		assertEquals(0, reached.completedTick(), "a frontier at tick zero is not negative");
		assertEquals(0, reached.version());
	}

}
