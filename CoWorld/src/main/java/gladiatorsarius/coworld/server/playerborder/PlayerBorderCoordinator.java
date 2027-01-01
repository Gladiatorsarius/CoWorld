package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.server.log.CoWorldLog;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.playerborder.CrossingPredictor.Assignment;
import gladiatorsarius.coworld.server.playerborder.CrossingPredictor.Position;
import gladiatorsarius.coworld.server.playerborder.PlayerAuthorityTracker.StandbyChange;
import gladiatorsarius.coworld.server.playerborder.PlayerAuthorityTracker.TickCompletion;
import gladiatorsarius.coworld.server.playerborder.PlayerAuthorityTracker.TickStart;
import gladiatorsarius.coworld.server.playerborder.PlayerAuthorityTracker.Transfer;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

/**
 * The real server's player authority view: which simulator the committed ledger makes authoritative for each standing
 * player, which one is warming for a predicted crossing, and the transfer ticket a crossing produced.
 *
 * <p>{@code docs/player-border-handover.md} fixes what this follows. "A player's authoritative simulator is the owner
 * of the chunk containing their position", with {@code floor(x / 16)} on both axes, so the authority is read from the
 * committed ledger at the player's own chunk and never from a radius or a claim. "A predicted crossing at or within
 * {@code player_handover_prediction_ticks} starts a warm standby on the destination owner", which is the standby this
 * records. "The current owner finishes tick N, including the movement that places the player in the destination chunk.
 * It remains the sole player authority for that complete tick. The destination begins with N+1", which is the ticket
 * {@link PlayerAuthorityTracker} issues with the completed tick and the final position. "A teleport is a
 * synchronization point, not a predictable continuous crossing", so a sample no player could have walked - a dimension
 * change or a step longer than {@link #TELEPORT_STEP} - is completed as a teleport and cancels any standby.
 *
 * <p>What this does not do is move a player. The real server keeps ticking every player exactly as vanilla does: the
 * state transfer a ticket describes is a separate path that does not exist yet, and nothing here may stop a player
 * from being ticked while it does not. A crossing is therefore an <em>owed</em> transfer: the ledger has already
 * committed the destination, the ticket says what that destination would have to install to be authoritative for N+1,
 * and the authority view then follows the ledger again, which is the doc's own rule for the chunk a player stands in.
 *
 * <p>Server thread only. It reads the ledger through {@link LedgerOwnerLookup}, the same committed owner and generation
 * every other reader sees, and it changes no ownership, no reservation and no chunk.
 */
public final class PlayerBorderCoordinator {
	/**
	 * The furthest a player can legitimately travel in one tick. Vanilla's fastest movement (riptide, elytra dives)
	 * stays well under this; a sample that jumps further did not move there, it was placed there.
	 */
	static final double TELEPORT_STEP = 16.0;

	/** One standing player, as the caller sampled it at this completed tick. */
	public interface Sample {
		UUID playerId();

		Identifier dimension();

		double x();

		double z();
	}

	/** One sampled player, for a caller that has nothing but a position to hand over. */
	public record Standing(UUID playerId, Identifier dimension, double x, double z) implements Sample {
		public Standing {
			Objects.requireNonNull(playerId, "playerId");
			Objects.requireNonNull(dimension, "dimension");
		}
	}

	/**
	 * One crossing this server decided: the chunk the player left, the chunk they entered, and the owners either side
	 * of it. The id is monotonic, so a caller that reads the same crossing twice can tell it is the same one and a
	 * handover cannot be started twice for it.
	 */
	public record Crossing(long id, UUID playerId, Identifier fromDimension, ChunkPos from, Identifier toDimension,
		ChunkPos to, OwnershipLedger.Owner source, OwnershipLedger.Owner destination, long destinationGeneration,
		long completedTick) {
	}

	/** One player's authority view: the simulator the ledger commits, and the one warming for a crossing. */
	public record View(OwnershipLedger.Owner authority, OwnershipLedger.Owner standby) {
		public View {
			Objects.requireNonNull(authority, "authority");
		}
	}

	/** Everything tracked for one player between ticks. */
	private static final class Tracked {
		private PlayerAuthorityTracker<OwnershipLedger.Owner> tracker;
		private Identifier dimension;
		/** The ledger's name for {@link #dimension}, rebuilt only when the player changes dimension. */
		private String dimensionKey;
		private double x;
		private double z;
		private OwnershipLedger.Owner standby;
		private Transfer<OwnershipLedger.Owner> owed;
		private Crossing crossing;

