package gladiatorsarius.coworld.server.entity;

import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Topology;
import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.protocol.GroupPackets;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Owner;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Ownership;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import gladiatorsarius.coworld.server.ownership.OwnershipSessions;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/**
 * The real server's entity authority view and the transfer of every group whose lead stands in another owner's chunk.
 *
 * <p>{@code docs/entity-handover.md} is the contract. The real server resolves the groups of the chunks sessions own
 * out of the live level, plans them with {@link EntityOwnershipTracker} against the committed ledger, and moves a
 * group that crossed: the whole group is held out of the tick ({@link EntityGroupInstalls} through
 * {@link EntityTickGate}), sent once with {@link EntityGroupStateProducer}, and installed by the destination before any
 * member ticks again. The source keeps its authoritative instances until the destination confirms the install with
 * {@code coworld:entity_group_installed}, and abandons the transfer after {@link #ABANDON_AFTER_TICKS} without one,
 * which releases the group and keeps the instances.
 *
 * <p>The scan runs on a cadence over the chunks sessions own, not over the level: the cost follows what is offloaded.
 * A group is only planned when every member was found, because a group sent short would install a destination that is
 * neither the old authority nor the new one.
 *
 * <p>Server thread only.
 */
public final class ServerEntityHandover {
	/** The scan cadence, in ticks. It walks every session-owned chunk and the entities standing in them. */
	static final int SCAN_INTERVAL_TICKS = 5;
	/** How many owned chunks one boundary inspects, so the cost per tick stays bounded whatever a session owns. */
	static final int SCAN_CHUNKS_PER_BOUNDARY = 32;
	/** How long a sent group may stay unconfirmed before the transfer is abandoned and the group ticks again. */
	static final int ABANDON_AFTER_TICKS = 200;
	private static final CanonicalReader.Limits LIMITS =
		new CanonicalReader.Limits(GroupPackets.GROUP_PAYLOAD_LIMIT, 32, 4_000_000);

	/** One group on its way to a session, at the attempt its payload named. */
	private record Flight(EntityGroupInstalls.GroupKey group, Identifier dimension, UUID lead, long generation, long tick,
			Set<UUID> members, SubServer destination) {
	}

	private final OwnershipLedger ledger;
	private final OwnershipSessions sessions;
	private final Function<Identifier, ServerLevel> levels;
	private final EntityGroupInstalls holds = new EntityGroupInstalls();
	private final EntityGroupTransfers transfers = new EntityGroupTransfers(holds);
	/** The session each group was confirmed to belong to, which is the old authority the next plan compares against. */
	private final Map<EntityGroupInstalls.GroupKey, Owner> owners = new HashMap<>();
	private final Map<Long, Flight> flights = new HashMap<>();
	/** How far into each session's owned chunks the scan has got, so every chunk is visited in turn. */
	private final Map<UUID, Integer> cursors = new HashMap<>();
	private long nextAttempt = 1;

	public ServerEntityHandover(OwnershipLedger ledger, OwnershipSessions sessions,
			Function<Identifier, ServerLevel> levels) {
		this.ledger = Objects.requireNonNull(ledger, "ledger");
		this.sessions = Objects.requireNonNull(sessions, "sessions");
		this.levels = Objects.requireNonNull(levels, "levels");
	}

	/** Start answering the entity tick gate with this view's holds. */
	public void install() {
		EntityTickGate.install(holds);
	}

	/** Stop: a server that is stopping holds nothing, and every entity may tick again. */
	public void clear() {
		flights.clear();
		owners.clear();
		cursors.clear();
		holds.clear();
		EntityTickGate.clear();
	}

	/** One server tick: abandon what waited too long, then walk the session-owned chunks on the cadence. */
	public void tick(MinecraftServer server, long tick) {
		abandon(tick);
		if (tick % SCAN_INTERVAL_TICKS != 0) return;
		for (var session : boundSessions(server)) scan(server, session, tick);
	}

	/**
	 * One destination's confirmation. It releases the hold and drops the source's instances, and only a confirmation
	 * that names the exact attempt, lead, generation and completed tick the source sent can do either.
	 */
	public void receive(SubServer reporter, GroupPackets.EntityGroupInstalled installed) {
		var flight = flights.get(installed.attemptId());
		if (flight == null) return;
		if (!flight.destination().equals(reporter)) return;
		if (!flight.dimension().equals(installed.dimension()) || !flight.lead().equals(installed.lead())) return;
		if (flight.generation() != installed.generation() || flight.tick() != installed.completedTick()) return;
		flights.remove(installed.attemptId());
		var level = levels.apply(flight.dimension());
		if (level != null) {
			var slots = new ServerEntityGroupSlots(level, LIMITS);
			for (var member : flight.members()) slots.remove(member);
		}
		transfers.release(flight.group(), flight.generation(), flight.tick());
		owners.put(flight.group(), reporter);
		if (flights.isEmpty()) EntityTickGate.clear();
		CoWorldLog.debug("[entity] group installed lead={} dimension={} session={} generation={} tick={} members={}",
			flight.lead(), flight.dimension(), reporter.sessionId(), flight.generation(), flight.tick(),
			flight.members().size());
	}

