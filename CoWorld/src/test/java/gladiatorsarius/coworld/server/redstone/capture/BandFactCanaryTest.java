package gladiatorsarius.coworld.server.redstone.capture;

import gladiatorsarius.coworld.server.redstone.BandFacts;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Position;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class BandFactCanaryTest {
	private static final Position CELL = new Position(-17, 3, -24);

	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void verifiesTheCertifiedSetAgainstTheRunningArtifact() {
		assertNull(BandFactCanary.check());
	}

	@Test
	void refusesEveryPlanUntilTheCanaryPasses() {
		assertNull(VanillaBandFacts.planVerified(false, Map.of(CELL, "minecraft:stone"), -64,
			BandFactCanaryTest::resolve));
	}

	@Test
	void plansTheCertifiedCellsOnceTheCanaryPassed() {
		assertEquals(7, VanillaBandFacts.planVerified(true, Map.of(CELL, "minecraft:stone"), -64,
			BandFactCanaryTest::resolve).size());
	}

	private static BlockState resolve(String token) {
		return switch (token) {
			case "minecraft:stone" -> Blocks.STONE.defaultBlockState();
			default -> null;
		};
	}
}
