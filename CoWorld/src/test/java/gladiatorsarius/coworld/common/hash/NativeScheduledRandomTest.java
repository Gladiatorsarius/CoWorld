package gladiatorsarius.coworld.common.hash;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NativeScheduledRandomTest {
	private static final ChunkPos WEST = new ChunkPos(-1, 0);
	private static final ChunkPos EAST = new ChunkPos(0, 0);
	private static final BlockPos POS = new BlockPos(-3, 64, 3);
	private static final RngCapture.PartitionState INITIAL = new RngCapture.PartitionState(
		new RngCapture.State("legacy", 97, false, 0), 12);

	@Test
	void scopedDrawDoesNotAdvanceNeighborPartition() {
		var partitions = new RngCapture.Partitions();
		partitions.install(WEST, INITIAL);
		partitions.install(EAST, INITIAL);
		var claim = NativeScheduledRandom.claim(partitions, WEST, POS);

		claim.take(POS).nextInt(3);

		assertNotEquals(INITIAL, partitions.require(WEST).capture());
		assertEquals(INITIAL, partitions.require(EAST).capture());
		assertEquals(INITIAL.positionState(), partitions.require(WEST).positions().state());
	}

	@Test
	void restoresNextScheduledDrawFromCapturedState() {
		var live = new RngCapture.Partitions();
		live.install(WEST, INITIAL);
		NativeScheduledRandom.claim(live, WEST, POS).take(POS).nextInt(3);
		NativeScheduledRandom.claim(live, WEST, POS).take(POS).nextInt(21);
		var restored = new RngCapture.Partitions();
		restored.install(WEST, live.require(WEST).capture());

		assertEquals(NativeScheduledRandom.claim(live, WEST, POS).take(POS).nextLong(),
			NativeScheduledRandom.claim(restored, WEST, POS).take(POS).nextLong());
	}

	@Test
	void leavesUnclaimedCallbackOnItsVanillaSource() {
		RandomSource vanilla = RandomSource.create(17);

		assertSame(vanilla, NativeScheduledRandom.select(null, POS, vanilla));
	}

	@Test
	void declinesMissingPartitionInsteadOfUsingVanillaRandom() {
		var partitions = new RngCapture.Partitions();

		assertThrows(IllegalStateException.class, () -> NativeScheduledRandom.claim(partitions, WEST, POS));
	}

	@Test
	void declinesWrongPositionBeforeConsumingClaim() {
		var partitions = new RngCapture.Partitions();
		partitions.install(WEST, INITIAL);
		var claim = NativeScheduledRandom.claim(partitions, WEST, POS);

		assertThrows(IllegalStateException.class,
			() -> NativeScheduledRandom.select(claim, POS.above(), RandomSource.create(17)));
		assertFalse(claim.consumed());
		assertEquals(INITIAL, partitions.require(WEST).capture());
	}

	@Test
	void declinesSecondUse() {
		var partitions = new RngCapture.Partitions();
		partitions.install(WEST, INITIAL);
		var claim = NativeScheduledRandom.claim(partitions, WEST, POS);
		NativeScheduledRandom.select(claim, POS, RandomSource.create(17));

		assertTrue(claim.consumed());
		assertThrows(IllegalStateException.class,
			() -> NativeScheduledRandom.select(claim, POS, RandomSource.create(17)));
	}

	@Test
	void declinesCrossChunkAndHorizontalBorder() {
		var partitions = new RngCapture.Partitions();
		partitions.install(WEST, INITIAL);

		assertThrows(IllegalArgumentException.class, () -> NativeScheduledRandom.claim(partitions, EAST, POS));
		assertThrows(IllegalArgumentException.class,
			() -> NativeScheduledRandom.claim(partitions, WEST, new BlockPos(-1, 64, 3)));
	}

	@Test
	void reservesRescheduleWithoutExhaustingSnapshotSubTickCounter() {
		assertFalse(NativeScheduledRandom.canReschedule(-1));
		assertTrue(NativeScheduledRandom.canReschedule(Long.MAX_VALUE - 2));
		assertFalse(NativeScheduledRandom.canReschedule(Long.MAX_VALUE - 1));
		assertFalse(NativeScheduledRandom.canReschedule(Long.MAX_VALUE));
	}

	@Test
	void failsClosedWhenNativeLightCouldAllowMelting() {
		assertTrue(NativeScheduledRandom.melts(8, 2, 2));
		assertFalse(NativeScheduledRandom.melts(7, 2, 2));
	}
}
