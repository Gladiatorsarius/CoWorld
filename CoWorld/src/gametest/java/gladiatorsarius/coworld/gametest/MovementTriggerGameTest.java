package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.server.ownership.MovementClaims;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.GameType;

/**
 * The movement trigger's one live seam: the sample the server takes of a real player.
 *
 * <p>docs/handover.md says a crossing ranks the chunks the player enters, with the direction of travel first. That
 * ranking is {@code MovementClaims.entered}, which takes numbers and is stated where numbers can be given, in
 * MovementClaimsTest. What a unit test cannot reach is {@code MovementClaims.standing}, which reads a player's own id,
 * position and dimension out of the game, so this asks that conversion of a real player standing in this level.
 */
public final class MovementTriggerGameTest {
	@GameTest
	public void standingReadsTheRealPlayersOwnPositionAndDimension(GameTestHelper helper) {
		var player = helper.makeMockPlayer(GameType.SURVIVAL);
		var start = helper.absolutePos(new BlockPos(8, 100, 8));
		player.setPos(start.getX() + 0.5, start.getY(), start.getZ() + 0.5);

		var standing = MovementClaims.standing(player);

		helper.assertTrue(standing.playerId().equals(player.getUUID()), "the sample names another player: " + standing);
		helper.assertTrue(standing.x() == start.getX() + 0.5 && standing.z() == start.getZ() + 0.5,
			"the sample does not carry the player's own position: " + standing);
		helper.assertTrue(standing.dimension().equals(helper.getLevel().dimension().identifier()),
			"the sample names another dimension than the player stands in: " + standing);
		helper.succeed();
	}
}
