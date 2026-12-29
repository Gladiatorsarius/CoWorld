package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.protocol.GroupPackets;
import gladiatorsarius.coworld.server.entity.ServerEntityGroupDelivery;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import gladiatorsarius.coworld.server.ownership.OwnershipSessions;
import gladiatorsarius.coworld.server.playerborder.GametestPlayers;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

/**
 * The one thing {@link ServerEntityGroupDelivery} is for: a group payload reaching the connection of the player whose
 * session owns it.
 *
 * <p>The unit tests next to the class can only prove the three refusals, because a refusal needs no player. The success
 * path needs a real {@code ServerPlayer}, and a unit test that never reaches it passes just as well when the routing
 * sends nothing at all - so the routing is proven here, against a real player on a real level.
 */
public final class EntityGroupDeliveryGameTest {
	private static final Identifier OVERWORLD = Identifier.withDefaultNamespace("overworld");
	private static final UUID LEAD = new UUID(0L, 0x21);
	private static final UUID SESSION = new UUID(0L, 0x22);

	@GameTest(maxTicks = 200)
	public void aGroupReachesTheConnectionOfTheSessionsPlayer(GameTestHelper helper) {
		ServerPlayer player = GametestPlayers.unregistered(helper);
		var sessions = new OwnershipSessions();
		sessions.bind(player.getUUID(), SESSION);
		var target = new AtomicReference<ServerPlayer>();
		var sent = new ArrayList<GroupPackets.EntityGroupState>();
		var delivery = new ServerEntityGroupDelivery(
			playerId -> playerId.equals(player.getUUID()) ? player : null,
			sessions,
			(connection, payload) -> {
				target.set(connection);
				sent.add(payload);
			});
		var payload = new GroupPackets.EntityGroupState(1L, OVERWORLD, LEAD, new ChunkPos(0, 0), 7L, 41L,
			List.of(new GroupPackets.Member(LEAD, new byte[] {1})));

		boolean delivered = delivery.send(new SubServer(SESSION), payload);

		helper.assertTrue(delivered, "the delivery refused the session's own online player");
		helper.assertTrue(target.get() == player, "the payload went to another player than the session's");
		helper.assertTrue(sent.size() == 1, "the payload was sent " + sent.size() + " times");
		helper.assertTrue(sent.getFirst() == payload, "another payload was sent than the one handed in");
		helper.succeed();
	}
}
