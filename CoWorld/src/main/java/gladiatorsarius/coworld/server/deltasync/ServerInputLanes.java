package gladiatorsarius.coworld.server.deltasync;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.inputsync.InputScope;
import gladiatorsarius.coworld.common.protocol.InputPackets;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * The real server's input routes, one per accepted session, and the floors they become for that session's next cycle.
 *
 * <p>docs/delta-sync.md gives the owner's acknowledgement one job beyond ordering: the applied sequence is the floor
 * the real server holds the owner to, and it travels with the next completed cycle's frontier. {@link InputRouting}
 * keeps the sequences and the acknowledged floor per target; this class keeps one routing per session, takes the
 * watermarks the owner sends, and projects those floors onto the chunks a cycle advertises.
 *
 * <p>A chunk nothing has ever been sequenced for has a real floor of zero: no input was assigned to it, so no applied
 * sequence can exist. A chunk routed to another session or generation is a different case and is left out of the map
 * entirely, which makes {@link CycleInstaller} refuse the cycle instead of installing state whose input bookkeeping
 * does not match the owner that produced it.
 *
 * <p>This is the receive half only. Nothing here intercepts a real-server action: which vanilla paths are the external
 * actions the docs list is still undecided, so {@link ServerInputForwarding} is not constructed and no action is
 * turned into a delivery. Server thread only.
 */
public final class ServerInputLanes {
	private final Map<UUID, InputRouting> routes = new HashMap<>();

	/** A session that owns something may receive and acknowledge inputs; its routing starts empty. */
	public void joined(UUID session) {
		routes.computeIfAbsent(Objects.requireNonNull(session, "session"), ignored -> new InputRouting());
	}

	/** Forget a session's routes. Its sequences do not outlive the session they were assigned for. */
	public void disconnect(UUID session) {
		routes.remove(Objects.requireNonNull(session, "session"));
	}

	/** The sessions that have a route, which is who may still have something to acknowledge. */
	public java.util.Set<UUID> sessions() {
		return java.util.Set.copyOf(routes.keySet());
	}

	/** This session's routing, or empty when it has none. */
	public Optional<InputRouting> routing(UUID session) {
		return Optional.ofNullable(routes.get(session));
	}

	/**
	 * Pause one target for a handover: the owner keeps its sequences but the real server stops forwarding to it until
	 * the attempt resolves, so an action that arrives during the attempt is retained rather than sent to an owner that
	 * is about to stop.
	 *
	 * @return false when this session has no such target at that generation
	 */
	public boolean pause(ChunkHashComparer.ChunkKey chunk, UUID session, long generation) {
		var routing = routes.get(Objects.requireNonNull(session, "session"));
		return routing != null && routing.pause(Objects.requireNonNull(chunk, "chunk"), session, generation);
	}

	/** Whether this session's target is held for a handover right now. */
	public boolean paused(UUID session, ChunkHashComparer.ChunkKey chunk) {
		var routing = routes.get(Objects.requireNonNull(session, "session"));
		return routing != null && routing.paused(Objects.requireNonNull(chunk, "chunk"));
	}

	/** Resume a target whose attempt failed, so the owner receives its retained actions again. */
	public boolean resume(ChunkHashComparer.ChunkKey chunk, UUID session, long generation) {
		var routing = routes.get(Objects.requireNonNull(session, "session"));
		return routing != null && routing.resume(Objects.requireNonNull(chunk, "chunk"), session, generation);
	}

	/**
	 * Move one target from the session handing it over to the session taking it, at the floor the handing-over session
	 * acknowledged. The sequence history travels with the target, so the new owner's routing answers for it and the
	 * old owner's no longer does.
	 *
	 * @return false when the handing-over session has no such target, so nothing was moved
	 */
	public boolean handOver(ChunkHashComparer.ChunkKey chunk, UUID fromSession, UUID toSession, long toGeneration) {
		Objects.requireNonNull(chunk, "chunk");
		Objects.requireNonNull(fromSession, "fromSession");
		Objects.requireNonNull(toSession, "toSession");
		var from = routes.get(fromSession);
		if (from == null) return false;
		var sequencer = from.take(chunk, fromSession, toSession, toGeneration);
		if (sequencer == null) return false;
		routes.computeIfAbsent(toSession, ignored -> new InputRouting()).adopt(chunk, sequencer);
		return true;
	}

	/**
	 * The sequence this session's route for the target acknowledged, or zero when nothing was ever sequenced for it.
	 * This is the floor a commit carries: it is what the owner said it applied, which is the only evidence the real
	 * server has of it.
	 */
	public long acknowledgedFloor(UUID session, ChunkHashComparer.ChunkKey chunk) {
		var routing = routes.get(Objects.requireNonNull(session, "session"));
		if (routing == null) return 0L;
		var route = routing.route(Objects.requireNonNull(chunk, "chunk"));
		if (route.isEmpty() || !route.get().ownerSession().equals(session)) return 0L;
		return routing.floors().get(chunk).lastAppliedSequence();
	}

	/**
	 * Take one acknowledgement from an owner. The watermark names its own target, session and generation, and a
	 * session can only acknowledge its own routing.
	 */
	public boolean acknowledge(UUID session, InputPackets.Watermark watermark) {
		Objects.requireNonNull(watermark, "watermark");
		var routing = routes.get(Objects.requireNonNull(session, "session"));
		return routing != null && routing.acknowledge(watermark);
	}

	/**
	 * The floor every chunk of one cycle has to carry. A chunk with no route has never been sequenced and floors at
	 * zero; a chunk routed to this session at this generation floors at the sequence it acknowledged; a chunk routed
	 * elsewhere is absent, so the install refuses the cycle rather than guessing.
	 */
	public Map<Chunk, Long> floors(UUID session, Map<CompletedCycles.History, CompletedCycles.Frontier> installed) {
		Objects.requireNonNull(installed, "installed");
		var routing = routes.get(Objects.requireNonNull(session, "session"));
		var floors = new HashMap<Chunk, Long>();
		for (var frontier : installed.values()) {
			for (var chunk : frontier.chunks().keySet()) {
				var key = key(chunk);
				Optional<InputScope<ChunkHashComparer.ChunkKey>> route = routing == null ? Optional.empty()
					: routing.route(key);
				if (route.isEmpty()) {
					floors.put(chunk, 0L);
					continue;
				}
				var scope = route.get();
				if (!scope.ownerSession().equals(session) || scope.generation() != frontier.generation()) continue;
				floors.put(chunk, routing.floors().get(key).lastAppliedSequence());
			}
		}
		return Map.copyOf(floors);
	}

	private static ChunkHashComparer.ChunkKey key(Chunk chunk) {
		return new ChunkHashComparer.ChunkKey(Identifier.parse(chunk.dimension()), new ChunkPos(chunk.x(), chunk.z()));
	}
}
