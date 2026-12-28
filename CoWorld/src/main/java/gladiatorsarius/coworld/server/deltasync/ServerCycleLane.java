package gladiatorsarius.coworld.server.deltasync;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Boundary;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Frontier;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.common.hash.ResidentChangeRecord;
import gladiatorsarius.coworld.common.protocol.CyclePackets;
import gladiatorsarius.coworld.server.handover.HandoverCoordinator;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;

import java.util.AbstractMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * One accepted session's completed-cycle lane as the real server runs it: admit the cycle the owner reports, install
 * the one that is complete, and age the liveness timer.
 *
 * <p>{@link SessionCycles} holds the admission rules and the timer; this class supplies the three things only a live
 * server can: the payload validator, the input floors and the install. The validator decodes the record's payload, so a
 * record this server cannot read refuses the whole cycle before anything is written. The install is
 * {@link ServerChunkInstall}, which writes the cycle's blocks and anchors its boundary or refuses the cycle whole. A
 * refusal is logged and leaves the installed boundary where it was, exactly as docs/delta-sync.md requires; the owner
 * then needs a fresh snapshot.
 *
 * <p>The input floor is zero for every chunk until {@link ServerCycleLanes} supplies the session's own routing: with
 * routing, the floor is the sequence the owner acknowledged for that chunk at that generation. Zero is a real floor
 * only while nothing has been sequenced for the chunk, so a chunk the routing leaves out is never read as zero; the
 * install refuses the cycle instead, because a missing floor means the chunk belongs to another session or another
 * generation.
 *
 * <p>Server thread only, like the ledger and the coordinator it drives.
 */
public final class ServerCycleLane {
	/** What one inbound cycle did: how it was admitted and, when it was, what the install decided. */
	public record Received(SessionCycles.Received admission, CycleInstaller.Outcome install,
			ServerChunkInstall.Refusal refusal) {
		public Received {
			Objects.requireNonNull(admission, "admission");
			Objects.requireNonNull(install, "install");
		}

		/** What one received cycle did, with no install refusal when there was none. */
		public Received(SessionCycles.Received admission, CycleInstaller.Outcome install) {
			this(admission, install, null);
		}
	}

	/**
	 * The floor map a cycle is installed against while no input sequencer exists. It answers zero for every chunk
	 * rather than being empty, because an absent floor would read as "no input was ever applied here" only by accident;
	 * this map says so on purpose, and a chunk the frontier names is exactly the one no input has reached yet.
	 */
	private static final Map<Chunk, Long> NO_INPUTS_ASSIGNED = new AbstractMap<>() {
		@Override
		public Long get(Object key) {
			return key instanceof Chunk ? 0L : null;
		}

		@Override
		public boolean containsKey(Object key) {
			return key instanceof Chunk;
		}

		@Override
		public Set<Entry<Chunk, Long>> entrySet() {
			return Set.of();
		}
	};

	/**
	 * The floor each chunk of a cycle has to carry: the owner's acknowledged input sequence once the session's routing
	 * supplies it, and zero for every chunk before then.
	 */
	@FunctionalInterface
	public interface Floors {
		java.util.Map<CompletedCycles.Chunk, Long> forFrontier(Map<History, Frontier> installed);
	}

	private final OwnershipLedger.SubServer session;
	private final SessionCycles cycles;
	private final ServerChunkInstall install;
	private final Map<History, Frontier> baseline;
	private Floors floors = installed -> NO_INPUTS_ASSIGNED;

	private ServerCycleLane(OwnershipLedger.SubServer session, SessionCycles cycles, ServerChunkInstall install,
			Map<History, Frontier> baseline) {
		this.session = session;
		this.cycles = cycles;
		this.install = install;
		this.baseline = Map.copyOf(baseline);
	}

	/**
	 * Open one session's lane at the boundary an ownership commit installed. The commit is the only place a frontier
	 * can come from: the destination confirmed that exact state, so the owner's next cycle continues it and nothing has
	 * to be inferred from arrival time.
	 */
	public static ServerCycleLane opened(OwnershipLedger.SubServer session, Map<History, Frontier> baseline,
			long sequence, long realTick, OwnershipLedger ledger, HandoverCoordinator handovers,
			ServerChunkInstall install, int timeoutTicks, int maxBufferedCycles, long maxBufferedBytes) {
		Objects.requireNonNull(baseline, "baseline");
		var cycles = new CompletedCycles(session.sessionId(), sequence, baseline, Set.of(), NO_INPUTS_ASSIGNED,
			realTick, timeoutTicks, maxBufferedCycles, maxBufferedBytes);
		var lane = new SessionCycles(session, cycles, new CycleInstaller(cycles), ledger, handovers);
		lane.ownershipCommitted();
		return new ServerCycleLane(session, lane, install, baseline);
	}

