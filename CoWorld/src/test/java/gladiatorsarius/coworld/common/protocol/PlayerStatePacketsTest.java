package gladiatorsarius.coworld.common.protocol;

import gladiatorsarius.coworld.common.protocol.PlayerStatePackets.Effect;
import gladiatorsarius.coworld.common.protocol.PlayerStatePackets.Transfer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerStatePacketsTest {
	private static final UUID PLAYER = new UUID(0, 11);
	private static final UUID SESSION = new UUID(0, 12);
	private static final Identifier OVERWORLD = Identifier.withDefaultNamespace("overworld");
	private static final Identifier SPEED = Identifier.withDefaultNamespace("speed");

	@Test
	void aTransferRoundTripsEveryField() {
		Transfer value = transfer(List.of(new Effect(SPEED, 1, 200),
			new Effect(Identifier.withDefaultNamespace("regeneration"), 0, 1)));

		Transfer decoded = roundTrip(value);

		assertEquals(PLAYER, decoded.playerId());
		assertEquals(SESSION, decoded.sessionId());
		assertEquals(40L, decoded.completedTick());
		assertEquals(OVERWORLD, decoded.dimension());
		assertEquals(12.5, decoded.x());
		assertEquals(64.0, decoded.y());
		assertEquals(-3.25, decoded.z());
		assertEquals(90.0f, decoded.yaw());
		assertEquals(-15.5f, decoded.pitch());
		assertEquals(0.25, decoded.velocityX());
		assertEquals(-0.5, decoded.velocityY());
		assertEquals(0.75, decoded.velocityZ());
		assertEquals(18.5f, decoded.health());
		assertEquals(2, decoded.effects().size());
		assertEquals(SPEED, decoded.effects().getFirst().id());
		assertEquals(1, decoded.effects().getFirst().amplifier());
		assertEquals(200, decoded.effects().getFirst().durationTicks());
		assertEquals(7L, decoded.destinationGeneration());
		assertTrue(decoded.teleport());
	}

	@Test
	void aCrossingWithoutEffectsOrTeleportRoundTrips() {
		Transfer decoded = roundTrip(crossing());

		assertEquals(0, decoded.effects().size());
		assertFalse(decoded.teleport());
	}

	@Test
	void theEffectsAreAnImmutableCopy() {
		var effects = new ArrayList<Effect>();
		effects.add(new Effect(SPEED, 0, 20));
		Transfer value = transfer(effects);

		effects.add(new Effect(SPEED, 1, 20));

		assertEquals(1, value.effects().size());
	}

	@Test
	void rejectsNegativeTicksAndGenerations() {
		Check.rejects(() -> new Transfer(PLAYER, SESSION, -1L, OVERWORLD, 0, 0, 0, 0, 0, 0, 0, 0, 20, List.of(), 0,
			false));
		Check.rejects(() -> new Transfer(PLAYER, SESSION, 1L, OVERWORLD, 0, 0, 0, 0, 0, 0, 0, 0, 20, List.of(), -1,
			false));
	}

	@Test
	void rejectsAPositionOrVelocityNoWorldCanHold() {
		Check.rejects(() -> new Transfer(PLAYER, SESSION, 1L, OVERWORLD, Double.NaN, 0, 0, 0, 0, 0, 0, 0, 20,
			List.of(), 0, false));
		Check.rejects(() -> new Transfer(PLAYER, SESSION, 1L, OVERWORLD, 0, Double.POSITIVE_INFINITY, 0, 0, 0, 0, 0,
			0, 20, List.of(), 0, false));
		Check.rejects(() -> new Transfer(PLAYER, SESSION, 1L, OVERWORLD, 0, 0, 4.0e7, 0, 0, 0, 0, 0, 20,
			List.of(), 0, false));
		Check.rejects(() -> new Transfer(PLAYER, SESSION, 1L, OVERWORLD, 0, 0, 0, 0, 0, Double.NaN, 0, 0, 20,
			List.of(), 0, false));
	}

	@Test
	void rejectsARotationOrHealthThatIsNotARealNumber() {
		Check.rejects(() -> new Transfer(PLAYER, SESSION, 1L, OVERWORLD, 0, 0, 0, Float.NaN, 0, 0, 0, 0, 20,
			List.of(), 0, false));
		Check.rejects(() -> new Transfer(PLAYER, SESSION, 1L, OVERWORLD, 0, 0, 0, 0, Float.NaN, 0, 0, 0, 20,
			List.of(), 0, false));
		Check.rejects(() -> new Transfer(PLAYER, SESSION, 1L, OVERWORLD, 0, 0, 0, 0, 0, 0, 0, 0, -1,
			List.of(), 0, false));
	}

	@Test
	void rejectsAMissingIdentityOrDimension() {
		Check.rejects(() -> new Transfer(null, SESSION, 1L, OVERWORLD, 0, 0, 0, 0, 0, 0, 0, 0, 20, List.of(), 0,
			false));
		Check.rejects(() -> new Transfer(PLAYER, null, 1L, OVERWORLD, 0, 0, 0, 0, 0, 0, 0, 0, 20, List.of(), 0,
			false));
		Check.rejects(() -> new Transfer(PLAYER, SESSION, 1L, null, 0, 0, 0, 0, 0, 0, 0, 0, 20, List.of(), 0,
			false));
	}

	@Test
	void rejectsMoreEffectsThanOneTransferMayCarry() {
		var effects = new ArrayList<Effect>();
		for (int index = 0; index <= PlayerStatePackets.MAX_EFFECTS; index++) effects.add(new Effect(SPEED, 0, 20));

		Check.rejects(() -> transfer(effects));
	}

	@Test
	void rejectsAnEffectWithNegativeState() {
		Check.rejects(() -> new Effect(SPEED, -1, 20));
		Check.rejects(() -> new Effect(SPEED, 0, -1));
		assertThrows(NullPointerException.class, () -> new Effect(null, 0, 20));
	}

	@Test
	void refusesTrailingBytes() {
		FriendlyByteBuf buf = Wire.buffer();
		Transfer.CODEC.encode(buf, transfer(List.of(new Effect(SPEED, 0, 20))));
		buf.writeByte(0);

		Check.rejects(() -> Transfer.CODEC.decode(buf));
	}

	private static Transfer roundTrip(Transfer value) {
		FriendlyByteBuf buf = Wire.buffer();
		Transfer.CODEC.encode(buf, value);
		return Transfer.CODEC.decode(buf);
	}

	/** The same player state as a continuous crossing: no effects, no teleport. */
	private static Transfer crossing() {
		return new Transfer(PLAYER, SESSION, 40L, OVERWORLD, 12.5, 64.0, -3.25, 90.0f, -15.5f, 0.25, -0.5, 0.75,
			18.5f, List.of(), 7L, false);
	}

	private static Transfer transfer(List<Effect> effects) {
		return new Transfer(PLAYER, SESSION, 40L, OVERWORLD, 12.5, 64.0, -3.25, 90.0f, -15.5f, 0.25, -0.5, 0.75,
			18.5f, effects, 7L, true);
	}
}
