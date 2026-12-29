package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.server.ownership.MovementClaims;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;

import java.util.List;

/**
 * The movement trigger against a real player in a loaded level.
 *
 * <p>docs/handover.md says a crossing ranks the chunks the player enters, with the direction of travel first. The
 * trigger reads a player's own coordinates and chunk, so the unit test can only feed it numbers; here it reads a real
 * player standing at real positions in this level, and the chunks it names are the level's own chunks.
 */
public final class MovementTriggerGameTest {
	@GameTest
	public void aRealPlayerCrossingNamesTheChunkAheadThenTheChunkEntered(GameTestHelper helper) {
		var level = helper.getLevel();
		var player = helper.makeMockPlayer(GameType.SURVIVAL);
		var start = helper.absolutePos(new BlockPos(8, 100, 8));
		player.setPos(start.getX() + 0.5, start.getY(), start.getZ() + 0.5);
		var claims = new MovementClaims();
		var first = new ChunkPos(start.getX() >> 4, start.getZ() >> 4);
		var entered = new ChunkPos(first.x() + 1, first.z());

		claims.entered(List.of(MovementClaims.standing(player)));
		player.setPos(entered.x() * 16 + 8.5, start.getY(), entered.z() * 16 + 8.5);
		var seeds = claims.entered(List.of(MovementClaims.standing(player)));

		helper.assertTrue(seeds.size() == 2, "a crossing must name the chunk ahead and the chunk entered, got "
			+ seeds);
		helper.assertTrue(seeds.getFirst().member().equals(new ChunkPos(entered.x() + 1, entered.z())),
			"the chunk ahead of the movement must be ranked first, got " + seeds.getFirst());
		helper.assertTrue(seeds.get(1).member().equals(entered),
			"the chunk the player entered must be ranked second, got " + seeds.get(1));
		helper.assertTrue(seeds.getFirst().dimension().equals(level.dimension().identifier()),
			"the seeds must name this level's dimension, got " + seeds.getFirst().dimension());
		helper.succeed();
	}

	@GameTest
	public void aPlayerStandingStillNamesNoChunk(GameTestHelper helper) {
		var player = helper.makeMockPlayer(GameType.SURVIVAL);
		var start = helper.absolutePos(new BlockPos(24, 100, 24));
		player.setPos(start.getX() + 0.5, start.getY(), start.getZ() + 0.5);
		var claims = new MovementClaims();

		claims.entered(List.of(MovementClaims.standing(player)));
		player.setPos(start.getX() + 0.9, start.getY(), start.getZ() + 0.9);
		var seeds = claims.entered(List.of(MovementClaims.standing(player)));

		helper.assertTrue(seeds.isEmpty(), "a player inside one chunk must not name a chunk, got " + seeds);
		helper.succeed();
	}
}
