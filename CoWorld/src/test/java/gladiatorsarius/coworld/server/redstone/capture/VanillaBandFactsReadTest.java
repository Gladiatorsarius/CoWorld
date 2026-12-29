package gladiatorsarius.coworld.server.redstone.capture;

import gladiatorsarius.coworld.server.redstone.BandFacts;
import gladiatorsarius.coworld.server.redstone.BandFacts.Answer;
import gladiatorsarius.coworld.server.redstone.BandFacts.Face;
import gladiatorsarius.coworld.server.redstone.BandFacts.Query;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Position;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.RedstoneWireBlock;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VanillaBandFactsReadTest {
	private static final Position CELL = new Position(-17, 3, -24);
	private static final Position NEIGHBOUR = new Position(-18, 3, -24);
	private static final Position BELOW = new Position(-17, 2, -24);
	private static final BlockPos CELL_POS = new BlockPos(-17, 3, -24);
	private static final BlockPos NEIGHBOUR_POS = new BlockPos(-18, 3, -24);
	private static final BlockPos BELOW_POS = new BlockPos(-17, 2, -24);

	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void readsTheStateAtTheFactsStatePosition() {
		var getter = ProbeGetter.of(Map.of(CELL_POS, Blocks.STONE.defaultBlockState()), Set.of(CELL_POS, NEIGHBOUR_POS));

		assertEquals(Answer.flag(true), VanillaBandFacts.read(getter,
			new BandFacts.Fact(Query.CONDUCTOR, CELL, NEIGHBOUR, null)));
	}

	@Test
	void readsAirAtTheFactsStatePosition() {
		var getter = ProbeGetter.of(Map.of(CELL_POS, Blocks.STONE.defaultBlockState()), Set.of(CELL_POS, NEIGHBOUR_POS));

		assertEquals(Answer.flag(false), VanillaBandFacts.read(getter,
			new BandFacts.Fact(Query.CONDUCTOR, NEIGHBOUR, CELL, null)));
	}

	@Test
	void readsTheDustSignalUpwardAndNotDownward() {
		var wire = Blocks.REDSTONE_WIRE.defaultBlockState().setValue(RedstoneWireBlock.POWER, 15);
		var getter = ProbeGetter.of(Map.of(CELL_POS, wire), Set.of(CELL_POS));

		assertEquals(Answer.level(15), VanillaBandFacts.read(getter,
			new BandFacts.Fact(Query.SIGNAL, CELL, CELL, Face.UP)));
		assertEquals(Answer.level(0), VanillaBandFacts.read(getter,
			new BandFacts.Fact(Query.SIGNAL, CELL, CELL, Face.DOWN)));
	}

	@Test
	void readsARedstoneBlockAsAConstantSourceOnEveryFace() {
		var getter = ProbeGetter.of(Map.of(CELL_POS, Blocks.REDSTONE_BLOCK.defaultBlockState()), Set.of(CELL_POS));

		for (var face : Face.values()) {
			assertEquals(Answer.level(15), VanillaBandFacts.read(getter,
				new BandFacts.Fact(Query.SIGNAL, CELL, CELL, face)));
			assertEquals(Answer.level(0), VanillaBandFacts.read(getter,
				new BandFacts.Fact(Query.DIRECT_SIGNAL, CELL, CELL, face)));
			assertEquals(Answer.flag(true), VanillaBandFacts.read(getter,
				new BandFacts.Fact(Query.SUPPORT, CELL, CELL, face)));
		}
		assertEquals(Answer.flag(false), VanillaBandFacts.read(getter,
			new BandFacts.Fact(Query.CONDUCTOR, CELL, CELL, null)));
	}

	@Test
	void readsAClosedShulkerBoxThroughItsOwnBlockEntity() {
		var state = Blocks.SHULKER_BOX.defaultBlockState();
		var getter = ProbeGetter.of(Map.of(CELL_POS, state),
			Map.of(CELL_POS, new ShulkerBoxBlockEntity(CELL_POS, state)), Set.of(CELL_POS));

		for (var face : Face.values()) {
			assertEquals(Answer.flag(true), VanillaBandFacts.read(getter,
				new BandFacts.Fact(Query.SUPPORT, CELL, CELL, face)));
		}
		assertEquals(Answer.flag(true), VanillaBandFacts.read(getter,
			new BandFacts.Fact(Query.CONDUCTOR, CELL, CELL, null)));
	}

	@Test
	void readsTheBelowCellFactsThroughBothCellsOfTheFact() {
		var getter = ProbeGetter.of(
			Map.of(CELL_POS, Blocks.STONE.defaultBlockState(), BELOW_POS, Blocks.REDSTONE_WIRE.defaultBlockState()),
			Set.of(CELL_POS, BELOW_POS));

		assertEquals(Answer.flag(true), VanillaBandFacts.read(getter,
			new BandFacts.Fact(Query.CONDUCTOR, CELL, BELOW, null)));
		assertEquals(Answer.flag(true), VanillaBandFacts.read(getter,
			new BandFacts.Fact(Query.SUPPORT, CELL, BELOW, Face.UP)));
	}

	@Test
	void readsTheBelowCellSupportOfAShulkerBoxAboveADustCell() {
		var state = Blocks.SHULKER_BOX.defaultBlockState();
		var getter = ProbeGetter.of(
			Map.of(CELL_POS, state, BELOW_POS, Blocks.REDSTONE_WIRE.defaultBlockState()),
			Map.of(CELL_POS, new ShulkerBoxBlockEntity(CELL_POS, state)), Set.of(CELL_POS, BELOW_POS));

		assertEquals(Answer.flag(true), VanillaBandFacts.read(getter,
			new BandFacts.Fact(Query.SUPPORT, CELL, BELOW, Face.UP)));
	}

	@Test
	void answersTheBlockEntityQuestionOnlyWhereTheStateHasOne() {
		var getter = ProbeGetter.of(
			Map.of(CELL_POS, Blocks.STONE.defaultBlockState(), NEIGHBOUR_POS, Blocks.SHULKER_BOX.defaultBlockState()),
			Set.of(CELL_POS, NEIGHBOUR_POS));

		assertNull(getter.getBlockEntity(CELL_POS));
		assertThrows(AssertionError.class, () -> getter.getBlockEntity(NEIGHBOUR_POS));
		assertThrows(AssertionError.class, () -> getter.getBlockEntity(new BlockPos(0, 0, 0)));
	}

	@Test
	void readsTheBlockEntityShapeOfACellThatHasOne() {
		var getter = ProbeGetter.of(Map.of(CELL_POS, Blocks.BARREL.defaultBlockState()), Set.of(CELL_POS));

		var shape = VanillaBandFacts.blockEntity(getter, CELL, pos -> "net.minecraft.world.level.block.entity.BarrelBlockEntity");

		assertEquals("net.minecraft.world.level.block.entity.BarrelBlockEntity", shape.type());
		assertEquals("0.0000,0.0000,0.0000,1.0000,1.0000,1.0000", shape.shape());
	}

	@Test
	void encodesABlockEntityWhoseCollisionShapeIsEmptyInsteadOfThrowing() {
		// A standing sign has a block entity and no collision box at all. Asking that empty shape for its bounds
		// throws, and the live server crashed on exactly this while capturing a band.
		var getter = ProbeGetter.of(Map.of(CELL_POS, Blocks.OAK_SIGN.defaultBlockState()), Set.of(CELL_POS));

		var shape = VanillaBandFacts.blockEntity(getter, CELL, pos -> "minecraft:sign");

		assertEquals("minecraft:sign", shape.type());
		assertEquals(BandFacts.BlockEntityShape.EMPTY, shape.shape());
		assertTrue(shape.isEmpty(), "an empty collision shape is the token empty");
	}

	@Test
	void refusesAMovingPistonWhoseCollisionShapeIsEmpty() {
		// A moving piston answers its shape from the block it carries, and vanilla answers empty when the block entity
		// is absent or of another type. The fact key does not name the carried block, so "empty" would collapse every
		// moving piston into one input; the band is refused instead.
		var state = Blocks.MOVING_PISTON.defaultBlockState();
		var getter = ProbeGetter.of(Map.of(CELL_POS, state),
			Map.of(CELL_POS, new PistonMovingBlockEntity(CELL_POS, state, Blocks.AIR.defaultBlockState(),
				Direction.EAST, true, false)),
			Set.of(CELL_POS));

		assertThrows(gladiatorsarius.coworld.server.redstone.BandFactSource.UnreadableFacts.class,
			() -> VanillaBandFacts.blockEntity(getter, CELL, pos -> "minecraft:piston_moving"));
	}

	@Test
	void reportsNoBlockEntityForACellWithoutOne() {
		var getter = ProbeGetter.of(Map.of(CELL_POS, Blocks.STONE.defaultBlockState()), Set.of(CELL_POS));

		assertNull(VanillaBandFacts.blockEntity(getter, CELL, pos -> {
			throw new AssertionError("entity lookup for a cell without a block entity");
		}));
	}

	@Test
	void refusesABlockEntityCellWhoseEntityIsNotMaterialised() {
		var getter = ProbeGetter.of(Map.of(CELL_POS, Blocks.BARREL.defaultBlockState()), Set.of(CELL_POS));

		assertThrows(gladiatorsarius.coworld.server.redstone.BandFactSource.UnreadableFacts.class,
			() -> VanillaBandFacts.blockEntity(getter, CELL, pos -> null));
	}

	@Test
	void keepsTheShapeReadInsideTheCell() {
		var getter = ProbeGetter.of(Map.of(CELL_POS, Blocks.BARREL.defaultBlockState()), Set.of(CELL_POS));

		VanillaBandFacts.blockEntity(getter, CELL, pos -> "net.minecraft.world.level.block.entity.BarrelBlockEntity");

		assertTrue(((ProbeGetter) java.lang.reflect.Proxy.getInvocationHandler(getter)).reads()
			.stream().allMatch(CELL_POS::equals));
	}
}
