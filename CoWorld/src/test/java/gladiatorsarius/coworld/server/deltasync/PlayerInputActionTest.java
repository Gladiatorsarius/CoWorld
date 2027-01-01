package gladiatorsarius.coworld.server.deltasync;

import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerInputActionTest {
	@Test
	void aWriteIsAPlayersOnlyWhileItsActionRuns() {
		assertFalse(PlayerInputAction.active(), "no action is in progress outside one");

		PlayerInputAction.begin(new java.util.UUID(0L, 1L), 7L);
		try {
			assertTrue(PlayerInputAction.active());
		} finally {
			PlayerInputAction.end();
		}

		assertFalse(PlayerInputAction.active(), "the mark does not outlive the action it was set for");
	}

	@Test
	void anotherThreadsActionDoesNotMarkThisThreadsWrites() throws Exception {
		var seen = new AtomicBoolean(true);
		var thread = new Thread(() -> {
			PlayerInputAction.begin(new java.util.UUID(0L, 1L), 7L);
			try {
				seen.set(PlayerInputAction.active());
			} finally {
				PlayerInputAction.end();
			}
		});
		thread.start();
		thread.join();

		assertTrue(seen.get(), "the action's own thread sees the mark");
		assertFalse(PlayerInputAction.active(), "a write on this thread is not that action's");
	}

	@Test
	void thePlayerOfAnActionInProgressIsTheOneWhoStartedIt() {
		var player = new UUID(0L, 77L);
		PlayerInputAction.begin(player, 9L);
		try {
			assertEquals(player, PlayerInputAction.player());
		} finally {
			PlayerInputAction.end();
		}
	}

	@Test
	void askingForAPlayerOutsideAnActionIsRefused() {
		assertThrows(IllegalStateException.class, PlayerInputAction::player);
	}

	@Test
	void theSameActionMakesTheSameCauseTwiceAndALaterOneDoesNot() {
		var position = new net.minecraft.core.BlockPos(2, 70, 3);
		var dimension = net.minecraft.resources.Identifier.withDefaultNamespace("overworld");

		PlayerInputAction.begin(new java.util.UUID(0L, 1L), 7L);
		var first = PlayerInputAction.cause(dimension, position, "minecraft:stone");
		var second = PlayerInputAction.cause(dimension, position, "minecraft:stone");
		PlayerInputAction.end();
		PlayerInputAction.begin(new java.util.UUID(0L, 1L), 8L);
		var nextTick = PlayerInputAction.cause(dimension, position, "minecraft:stone");
		PlayerInputAction.end();

		assertEquals(first, second, "the same action making the same write twice is one action");
		assertNotEquals(first, nextTick, "the same write on a later tick is a different action");
	}

	@Test
	void aCauseOutsideAnActionIsRefused() {
		assertThrows(IllegalStateException.class, () -> PlayerInputAction.cause(
			net.minecraft.resources.Identifier.withDefaultNamespace("overworld"),
			new net.minecraft.core.BlockPos(0, 0, 0), "minecraft:stone"));
	}
}