	public OwnershipLedger.SubServer session() {
		return session;
	}

	/** The frontier this lane was opened at, which the owner's first cycle has to continue. */
	public Map<History, Frontier> baseline() {
		return baseline;
	}

	/** The frontier this lane has installed now, which a rebuilt lane carries forward instead of the one it opened at. */
	public Map<History, Frontier> installed() {
		return cycles.installed();
	}

	/** The sequence the last installed cycle carried, which the next lane for this session continues. */
	public long installedSequence() {
		return cycles.installedSequence();
	}

	/**
	 * Admit one reported cycle and, when it was taken, try to install it. The caller has already established which
	 * session sent it; a cycle that belongs to another session is refused by admission, not here.
	 */
	public Received receive(CyclePackets.Cycle cycle, long now) {
		Objects.requireNonNull(cycle, "cycle");
		var received = cycles.receive(cycle, CyclePackets.accountedBytes(cycle), now);
		if (!received.taken()) return new Received(received, CycleInstaller.Outcome.NOTHING_READY);
		var outcome = installNext();
		return new Received(received, outcome.outcome(), outcome.refusal());
	}

	/**
	 * Install the next complete cycle. Every record's payload has to decode, and the install either writes the whole
	 * cycle and anchors its boundary or writes nothing.
	 */
	public Installed installNext() {
		try {
			return new Installed(cycles.installNext(ServerCycleLane::decodes,
				floors.forFrontier(cycles.installed()), candidate -> {
				var plan = ServerChunkInstall.plan(candidate.header(), candidate.records());
				install.apply(plan);
			}), null);
		} catch (ServerChunkInstall.Refused refused) {
			return new Installed(CycleInstaller.Outcome.FAILED, refused.refusal());
		}
	}

	/** What one install attempt decided, and which step refused it when one did. */
	public record Installed(CycleInstaller.Outcome outcome, ServerChunkInstall.Refusal refusal) {
		public Installed {
			Objects.requireNonNull(outcome, "outcome");
		}
	}

	/** Take the floors from wherever the session's input routing lives; the default is the zero floor above. */
	public void floors(Floors floors) {
		this.floors = Objects.requireNonNull(floors, "floors");
	}

	/** Ages the liveness timer; a reclaim means this lane is done and the registry drops it. */
	public Optional<OwnershipLedger.Reclaimed> tick(long now) {
		return cycles.tick(now);
	}

	public boolean retired() {
		return cycles.retired();
	}

	/** The record payload this server understands, which is the only one it can install. */
	private static boolean decodes(CompletedCycles.Change change) {
		return ResidentChangeRecord.decode(change.encoded()).isPresent();
	}

	/** One boundary of a committed unit as a completed cycle reports it. */
	public static Frontier frontierOf(OwnershipLedger.Commit commit, long generation) {
		return frontierOf(commit, generation, java.util.Map.of());
	}

	/**
	 * The committed frontier, carrying the input sequence the owner acknowledged for each member.
	 *
	 * <p>The floor is what the session that held the unit said it applied, which is the same number the real server
	 * holds that owner to. A member with no route at all floors at zero, which is a real floor: nothing was ever
	 * sequenced for it.
	 */
	public static Frontier frontierOf(OwnershipLedger.Commit commit, long generation,
									  java.util.Map<net.minecraft.world.level.ChunkPos, Long> appliedInputs) {
		Objects.requireNonNull(commit, "commit");
		Objects.requireNonNull(appliedInputs, "appliedInputs");
		var dimension = commit.offer().unit().dimension().toString();
		var chunks = new java.util.HashMap<Chunk, Boundary>();
		long tick = 0;
		for (var entry : commit.installed().boundary().chunks().entrySet()) {
			chunks.put(new Chunk(dimension, entry.getKey().x(), entry.getKey().z()),
				new Boundary(entry.getValue().version(), appliedInputs.getOrDefault(entry.getKey(), 0L)));
			tick = Math.max(tick, entry.getValue().completedTick());
		}
		return new Frontier(generation, tick, chunks, Set.of());
	}
}
