package gladiatorsarius.coworld.server.handshake;

/**
 * A login the server refuses before any handshake outcome: {@code require_coworld} is on and no
 * CoWorld client answered within the Hello window.
 */
public record Rejection(String reason, String message) {
}
