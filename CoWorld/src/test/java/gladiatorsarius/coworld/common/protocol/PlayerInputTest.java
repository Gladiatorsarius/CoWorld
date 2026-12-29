package gladiatorsarius.coworld.common.protocol;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Input;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerInputTest {
	private static final UUID SESSION = new UUID(0, 81);
	private static final UUID PLAYER = new UUID(0, 82);
	private static final Input KEYS = new Input(true, false, false, false, true, false, true);

	@Test
	void thePayloadTypeIsTheRegisteredOne() {
		var input = new PlayerInput(SESSION, PLAYER, 1L, KEYS, 0.0f, 0.0f);

		assertEquals(PlayerInput.TYPE, input.type(), "the payload registers itself under its own type");
	}

	@Test
	void aPlayerInputRoundTrips() {
		var input = new PlayerInput(SESSION, PLAYER, 40L, KEYS, 12.5f, -30.0f);
		FriendlyByteBuf buf = Wire.buffer();

		PlayerInput.CODEC.encode(buf, input);
		var decoded = PlayerInput.CODEC.decode(buf);

		assertEquals(SESSION, decoded.sessionId());
		assertEquals(PLAYER, decoded.playerId());
		assertEquals(40L, decoded.tick());
		assertEquals(KEYS, decoded.keys(), "the game's own input survives the hop");
		assertEquals(12.5f, decoded.yaw());
		assertEquals(-30.0f, decoded.pitch());
	}

	@Test
	void aRotationThatIsNotANumberIsRefused() {
		Check.rejects(() -> new PlayerInput(SESSION, PLAYER, 1L, KEYS, Float.NaN, 0.0f));
		Check.rejects(() -> new PlayerInput(SESSION, PLAYER, 1L, KEYS, 0.0f, Float.POSITIVE_INFINITY));
	}

	@Test
	void aRotationBeyondTheWorldIsRefused() {
		Check.rejects(() -> new PlayerInput(SESSION, PLAYER, 1L, KEYS, PlayerInput.MAX_YAW + 1.0f, 0.0f));
		Check.rejects(() -> new PlayerInput(SESSION, PLAYER, 1L, KEYS, 0.0f, PlayerInput.MAX_PITCH + 1.0f));
		Check.accepts(() -> new PlayerInput(SESSION, PLAYER, 1L, KEYS, PlayerInput.MAX_YAW, -PlayerInput.MAX_PITCH));
	}

	@Test
	void aNegativeTickAndAMissingIdentityAreRefused() {
		Check.rejects(() -> new PlayerInput(SESSION, PLAYER, -1L, KEYS, 0.0f, 0.0f));
		assertThrows(NullPointerException.class, () -> new PlayerInput(null, PLAYER, 1L, KEYS, 0.0f, 0.0f));
		assertThrows(NullPointerException.class, () -> new PlayerInput(SESSION, null, 1L, KEYS, 0.0f, 0.0f));
		assertThrows(NullPointerException.class, () -> new PlayerInput(SESSION, PLAYER, 1L, null, 0.0f, 0.0f));
	}

	@Test
	void trailingBytesAreRefused() {
		FriendlyByteBuf buf = Wire.buffer();
		PlayerInput.CODEC.encode(buf, new PlayerInput(SESSION, PLAYER, 1L, KEYS, 0.0f, 0.0f));
		buf.writeByte(0);

		Check.rejects(() -> PlayerInput.CODEC.decode(buf));
	}

	@Test
	void aMessageIsOnlyForItsOwnSessionsPlayer() {
		var input = new PlayerInput(SESSION, PLAYER, 1L, KEYS, 0.0f, 0.0f);

		assertTrue(input.forPlayer(SESSION, PLAYER));
		assertFalse(input.forPlayer(new UUID(0, 83), PLAYER), "another session may not apply it");
		assertFalse(input.forPlayer(SESSION, new UUID(0, 84)), "another player may not have it");
	}

	@Test
	void everyBoundIsInclusiveAtItsEdge() {
		assertDoesNotThrow(() -> new PlayerInput(SESSION, PLAYER, 0L, KEYS, PlayerInput.MAX_YAW,
			-PlayerInput.MAX_PITCH), "a tick of zero and a yaw and pitch exactly at their bounds are legal");
		assertThrows(IllegalArgumentException.class,
			() -> new PlayerInput(SESSION, PLAYER, -1L, KEYS, 0.0f, 0.0f), "a negative tick is not");
		assertThrows(IllegalArgumentException.class,
			() -> new PlayerInput(SESSION, PLAYER, 0L, KEYS, PlayerInput.MAX_YAW + 1.0f, 0.0f),
			"a yaw past a full turn is not");
		assertThrows(IllegalArgumentException.class,
			() -> new PlayerInput(SESSION, PLAYER, 0L, KEYS, 0.0f, PlayerInput.MAX_PITCH + 1.0f),
			"a pitch past the vertical is not");
	}
}
