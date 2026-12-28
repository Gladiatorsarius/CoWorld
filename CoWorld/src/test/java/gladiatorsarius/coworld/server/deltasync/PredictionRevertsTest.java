package gladiatorsarius.coworld.server.deltasync;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

class PredictionRevertsTest {
	private static final Identifier WORLD = Identifier.withDefaultNamespace("overworld");
	private static final UUID PLAYER = new UUID(0L, 0xCC);

	@Test
	void drainsAtMostTheCapAndKeepsTheRestQueued() {
		var reverts = new PredictionReverts();
		for (int x = 0; x < 5; x++) {
			reverts.revert(PLAYER, WORLD, new BlockPos(x, 70, 0));
		}

		var first = reverts.drain(PLAYER, 2);

		assertEquals(2, first.size(), "the cap bounds what one tick sends");
		assertEquals(new BlockPos(0, 70, 0), first.getFirst().position(), "oldest first");
		assertEquals(3, reverts.queued(PLAYER), "what the cap defers stays queued rather than being dropped");
		assertEquals(3, reverts.drain(PLAYER, 10).size(), "and the next tick continues where this one stopped");
		assertEquals(0, reverts.queued(PLAYER));
	}

	@Test
	void aDrainOfExactlyTheQueueSizeTakesAllOfIt() {
		var reverts = new PredictionReverts();
		reverts.revert(PLAYER, WORLD, new BlockPos(0, 70, 0));
		reverts.revert(PLAYER, WORLD, new BlockPos(1, 70, 0));

		assertEquals(2, reverts.drain(PLAYER, 2).size(), "a cap equal to the queue takes the queue, not one more");
	}

	@Test
	void aCapOfZeroSendsNothing() {
		var reverts = new PredictionReverts();
		reverts.revert(PLAYER, WORLD, new BlockPos(0, 70, 0));

		assertEquals(0, reverts.drain(PLAYER, 0).size(), "a cap of zero is a tick that sends nothing");
		assertEquals(1, reverts.queued(PLAYER), "and leaves the queue alone");
	}

	@Test
	void refusesToQueueBeyondItsBound() {
		var reverts = new PredictionReverts();
		for (int x = 0; x < PredictionReverts.MAX_QUEUED; x++) {
			assertTrue(reverts.revert(PLAYER, WORLD, new BlockPos(x, 70, 0)));
		}

		assertFalse(reverts.revert(PLAYER, WORLD, new BlockPos(0, 70, 1)),
			"a full queue is refused so the caller can say so instead of losing a correction silently");
	}

	@Test
	void forgetsAPlayerWhoLeft() {
		var reverts = new PredictionReverts();
		reverts.revert(PLAYER, WORLD, new BlockPos(0, 70, 0));

		reverts.forgetPlayer(PLAYER);

		assertEquals(0, reverts.queued(PLAYER), "a player who left is owed nothing here");
	}
}
