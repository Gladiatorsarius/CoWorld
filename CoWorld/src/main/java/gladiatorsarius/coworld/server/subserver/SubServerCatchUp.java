package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.client.deltasync.RelayedCycleApplier;
import gladiatorsarius.coworld.common.protocol.CyclePackets;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Another owner's results, applied to a unit this child is preparing and does not own yet ({@code docs/delta-sync.md}).
 *
 * <p>Readiness only says a snapshot is here; the installation the stop asks for is the source's state through the
 * stop tick, and a destination that holds nothing but a snapshot at N does not have it. This is the child's half of
 * closing that gap: the client relays the real server's completed cycles down the link, and this applies their records
 * to the child's own chunks so its copy carries the source's changes.
 *
 * <p>The record decision is {@link RelayedCycleApplier}'s, which is the same one the client makes for its own world
 * copy: a record is applied only for the chunk it names, only when its version is newer than the one last applied
 * there, and only when the slot still holds the state the record says it held. A cycle that dropped any record
 * advances nothing, because this cannot tell which chunk its copy now differs on, and a frontier that would move a
 * chunk back is refused rather than recorded.
 *
 * <p>What it records is only what it applied: {@link #reached} is the source's frontier for each chunk this child has
 * followed, and nothing here attests it. The write itself is the caller's, on the child's paused tail. Server thread
 * only, like the tail that calls it.
 */
public final class SubServerCatchUp {
	/** One chunk's frontier as this child last followed it: the source's completed tick and that chunk's version. */
	public record Reached(long completedTick, long version) {
		public Reached {
			if (completedTick < 0 || version < 0) throw new IllegalArgumentException("negative reached frontier");
		}
	}

	/** What one relayed cycle did: how many records it applied, dropped, and how many frontiers it moved. */
	public record Applied(int records, int dropped, int advanced) {
		public Applied {
			if (records < 0 || dropped < 0 || advanced < 0) throw new IllegalArgumentException("negative count");
		}
	}

	private final RelayedCycleApplier applier = new RelayedCycleApplier();
	private final Map<ChunkHashComparer.ChunkKey, Reached> reached = new HashMap<>();

	/** Apply one relayed cycle, in the cycle's own record order. */
	public Applied apply(CyclePackets.Cycle cycle, RelayedCycleApplier.Slots slots) {
		Objects.requireNonNull(cycle, "cycle");
		var applied = applier.apply(cycle, slots);
		if (applied.dropped() > 0) {
			// One dropped record is one chunk this child's copy no longer agrees with the source about, and the applier
			// reports only totals: advancing any frontier here would claim a state this child cannot vouch for.
			return new Applied(applied.records(), applied.dropped(), 0);
		}
		int advanced = 0;
		for (var frontier : cycle.frontiers().values()) {
			for (var entry : frontier.chunks().entrySet()) {
				var chunk = entry.getKey();
				var dimension = Identifier.tryParse(chunk.dimension());
				if (dimension == null) continue;
				var incoming = new Reached(frontier.tick(), entry.getValue().version());
				var key = new ChunkHashComparer.ChunkKey(dimension, new ChunkPos(chunk.x(), chunk.z()));
				var previous = reached.get(key);
				// A tick that changed nothing keeps its version, so either number moving forward is the frontier moving.
				if (previous != null && incoming.completedTick() <= previous.completedTick()
						&& incoming.version() <= previous.version()) {
					continue;
				}
				reached.put(key, incoming);
				advanced++;
			}
		}
		return new Applied(applied.records(), 0, advanced);
	}

	/** The frontier this child has followed for one chunk, or empty when it has followed none. */
	public Optional<Reached> reached(Identifier dimension, ChunkPos position) {
		if (dimension == null || position == null) return Optional.empty();
		return Optional.ofNullable(reached.get(new ChunkHashComparer.ChunkKey(dimension, position)));
	}

	/** Forget one chunk, when this child stops holding it or another owner takes it. */
	public boolean drop(Identifier dimension, ChunkPos position) {
		if (dimension == null || position == null) return false;
		return reached.remove(new ChunkHashComparer.ChunkKey(dimension, position)) != null;
	}

	/** How many chunks this child has followed a frontier for. */
	public int followedChunks() {
		return reached.size();
	}
}
