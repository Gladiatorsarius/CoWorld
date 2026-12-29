package gladiatorsarius.coworld.common.config;

import net.fabricmc.loader.api.FabricLoader;

public final class CoWorldDefaults {
	public static final String LOG_LEVEL = "normal";
	public static final long DISK_ALLOWANCE_BYTES = 1L << 30;
	public static final int SUBSERVER_MIN_HEAP_MB = 256;
	public static final int SUBSERVER_DEFAULT_HEAP_MB = 1024;
	public static final int SUBSERVER_MAX_HEAP_MB = 1_048_576;
	public static final int MAX_PING = 70;
	public static final int HANDSHAKE_HELLO_TIMEOUT_TICKS = 100;
	public static final int PING_PROBE_TIMEOUT_TICKS = 100;
	public static final int HIGH_PING_TICKS = 100;
	public static final int MAX_OWNERSHIP_RADIUS = 8;
	/** {@code offload_level}: the default keeps every claim inside the session's own requested square. */
	public static final OffloadLevel OFFLOAD_LEVEL = OffloadLevel.DEFAULT;
	public static final long SYNC_SPEED_LIMIT = 10_000_000L;
	public static final int VANILLA_PLAYER_HANDOVER_RELEASE_DISTANCE = 12;
	public static final int REDSTONE_TAKEOVER_MAX_CHUNKS = 64;
	/** How many chunks from a member a session's player may stand and still claim it. */
	public static final int REDSTONE_CLAIM_RADIUS_CHUNKS = 8;

	/** Whether a player action on a chunk a child owns leaves the real server as that owner's input. Off by default. */
	public static final boolean FORWARD_PLAYER_INPUT = false;
	/**
	 * Whether the real server may stop publishing a player whose chunk a child owns. Off by default: the freeze is only
	 * safe once the whole round trip exists - input reaches the child, the child's position reaches the real client,
	 * the state comes back - and switching it on before then would leave players stuck.
	 */
	public static final boolean PLAYER_FREEZE_ENABLED = false;
	/**
	 * How far a frozen player's client may drift from the child's position before it is corrected, in blocks. Small
	 * enough that a player does not see themselves somewhere else, large enough not to fight the client's own
	 * prediction every tick.
	 */
	public static final double POSITION_CORRECTION_THRESHOLD = 0.5;
	public static final int HANDOVER_OFFER_TIMEOUT_TICKS = 100;
	public static final int DISCONNECT_GRACE_TICKS = 20;
	public static final int RESEND_HISTORY_TICKS = 200;
	public static final long RESEND_HISTORY_BYTES = 64_000_000L;
	public static final int DISCONNECT_TIMEOUT_TICKS = 600;
	public static final int MIN_SUBSERVER_TPS = 20;
	public static final int SUBSERVER_TPS_WINDOW_TICKS = 100;
	public static final int PLAYER_HANDOVER_PREDICTION_TICKS = 40;
	public static final int HANDOVER_VERIFICATION_TICKS = 0;

	private CoWorldDefaults() {
	}

	public static String releaseVersion() {
		return FabricLoader.getInstance()
			.getModContainer("coworld")
			.map(container -> container.getMetadata().getVersion().getFriendlyString())
			.orElseThrow(() -> new IllegalStateException("coworld mod metadata is unavailable"));
	}
}