		private Tracked(Sample sample) {
			this.dimension = sample.dimension();
			this.dimensionKey = sample.dimension().toString();
			this.x = sample.x();
			this.z = sample.z();
		}

		/**
		 * The name the ledger keys a dimension by, for a sample taken before {@link #dimension} moves to it. The name is
		 * built once per dimension change rather than once per tick, which is what a standing player would pay for.
		 */
		private String dimensionKey(Identifier current) {
			if (!current.equals(dimension)) dimensionKey = current.toString();
			return dimensionKey;
		}
	}

	private final LedgerOwnerLookup owners;
	private final int predictionTicks;
	private final Map<UUID, Tracked> players = new HashMap<>();
	/** Counts the crossings this server has decided, so a repeated read of one cannot look like a new crossing. */
	private long crossings;
	/** Reused so a tick over standing players allocates nothing for membership alone. */
	private final Set<UUID> seen = new HashSet<>();

	/**
	 * @param ledger the committed ownership this reads, on the thread that serializes it
	 * @param dimensions the trusted resolver from a known dimension key to its identifier, which is what the ledger is
	 *                   keyed by; it returns null for a key this server has no level for
	 * @param predictionTicks {@code player_handover_prediction_ticks}
	 */
	public PlayerBorderCoordinator(OwnershipLedger ledger, Function<String, Identifier> dimensions, int predictionTicks) {
		if (predictionTicks < 0) throw new IllegalArgumentException("negative prediction horizon");
		this.owners = new LedgerOwnerLookup(Objects.requireNonNull(ledger, "ledger"), Objects.requireNonNull(dimensions));
		this.predictionTicks = predictionTicks;
	}

	/**
	 * One server tick over every standing player. A player first seen here starts with the authority the ledger commits
	 * at its own position; a player that crossed hands its ticket to {@link #owedTransfer(UUID)}.
	 *
	 * <p>Every player is granted and completed in the same tick because the real server is what ticks players: the
	 * tracker's grant is this server's own tick, and the completion is the position that tick produced.
	 */
	public void tick(long tick, List<? extends Sample> standing) {
		Objects.requireNonNull(standing, "standing");
		seen.clear();
		for (Sample sample : standing) {
			Objects.requireNonNull(sample, "sample");
			seen.add(sample.playerId());
			step(tick, sample);
		}
		players.keySet().removeIf(player -> !seen.contains(player));
	}

	private void step(long tick, Sample sample) {
		Tracked tracked = players.get(sample.playerId());
		boolean first = tracked == null;
		if (first) tracked = new Tracked(sample);
		Position position = new Position(tracked.dimensionKey(sample.dimension()), sample.x(), sample.z());
		if (first) {
			tracked.tracker = open(tick, position);
			players.put(sample.playerId(), tracked);
		}
		boolean teleport = !tracked.dimension.equals(sample.dimension())
			|| Math.abs(sample.x() - tracked.x) > TELEPORT_STEP
			|| Math.abs(sample.z() - tracked.z) > TELEPORT_STEP;
		// A teleport is not a direction to predict along, so it predicts with no velocity instead of reading the jump
		// as speed; a standstill is no movement either, and predicts nothing.
		double velocityX = teleport ? 0 : sample.x() - tracked.x;
		double velocityZ = teleport ? 0 : sample.z() - tracked.z;
		double previousX = tracked.x;
		double previousZ = tracked.z;
		Identifier previousDimension = tracked.dimension;
		tracked.dimension = sample.dimension();
		tracked.x = sample.x();
		tracked.z = sample.z();

		StandbyChange<OwnershipLedger.Owner> standby = tracked.tracker.updateStandby(position, velocityX, velocityZ);
		if (standby.start() != null || standby.cancel() != null) {
			tracked.standby = standby.start();
			CoWorldLog.debug("[playerborder] standby player={} previous={} destination={} horizon_ticks={}",
				sample.playerId(), name(standby.cancel()), name(standby.start()), predictionTicks);
		}

		TickStart<OwnershipLedger.Owner> start = tracked.tracker.tryBeginTick(tick);
		if (start.simulator() == null) {
			// Nothing to do and nothing to replace. A blocked start cannot carry a transfer - a transfer comes from a
			// crossing, and every crossing replaces the tracker at the next tick - and it cannot leave a tick open
			// either: the only way to be blocked here is a tick this player has already completed, because completeTick
			// is called below with the owner the tracker just granted.
			return;
		}
		// A completion cannot cancel a standby here: a standby is cancelled by the standby update above, which runs
		// before the tick is begun, and a teleport predicts nothing at all, so nothing is left for the completion to
		// cancel.
		TickCompletion<OwnershipLedger.Owner> completion = tracked.tracker.completeTick(start.simulator(), tick,
			position, teleport);
		Transfer<OwnershipLedger.Owner> transfer = completion.transfer();
		if (transfer == null) return;
		tracked.owed = transfer;
		tracked.crossing = new Crossing(++crossings, sample.playerId(), previousDimension,
			new ChunkPos(floorChunk(previousX), floorChunk(previousZ)), sample.dimension(),
			new ChunkPos(floorChunk(sample.x()), floorChunk(sample.z())), transfer.source(),
			transfer.destination(), transfer.destinationGeneration(), transfer.completedTick());
		CoWorldLog.debug("[playerborder] crossing player={} from={} to={} generation={} tick={} teleport={}",
			sample.playerId(), name(transfer.source()), name(transfer.destination()), transfer.destinationGeneration(),
			transfer.completedTick(), transfer.teleport());
		// The destination is committed by the ledger and the state transfer is owed, so the next tick reads the ledger
		// again rather than waiting for an install this server cannot produce.
		resync(tick, sample, position, tracked, "crossing");
	}

