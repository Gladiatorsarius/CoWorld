package gladiatorsarius.coworld.common.protocol;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerPositionTest {
	private static final UUID SESSION = new UUID(0, 401);
	private static final UUID PLAYER = new UUID(0, 402);

	@Test
	void thePayloadTypeIsTheRegisteredOne() {
		var position = new PlayerPosition(SESSION, PLAYER, 1L, 0.0, 64.0, 0.0, 0.0, 0.0, 0.0, 0.0f, 0.0f, false);

		assertEquals(PlayerPosition.TYPE, position.type(), "the payload registers itself under its own type");
	}

	@Test
	void aPositionSurvivesTheCodec() {
		PlayerPosition position = new PlayerPosition(SESSION, PLAYER, 12L, 1.5, 64.0, -3.25, 0.1, -0.2, 0.3,
			90.0f, -12.5f, true);

		PlayerPosition read = roundTrip(position);

		assertEquals(position, read);
	}

	@Test
	void aNonFinitePositionIsRefused() {
		assertThrows(IllegalArgumentException.class,
			() -> new PlayerPosition(SESSION, PLAYER, 1L, Double.NaN, 64.0, 0.0, 0.0, 0.0, 0.0, 0.0f, 0.0f, false));
		assertThrows(IllegalArgumentException.class,
			() -> new PlayerPosition(SESSION, PLAYER, 1L, 0.0, Double.POSITIVE_INFINITY, 0.0, 0.0, 0.0, 0.0, 0.0f,
				0.0f, false));
		assertThrows(IllegalArgumentException.class,
			() -> new PlayerPosition(SESSION, PLAYER, 1L, 0.0, 0.0, 0.0, Double.NaN, 0.0, 0.0, 0.0f, 0.0f, false));
	}

	@Test
	void aPositionOutsideAnyWorldIsRefused() {
		assertThrows(IllegalArgumentException.class,
			() -> new PlayerPosition(SESSION, PLAYER, 1L, 40_000_000.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0f, 0.0f, false));
		assertThrows(IllegalArgumentException.class,
			() -> new PlayerPosition(SESSION, PLAYER, 1L, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 400.0f, 0.0f, false));
		assertThrows(IllegalArgumentException.class,
			() -> new PlayerPosition(SESSION, PLAYER, 1L, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0f, 91.0f, false));
	}

	@Test
	void trailingBytesAreRefused() {
		var buf = new FriendlyByteBuf(Unpooled.buffer());
		PlayerPosition.CODEC.encode(buf, position());
		buf.writeByte(7);

		assertThrows(IllegalArgumentException.class, () -> PlayerPosition.CODEC.decode(buf));
	}

	@Test
	void onlyTheSessionsOwnPlayerIsThisMessages() {
		assertTrue(position().forPlayer(SESSION, PLAYER));
		assertTrue(!position().forPlayer(SESSION, new UUID(0, 403)));
	}

	private static PlayerPosition roundTrip(PlayerPosition position) {
		var buf = new FriendlyByteBuf(Unpooled.buffer());
		PlayerPosition.CODEC.encode(buf, position);
		return PlayerPosition.CODEC.decode(buf);
	}

	private static PlayerPosition position() {
		return new PlayerPosition(SESSION, PLAYER, 1L, 0.0, 64.0, 0.0, 0.0, 0.0, 0.0, 0.0f, 0.0f, true);
	}

	@Test
	void everyBoundIsInclusiveAtItsEdge() {
		assertDoesNotThrow(() -> new PlayerPosition(SESSION, PLAYER, 0L, PlayerPosition.MAX_COORDINATE,
			PlayerPosition.MAX_COORDINATE, -PlayerPosition.MAX_COORDINATE, PlayerPosition.MAX_SPEED,
			-PlayerPosition.MAX_SPEED, PlayerPosition.MAX_SPEED, PlayerPosition.MAX_YAW, -PlayerPosition.MAX_PITCH,
			false), "a tick of zero and every coordinate, speed, yaw and pitch exactly at its bound are legal");
		assertThrows(IllegalArgumentException.class, () -> new PlayerPosition(SESSION, PLAYER, -1L, 0.0, 0.0, 0.0,
			0.0, 0.0, 0.0, 0.0f, 0.0f, false), "a negative tick is not");
		assertThrows(IllegalArgumentException.class, () -> new PlayerPosition(SESSION, PLAYER, 0L,
			PlayerPosition.MAX_COORDINATE * 2, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0f, 0.0f, false),
			"a coordinate past its bound is not");
		assertThrows(IllegalArgumentException.class, () -> new PlayerPosition(SESSION, PLAYER, 0L, 0.0, 0.0, 0.0,
			PlayerPosition.MAX_SPEED * 2, 0.0, 0.0, 0.0f, 0.0f, false), "a speed past its bound is not");
		assertThrows(IllegalArgumentException.class, () -> new PlayerPosition(SESSION, PLAYER, 0L, 0.0, 0.0, 0.0,
			0.0, 0.0, 0.0, PlayerPosition.MAX_YAW + 1.0f, 0.0f, false), "a yaw past a full turn is not");
		assertThrows(IllegalArgumentException.class, () -> new PlayerPosition(SESSION, PLAYER, 0L, 0.0, 0.0, 0.0,
			0.0, 0.0, 0.0, 0.0f, PlayerPosition.MAX_PITCH + 1.0f, false), "a pitch past the vertical is not");
	}
}
