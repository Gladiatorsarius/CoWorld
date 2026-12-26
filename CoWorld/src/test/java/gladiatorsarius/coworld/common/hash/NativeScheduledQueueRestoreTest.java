package gladiatorsarius.coworld.common.hash;

import net.minecraft.core.BlockPos;
import net.minecraft.world.ticks.ScheduledTick;
import net.minecraft.world.ticks.TickPriority;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class NativeScheduledQueueRestoreTest {
	@Test
	void sharedCounterAdvancesOrKeepsDestinationFrontier() {
		assertEquals(41, NativeScheduledQueueRestore.checkedNextOrder(12, 41));
		assertEquals(52, NativeScheduledQueueRestore.checkedNextOrder(52, 41));
	}

	@Test
	void rejectsExhaustedAndNegativeCounters() {
		assertThrows(IllegalArgumentException.class, () -> NativeScheduledQueueRestore.checkedNextOrder(Long.MAX_VALUE, 12));
		assertThrows(IllegalArgumentException.class, () -> NativeScheduledQueueRestore.checkedNextOrder(41, -1));
	}

	@Test
	void acceptsNativeNegativePendingOrdersAndDistinctActiveOrders() {
		assertDoesNotThrow(() -> NativeScheduledQueueRestore.requireUnambiguousOrder(
			List.of(tick(1, -1), tick(2, 0), tick(3, 5)), 6));
	}

	@Test
	void rejectsOrdersThatTheNextVanillaScheduleCouldReuse() {
		assertThrows(IllegalArgumentException.class,
			() -> NativeScheduledQueueRestore.requireUnambiguousOrder(List.of(tick(1, 6)), 6));
	}

	@Test
	void declinesSameNativeOrderKeyAtDistinctPositions() {
		assertThrows(IllegalArgumentException.class,
			() -> NativeScheduledQueueRestore.requireUnambiguousOrder(List.of(tick(1, 5), tick(2, 5)), 6));
	}

	private static ScheduledTick<String> tick(int x, long order) {
		return new ScheduledTick<>("lamp", new BlockPos(x, 3, 4), 70, TickPriority.NORMAL, order);
	}
}