	/** Release every transfer that the destination never confirmed, and keep the source's instances. */
	private void abandon(long tick) {
		for (var iterator = flights.entrySet().iterator(); iterator.hasNext(); ) {
			var entry = iterator.next();
			var flight = entry.getValue();
			if (tick - flight.tick() < ABANDON_AFTER_TICKS) continue;
			iterator.remove();
			transfers.release(flight.group(), flight.generation(), flight.tick());
			CoWorldLog.debug("[entity] group transfer abandoned lead={} dimension={} session={} attempt={} waited={}",
				flight.lead(), flight.dimension(), flight.destination().sessionId(), entry.getKey(),
				tick - flight.tick());
		}
		if (flights.isEmpty()) EntityTickGate.clear();
	}

	private List<SubServer> boundSessions(MinecraftServer server) {
		var bound = new ArrayList<SubServer>();
		for (var player : server.getPlayerList().getPlayers()) {
			var session = sessions.session(player.getUUID());
			if (session != null) bound.add(new SubServer(session));
		}
		return bound;
	}

	/** One session's owned chunks: their groups, planned against the committed ownership of the lead's chunk. */
	private void scan(MinecraftServer server, SubServer session, long tick) {
		var owned = new ArrayList<Map.Entry<Identifier, ChunkPos>>();
		for (var entry : ledger.ownedChunks(session).entrySet()) {
			for (var chunk : entry.getValue()) owned.add(Map.entry(entry.getKey(), chunk));
		}
		if (owned.isEmpty()) {
			cursors.remove(session.sessionId());
			return;
		}
		int start = Math.floorMod(cursors.getOrDefault(session.sessionId(), 0), owned.size());
		int count = Math.min(SCAN_CHUNKS_PER_BOUNDARY, owned.size());
		for (int index = 0; index < count; index++) {
			var entry = owned.get((start + index) % owned.size());
			var level = levels.apply(entry.getKey());
			if (level == null) continue;
			var seeds = ServerEntityTopology.entitiesIn(level, entry.getValue());
			if (seeds.isEmpty()) continue;
			var topology = ServerEntityTopology.of(level, seeds);
			if (topology != null) plan(server, level, entry.getKey(), topology, tick);
		}
		cursors.put(session.sessionId(), (start + count) % owned.size());
	}

	/**
	 * Plan every group this scan found. A group already on its way is left alone: its hold is what stops it ticking,
	 * and a second plan would only replace the attempt the destination is installing.
	 */
	private void plan(MinecraftServer server, ServerLevel level, Identifier dimension, Topology topology, long tick) {
		var committed = new HashMap<ChunkPos, Ownership>();
		var roster = new ArrayList<EntityOwnershipTracker.CompletedGroup>();
		for (var group : topology.groups().values()) {
			var key = new EntityGroupInstalls.GroupKey(dimension, group.lead());
			committed.put(group.chunk(), ledger.ownership(dimension, group.chunk()));
			roster.add(new EntityOwnershipTracker.CompletedGroup(group.lead(), group.members(),
				owners.getOrDefault(key, RealServer.INSTANCE)));
		}
		var planned = EntityOwnershipTracker.plan(dimension, tick, committed, roster, topology);
		for (var candidate : planned.transfers().values()) {
			var key = new EntityGroupInstalls.GroupKey(dimension, candidate.group().lead());
			if (transfers.pending(key).isPresent()) continue;
			// v1: the real server moves a group out of its own chunks into a session. A group that already belongs
			// to a session needs that session's state, which is the reverse direction and not built yet.
			if (!(candidate.destination().owner() instanceof SubServer destination)) continue;
			send(server, level, dimension, topology, candidate, destination, tick);
		}
	}

	private void send(MinecraftServer server, ServerLevel level, Identifier dimension, Topology topology,
			EntityOwnershipTracker.TransferCandidate candidate, SubServer destination, long tick) {
		var player = player(server, destination);
		if (player == null) return;
		var produced = EntityGroupStateProducer.produce(candidate.group(), topology.riding(), topology.leashes(),
			new ServerEntityStates(level)).orElse(null);
		if (produced == null) {
			CoWorldLog.debug("[entity] group refused lead={} dimension={} reason=member-gone",
				candidate.group().lead(), dimension);
			return;
		}
		var attempt = nextAttempt++;
		transfers.begin(dimension, tick, candidate);
		var flight = new Flight(new EntityGroupInstalls.GroupKey(dimension, candidate.group().lead()), dimension,
			candidate.group().lead(), candidate.destination().generation(), tick, candidate.group().members(),
			destination);
		flights.put(attempt, flight);
		EntityTickGate.install(holds);
		ServerPlayNetworking.send(player, new GroupPackets.EntityGroupState(attempt, dimension,
			candidate.group().lead(), candidate.destination().generation(), tick, produced.members()));
		CoWorldLog.debug("[entity] group sent lead={} dimension={} session={} generation={} tick={} members={}",
			candidate.group().lead(), dimension, destination.sessionId(), candidate.destination().generation(), tick,
			produced.members().size());
	}

	private ServerPlayer player(MinecraftServer server, SubServer destination) {
		var playerId = sessions.player(destination.sessionId());
		return playerId == null ? null : server.getPlayerList().getPlayer(playerId);
	}
}
