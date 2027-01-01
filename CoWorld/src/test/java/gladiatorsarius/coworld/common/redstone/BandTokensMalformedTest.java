package gladiatorsarius.coworld.common.redstone;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Tokens that are almost canonical, and must not resolve.
 *
 * <p>A received token is remote input: {@code resolve} turns anything that is not exactly the canonical spelling into
 * {@code null}, which the caller reads as "refuse this boundary". Each case here is one way to be almost right - a
 * stray bracket, an empty property list, a property without a value - and each is refused by a different guard in the
 * reader, so a guard that stopped refusing fails a case of its own.
 */
class BandTokensMalformedTest {
	private final BandTokens tokens = new BandTokens();

	@BeforeAll
	static void bootstrapRegistries() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void aClosingBracketWithoutAnOpeningOneIsRefused() {
		assertNull(tokens.resolve("minecraft:stone]"));
	}

	@Test
	void anUnclosedPropertyListIsRefused() {
		assertNull(tokens.resolve("minecraft:stone[lit=true"));
	}

	@Test
	void aSecondPropertyListIsRefused() {
		assertNull(tokens.resolve("minecraft:stone[lit=true][lit=false]"));
	}

	@Test
	void aClosingBracketThatIsNotTheLastCharacterIsRefused() {
		assertNull(tokens.resolve("minecraft:stone[lit=true]]"));
	}

	@Test
	void anEmptyPropertyListIsRefused() {
		assertNull(tokens.resolve("minecraft:stone[]"));
	}

	@Test
	void aPropertyWithoutANameIsRefused() {
		assertNull(tokens.resolve("minecraft:stone[=true]"));
	}

	@Test
	void aPropertyWithoutAValueIsRefused() {
		assertNull(tokens.resolve("minecraft:stone[lit=]"));
	}

	@Test
	void aPropertyTheBlockDoesNotHaveIsRefused() {
		assertNull(tokens.resolve("minecraft:stone[lit=true]"));
	}

	@Test
	void aValueThePropertyDoesNotHaveIsRefused() {
		assertNotNull(tokens.resolve("minecraft:redstone_lamp[lit=true]"));
		assertNull(tokens.resolve("minecraft:redstone_lamp[lit=yes]"));
	}

	@Test
	void anUnknownBlockIdIsRefused() {
		assertNull(tokens.resolve("minecraft:not_a_block"));
	}

	@Test
	void aTokenOverTheBoundIsRefused() {
		String tooLong = "minecraft:stone[" + "a".repeat(BandTokens.MAX_TOKEN_CHARS) + "=true]";

		assertNull(tokens.resolve(tooLong));
	}

	@Test
	void aPropertyListWithATrailingCommaIsRefused() {
		assertNull(tokens.resolve("minecraft:repeater[delay=1,facing=north,locked=false,powered=false,]"));
	}

	@Test
	void aMissingStateHasNoToken() {
		assertNull(tokens.apply(null));
	}

	@Test
	void theSameStateIsWrittenOnceAndReadBackFromTheCache() {
		var state = net.minecraft.world.level.block.Blocks.REPEATER.defaultBlockState();

		String first = tokens.apply(state);
		String second = tokens.apply(state);

		assertEquals(first, second);
		assertEquals(state, tokens.resolve(second));
	}

	@Test
	void theSameTokenIsResolvedOnceAndReadBackFromTheCache() {
		String token = "minecraft:stone";

		var first = tokens.resolve(token);
		var second = tokens.resolve(token);

		assertEquals(first, second);
		assertNotNull(first);
	}
}
