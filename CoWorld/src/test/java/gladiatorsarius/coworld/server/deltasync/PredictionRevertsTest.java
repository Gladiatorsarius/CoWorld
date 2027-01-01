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
	void aNonPositiveCapTakesNothingAndKeepsTheQueue() {
		var reverts = new PredictionReverts();
		reverts.revert(PLAYER, WORLD, new BlockPos(0, 70, 0));

		assertEquals(0, reverts.drain(PLAYER, 0).size(), "a cap of zero takes nothing");
		assertEquals(0, reverts.drain(PLAYER, -1).size(), "a nonsensical cap is refused rather than throwing");
		assertEquals(1, reverts.queued(PLAYER), "nothing was dropped");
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
	void namesOnlyThePlayersThatStillHaveACorrection() {
		var reverts = new PredictionReverts();
		UUID other = new UUID(0L, 0xDD);

		assertTrue(reverts.players().isEmpty(), "nothing queued is nobody to send to");

		reverts.revert(PLAYER, WORLD, new BlockPos(0, 70, 0));
		reverts.revert(other, WORLD, new BlockPos(1, 70, 0));

		assertEquals(java.util.Set.of(PLAYER, other), reverts.players(), "every player with a correction is named");

		reverts.drain(PLAYER, 1);

		assertEquals(java.util.Set.of(other), reverts.players(), "a player whose queue is empty is not named");
	}

	@Test
	void forgetsAPlayerWhoLeft() {
		var reverts = new PredictionReverts();
		reverts.revert(PLAYER, WORLD, new BlockPos(0, 70, 0));

		reverts.forgetPlayer(PLAYER);

		assertEquals(0, reverts.queued(PLAYER), "a player who left is owed nothing here");
	}
}
