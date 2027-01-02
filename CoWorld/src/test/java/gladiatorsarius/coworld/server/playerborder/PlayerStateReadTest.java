package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.common.protocol.PlayerStatePackets;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerStateReadTest {
	private static final UUID PLAYER = new UUID(0, 21);
	private static final UUID SESSION = new UUID(0, 22);
	private static final Identifier OVERWORLD = Identifier.withDefaultNamespace("overworld");

	@Test
	void aWholeTransferReadsBackAsItsThreeParts() {
		var savedData = player();
		var cursor = cursor();
		var state = PlayerStateRead.read(transfer(write(savedData), write(cursor)));

		assertEquals(savedData.getInt("XpLevel"), state.savedData().getInt("XpLevel"));
		assertEquals(java.util.Optional.of("minecraft:stone"), state.cursorStack().getString("id"));
		assertEquals(0.25, state.velocityX());
		assertEquals(-0.5, state.velocityY());
	}

	@Test
	void anEmptyCursorStackIsAValidStack() {
		var state = PlayerStateRead.read(transfer(write(player()), write(new CompoundTag())));

		assertTrue(state.cursorStack().isEmpty(), "an empty hand is a stack the format allows");
	}

	@Test
	void bytesThatAreNotASavedStateRefuseTheWholeTransfer() {
		assertThrows(IllegalArgumentException.class, () -> PlayerStateRead.read(transfer(new byte[]{1, 2, 3},
			write(cursor()))));
	}

	@Test
	void anEmptySavedDataRefusesTheWholeTransfer() {
		assertThrows(IllegalArgumentException.class, () -> PlayerStateRead.read(transfer(write(new CompoundTag()),
			write(cursor()))));
	}

	@Test
	void aCursorStackThatDoesNotParseRefusesTheWholeTransfer() {
		// The saved data is fine; one bad field still refuses the transfer rather than sending part of it.
		assertThrows(IllegalArgumentException.class, () -> PlayerStateRead.read(transfer(write(player()),
			new byte[]{9, 9, 9})));
	}

	@Test
	void aStateWithManySmallTagsReadsEvenThoughItsTagsCostMoreThanItsBytes() {
		// A real player's save is many small tags. The counter charges each tag's own overhead on top of its payload,
		// so a quota sized to the byte length refuses a state the format allows - which is exactly what happened in
		// the gametest before the quota became the field's bound.
		var wide = new CompoundTag();
		for (int index = 0; index < 400; index++) wide.putInt("k" + index, index);
		byte[] bytes = write(wide);

		var state = PlayerStateRead.read(transfer(bytes, write(cursor())));

		assertEquals(399, state.savedData().getInt("k399").orElseThrow());
	}

	@Test
	void trailingBytesAfterAFieldRefuseTheWholeTransfer() {
		byte[] withTrailing = concat(write(cursor()), new byte[]{0});

		assertThrows(IllegalArgumentException.class, () -> PlayerStateRead.read(transfer(write(player()), withTrailing)));
	}

	@Test
	void aCursorStackIsChargedByItsOwnBoundNotByItsLength() {
		// The accounter charges a string's characters on top of the bytes that carry them, so a stack of many long
		// strings costs more than its serialized size. This one is under MAX_CURSOR_BYTES and must still read.
		var cursor = new CompoundTag();
		for (int i = 0; i < 4; i++) {
			cursor.putString("s" + i, "a".repeat(60_000));
		}

		var state = PlayerStateRead.read(transfer(write(player()), write(cursor)));

		assertEquals(60_000, state.cursorStack().getString("s0").orElseThrow().length());
	}

	private static PlayerStatePackets.Transfer transfer(byte[] savedData, byte[] cursorStack) {
		return new PlayerStatePackets.Transfer(PLAYER, SESSION, 40L, OVERWORLD, 0.25, -0.5, 0.0, 7L, true, savedData,
			cursorStack);
	}

	/** A stand-in for what vanilla writes for a player: the format treats it as one opaque compound. */
	private static CompoundTag player() {
		var tag = new CompoundTag();
		tag.putInt("XpLevel", 12);
		tag.putDouble("Health", 20.0);
		tag.putString("Dimension", "minecraft:overworld");
		return tag;
	}

	private static CompoundTag cursor() {
		var tag = new CompoundTag();
		tag.putString("id", "minecraft:stone");
		tag.putInt("count", 3);
		return tag;
	}

	private static byte[] write(CompoundTag tag) {
		var bytes = new ByteArrayOutputStream();
		try (var out = new DataOutputStream(bytes)) {
			NbtIo.write(tag, out);
		} catch (IOException impossible) {
			throw new IllegalStateException(impossible);
		}
		return bytes.toByteArray();
	}

	private static byte[] concat(byte[] first, byte[] second) {
		byte[] both = new byte[first.length + second.length];
		System.arraycopy(first, 0, both, 0, first.length);
		System.arraycopy(second, 0, both, first.length, second.length);
		return both;
	}
}
