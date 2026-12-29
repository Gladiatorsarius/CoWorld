package gladiatorsarius.coworld.common.protocol;

import gladiatorsarius.coworld.common.handover.HandoverRelay;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerReleaseTest {
	private static final UUID SESSION = new UUID(0, 31);
	private static final UUID PLAYER = new UUID(0, 32);

	@Test
	void aReleaseSurvivesTheCodec() {
		var release = new PlayerRelease(SESSION, PLAYER);

		var buf = new FriendlyByteBuf(Unpooled.buffer());
		PlayerRelease.CODEC.encode(buf, release);

		assertEquals(release, PlayerRelease.CODEC.decode(buf));
	}

	@Test
	void aReleaseCrossesTheHandoverLink() {
		var release = new PlayerRelease(SESSION, PLAYER);

		var frame = HandoverRelay.frame(release);

		assertEquals(HandoverRelay.PLAYER_RELEASE, frame[0], "a release has its own tag");
		var decoded = assertInstanceOf(PlayerRelease.class, HandoverRelay.payload(frame));
		assertEquals(release, decoded);
	}

	@Test
	void trailingBytesAreRefused() {
		var buf = new FriendlyByteBuf(Unpooled.buffer());
		PlayerRelease.CODEC.encode(buf, new PlayerRelease(SESSION, PLAYER));
		buf.writeByte(1);

		assertThrows(IllegalArgumentException.class, () -> PlayerRelease.CODEC.decode(buf));
	}

	@Test
	void onlyTheSessionsOwnPlayerIsThisMessages() {
		var release = new PlayerRelease(SESSION, PLAYER);

		assertTrue(release.forPlayer(SESSION, PLAYER));
		assertFalse(release.forPlayer(SESSION, new UUID(0, 33)), "another player was accepted");
		assertFalse(release.forPlayer(new UUID(0, 34), PLAYER), "another session was accepted");
	}

	@Test
	void aReleaseNamesItsOwnPayloadType() {
		assertEquals(PlayerRelease.TYPE, new PlayerRelease(SESSION, PLAYER).type(),
			"a release reports another payload type, so it would be routed as something else");
		assertEquals(PlayerRelease.ID, PlayerRelease.TYPE.id());
	}
}
