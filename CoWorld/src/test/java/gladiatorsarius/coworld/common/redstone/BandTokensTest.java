package gladiatorsarius.coworld.common.redstone;

import net.minecraft.SharedConstants;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RepeaterBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BandTokensTest {
	private final BandTokens tokens = new BandTokens();

	@BeforeAll
	static void bootstrapRegistries() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void everyRegisteredStateRoundTrips() {
		var states = BuiltInRegistries.BLOCK.stream()
			.flatMap(block -> block.getStateDefinition().getPossibleStates().stream())
			.toList();
		assertTrue(states.size() > 10_000, "the block registry must be populated");
		assertEquals(states, states.stream().map(tokens::apply).map(tokens::resolve).toList());
	}

	@Test
	void aNullStateHasNoToken() {
		assertNull(tokens.apply(null));
	}

	/**
	 * Both caches are what make a capture allocate one token per distinct state rather than per cell, and a
	 * resolve reuse one parsed state rather than re-parsing it. Neither was reached twice in any test, so the
	 * second call is what proves the cached value is the value.
	 */
	@Test
	void aStateIsNamedFromItsCacheTheSecondTime() {
		var stone = Blocks.STONE.defaultBlockState();

		assertEquals("minecraft:stone", tokens.apply(stone));
		assertEquals("minecraft:stone", tokens.apply(stone));
	}

	@Test
	void aTokenIsResolvedFromItsCacheTheSecondTime() {
		assertEquals(Blocks.STONE.defaultBlockState(), tokens.resolve("minecraft:stone"));
		assertEquals(Blocks.STONE.defaultBlockState(), tokens.resolve("minecraft:stone"));
	}

	@Test
	void aBlockWithoutPropertiesIsItsId() {
		assertEquals("minecraft:stone", tokens.apply(Blocks.STONE.defaultBlockState()));
	}

	@Test
	void airKeepsTheReservedToken() {
		assertEquals("minecraft:air", tokens.apply(Blocks.AIR.defaultBlockState()));
	}

	@Test
	void aStateCarriesEveryPropertyInDefinitionOrder() {
		var repeater = Blocks.REPEATER.defaultBlockState()
			.setValue(RepeaterBlock.FACING, Direction.WEST)
			.setValue(RepeaterBlock.DELAY, 4);
		assertEquals("minecraft:repeater[delay=4,facing=west,locked=false,powered=false]",
			tokens.apply(repeater));
	}

	@Test
	void aPropertyTokenResolvesBackToTheState() {
		var lamp = Blocks.REDSTONE_LAMP.defaultBlockState().setValue(RedstoneLampBlock.LIT, true);
		assertEquals(lamp, tokens.resolve("minecraft:redstone_lamp[lit=true]"));
	}

	@Test
	void anUnknownBlockIdIsRefused() {
		assertNull(tokens.resolve("minecraft:no_such_block"));
	}

	@Test
	void aTokenWithoutANamespaceIsRefused() {
		assertNull(tokens.resolve("stone"));
	}

	@Test
	void aNonCanonicalBlockIdIsRefused() {
		assertNull(tokens.resolve("Minecraft:Stone"));
	}

	@Test
	void anEmptyTokenIsRefused() {
		assertNull(tokens.resolve(""));
	}

	@Test
	void aNullTokenIsRefused() {
		assertNull(tokens.resolve(null));
	}

	@Test
	void aMissingPropertyIsRefused() {
		assertNull(tokens.resolve("minecraft:redstone_lamp"));
	}

	@Test
	void anUnknownPropertyIsRefused() {
		assertNull(tokens.resolve("minecraft:redstone_lamp[lit=true,fake=1]"));
	}

	@Test
	void anUnknownPropertyValueIsRefused() {
		assertNull(tokens.resolve("minecraft:redstone_lamp[lit=yes]"));
	}

	@Test
	void aNonCanonicalPropertyValueIsRefused() {
		assertNull(tokens.resolve("minecraft:redstone_lamp[lit=TRUE]"));
	}

	@Test
	void aReorderedPropertyListIsRefused() {
		assertNull(tokens.resolve("minecraft:repeater[facing=west,delay=4,locked=false,powered=false]"));
	}

	@Test
	void aDuplicatedPropertyIsRefused() {
		assertNull(tokens.resolve("minecraft:redstone_lamp[lit=true,lit=false]"));
	}

	@Test
	void anEmptyPropertyListIsRefused() {
		assertNull(tokens.resolve("minecraft:stone[]"));
	}

	@Test
	void anUnclosedBracketIsRefused() {
		assertNull(tokens.resolve("minecraft:redstone_lamp[lit=true"));
	}

	@Test
	void aStrayClosingBracketIsRefused() {
		assertNull(tokens.resolve("minecraft:redstone_lamp]"));
	}

	@Test
	void trailingBytesAreRefused() {
		assertNull(tokens.resolve("minecraft:redstone_lamp[lit=true]x"));
	}

	@Test
	void theResolutionCacheStaysBounded() {
		var states = BuiltInRegistries.BLOCK.stream()
			.flatMap(block -> block.getStateDefinition().getPossibleStates().stream())
			.toList();
		states.stream().limit(4L * BandTokens.MAX_CACHED_TOKENS)
			.forEach(state -> tokens.resolve(tokens.apply(state)));
		assertEquals(BandTokens.MAX_CACHED_TOKENS, tokens.cachedTokens());
	}

	@Test
	void aClosingBracketWithoutAnOpeningOneIsRefused() {
		assertNull(tokens.resolve("minecraft:redstone_lamp]"));
	}

	@Test
	void aBracketPairWithNothingInsideItIsRefused() {
		assertNull(tokens.resolve("minecraft:redstone_lamp[]"));
	}

	@Test
	void aPropertyWithNoValueIsRefused() {
		assertNull(tokens.resolve("minecraft:redstone_lamp[lit=]"));
	}

	@Test
	void aPropertyWithNoNameIsRefused() {
		assertNull(tokens.resolve("minecraft:redstone_lamp[=true]"));
	}

	@Test
	void aTokenThatDoesNotEndInItsBracketIsRefused() {
		assertNull(tokens.resolve("minecraft:redstone_lamp[lit=true]x"));
	}

	@Test
	void aTokenWithATrailingCommaIsRefused() {
		assertNull(tokens.resolve("minecraft:redstone_lamp[lit=true,]"));
	}
}
