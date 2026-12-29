package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.common.protocol.PlayerPosition;

import java.util.Objects;

/**
 * Puts the child's position on the real player, and corrects the client only when it has drifted.
 *
 * <p>{@code docs/player-border-handover.md}: only the current owner publishes authoritative results. While a player is
 * frozen the child is their simulator, so the real player's position follows the child's. Their client keeps predicting
 * its own movement between updates, as it always does, so it is corrected only when what it predicted has drifted
 * further from the child's position than {@link #DEFAULT_THRESHOLD} - a correction every tick would fight the client's
 * own prediction and make the player feel dragged.
 *
 * <p>The correction is vanilla's own: the caller's {@link Target} sends the game's position packet, so no new client
 * receiver exists and nothing about how a client handles a position change is reimplemented here.
 *
 * <p>Server thread only.
 */
public final class PlayerPositionApplier implements PlayerPositionRelay.Apply {
	/** How far the client may drift from the child's position before it is corrected, in blocks. */
	public static final double DEFAULT_THRESHOLD = gladiatorsarius.coworld.common.config.CoWorldDefaults
		.POSITION_CORRECTION_THRESHOLD;

	/** What a position is applied to: the player's own entity and their client. */
	public interface Target {
		double x();

		double y();

		double z();

		/** Move the player to this position and rotation, without telling their client. */
		void moveTo(double x, double y, double z, float yaw, float pitch);

		/** Send the game's own position correction, which puts the player there and tells their client. */
		void correct(PlayerPosition position);
	}

	/** What one applied position did. */
	public enum Result {
		/** The player moved and their client was not told, because it had not drifted far enough. */
		MOVED,
		/** The player moved and vanilla's correction went to their client. */
		MOVED_AND_CORRECTED
	}

	private final Target target;
	private final double threshold;

	public PlayerPositionApplier(Target target) {
		this(target, DEFAULT_THRESHOLD);
	}

	public PlayerPositionApplier(Target target, double threshold) {
		this.target = Objects.requireNonNull(target, "target");
		if (!Double.isFinite(threshold) || threshold < 0.0) {
			throw new IllegalArgumentException("a threshold below zero is not a drift");
		}
		this.threshold = threshold;
	}

	@Override
	public void position(PlayerPosition position) {
		Objects.requireNonNull(position, "position");
		accept(position);
	}

	/** Apply one position and say whether the client had to be corrected. */
	public Result accept(PlayerPosition position) {
		Objects.requireNonNull(position, "position");
		double dx = position.x() - target.x();
		double dy = position.y() - target.y();
		double dz = position.z() - target.z();
		if (dx * dx + dy * dy + dz * dz > threshold * threshold) {
			target.correct(position);
			return Result.MOVED_AND_CORRECTED;
		}
		target.moveTo(position.x(), position.y(), position.z(), position.yaw(), position.pitch());
		return Result.MOVED;
	}
}
