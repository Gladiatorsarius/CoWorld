package gladiatorsarius.coworld.server.entity;

import gladiatorsarius.coworld.common.protocol.GroupPackets;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import gladiatorsarius.coworld.server.ownership.OwnershipSessions;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;

class ServerEntityGroupDeliveryTest {
	private static final Identifier OVERWORLD = Identifier.parse("minecraft:overworld");
	private static final UUID LEAD = new UUID(0L, 0x11);
	private static final UUID PLAYER = new UUID(0L, 0xAA);
	private static final UUID SESSION = new UUID(0L, 0xBB);

	private static GroupPackets.EntityGroupState group() {
		return new GroupPackets.EntityGroupState(1L, OVERWORLD, LEAD, new ChunkPos(0, 0), 7L, 41L,
			List.of(new GroupPackets.Member(LEAD, new byte[] {1})));
	}

	@Test
	void aRealServerDestinationNeedsNoPayload() {
		var delivery = new ServerEntityGroupDelivery(playerId -> null, new OwnershipSessions(),
			(player, payload) -> { throw new IllegalStateException("nothing is sent to the real server"); });

		assertFalse(delivery.send(RealServer.INSTANCE, group()));
	}

	@Test
	void aSessionWithNoPlayerBehindItIsRefused() {
		var delivery = new ServerEntityGroupDelivery(playerId -> null, new OwnershipSessions(),
			(player, payload) -> { throw new IllegalStateException("nobody is there to receive it"); });

		assertFalse(delivery.send(new SubServer(SESSION), group()));
	}

	@Test
	void aPlayerWhoIsNoLongerOnlineIsRefused() {
		var sessions = new OwnershipSessions();
		sessions.bind(PLAYER, SESSION);
		var delivery = new ServerEntityGroupDelivery(playerId -> null, sessions,
			(player, payload) -> { throw new IllegalStateException("the player is gone"); });

		assertFalse(delivery.send(new SubServer(SESSION), group()));
	}
}
