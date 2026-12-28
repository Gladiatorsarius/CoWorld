package gladiatorsarius.coworld.server.deltasync;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Frontier;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.common.cyclesync.UnitHistory;
import gladiatorsarius.coworld.common.protocol.CyclePackets;
import gladiatorsarius.coworld.server.handover.HandoverCoordinator;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.LongSupplier;

/**
 * The real server's completed-cycle lanes, one per accepted session that owns something.
 *
 * <p>A lane is opened at an ownership commit and only there: the commit is the one moment the real server knows which
 * unit a session owns, at which generation, and from which boundary the owner's simulation continues. The ledger tells
 * this class about every commit in the same serialized step that grants the ownership
 * ({@link OwnershipLedger#onCommit}), so the lane's baseline can never be older than the ownership it describes. A
 * commit moves the unit out of the source session's lane and into the destination's in that same call.
 *
 * <p>A session that owns nothing has no lane, and a cycle from it is dropped rather than admitted against an invented
 * baseline. A lane whose liveness timer expires reclaims through {@link SessionCycles} and is dropped here, and a
 * disconnect drops the lane without reclaiming: the ledger's disconnect recovery owns that decision.
 *
 * <p>Server thread only.
 */
public final class ServerCycleLanes {
	/**
	 * Complete cycles a session may buffer behind a gap. A cycle is one tick's changes, so a handful covers ordinary
	 * reordering; a longer gap needs a fresh snapshot rather than a longer queue.
	 */
	public static final int MAX_BUFFERED_CYCLES = 8;
	/** Bytes those buffered cycles may hold, counted from the messages that arrived. */
	public static final long MAX_BUFFERED_BYTES = 16L * 1024 * 1024;

	private final OwnershipLedger ledger;
	private final HandoverCoordinator handovers;
	private final ServerChunkInstall install;
	private final int timeoutTicks;
	private final LongSupplier ticks;
	private final Map<UUID, ServerCycleLane> lanes = new HashMap<>();
	private Relay relay = (producer, cycle, header) -> { };
	private ServerInputLanes inputs;

	public ServerCycleLanes(OwnershipLedger ledger, HandoverCoordinator handovers, ServerChunkInstall install,
			int timeoutTicks, LongSupplier ticks) {
		this.ledger = Objects.requireNonNull(ledger, "ledger");
		this.handovers = Objects.requireNonNull(handovers, "handovers");
		this.install = Objects.requireNonNull(install, "install");
		this.ticks = Objects.requireNonNull(ticks, "ticks");
		if (timeoutTicks < 1) throw new IllegalArgumentException("non-positive timeout");
		this.timeoutTicks = timeoutTicks;
	}

	/**
	 * Where an installed cycle goes next. A relay is only ever told about a cycle the server installed, because a
	 * result the real server refused must not reach anyone else's cache as if it were accepted.
	 */
	@FunctionalInterface
	public interface Relay {
		/** One installed cycle, the session that produced it and the header it was admitted as. */
		void installed(UUID producer, CyclePackets.Cycle cycle, CompletedCycles.Header header);
	}

	/**
	 * Take each cycle's input floors from this session's input routing, so a cycle that does not carry the sequence the
	 * owner acknowledged is refused instead of installed. Without one, every floor stays zero, which is true while no
	 * input has been sequenced for any chunk.
	 */
	public void inputs(ServerInputLanes inputs) {
		this.inputs = Objects.requireNonNull(inputs, "inputs");
	}

	/** Route every installed cycle to this relay; the default relay sends nothing. */
	public void relay(Relay relay) {
		this.relay = Objects.requireNonNull(relay, "relay");
	}

	/**
	 * Take one committed transfer into account: the destination gains the unit's history at the boundary it installed,
	 * and the source loses it. Both lanes are rebuilt rather than patched, because a lane's baseline is immutable
	 * admission state and a commit is exactly the point where the old epoch's remaining cycles stop being admissible.
	 */
	public void committed(OwnershipLedger.Commit commit) {
		Objects.requireNonNull(commit, "commit");
		var unit = commit.offer().unit();
		var history = UnitHistory.of(unit);
		var frontier = ServerCycleLane.frontierOf(commit, commit.ownership().generation(),
			appliedInputs(commit, unit));
		if (commit.ownership().owner() instanceof OwnershipLedger.SubServer destination) {
			var existing = lanes.get(destination.sessionId());
			var baseline = new HashMap<History, Frontier>();
			long sequence = 0;
			if (existing != null) {
				baseline.putAll(existing.installed());
				sequence = existing.installedSequence();
			}
			baseline.put(history, frontier);
			lanes.put(destination.sessionId(), open(destination, baseline, sequence));
		}
		if (commit.offer().source() instanceof OwnershipLedger.SubServer source) {
			var existing = lanes.get(source.sessionId());
			if (existing != null) {
				var baseline = new HashMap<>(existing.installed());
				baseline.remove(history);
				lanes.put(source.sessionId(), open(source, baseline, existing.installedSequence()));
			}
		}
		var inputs = this.inputs;
		if (inputs != null && commit.offer().source() instanceof OwnershipLedger.SubServer source
				&& commit.ownership().owner() instanceof OwnershipLedger.SubServer destination) {
			// The sequence history of every member travels with the unit: a target left on the old session's routing
			// would send the new owner's actions to a session that no longer owns the chunk.
			for (var member : unit.chunks()) {
				inputs.handOver(new ChunkHashComparer.ChunkKey(unit.dimension(), member), source.sessionId(),
					destination.sessionId(), commit.ownership().generation());
			}
		}
	}

