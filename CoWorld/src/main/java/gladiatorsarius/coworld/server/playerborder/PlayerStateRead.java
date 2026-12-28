package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.common.protocol.PlayerStatePackets;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.Objects;

/**
 * One player state transfer, read back into the pieces it carries.
 *
 * <p>{@code docs/player-border-handover.md} line 17: "The complete player state a transfer carries is the player's own
 * saved data, which is what vanilla writes for that player and so covers inventory, experience, food and saturation,
 * the selected slot, the ender chest and everything else it saves, plus what that data omits and a transfer needs: at
 * least the cursor stack and the velocity. A transfer is whole or it is refused."
 *
 * <p>So this refuses rather than repairs. Bytes that do not parse as the compound vanilla writes, an empty saved data,
 * a cursor stack that is not a compound, or a velocity that is not a number a player could have all refuse the whole
 * transfer - there is no partial state to hand on, because a player missing an inventory or a slot is worse than one
 * that was not moved at all.
 *
 * <p>It reads only: nothing here touches a player, a level or a connection, and the pieces it returns are plain data.
 * Applying them to a live player is a separate step that this class deliberately does not take.
 *
 * <p>Any thread.
 */
public final class PlayerStateRead {
	/** What a transfer carries, read back: the two saved states and the velocity the player had. */
	public record State(CompoundTag savedData, CompoundTag cursorStack, double velocityX, double velocityY,
			double velocityZ) {
		public State {
			Objects.requireNonNull(savedData, "savedData");
			Objects.requireNonNull(cursorStack, "cursorStack");
		}
	}

	private PlayerStateRead() {
	}

	/**
	 * Read one transfer back.
	 *
	 * @throws IllegalArgumentException when any part of it cannot be read, because a transfer is whole or refused
	 */
	public static State read(PlayerStatePackets.Transfer transfer) {
		Objects.requireNonNull(transfer, "transfer");
		CompoundTag savedData = compound(transfer.savedData(), "saved data",
			PlayerStatePackets.MAX_SAVED_DATA_BYTES);
		if (savedData.isEmpty()) throw new IllegalArgumentException("empty player saved data");
		CompoundTag cursorStack = compound(transfer.cursorStack(), "cursor stack",
			PlayerStatePackets.MAX_CURSOR_BYTES);
		return new State(savedData, cursorStack, transfer.velocityX(), transfer.velocityY(), transfer.velocityZ());
	}

	/**
	 * One field of the transfer, parsed as the compound it must be.
	 *
	 * <p>The quota is the field's own protocol bound rather than a multiple of what arrived: the counter charges each
	 * tag's own overhead on top of its payload, so a real player's save - many small tags - costs noticeably more than
	 * its length, and a quota sized to the length refuses a state the format allows. The bytes were already bounded by
	 * the transfer, so the ceiling here is the same ceiling.
	 */
	private static CompoundTag compound(byte[] bytes, String what, int bound) {
		Objects.requireNonNull(bytes, what);
		var counter = NbtAccounter.create(Math.max(1024L, (long) bound * 4));
		try (var input = new DataInputStream(new ByteArrayInputStream(bytes))) {
			CompoundTag tag = NbtIo.read(input, counter);
			if (input.available() > 0) throw new IllegalArgumentException("trailing bytes after the " + what);
			return tag;
		} catch (IOException | RuntimeException unreadable) {
			throw new IllegalArgumentException("unreadable " + what + ": " + unreadable.getMessage(), unreadable);
		}
	}
}