	/**
	 * Take the ledger's committed authority at this position as the view's authority. A ticket that named the previous
	 * destination stays in {@link #owedTransfer(UUID)}; this only stops a view that cannot be installed from freezing
	 * every later tick of the same player.
	 */
	private void resync(long tick, Sample sample, Position position, Tracked tracked, String reason) {
		OwnershipLedger.Owner previous = tracked.tracker.owner();
		// The replacement starts at the next tick, because this one is already being handled: a tracker opened at this
		// tick expects its first begin at this tick, the next tick is refused as out of order, and resync runs again -
		// which replaced the tracker every tick for ever and left the player's first crossing their last one.
		tracked.tracker = open(tick + 1, position);
		tracked.standby = null;
		if (!previous.equals(tracked.tracker.owner())) {
			CoWorldLog.debug("[playerborder] authority follows ledger player={} from={} to={} reason={}",
				sample.playerId(), name(previous), name(tracked.tracker.owner()), reason);
		}
	}

	/** A tracker that starts at the authority the ledger commits at this position, from this tick. */
	private PlayerAuthorityTracker<OwnershipLedger.Owner> open(long tick, Position position) {
		Assignment<OwnershipLedger.Owner> committed = owners.assignmentAt(position.dimension(), position.chunkX(),
			position.chunkZ());
		return new PlayerAuthorityTracker<>(committed.owner(), position, tick, predictionTicks, owners);
	}

	/**
	 * The last crossing this player's authority produced, or null when there has not been one since they were tracked.
	 *
	 * <p>The id is monotonic across the server, so a caller reading it twice sees the same id and knows it is the same
	 * crossing rather than a second one.
	 */
	public Crossing crossing(UUID player) {
		Tracked tracked = players.get(Objects.requireNonNull(player, "player"));
		return tracked == null ? null : tracked.crossing;
	}

	/** The chunk a block coordinate falls in, which is what a crossing names. */
	private static int floorChunk(double coordinate) {
		return (int) Math.floor(coordinate) >> 4;
	}

	/** The authority view of one tracked player, or null when it is not standing. */
	public View view(UUID player) {
		Tracked tracked = players.get(Objects.requireNonNull(player, "player"));
		if (tracked == null) return null;
		return new View(tracked.tracker.owner(), tracked.standby);
	}

	/**
	 * The last transfer this player's authority view produced and this server could not install, or null. It stays
	 * until a later crossing replaces it or the player stops being tracked; it is the ticket a player-state transfer
	 * would install, and the record that the destination's authority is owed state rather than complete.
	 */
	public Transfer<OwnershipLedger.Owner> owedTransfer(UUID player) {
		Tracked tracked = players.get(Objects.requireNonNull(player, "player"));
		return tracked == null ? null : tracked.owed;
	}

	/** This player's connection ended: nothing about it is tracked any more. */
	public void forget(UUID player) {
		players.remove(Objects.requireNonNull(player, "player"));
	}

	/** How many players this is tracking, which is how many the caller sampled and did not retire. */
	public int trackedPlayers() {
		return players.size();
	}

	private static String name(OwnershipLedger.Owner owner) {
		if (owner == null) return "none";
		return owner instanceof OwnershipLedger.SubServer session ? "session:" + session.sessionId() : "server";
	}
}