	/**
	 * Admit and install one reported cycle for the session the connection authenticated. A session with no lane owns
	 * nothing, so there is no frontier its cycle could continue and the message is dropped.
	 */
	public Optional<ServerCycleLane.Received> receive(UUID session, CyclePackets.Cycle cycle, long now) {
		Objects.requireNonNull(session, "session");
		Objects.requireNonNull(cycle, "cycle");
		var lane = lanes.get(session);
		if (lane == null) return Optional.empty();
		var received = lane.receive(cycle, now);
		if (received.install() == CycleInstaller.Outcome.INSTALLED) {
			relay.installed(session, cycle, cycle.header(CyclePackets.accountedBytes(cycle)));
		}
		return Optional.of(received);
	}

	/** Age every lane's liveness timer and drop the ones that reclaimed their session. */
	public void tick(long now) {
		if (lanes.isEmpty()) return;
		var iterator = lanes.values().iterator();
		while (iterator.hasNext()) {
			var lane = iterator.next();
			Optional<OwnershipLedger.Reclaimed> reclaimed;
			try {
				reclaimed = lane.tick(now);
			} catch (RuntimeException failure) {
				// A lane that cannot age must not stop the server tick; it is dropped and its session keeps no lane.
				iterator.remove();
				continue;
			}
			if (reclaimed.isPresent()) iterator.remove();
		}
	}

	/** Forget a session's lane. Its chunks stay the session's until the ledger reclaims them. */
	public void disconnect(UUID session) {
		lanes.remove(Objects.requireNonNull(session, "session"));
		var routing = inputs;
		if (routing != null) routing.disconnect(session);
	}

	/** Whether this session currently has a lane, which is what makes its cycles admissible at all. */
	public boolean active(UUID session) {
		return lanes.containsKey(session);
	}

	/** The sessions that hold a lane, which are the sessions that own something. */
	public Set<UUID> sessions() {
		return Set.copyOf(lanes.keySet());
	}

	/**
	 * The newest completed tick this session has installed, or -1 when it holds no lane. A lane's baseline is the
	 * boundary its ownership was committed at, so this advance is the sub-server's own progress, not the real
	 * server's: it is what a TPS window measures.
	 */
	public long installedTick(UUID session) {
		var lane = lanes.get(session);
		if (lane == null) return -1;
		long newest = -1;
		for (var frontier : lane.installed().values()) {
			newest = Math.max(newest, frontier.tick());
		}
		return newest;
	}

	/** This session's lane, for the caller that has to read what it holds. */
	Optional<ServerCycleLane> lane(UUID session) {
		return Optional.ofNullable(lanes.get(session));
	}

	private ServerCycleLane open(OwnershipLedger.SubServer session, Map<History, Frontier> baseline, long sequence) {
		var lane = ServerCycleLane.opened(session, baseline, sequence, ticks.getAsLong(), ledger, handovers, install,
			timeoutTicks, MAX_BUFFERED_CYCLES, MAX_BUFFERED_BYTES);
		var routing = inputs;
		if (routing != null) {
			routing.joined(session.sessionId());
			lane.floors(installed -> routing.floors(session.sessionId(), installed));
		}
		return lane;
	}
	/**
	 * The input sequence the session handing this unit over acknowledged for each member, which is the floor the
	 * destination's baseline starts from. A hand-back from the real server has no input route, so every member
	 * floors at zero.
	 */
	private Map<net.minecraft.world.level.ChunkPos, Long> appliedInputs(OwnershipLedger.Commit commit,
			gladiatorsarius.coworld.common.types.TransferUnit unit) {
		var lanes = this.inputs;
		if (lanes == null || !(commit.offer().source() instanceof OwnershipLedger.SubServer source)) {
			return Map.of();
		}
		var applied = new HashMap<net.minecraft.world.level.ChunkPos, Long>();
		for (var member : unit.chunks()) {
			applied.put(member, lanes.acknowledgedFloor(source.sessionId(),
				new ChunkHashComparer.ChunkKey(unit.dimension(), member)));
		}
		return applied;
	}


	/** The installed baseline this session's lane holds, or an empty map when it has no lane. */
	public Map<gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History,
			gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Frontier> baseline(UUID session) {
		var lane = lanes.get(Objects.requireNonNull(session, "session"));
		return lane == null ? Map.of() : lane.baseline();
	}


}
