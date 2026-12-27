package gladiatorsarius.coworld.server.handshake;

/**
 * The {@code require_coworld} admission rule from {@code docs/configs.md}. It is not a handshake
 * outcome: every Decline still means normal play, and only a login that sends no Hello at all is
 * refused, because only then is no CoWorld client present.
 */
public final class RequiredClient {
	public static final String REASON = "no CoWorld client";
	public static final String MESSAGE = "This server requires the CoWorld mod. Install CoWorld and reconnect.";

	private RequiredClient() {
	}

	/** The rejection to disconnect with, or null when the login continues as a normal client. */
	public static Rejection rejection(boolean requireCoworld) {
		return requireCoworld ? new Rejection(REASON, MESSAGE) : null;
	}
}
