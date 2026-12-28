package gladiatorsarius.coworld.client.deltasync;

import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RelayedSlotReconciliationTest {
	@BeforeAll
	static void bootstrapRegistry() {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
	}

	@Test
	void aSlotHoldingTheExpectedStateIsWritten() {
		assertEquals(RelayedSlotReconciliation.Decision.WRITE, RelayedSlotReconciliation.decide(
			Blocks.STONE.defaultBlockState(), Blocks.STONE.defaultBlockState(), Blocks.ANDESITE.defaultBlockState()));
	}

	@Test
	void aSlotAlreadyHoldingTheTargetIsAppliedWithoutAWrite() {
		assertEquals(RelayedSlotReconciliation.Decision.ALREADY_APPLIED, RelayedSlotReconciliation.decide(
			Blocks.ANDESITE.defaultBlockState(), Blocks.STONE.defaultBlockState(), Blocks.ANDESITE.defaultBlockState()),
			"a player's own prediction already put the target state there");
	}

	@Test
	void aSlotHoldingNeitherStateIsRefused() {
		assertEquals(RelayedSlotReconciliation.Decision.REFUSED, RelayedSlotReconciliation.decide(
			Blocks.DIRT.defaultBlockState(), Blocks.STONE.defaultBlockState(), Blocks.ANDESITE.defaultBlockState()));
	}
}
