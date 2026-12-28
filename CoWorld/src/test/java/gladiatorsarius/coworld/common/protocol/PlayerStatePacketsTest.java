package gladiatorsarius.coworld.common.protocol;

import gladiatorsarius.coworld.common.protocol.PlayerStatePackets.Transfer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerStatePacketsTest {
	private static final UUID PLAYER = new UUID(0, 11);
	private static final UUID SESSION = new UUID(0, 12);
	private static final Identifier OVERWORLD = Identifier.withDefaultNamespace("overworld");

	@Test
	void aTransferRoundTripsItsHeaderAndBothStateFields() {
		Transfer decoded = roundTrip(transfer(savedData(), cursor()));

		assertEquals(PLAYER, decoded.playerId());
		assertEquals(SESSION, decoded.sessionId());
		assertEquals(40L, decoded.completedTick());
		assertEquals(OVERWORLD, decoded.dimension());
		assertEquals(0.25, decoded.velocityX());
		assertEquals(-0.5, decoded.velocityY());
		assertEquals(0.75, decoded.velocityZ());
		assertEquals(7L, decoded.destinationGeneration());
		assertTrue(decoded.teleport());
		assertArrayEquals(savedData(), decoded.savedData());
		assertArrayEquals(cursor(), decoded.cursorStack());
	}

	@Test
	void aCrossingWithoutATeleportOrCursorStackRoundTrips() {
		Transfer decoded = roundTrip(new Transfer(PLAYER, SESSION, 40L, OVERWORLD, 0.25, -0.5, 0.75, 7L, false, savedData(),
			new byte[0]));

		assertFalse(decoded.teleport());
		assertEquals(0, decoded.cursorStack().length);
	}

	@Test
	void theStateIsHeldAndHandedOutAsACopy() {
		byte[] saved = savedData();
		byte[] cursor = cursor();
		Transfer value = new Transfer(PLAYER, SESSION, 40L, OVERWORLD, 0.25, -0.5, 0.75, 7L, true, saved, cursor);

		saved[0] = (byte) 99;
		cursor[0] = (byte) 98;
		assertArrayEquals(savedData(), value.savedData(), "the constructor keeps its own copy");
		assertArrayEquals(cursor(), value.cursorStack());

		byte[] returned = value.savedData();
		returned[1] = (byte) 97;
		assertArrayEquals(savedData(), value.savedData(), "the accessor hands out a copy");
	}

	@Test
	void rejectsSavedDataThatIsMissingOrTooLarge() {
		Check.rejects(() -> new Transfer(PLAYER, SESSION, 40L, OVERWORLD, 0.25, -0.5, 0.75, 7L, true, null, new byte[0]));
		Check.rejects(() -> new Transfer(PLAYER, SESSION, 40L, OVERWORLD, 0.25, -0.5, 0.75, 7L, true, new byte[0], new byte[0]));
		Check.rejects(() -> new Transfer(PLAYER, SESSION, 40L, OVERWORLD, 0.25, -0.5, 0.75, 7L, true,
			new byte[PlayerStatePackets.MAX_SAVED_DATA_BYTES + 1], new byte[0]));
	}

	@Test
	void rejectsACursorStackThatIsMissingOrTooLarge() {
		Check.rejects(() -> new Transfer(PLAYER, SESSION, 40L, OVERWORLD, 0.25, -0.5, 0.75, 7L, true, savedData(), null));
		Check.rejects(() -> new Transfer(PLAYER, SESSION, 40L, OVERWORLD, 0.25, -0.5, 0.75, 7L, true, savedData(),
			new byte[PlayerStatePackets.MAX_CURSOR_BYTES + 1]));
	}

	@Test
	void acceptsAFullSizedSavedDataAndCursorStack() {
		Check.accepts(() -> new Transfer(PLAYER, SESSION, 40L, OVERWORLD, 0.25, -0.5, 0.75, 7L, true,
			new byte[PlayerStatePackets.MAX_SAVED_DATA_BYTES], new byte[PlayerStatePackets.MAX_CURSOR_BYTES]));
	}

	@Test
	void rejectsAVelocityNoPlayerCouldHave() {
		Check.rejects(() -> new Transfer(PLAYER, SESSION, 40L, OVERWORLD, Double.NaN, 0, 0, 7L, true, savedData(),
			cursor()));
		Check.rejects(() -> new Transfer(PLAYER, SESSION, 40L, OVERWORLD, 0, Double.POSITIVE_INFINITY, 0, 7L, true,
			savedData(), cursor()));
		Check.rejects(() -> new Transfer(PLAYER, SESSION, 40L, OVERWORLD, 0, 0,
			PlayerStatePackets.MAX_VELOCITY + 1, 7L, true, savedData(), cursor()));
	}

	@Test
	void rejectsNegativeTicksAndGenerations() {
		Check.rejects(() -> new Transfer(PLAYER, SESSION, -1L, OVERWORLD, 0.25, -0.5, 0.75, 7L, true, savedData(), cursor()));
		Check.rejects(() -> new Transfer(PLAYER, SESSION, 40L, OVERWORLD, 0.25, -0.5, 0.75, -1L, true, savedData(), cursor()));
	}

	@Test
	void rejectsAMissingIdentityOrDimension() {
		Check.rejects(() -> new Transfer(null, SESSION, 40L, OVERWORLD, 0.25, -0.5, 0.75, 7L, true, savedData(), cursor()));
		Check.rejects(() -> new Transfer(PLAYER, null, 40L, OVERWORLD, 0.25, -0.5, 0.75, 7L, true, savedData(), cursor()));
		Check.rejects(() -> new Transfer(PLAYER, SESSION, 40L, null, 0.25, -0.5, 0.75, 7L, true, savedData(), cursor()));
	}

	@Test
	void refusesASavedDataLengthTheMessageCannotCarry() {
		// The saved data length sits right after the header: player, session, tick, dimension, generation, teleport.
		FriendlyByteBuf tampered = Wire.buffer();
		tampered.writeUUID(PLAYER).writeUUID(SESSION).writeVarLong(40L)
			.writeUtf(OVERWORLD.toString()).writeDouble(0.25).writeDouble(-0.5).writeDouble(0.75)
			.writeVarLong(7L).writeBoolean(true)
			.writeVarInt(PlayerStatePackets.MAX_SAVED_DATA_BYTES + 1);

		Check.rejects(() -> Transfer.CODEC.decode(tampered));
	}

	@Test
	void refusesTrailingBytes() {
		FriendlyByteBuf buf = Wire.buffer();
		Transfer.CODEC.encode(buf, transfer(savedData(), cursor()));
		buf.writeByte(0);

		Check.rejects(() -> Transfer.CODEC.decode(buf));
	}

	private static Transfer roundTrip(Transfer value) {
		FriendlyByteBuf buf = Wire.buffer();
		Transfer.CODEC.encode(buf, value);
		return Transfer.CODEC.decode(buf);
	}

	private static Transfer transfer(byte[] savedData, byte[] cursorStack) {
		return new Transfer(PLAYER, SESSION, 40L, OVERWORLD, 0.25, -0.5, 0.75, 7L, true, savedData, cursorStack);
	}

	/** A stand-in for the bytes vanilla's save writes for a player: the format treats them as one opaque value. */
	private static byte[] savedData() {
		return new byte[]{10, 0, 3, 'X', 'p', 0};
	}

	private static byte[] cursor() {
		return new byte[]{10, 0, 0};
	}
}
