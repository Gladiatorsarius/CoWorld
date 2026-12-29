package gladiatorsarius.coworld.common.sync;

/**
 * Whether a child may start yet, given what the world transfer has done.
 *
 * <p>A client that was offered no manifest launches as it always did. One whose transfer is still receiving waits, and
 * waits only so long: past the deadline the launch is refused rather than starting a child on a world the server never
 * finished giving this client. A refused transfer stops the launch outright. The decision is pure so the launch path
 * has nothing to reason about and a test can drive every case.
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
	 * @param waitedTicks how many ticks the launch has already been held
	 * @param deadlineTicks how many ticks it may be held for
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

	/** Why a refused launch was refused, for the log line. */
	public static String reason(ClientTransferStatus status, String transferReason) {
		if (status == ClientTransferStatus.REFUSED && transferReason != null && !transferReason.isBlank()) {
			return transferReason;
		}
		return "world transfer did not finish in time";
	}
}
