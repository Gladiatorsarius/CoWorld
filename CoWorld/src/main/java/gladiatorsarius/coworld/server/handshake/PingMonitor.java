package gladiatorsarius.coworld.server.handshake;

import gladiatorsarius.coworld.server.log.CoWorldLog;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundKeepAlivePacket;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Post-Accept ping monitoring (configs.md {@code high_ping_ticks}, handover.md triggers).
 *
 * <p>After Accept the handshake prober is gone, so this monitor keeps sampling the real RTT over the same
 * vanilla keepalive path: one probe per {@link #SAMPLE_INTERVAL_TICKS}, measured between the Netty write
 * and the echoed packet on the network thread, never through a tick wait.
 *
 * <p>One probe ID is allocated per connection and kept registered for the connection's whole life. Vanilla
 * disconnects a player whose echoed keepalive ID is not its own pending challenge, so every echo of our ID
 * has to keep being consumed; a fresh ID per sample would either leak one registry entry per second or let
 * a late echo reach vanilla. A sample whose write or echo never happened is dropped instead of guessed, and
 * only a completed sample moves the counter.
 *
 * <p>The monitor owns no ownership authority. Reaching the threshold reports one hand-back request through
 * {@link HandBackRequest}, and the server installs a sink that only records the session: the tick that drains it
 * starts the hand-back, so every reservation and ownership change stays on the serialized thread.
 */
public final class PingMonitor {
	public static final int SAMPLE_INTERVAL_TICKS = 20;
	static final long PROBE_TIMEOUT_NANOS = 5_000_000_000L;

	/** Receives one sustained-high-ping event per stretch above the cap. */
	public interface HandBackRequest {
		void sustainedHighPing(UUID sessionId, long rttMillis, int ticksAbove);
	}

	private static final HandBackRequest NO_REQUEST = (sessionId, rttMillis, ticksAbove) -> {
	};
	private static final Map<Long, PingMonitor> PROBES = new ConcurrentHashMap<>();
	/** The one monitor per accepted session, so the ownership path can ask for its ping without a probe id. */
	private static final Map<UUID, PingMonitor> BY_SESSION = new ConcurrentHashMap<>();
	private static volatile HandBackRequest handBack = NO_REQUEST;

	private final ServerGamePacketListenerImpl listener;
	private final String player;
	private final UUID sessionId;
	private final long probeId;
	private final SustainedPingCounter counter;
	private final AtomicLong writtenAtNanos = new AtomicLong(-1);
	private volatile long sentAtNanos;
	private volatile boolean outstanding;
	private volatile boolean closed;
	private long nextSampleTick;

	public PingMonitor(ServerGamePacketListenerImpl listener, UUID sessionId, int maxPing, int highPingTicks,
					   long firstSampleTick) {
		this.listener = listener;
		this.player = listener.player.getGameProfile().name();
		this.sessionId = sessionId;
		this.counter = new SustainedPingCounter(maxPing, highPingTicks, SAMPLE_INTERVAL_TICKS);
		this.nextSampleTick = firstSampleTick;
		long id;
		do {
			id = Long.MIN_VALUE | (ThreadLocalRandom.current().nextLong() & Long.MAX_VALUE);
		} while (PROBES.putIfAbsent(id, this) != null);
		this.probeId = id;
		BY_SESSION.put(sessionId, this);
	}

	/**
	 * Whether this session's latest completed post-Accept sample is at or below {@code max_ping}, which is the evidence
	 * {@code offload_level=maximum} needs before a client may simulate chunks away from itself. A session with no
	 * monitor, or with no completed sample yet, answers no: an unmeasured ping is not a clear one.
	 */
	public static boolean atOrBelowCap(UUID sessionId) {
		if (sessionId == null) return false;
		PingMonitor monitor = BY_SESSION.get(sessionId);
		return monitor != null && !monitor.closed && monitor.counter.samples() > 0
			&& monitor.counter.ticksAbove() == 0;
	}

	/** Installs the sink the ownership path records a request through; without one, a request is only logged. */
	public static void setHandBackRequest(HandBackRequest request) {
		handBack = request == null ? NO_REQUEST : request;
	}

	public void tick(long serverTick) {
		if (closed) return;
		long written = writtenAtNanos.get();
		long since = written >= 0 ? written : sentAtNanos;
		if (outstanding && System.nanoTime() - since > PROBE_TIMEOUT_NANOS) {
			outstanding = false;
			writtenAtNanos.set(-1);
			CoWorldLog.debug("[ping] sample timed out player={} id={}", player, probeId);
		}
		if (serverTick < nextSampleTick) return;
		nextSampleTick = serverTick + SAMPLE_INTERVAL_TICKS;
		if (outstanding) return;
		outstanding = true;
		writtenAtNanos.set(-1);
		sentAtNanos = System.nanoTime();
		listener.send(new ClientboundKeepAlivePacket(probeId));
		CoWorldLog.debug("[ping] probe sent player={} id={} tick={}", player, probeId, serverTick);
	}

	public long probeId() {
		return probeId;
	}

	public int ticksAbove() {
		return counter.ticksAbove();
	}

	private void echoed(long echoedAtNanos) {
		if (closed || !outstanding) return;
		outstanding = false;
		long written = writtenAtNanos.get();
		writtenAtNanos.set(-1);
		if (written < 0) {
			CoWorldLog.debug("[ping] probe echo without write player={} id={}", player, probeId);
			return;
		}
		long rttMillis = Math.max(0L, (echoedAtNanos - written) / 1_000_000L);
		boolean reached = counter.record(rttMillis);
		CoWorldLog.debug("[ping] sample player={} rtt_ms={} ticks_above={}/{}", player, rttMillis,
			counter.ticksAbove(), counter.thresholdTicks());
		if (!reached) return;
		CoWorldLog.debug("[ping] hand-back requested player={} rtt_ms={} ticks_above={} threshold={}",
			player, rttMillis, counter.ticksAbove(), counter.thresholdTicks());
		handBack.sustainedHighPing(sessionId, rttMillis, counter.ticksAbove());
	}

	public void close() {
		closed = true;
		PROBES.remove(probeId, this);
		BY_SESSION.remove(sessionId, this);
	}

	/** Network-thread write timestamp for the probe that is currently outstanding. */
	public static void onPacketSent(Packet<?> packet) {
		if (!(packet instanceof ClientboundKeepAlivePacket keepAlive)) return;
		PingMonitor monitor = PROBES.get(keepAlive.getId());
		if (monitor == null || monitor.closed) return;
		monitor.writtenAtNanos.compareAndSet(-1, System.nanoTime());
	}

	/**
	 * Consumes the echo of a monitor probe. Returns false for every other ID, so the handshake prober and
	 * then vanilla handle it.
	 */
	public static boolean onServerboundKeepAlive(ServerCommonPacketListenerImpl listener, long id) {
		PingMonitor monitor = PROBES.get(id);
		if (monitor == null || monitor.listener != listener) return false;
		monitor.echoed(System.nanoTime());
		return true;
	}
}
