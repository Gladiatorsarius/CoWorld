package gladiatorsarius.coworld.common.hash;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.ticks.LevelChunkTicks;
import net.minecraft.world.ticks.LevelTicks;
import net.minecraft.world.ticks.ScheduledTick;

import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NativeScheduledTickBoundaryTest {
	private static final ChunkPos POS = new ChunkPos(-1, 0);
	private static final BlockPos BLOCK = new BlockPos(-1, 2, 0);

	@BeforeAll
	static void verifyAccessorShape() throws AdapterAccessor.Mismatch {
		NativeScheduledTickBoundary.verify();
	}

	@Test
	void resolvesItsAccessorsOnceAndRefusesUntilItHas() throws AdapterAccessor.Mismatch {
		var world = new LevelTicks<String>(ignored -> true);
		var chunk = new LevelChunkTicks<String>();
		world.addContainer(POS, chunk);
		NativeScheduledTickBoundary.reset();
		try {
			var refused = assertThrows(IllegalStateException.class,
				() -> NativeScheduledTickBoundary.requireConsistent(POS, world, chunk));
			assertEquals("scheduled tick boundary accessors unavailable", refused.getMessage(),
				"a check before the accessors are resolved must say so instead of reading an unset field");
			NativeScheduledTickBoundary.verify();
			assertDoesNotThrow(() -> NativeScheduledTickBoundary.requireConsistent(POS, world, chunk),
				"one verify must be enough for every check after it");
		} finally {
			NativeScheduledTickBoundary.verify();
		}
	}

	@Test
	void acceptsEmptyRegisteredContainer() {
		var world = new LevelTicks<String>(ignored -> true);
		var chunk = new LevelChunkTicks<String>();
		world.addContainer(POS, chunk);
		assertDoesNotThrow(() -> NativeScheduledTickBoundary.requireConsistent(POS, world, chunk));
	}

	@Test
	void acceptsIndexedFutureTickAndLeavesItUnchanged() {
		var world = new LevelTicks<String>(ignored -> true);
		var chunk = new LevelChunkTicks<String>();
		world.addContainer(POS, chunk);
		world.schedule(new ScheduledTick<>("lamp", BLOCK, 10, 12));
		assertDoesNotThrow(() -> NativeScheduledTickBoundary.requireConsistent(POS, world, chunk));
		assertEquals(10, chunk.peek().triggerTick());
		assertEquals(12, chunk.peek().subTickOrder());
	}

	@Test
	void rejectsRegisteredContainerFromAnotherChunkObject() {
		var world = new LevelTicks<String>(ignored -> true);
		world.addContainer(POS, new LevelChunkTicks<>());
		assertThrows(IllegalStateException.class,
			() -> NativeScheduledTickBoundary.requireConsistent(POS, world, new LevelChunkTicks<>()));
	}

	@Test
	void declinesCaptureDuringNativeTickDispatchAndAcceptsAfterCleanup() {
		var world = new LevelTicks<String>(ignored -> true);
		var chunk = new LevelChunkTicks<String>();
		world.addContainer(POS, chunk);
		world.schedule(new ScheduledTick<>("lamp", BLOCK, 10, 12));
		var checked = new AtomicBoolean();
		world.tick(10, 1, (pos, id) -> {
			assertThrows(IllegalStateException.class, () -> NativeScheduledTickBoundary.requireConsistent(POS, world, chunk));
			checked.set(true);
		});
		assertTrue(checked.get());
		assertDoesNotThrow(() -> NativeScheduledTickBoundary.requireConsistent(POS, world, chunk));
	}

	@Test
	void rejectsDueIndexThatStillPointsAtARemovedTick() {
		var world = new LevelTicks<String>(ignored -> true);
		var chunk = new LevelChunkTicks<String>();
		world.addContainer(POS, chunk);
		world.schedule(new ScheduledTick<>("lamp", BLOCK, 10, 12));
		chunk.poll();
		assertThrows(IllegalStateException.class, () -> NativeScheduledTickBoundary.requireConsistent(POS, world, chunk));
	}
}
