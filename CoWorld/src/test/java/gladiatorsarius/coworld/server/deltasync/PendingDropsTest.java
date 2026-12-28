package gladiatorsarius.coworld.server.deltasync;

import gladiatorsarius.coworld.common.hash.PlainSlotState;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PendingDropsTest {
	private static final Identifier WORLD = Identifier.withDefaultNamespace("overworld");
	private static final UUID PLAYER = new UUID(0L, 0xAA);
	private static final UUID OTHER_PLAYER = new UUID(0L, 0xBB);
	private static final PlainSlotState STONE = new PlainSlotState("minecraft:stone");

	@Test
	void aBreakIsDroppedOnceItsOwnersCycleConfirmsTheRemoval() {
		var drops = new PendingDrops();
		var position = new BlockPos(2, 70, 3);
		drops.broke(PLAYER, WORLD, position, STONE, 0);

		assertTrue(drops.confirmed(WORLD, chunkOf(position), Set.of()).isEmpty(),
			"a cycle that removed nothing owes nothing");
		assertTrue(drops.confirmed(WORLD, chunkOf(position), Set.of(new BlockPos(9, 70, 9))).isEmpty(),
			"another position is not this break");

		var confirmed = drops.confirmed(WORLD, chunkOf(position), Set.of(position));

		assertEquals(1, confirmed.size(), "the removal the owner confirmed is the break that is owed a drop");
		assertEquals(PLAYER, confirmed.get(0).player());
		assertEquals(STONE, confirmed.get(0).state(), "the drop is computed from the state the owner confirmed");
		assertTrue(drops.confirmed(WORLD, chunkOf(position), Set.of(position)).isEmpty(),
			"a second cycle over the same position cannot drop it twice");
	}

	@Test
	void aBreakTheOwnerNeverConfirmsIsForgottenAfterItsTimeout() {
		var drops = new PendingDrops();
		long broke = 1_000;
		drops.broke(PLAYER, WORLD, new BlockPos(2, 70, 3), STONE, broke);

		drops.expire(broke + PendingDrops.TTL_TICKS);
		assertEquals(1, drops.size(), "still inside its life");

		drops.expire(broke + PendingDrops.TTL_TICKS + 1);
		assertEquals(0, drops.size(), "a block the owner never confirmed was never removed, so nothing is owed");
	}

	@Test
	void aPlayerWhoLeavesIsOwedNothingHere() {
		var drops = new PendingDrops();
		drops.broke(PLAYER, WORLD, new BlockPos(2, 70, 3), STONE, 0);
		drops.broke(OTHER_PLAYER, WORLD, new BlockPos(4, 70, 3), STONE, 0);

		drops.forgetPlayer(PLAYER);

		assertEquals(1, drops.size());
		var remaining = drops.confirmed(WORLD, chunkOf(new BlockPos(4, 70, 3)), Set.of(new BlockPos(4, 70, 3)));
		assertEquals(OTHER_PLAYER, remaining.get(0).player());
	}

	@Test
	void oneChunkCannotHoldMoreBreaksThanItsBound() {
		var drops = new PendingDrops();
		for (int i = 0; i < PendingDrops.MAX_PER_CHUNK + 5; i++) {
			drops.broke(PLAYER, WORLD, new BlockPos(i % 16, 70, i / 16), STONE, 0);
		}

		assertEquals(PendingDrops.MAX_PER_CHUNK, drops.size(), "the oldest breaks are dropped first");
		assertTrue(drops.confirmed(WORLD, chunkOf(new BlockPos(0, 70, 3)), Set.of(new BlockPos(0, 70, 3))).isEmpty(),
			"the oldest one is no longer waiting");
	}

	private static ChunkPos chunkOf(BlockPos position) {
		return new ChunkPos(position.getX() >> 4, position.getZ() >> 4);
	}
}
