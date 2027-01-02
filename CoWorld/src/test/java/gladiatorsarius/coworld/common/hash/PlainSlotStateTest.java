package gladiatorsarius.coworld.common.hash;

import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlainSlotStateTest {
	@BeforeAll
	static void bootstrapRegistry() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void aPlainStateCarriesItsCanonicalString() {
		var stone = PlainSlotState.of(Blocks.STONE.defaultBlockState());

		assertEquals("minecraft:stone", stone.id());
		assertTrue(stone.parse(BuiltInRegistries.BLOCK).is(Blocks.STONE));
	}

	@Test
	void aPropertyBearingStateRoundTripsThroughItsString() {
		var stairs = Blocks.OAK_STAIRS.defaultBlockState()
			.setValue(net.minecraft.world.level.block.StairBlock.FACING, net.minecraft.core.Direction.EAST);

		assertEquals(stairs, PlainSlotState.of(stairs).parse(BuiltInRegistries.BLOCK));
	}

	@Test
	void aBlockEntityStateIsRefused() {
		assertThrows(IllegalArgumentException.class, () -> PlainSlotState.of(Blocks.CHEST.defaultBlockState()));
	}

	@Test
	void aLightEmittingStateIsRefused() {
		assertThrows(IllegalArgumentException.class, () -> PlainSlotState.of(Blocks.TORCH.defaultBlockState()));
	}

	@Test
	void aPairAcrossTheHeightmapClassesIsRefused() {
		assertThrows(IllegalArgumentException.class, () -> PlainSlotState.requirePair(
			Blocks.STONE.defaultBlockState(), Blocks.OAK_SLAB.defaultBlockState()));
		assertThrows(IllegalArgumentException.class, () -> PlainSlotState.requirePair(
			Blocks.OAK_SLAB.defaultBlockState(), Blocks.STONE.defaultBlockState()));
	}

	@Test
	void aPairOfPlainStatesOfTheSameClassIsAllowed() {
		PlainSlotState.requirePair(Blocks.STONE.defaultBlockState(), Blocks.ANDESITE.defaultBlockState());
		PlainSlotState.requirePair(Blocks.OAK_SLAB.defaultBlockState(),
			Blocks.OAK_SLAB.defaultBlockState().setValue(net.minecraft.world.level.block.SlabBlock.TYPE,
				net.minecraft.world.level.block.state.properties.SlabType.TOP));
	}

	@Test
	void oneStateAgainstItselfIsNotAChange() {
		assertThrows(IllegalArgumentException.class, () -> PlainSlotState.requirePair(
			Blocks.STONE.defaultBlockState(), Blocks.STONE.defaultBlockState()));
	}

	@Test
	void anUnknownOrOversizedIdIsRefused() {
		assertThrows(IllegalArgumentException.class,
			() -> new PlainSlotState("minecraft:not_a_block").parse(BuiltInRegistries.BLOCK));
		assertThrows(IllegalArgumentException.class, () -> new PlainSlotState(""));
		assertThrows(IllegalArgumentException.class, () -> new PlainSlotState(null));
		assertThrows(IllegalArgumentException.class,
			() -> new PlainSlotState("s".repeat(ResidentChangeRecord.MAX_STATE_CHARS + 1)));
	}

	@Test
	void anIdOfExactlyTheLimitIsAccepted() {
		// The limit is a maximum, not an exclusive bound: a state string of exactly the documented length is carried.
		var id = "s".repeat(ResidentChangeRecord.MAX_STATE_CHARS);

		assertEquals(id, new PlainSlotState(id).id());
	}

	@Test
	void aPairWhoseFirstStateIsNotPlainIsRefused() {
		// Glowstone is a solid block, so the heightmap classes match and the plain check is the one that has to refuse.
		assertThrows(IllegalArgumentException.class, () -> PlainSlotState.requirePair(
			Blocks.GLOWSTONE.defaultBlockState(), Blocks.STONE.defaultBlockState()));
	}

	@Test
	void aPairWhoseSecondStateIsNotPlainIsRefused() {
		assertThrows(IllegalArgumentException.class, () -> PlainSlotState.requirePair(
			Blocks.STONE.defaultBlockState(), Blocks.GLOWSTONE.defaultBlockState()));
	}

	@Test
	void refusesToCheckNothing() {
		assertThrows(NullPointerException.class, () -> PlainSlotState.of(null));
		assertThrows(NullPointerException.class, () -> PlainSlotState.requirePair(null, Blocks.STONE.defaultBlockState()));
		assertThrows(NullPointerException.class, () -> PlainSlotState.requirePair(Blocks.STONE.defaultBlockState(), null));
	}
}
