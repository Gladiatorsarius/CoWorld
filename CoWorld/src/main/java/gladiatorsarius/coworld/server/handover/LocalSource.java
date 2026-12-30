package gladiatorsarius.coworld.server.handover;

import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.level.ChunkPos;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

/**
 * The real server's source role for one handover ({@code docs/handover.md}, "Role collapse").
 *
 * <p>When the real server is the source, the stop the coordinator sends comes back to it in process instead of
 * addressing a packet to itself. Nothing answered it: the payload fell past the local destination, which holds only
 * a destination's payloads, and the coordinator has no case for a stop, so the stop was dropped and the source never
 * sent the final marker the destination attests against - the chain waited out its budget with the stop tick never
 * named.
 *
 * <p>This is that in-process source. It takes the stop, selects the tick the source's own simulation reached when the
 * stop arrived, and answers with the final marker the coordinator relays to the destination: the tick each member
 * stopped at, the frontier exactly one tick past it, and the correlation id the destination echoes back with its
 * installation. It answers no offer, readiness or commit, which are the other roles'.
 *
 * <p>It decides nothing about eligibility or ownership and installs nothing: the ledger decides every phase, and the
 * coordinator relays what this reports exactly as it relays a sub-server source's marker. Server thread only.
 */
public final class LocalSource {
	/** Where the final marker goes: the coordinator, as the source's report. */
	private final Consumer<CustomPacketPayload> report;
	/** The tick this server's simulation has completed, which is the first tick a stop can name. */
	private final LongSupplier completedTick;
	/** The attempts whose stop this source holds, so a commit or an abort can end them. */
	private final Map<Long, HandoverPackets.Stop> held = new LinkedHashMap<>();

	public LocalSource(Consumer<CustomPacketPayload> report, LongSupplier completedTick) {
		this.report = Objects.requireNonNull(report, "report");
		this.completedTick = Objects.requireNonNull(completedTick, "completedTick");
	}

	/**
	 * Take one payload the real server received as a source. Returns true when this class consumed it, so the caller
	 * must not hand it to the coordinator as a destination's message.
	 */
	public boolean accept(CustomPacketPayload payload) {
		return switch (payload) {
			case HandoverPackets.Stop stop -> stop(stop);
			case HandoverPackets.Commit commit -> held.remove(commit.attemptId()) != null;
			case HandoverPackets.Abort abort -> held.remove(abort.attemptId()) != null;
			default -> false;
		};
	}

	/** Whether this source is still holding a stop for an attempt. */
	public boolean holding(long attemptId) {
		return held.containsKey(attemptId);
	}

	/**
	 * The source stops here. The tick it reports is the one its simulation completed when the stop arrived, and the
	 * frontier is exactly one tick past it, which is what the ledger checks before it accepts the marker.
	 */
	private boolean stop(HandoverPackets.Stop stop) {
		long stoppedAt = completedTick.getAsLong();
		var ticks = new LinkedHashMap<ChunkPos, Long>();
		var boundary = new LinkedHashMap<ChunkPos, HandoverPackets.Frontier>();
		for (var chunk : stop.unit().chunks()) {
			ticks.put(chunk, stoppedAt);
			boundary.put(chunk, new HandoverPackets.Frontier(stoppedAt + 1, 0L));
		}
		held.put(stop.attemptId(), stop);
		// The correlation id ties this marker to the installation the destination answers with, and the destination
		// echoes the state it was given rather than deriving one of its own.
		var stateId = UUID.randomUUID();
		report.accept(new HandoverPackets.FinalMarker(stop.attemptId(), new HandoverPackets.FinalState(ticks,
			new HandoverPackets.Boundary(boundary), stateId, Map.of())));
		CoWorldLog.info("[handover] source stopped attempt={} tick={} chunks={}", stop.attemptId(), stoppedAt,
			ticks.size());
		return true;
	}
}
