package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.common.protocol.PlayerStatePackets;
import net.minecraft.nbt.CompoundTag;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Puts one player state transfer onto the player it belongs to, or leaves that player exactly as it was.
 *
 * <p>{@code docs/player-border-handover.md} line 17: "A transfer is whole or it is refused. A slot or field that cannot
 * be encoded or decoded rejects the entire transfer rather than sending part of it." This is the other end of that
 * rule: a transfer that does not read is refused before anything is touched, and a transfer that reads but cannot be
 * applied leaves the player as it found them.
 *
 * <p>Two things it will not do, because either one costs a player their items:
 *
 * <ul>
 * <li><b>Apply the same transfer twice.</b> A retry after a lost acknowledgement is the same session at the same
 * destination generation, and applying it again would put the same inventory on the player a second time. The second
 * attempt is refused, and the state stays what the first attempt made it.</li>
 * <li><b>Leave a half-applied state behind.</b> The player's own state is read before anything is written, and a
 * failure part-way puts it back. If even that fails the failure is raised rather than swallowed, because a player who
 * is neither in their old state nor in the transfer's is the one case a caller must stop for.</li>
 * </ul>
 *
 * <p>The target is a seam: nothing here reaches a real player, a level or a connection, and the class does not move
 * anybody. Applying it to a live player is a step a caller takes deliberately, once the rest of the chain is proven.
 *
 * <p>Server thread only, once it is wired; it holds nothing but the transfers it has already applied.
 */
public final class PlayerStateInstall {
	/** How many applied transfers are remembered, so a retry of any of them is refused. */
	public static final int REMEMBERED = 64;

	/** What a transfer is applied to: the player's own state, read and written as one thing. */
	public interface Target {
		/** The state this player has now, as the format would carry it. */
		PlayerStateRead.State state();

		/** Put this state on the player, whole. A failure must leave nothing of a partial write behind. */
		void restore(PlayerStateRead.State state);
	}

	/** What one attempt did. */
	public enum Result {
		/** The player now holds the transfer's state, and this transfer will not be applied again. */
		INSTALLED,
		/** The same transfer was already applied; nothing changed. */
		REFUSED_ALREADY_APPLIED,
		/** The transfer does not read, so the player was not touched. */
		REFUSED_UNREADABLE,
		/** Applying it failed and the player was put back to the state they had. */
		ROLLED_BACK
	}

	private record Key(UUID sessionId, long destinationGeneration) {
	}

	private final Map<Key, Boolean> applied = new LinkedHashMap<>();

	/**
	 * Apply one transfer.
	 *
	 * @throws IllegalStateException when the player could not be put back after a failed apply, which the caller must
	 * 	not treat as a refused transfer
	 */
	public Result install(PlayerStatePackets.Transfer transfer, Target target) {
		Objects.requireNonNull(transfer, "transfer");
		Objects.requireNonNull(target, "target");
		Key key = new Key(transfer.sessionId(), transfer.destinationGeneration());
		if (applied.containsKey(key)) return Result.REFUSED_ALREADY_APPLIED;
		PlayerStateRead.State incoming;
		try {
			incoming = PlayerStateRead.read(transfer);
		} catch (IllegalArgumentException unreadable) {
			return Result.REFUSED_UNREADABLE;
		}
		PlayerStateRead.State before = target.state();
		try {
			target.restore(incoming);
		} catch (RuntimeException failed) {
			try {
				target.restore(before);
			} catch (RuntimeException unrollbackable) {
				unrollbackable.addSuppressed(failed);
				throw new IllegalStateException("the player state could not be put back after a failed apply",
					unrollbackable);
			}
			return Result.ROLLED_BACK;
		}
		remember(key);
		return Result.INSTALLED;
	}

	/** How many transfers this instance will still refuse as already applied. */
	public int remembered() {
		return applied.size();
	}

	/** Forgets what was applied, for a session that ended: a later session's transfer is a different key anyway. */
	public void clear() {
		applied.clear();
	}

	private void remember(Key key) {
		applied.put(key, Boolean.TRUE);
		while (applied.size() > REMEMBERED) {
			var eldest = applied.keySet().iterator();
			eldest.next();
			eldest.remove();
		}
	}

	/** The state a target reports, as the format carries it: a convenience for a target built from plain fields. */
	public static PlayerStateRead.State state(CompoundTag savedData, CompoundTag cursorStack, double velocityX,
			double velocityY, double velocityZ) {
		return new PlayerStateRead.State(savedData, cursorStack, velocityX, velocityY, velocityZ);
	}
}
