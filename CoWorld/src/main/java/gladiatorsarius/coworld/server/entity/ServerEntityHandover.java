package gladiatorsarius.coworld.server.entity;

import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Topology;
import gladiatorsarius.coworld.common.handover.HandoverRelay;
import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.EntityStateBytes;
import gladiatorsarius.coworld.common.protocol.GroupPackets;
import gladiatorsarius.coworld.common.protocol.SubServerLink;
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
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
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
 * {@link EntityTickGate}, which is armed only while a transfer is in flight so the ordinary entity tick pays one
 * volatile read), sent once with {@link EntityGroupStateProducer}, and installed by the destination before any member
 * ticks again. The source keeps its authoritative instances until the destination confirms the install with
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

	/** One group that came back, with the session that sent it and must be told when it is installed here. */
	private record Returning(ServerEntityGroupRecovery.Baseline baseline, SubServer sender) {
	}

	/** One group the real server passed from its owner to another session. */
	private record Forward(SubServer sender, SubServer destination, EntityGroupInstalls.GroupKey group) {
	}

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
	/** The state of every group the real server has sent away, so a group is never lost with its session. */
	private final ServerEntityGroupRecovery recovery = new ServerEntityGroupRecovery();
	/** Groups that came back and wait for the real server's tail, with the session to confirm to when they land. */
	private final ArrayDeque<Returning> returning = new ArrayDeque<>();
	/** Groups the real server forwarded to another session, so that session's confirmation reaches the sender. */
	private final Map<Long, Forward> forwards = new HashMap<>();
	/** How far into each session's owned chunks the scan has got, so every chunk is visited in turn. */
	private final Map<UUID, Integer> cursors = new HashMap<>();
	private long nextAttempt = 1;
	/** The server this view ticks with, for the confirmations it sends outside a tick. */
	private volatile MinecraftServer server;

	public ServerEntityHandover(OwnershipLedger ledger, OwnershipSessions sessions,
			Function<Identifier, ServerLevel> levels) {
		this.ledger = Objects.requireNonNull(ledger, "ledger");
		this.sessions = Objects.requireNonNull(sessions, "sessions");
		this.levels = Objects.requireNonNull(levels, "levels");
	}

	/** Stop: a server that is stopping holds nothing, and every entity may tick again. */
	public void clear() {
		flights.clear();
		forwards.clear();
		returning.clear();
		owners.clear();
		cursors.clear();
		holds.clear();
		EntityTickGate.release(holds);
	}

	/** One server tick: abandon what waited too long, then walk the session-owned chunks on the cadence. */
	public void tick(MinecraftServer server, long tick) {
		this.server = server;
		abandon(tick);
		installReturning();
		if (tick % SCAN_INTERVAL_TICKS != 0) return;
		for (var session : boundSessions(server)) scan(server, session, tick);
	}

	/**
	 * One destination's confirmation. It releases the hold and drops the source's instances, and only a confirmation
	 * that names the exact attempt, lead, generation and completed tick the source sent can do either.
	 */
	public void receive(SubServer reporter, GroupPackets.EntityGroupInstalled installed) {
		var flight = flights.get(installed.attemptId());
		if (flight == null) {
			forwarded(reporter, installed);
			return;
		}
		if (!flight.destination().equals(reporter)) return;
		if (!flight.dimension().equals(installed.dimension()) || !flight.lead().equals(installed.lead())) return;
		if (flight.generation() != installed.generation() || flight.tick() != installed.completedTick()) return;
		flights.remove(installed.attemptId());
		if (!installed.accepted()) {
			// The destination could not install the group: the source keeps it and every member ticks again.
			transfers.release(flight.group(), flight.generation(), flight.tick());
			recovery.forget(flight.group());
			if (flights.isEmpty()) EntityTickGate.release(holds);
			CoWorldLog.debug("[entity] group refused by its destination lead={} dimension={} session={} attempt={}",
				flight.lead(), flight.dimension(), reporter.sessionId(), installed.attemptId());
			return;
		}
		var level = levels.apply(flight.dimension());
		if (level != null) {
			var slots = new ServerEntityGroupSlots(level, LIMITS);
			for (var member : flight.members()) slots.remove(member);
		}
		transfers.release(flight.group(), flight.generation(), flight.tick());
		owners.put(flight.group(), reporter);
		if (flights.isEmpty()) EntityTickGate.release(holds);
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
		if (flights.isEmpty()) EntityTickGate.release(holds);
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
			// The real server moves a group out of its own chunks into a session. A group that already belongs to a
			// session is moved by that session: it sends the group back, and receiveGroupState passes it on.
			if (!(candidate.destination().owner() instanceof SubServer destination)) continue;
			try {
				send(server, level, dimension, topology, candidate, destination, tick);
			} catch (RuntimeException unsendable) {
				// One group the hold map refuses must not take the server's tick with it: the next boundary tries it
				// again, and every other group on this boundary still moves.
				CoWorldLog.debug("[entity] group not sent lead={} dimension={} reason={}", candidate.group().lead(),
					dimension, unsendable.getMessage());
			}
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
		var payload = new GroupPackets.EntityGroupState(nextAttempt, dimension, candidate.group().lead(),
			candidate.destination().generation(), tick, produced.members());
		int bytes = HandoverRelay.frame(payload).length;
		if (bytes > SubServerLink.MAX_FRAME_BYTES) {
			// The group state crosses the sub-server link, so a group bigger than one frame could never arrive. It is
			// refused here, where the source still holds it, instead of being dropped in the relay.
			CoWorldLog.debug("[entity] group refused lead={} dimension={} reason=too-large bytes={} limit={}",
				candidate.group().lead(), dimension, bytes, SubServerLink.MAX_FRAME_BYTES);
			return;
		}
		var attempt = nextAttempt++;
		transfers.begin(dimension, tick, candidate);
		var flight = new Flight(new EntityGroupInstalls.GroupKey(dimension, candidate.group().lead()), dimension,
			candidate.group().lead(), candidate.destination().generation(), tick, candidate.group().members(),
			destination);
		flights.put(attempt, flight);
		recovery.remember(new EntityGroupInstalls.GroupKey(dimension, candidate.group().lead()),
			new ServerEntityGroupRecovery.Baseline(attempt, dimension, candidate.group().lead(),
				candidate.destination().generation(), tick, produced.members(), destination));
		EntityTickGate.install(holds);
		ServerPlayNetworking.send(player, payload);
		CoWorldLog.debug("[entity] group sent lead={} dimension={} session={} generation={} tick={} members={}",
			candidate.group().lead(), dimension, destination.sessionId(), candidate.destination().generation(), tick,
			produced.members().size());
	}

	/**
	 * One group its owner sent back, because the lead left the chunks that owner holds. The real server installs it
	 * when the lead stands in a chunk it owns, and otherwise passes it to the session that owns that chunk; either way
	 * the sender is only told once the group is somewhere.
	 */
	public void receiveGroupState(SubServer sender, GroupPackets.EntityGroupState state) {
		var key = new EntityGroupInstalls.GroupKey(state.dimension(), state.lead());
		var owner = owners.get(key);
		if (owner == null) {
			refuse(sender, state, "unknown-group");
			return;
		}
		if (!sender.equals(owner)) {
			// The group is not this session's any more. Whoever holds it now is the authority, so the sender is told
			// its copy may leave.
			confirm(sender, accepted(state));
			CoWorldLog.debug("[entity] group returned by a session that does not own it lead={} session={}",
				state.lead(), sender.sessionId());
			return;
		}
		var baseline = recovery.baseline(key);
		if (baseline != null) {
			var known = new HashSet<UUID>();
			for (var member : baseline.members()) known.add(member.uuid());
			for (var member : state.members()) {
				if (!known.contains(member.uuid())) {
					// A session may hand back the group the real server sent it, never a member it named itself:
					// otherwise a session that owns one group could name any entity and have it replaced.
					refuse(sender, state, "unknown-member");
					return;
				}
			}
		}
		var chunk = leadChunk(state);
		if (chunk == null) {
			refuse(sender, state, "no-position");
			return;
		}
		var destination = ledger.ownership(state.dimension(), chunk).owner();
		if (destination instanceof SubServer next) {
			if (next.equals(sender)) {
				// The committed ledger still gives this session the lead's chunk, so the group has nowhere to go yet.
				// The sender keeps it and offers it again once the ledger catches up.
				refuse(sender, state, "still-owned");
				return;
			}
			var player = player(next);
			if (player == null) {
				refuse(sender, state, "destination-offline");
				return;
			}
			forwards.put(state.attemptId(), new Forward(sender, next, key));
			ServerPlayNetworking.send(player, state);
			CoWorldLog.debug("[entity] group forwarded lead={} from={} to={}", state.lead(), sender.sessionId(),
				next.sessionId());
			return;
		}
		if (!(destination instanceof RealServer)) {
			refuse(sender, state, "no-destination");
			return;
		}
		returning.add(new Returning(new ServerEntityGroupRecovery.Baseline(state.attemptId(), state.dimension(),
			state.lead(), state.generation(), state.completedTick(), state.members(), sender), sender));
	}

	/** The accepted answer to one transfer: the destination holds the group, so the sender may drop its copy. */
	private static GroupPackets.EntityGroupInstalled accepted(GroupPackets.EntityGroupState state) {
		return new GroupPackets.EntityGroupInstalled(state.attemptId(), state.dimension(), state.lead(),
			state.generation(), state.completedTick(), true);
	}

	/** The refused answer to a return: the group was not taken, so the sender keeps it and offers it again later. */
	private void refuse(SubServer sender, GroupPackets.EntityGroupState state, String reason) {
		refuse(sender, state.attemptId(), state.dimension(), state.lead(), state.generation(), state.completedTick(),
			reason);
	}

	/** The refused answer to a return the real server could not install. */
	private void refuse(SubServer sender, ServerEntityGroupRecovery.Baseline baseline, String reason) {
		refuse(sender, baseline.attemptId(), baseline.dimension(), baseline.lead(), baseline.generation(),
			baseline.completedTick(), reason);
	}

	private void refuse(SubServer sender, long attempt, Identifier dimension, UUID lead, long generation, long tick,
			String reason) {
		confirm(sender, new GroupPackets.EntityGroupInstalled(attempt, dimension, lead, generation, tick, false));
		CoWorldLog.debug("[entity] group return refused lead={} session={} reason={}", lead, sender.sessionId(),
			reason);
	}

	/** One session's connection ended: every group it held comes back from the state the real server kept. */
	public void forgetSession(SubServer gone) {
		for (var iterator = flights.entrySet().iterator(); iterator.hasNext(); ) {
			var entry = iterator.next();
			if (!entry.getValue().destination().equals(gone)) continue;
			iterator.remove();
			transfers.release(entry.getValue().group(), entry.getValue().generation(), entry.getValue().tick());
		}
		forwards.entrySet().removeIf(entry -> entry.getValue().destination().equals(gone));
		var lost = recovery.lost(gone);
		for (var baseline : lost) {
			owners.remove(new EntityGroupInstalls.GroupKey(baseline.dimension(), baseline.lead()));
			returning.add(new Returning(baseline, gone));
		}
		if (flights.isEmpty()) EntityTickGate.release(holds);
		CoWorldLog.debug("[entity] session lost session={} groups={}", gone.sessionId(), lost.size());
	}

	/** Install every group that came back, at the real server's own tail. */
	private void installReturning() {
		while (!returning.isEmpty()) {
			var back = returning.poll();
			var level = levels.apply(back.baseline().dimension());
			if (level == null) continue;
			if (!recovery.install(level, back.baseline())) {
				// The group cannot come back here either: the sender keeps it rather than waiting on no answer.
				refuse(back.sender(), back.baseline(), "install-failed");
				continue;
			}
			var key = new EntityGroupInstalls.GroupKey(back.baseline().dimension(), back.baseline().lead());
			owners.put(key, RealServer.INSTANCE);
			recovery.forget(key);
			confirm(back.sender(), new GroupPackets.EntityGroupInstalled(back.baseline().attemptId(),
				back.baseline().dimension(), back.baseline().lead(), back.baseline().generation(),
				back.baseline().completedTick(), true));
			CoWorldLog.debug("[entity] group back on the real server lead={} dimension={}",
				back.baseline().lead(), back.baseline().dimension());
		}
	}

	/** A confirmation for a group the real server passed on: the sender may drop its instances now. */
	private void forwarded(SubServer reporter, GroupPackets.EntityGroupInstalled installed) {
		var forward = forwards.get(installed.attemptId());
		if (forward == null || !forward.destination().equals(reporter)) return;
		if (!forward.group().dimension().equals(installed.dimension())
			|| !forward.group().lead().equals(installed.lead())) {
			return;
		}
		forwards.remove(installed.attemptId());
		owners.put(forward.group(), reporter);
		var baseline = recovery.baseline(forward.group());
		if (baseline != null) {
			recovery.remember(forward.group(), new ServerEntityGroupRecovery.Baseline(baseline.attemptId(),
				baseline.dimension(), baseline.lead(), installed.generation(), installed.completedTick(),
				baseline.members(), reporter));
		}
		confirm(forward.sender(), installed);
		CoWorldLog.debug("[entity] group moved between sessions lead={} to={}", installed.lead(), reporter.sessionId());
	}

	private void confirm(SubServer session, GroupPackets.EntityGroupInstalled installed) {
		var player = player(session);
		if (player == null) return;
		ServerPlayNetworking.send(player, installed);
	}

	/** The lead's chunk, read from the state the owner sent: the member's own saved position. */
	private static ChunkPos leadChunk(GroupPackets.EntityGroupState state) {
		for (var member : state.members()) {
			if (!member.uuid().equals(state.lead())) continue;
			var data = EntityStateBytes.decode(member.data(), LIMITS);
			if (!(data.get("Pos") instanceof ListTag position) || position.size() != 3) return null;
			var x = coordinate(position.get(0));
			var z = coordinate(position.get(2));
			return x == null || z == null ? null : new ChunkPos(x >> 4, z >> 4);
		}
		return null;
	}

	private static Integer coordinate(Tag tag) {
		if (!(tag instanceof net.minecraft.nbt.DoubleTag value) || !Double.isFinite(value.value())) return null;
		return (int) Math.floor(value.value());
	}

	private ServerPlayer player(SubServer destination) {
		var current = server;
		return current == null ? null : player(current, destination);
	}

	private ServerPlayer player(MinecraftServer server, SubServer destination) {
		var playerId = sessions.player(destination.sessionId());
		return playerId == null ? null : server.getPlayerList().getPlayer(playerId);
	}
}
