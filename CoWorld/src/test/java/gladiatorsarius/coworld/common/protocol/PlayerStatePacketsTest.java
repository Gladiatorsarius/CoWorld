package gladiatorsarius.coworld.common.protocol;

import gladiatorsarius.coworld.common.protocol.PlayerStatePackets.Transfer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerStatePacketsTest {
	@Test
	void aTransferNamesItsOwnPayloadType() {
		// The type accessor is what the wire registration keys on: a transfer whose type() returned null would
		// encode under no id at all, and nothing else in this test exercises that accessor.
		var value = transfer(savedData(), cursor());

		assertEquals(Transfer.TYPE, value.type());
		assertEquals(Transfer.ID, value.type().id());
	}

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
	void acceptsTheFirstTickAndGenerationZero() {
		// A session's first completed tick is 0 and a chunk nobody has handed over is at generation 0, so both are
		// real values rather than boundaries to refuse.
		Check.accepts(() -> new Transfer(PLAYER, SESSION, 0L, OVERWORLD, 0.25, -0.5, 0.75, 0L, false, savedData(),
			cursor()));
	}

	@Test
	void acceptsOneByteOfSavedDataAndRefusesNone() {
		Check.accepts(() -> new Transfer(PLAYER, SESSION, 40L, OVERWORLD, 0, 0, 0, 7L, true, new byte[]{1},
			new byte[0]));
		Check.rejects(() -> new Transfer(PLAYER, SESSION, 40L, OVERWORLD, 0, 0, 0, 7L, true, new byte[0],
			new byte[0]));
	}

	@Test
	void acceptsACursorStackExactlyAtItsBound() {
		Check.accepts(() -> new Transfer(PLAYER, SESSION, 40L, OVERWORLD, 0, 0, 0, 7L, true, savedData(),
			new byte[PlayerStatePackets.MAX_CURSOR_BYTES]));
	}

	@Test
	void acceptsAVelocityExactlyAtItsBound() {
		Check.accepts(() -> new Transfer(PLAYER, SESSION, 40L, OVERWORLD, PlayerStatePackets.MAX_VELOCITY, 0,
			-PlayerStatePackets.MAX_VELOCITY, 7L, true, savedData(), cursor()));
	}

	@Test
	void aDecodedFieldAtItsBoundsIsAcceptedAndPastThemRefused() {
		FriendlyByteBuf smallest = Wire.buffer();
		Transfer.CODEC.encode(smallest, new Transfer(PLAYER, SESSION, 40L, OVERWORLD, 0, 0, 0, 7L, false,
			new byte[]{1}, new byte[0]));
		assertEquals(1, Transfer.CODEC.decode(smallest).savedData().length);

		// One byte is the smallest saved data a decode may accept, and an empty field is refused.
		FriendlyByteBuf emptySavedData = Wire.buffer();
		emptySavedData.writeUUID(PLAYER).writeUUID(SESSION).writeVarLong(40L)
			.writeUtf(OVERWORLD.toString()).writeDouble(0).writeDouble(0).writeDouble(0)
			.writeVarLong(7L).writeBoolean(false).writeVarInt(0).writeVarInt(0);
		Check.rejects(() -> Transfer.CODEC.decode(emptySavedData));

		// A field longer than the message carries is refused rather than read past the end.
		FriendlyByteBuf overrun = Wire.buffer();
		overrun.writeUUID(PLAYER).writeUUID(SESSION).writeVarLong(40L)
			.writeUtf(OVERWORLD.toString()).writeDouble(0).writeDouble(0).writeDouble(0)
			.writeVarLong(7L).writeBoolean(false).writeVarInt(2).writeByte(1);
		Check.rejects(() -> Transfer.CODEC.decode(overrun));
	}

	@Test
	void aDecodedFieldExactlyAtItsLimitIsAccepted() {
		// Both fields are at their own maximum, so a decode that refused a length equal to the limit would refuse a
		// message the format allows - and the cursor stack ends the message, so its length is exactly what is left.
		var fullSavedData = new byte[PlayerStatePackets.MAX_SAVED_DATA_BYTES];
		var fullCursor = new byte[PlayerStatePackets.MAX_CURSOR_BYTES];
		fullSavedData[0] = 1;
		fullCursor[0] = 2;

		Transfer decoded = roundTrip(transfer(fullSavedData, fullCursor));

		assertEquals(PlayerStatePackets.MAX_SAVED_DATA_BYTES, decoded.savedData().length);
		assertEquals(PlayerStatePackets.MAX_CURSOR_BYTES, decoded.cursorStack().length);
		assertArrayEquals(fullSavedData, decoded.savedData());
		assertArrayEquals(fullCursor, decoded.cursorStack());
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

	@Test
	void aStateAtTheFrameBoundCrossesTheLink() {
		// The whole point of MAX_TOTAL_BYTES: the largest state this payload allows must still be one link frame,
		// because that is how it travels. Before the bound, a state at both field caps was accepted here and then
		// thrown out by the relay as a payload that does not cross the link.
		var transfer = transfer(PlayerStatePackets.MAX_SAVED_DATA_BYTES, PlayerStatePackets.MAX_CURSOR_BYTES);

		var frame = gladiatorsarius.coworld.common.handover.HandoverRelay.frame(transfer);

		assertTrue(frame.length <= gladiatorsarius.coworld.common.protocol.SubServerLink.MAX_FRAME_BYTES,
			"the largest allowed state does not fit one link frame: " + frame.length);
		var decoded = assertInstanceOf(PlayerStatePackets.Transfer.class,
			gladiatorsarius.coworld.common.handover.HandoverRelay.payload(frame));
		assertEquals(transfer.savedData().length, decoded.savedData().length);
	}

	@Test
	void aStatePastTheFrameBoundIsRefusedWhole() {
		assertThrows(IllegalArgumentException.class,
			() -> transfer(PlayerStatePackets.MAX_SAVED_DATA_BYTES + 1, 1),
			"a state that cannot cross the link was accepted");
	}

	private static PlayerStatePackets.Transfer transfer(int savedBytes, int cursorBytes) {
		return new PlayerStatePackets.Transfer(new UUID(0L, 21L), new UUID(0L, 22L), 40L,
			net.minecraft.resources.Identifier.withDefaultNamespace("overworld"), 0.0, 0.0, 0.0, 1L, false,
			new byte[savedBytes], new byte[cursorBytes]);
	}
}
