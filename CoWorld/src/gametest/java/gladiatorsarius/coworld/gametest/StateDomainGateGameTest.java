package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.server.config.ModStateDomains;
import gladiatorsarius.coworld.server.ownership.ChunkStateMods;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.ChunkPos;

/**
 * The state-domain gate against a loaded chunk of a live server.
 *
 * <p>docs/handover.md pins a chunk whose required behaviour is unknown, and the declaration file is how a mod says
 * what it needs. The gate reads a real chunk's block palettes, block entities and entities, so a unit test cannot
 * reach it; here the chunk is this level's own chunk and the answer is the one the claim path gets.
 */
public final class StateDomainGateGameTest {
	private static final String DECLARED = """
		{"mods": [
			{"modid": "quietmod", "domains": [{"domain": "chunk", "name": "tiles", "mode": "transferable"}]}
		]}""";

	private static ChunkPos chunkOf(GameTestHelper helper) {
		var position = helper.absolutePos(new BlockPos(8, 100, 8));
		return new ChunkPos(position.getX() >> 4, position.getZ() >> 4);
	}

	@GameTest
	public void aVanillaChunkIsNotPinned(GameTestHelper helper) {
		var level = helper.getLevel();
		var chunk = chunkOf(helper);
		level.getChunk(chunk.x(), chunk.z());

		var verdict = ChunkStateMods.answer(level, chunk, ModStateDomains.empty());

		helper.assertTrue(verdict.transferable(),
			"a chunk of vanilla blocks must not be pinned by an empty declaration, got " + verdict);
		helper.succeed();
	}

	@GameTest
	public void aDeclarationForAModThisChunkDoesNotHoldStillLetsItMove(GameTestHelper helper) {
		var level = helper.getLevel();
		var chunk = chunkOf(helper);
		level.getChunk(chunk.x(), chunk.z());

		var verdict = ChunkStateMods.answer(level, chunk, ModStateDomains.parse(DECLARED));

		helper.assertTrue(verdict.transferable(),
			"a declared mod that holds nothing in this chunk must not pin it, got " + verdict);
		helper.succeed();
	}

	@GameTest
	public void aFailedDeclarationPinsEveryChunk(GameTestHelper helper) {
		var level = helper.getLevel();
		var chunk = chunkOf(helper);
		level.getChunk(chunk.x(), chunk.z());

		var verdict = ChunkStateMods.answer(level, chunk, ModStateDomains.parse("{\"mods\": ["));

		helper.assertFalse(verdict.transferable(),
			"a malformed declaration must fail closed and pin, got " + verdict);
		helper.succeed();
	}
}
