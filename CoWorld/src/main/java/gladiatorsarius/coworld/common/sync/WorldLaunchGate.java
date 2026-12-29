package gladiatorsarius.coworld.common.sync;

/**
 * Whether a child may start yet, given what the world transfer has done.
 *
 * <p>A client that was offered no manifest launches as it always did. One whose transfer is still receiving waits, and
 * waits only so long: past the deadline the launch is refused rather than starting a child on a world the server never
 * finished giving this client. A refused transfer stops the launch outright. The decision is pure so the launch path
 * has nothing to reason about and a test can drive every case.
 *
 * <p>The deadline runs on progress, not on the clock since the launch: every part that arrives is progress, so a slow
 * transfer is not refused for being slow, and one that stopped is. {@link #shouldAskAgain} is the other half of that:
 * a transfer that is still owed parts asks the server for them again on a cadence, because one answer carries only so
 * much and a send can stop on a read failure.
 */
public final class WorldLaunchGate {
	/** What the launch may do now. */
	public enum Decision {
		/** Start the child. */
		LAUNCH,
		/** Hold the launch and look again next tick. */
		WAIT,
		/** Do not start the child at all. */
		REFUSE
	}

	private WorldLaunchGate() {
	}

	/**
	 * @param status what the transfer has done
	 * @param complete whether every entry's bytes are here
	 * @param waitedTicks how many ticks the transfer has gone without progress; a part that arrives resets it
	 * @param deadlineTicks how many ticks it may go without progress before the launch is refused
	 */
	public static Decision decide(ClientTransferStatus status, boolean complete, int waitedTicks,
								int deadlineTicks) {
		if (status == null) throw new IllegalArgumentException("transfer status is required");
		if (waitedTicks < 0 || deadlineTicks < 0) throw new IllegalArgumentException("negative wait");
		return switch (status) {
			case NONE, INSTALLED -> Decision.LAUNCH;
			case REFUSED -> Decision.REFUSE;
			case RECEIVING -> {
				if (complete) yield Decision.LAUNCH;
				yield waitedTicks >= deadlineTicks ? Decision.REFUSE : Decision.WAIT;
			}
		};
	}

	/**
	 * Whether a transfer that is still waiting should ask the server for what it is missing again.
	 *
	 * <p>One answer carries a bounded number of parts and a send can stop on a read failure, so the client repeats its
	 * have-list on a cadence until it is complete; each answer names only what is still missing, which is what makes
	 * the repeated question the resume.
	 *
	 * @param complete whether every entry's bytes are here
	 * @param waitedTicks how many ticks the transfer has gone without progress
	 * @param retryTicks how many ticks apart the question is repeated
	 */
	public static boolean shouldAskAgain(boolean complete, int waitedTicks, int retryTicks) {
		if (retryTicks <= 0) throw new IllegalArgumentException("invalid retry interval");
		if (waitedTicks < 0) throw new IllegalArgumentException("negative wait");
		return !complete && waitedTicks > 0 && waitedTicks % retryTicks == 0;
	}

	/** Why a refused launch was refused, for the log line. */
	public static String reason(ClientTransferStatus status, String transferReason) {
		if (status == ClientTransferStatus.REFUSED && transferReason != null && !transferReason.isBlank()) {
			return transferReason;
		}
		return "world transfer did not finish in time";
	}
}
