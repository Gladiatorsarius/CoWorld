package gladiatorsarius.coworld.server.redstone.capture;

import gladiatorsarius.coworld.server.redstone.BandFactSource;
import gladiatorsarius.coworld.server.redstone.BandFacts;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Position;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VanillaBandFactsTest {
	private static final Position CELL = new Position(-17, 3, -24);
	private static final Position BELOW = new Position(-17, 2, -24);

	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void plansAConductorAndSixSupportFactsForACertifiedBlock() {
		assertEquals(7, plan(Map.of(CELL, "minecraft:stone")).size());
	}

	@Test
	void plansNoFactsForABlockOutsideTheCertifiedSet() {
		assertEquals(List.of(), plan(Map.of(CELL, "minecraft:chest")));
	}

	@Test
	void plansTheShapeCheckFactsForTheStateAboveADustCell() {
		var facts = plan(Map.of(CELL, "minecraft:stone", BELOW, "minecraft:redstone_wire"));

		assertTrue(facts.contains(planned(new BandFacts.Fact(BandFacts.Query.CONDUCTOR, CELL, BELOW, null))));
		assertTrue(facts.contains(planned(new BandFacts.Fact(BandFacts.Query.SUPPORT, CELL, BELOW, BandFacts.Face.UP))));
	}

	@Test
	void plansPerFaceSignalFactsForACertifiedSourceClass() {
		assertEquals(19, plan(Map.of(BELOW, "minecraft:repeater")).size());
	}

	@Test
	void plansOnlyTheUpAndDownSignalFactsForADustCell() {
		assertEquals(11, plan(Map.of(BELOW, "minecraft:redstone_wire")).size());
	}

	@Test
	void plansPerFaceSignalFactsForARedstoneBlock() {
		var facts = plan(Map.of(CELL, "minecraft:redstone_block"));

		assertEquals(19, facts.size());
		for (var face : BandFacts.Face.values()) {
			assertTrue(facts.contains(planned(new BandFacts.Fact(BandFacts.Query.SIGNAL, CELL, CELL, face))));
			assertTrue(facts.contains(planned(new BandFacts.Fact(BandFacts.Query.DIRECT_SIGNAL, CELL, CELL, face))));
		}
	}

	@Test
	void plansNoSignalFactsForAComparator() {
		assertEquals(7, plan(Map.of(BELOW, "minecraft:comparator")).size());
	}

	@Test
	void plansNoFactsForATokenTheAdapterCannotResolve() {
		assertEquals(List.of(), plan(Map.of(CELL, "test:unknown")));
	}

	@Test
	void plansPerFaceSignalFactsForACertifiedSource() {
		var facts = plan(Map.of(BELOW, "minecraft:redstone_wire"));

		assertTrue(facts.contains(planned(new BandFacts.Fact(BandFacts.Query.SIGNAL, BELOW, BELOW, BandFacts.Face.UP))));
		assertTrue(facts.contains(planned(
			new BandFacts.Fact(BandFacts.Query.DIRECT_SIGNAL, BELOW, BELOW, BandFacts.Face.DOWN))));
	}

	@Test
	void plansNoSignalFactsForANonSourceBlock() {
		var facts = plan(Map.of(CELL, "minecraft:stone"));

		assertFalse(facts.contains(planned(new BandFacts.Fact(BandFacts.Query.SIGNAL, CELL, CELL, BandFacts.Face.UP))));
	}

	private static List<BandFactSource.PlannedFact> plan(Map<Position, String> states) {
		return VanillaBandFacts.planFacts(states, -64, VanillaBandFactsTest::resolve);
	}

	private static BandFactSource.PlannedFact planned(BandFacts.Fact fact) {
		return BandFactSource.PlannedFact.of(fact);
	}

	private static BlockState resolve(String token) {
		return switch (token) {
			case "minecraft:stone" -> Blocks.STONE.defaultBlockState();
			case "minecraft:redstone_wire" -> Blocks.REDSTONE_WIRE.defaultBlockState();
			case "minecraft:chest" -> Blocks.CHEST.defaultBlockState();
			case "minecraft:repeater" -> Blocks.REPEATER.defaultBlockState();
			case "minecraft:comparator" -> Blocks.COMPARATOR.defaultBlockState();
			case "minecraft:redstone_block" -> Blocks.REDSTONE_BLOCK.defaultBlockState();
			default -> null;
		};
	}
}
