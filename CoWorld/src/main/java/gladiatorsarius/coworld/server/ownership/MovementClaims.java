package gladiatorsarius.coworld.server.ownership;

import gladiatorsarius.coworld.server.ownership.ClaimRounds.Seed;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * The movement trigger of docs/handover.md: "entering chunks sync first, with movement direction prioritized".
 *
 * <p>A claim round otherwise runs on its cadence over the chunks the border capture knows, so a player who walks into
 * a new chunk waits for that cadence before anything is ranked for it. This remembers where each accepted session's
 * player stood at the previous sample and, on a crossing, names the chunk it entered and the chunk one step further
 * along the direction of travel, in that order. The round then ranks the direction of travel before the chunks behind
 * the player, which is what makes a crossing sync before the trailing edge.
 *
 * <p>It only names seeds. It does not rank, reserve, offer or move anything: a seed that the border graph does not
 * know ranks nothing, so a chunk with no captured band is unaffected. The first sample of a player is not a movement:
 * joining is the join trigger, and naming every chunk of a fresh session would rank the whole neighbourhood twice.
 *
 * <p>Server thread only.
 */
public final class MovementClaims {
	/** One standing player as the caller sampled it for this tick. */
	public record Standing(UUID playerId, Identifier dimension, double x, double z) {
		public Standing {
			Objects.requireNonNull(playerId, "player");
			Objects.requireNonNull(dimension, "dimension");
		}
	}

	/** One standing player as the server samples it: the same conversion the tick loop and a game test use. */
	public static Standing standing(net.minecraft.world.entity.player.Player player) {
		Objects.requireNonNull(player, "player");
		return new Standing(player.getUUID(), player.level().dimension().identifier(), player.getX(), player.getZ());
	}

	private final Map<UUID, ChunkPos> lastChunk = new HashMap<>();
	private final Map<UUID, Identifier> lastDimension = new HashMap<>();

	/**
	 * The chunks the players entered since the previous sample, in every dimension, the chunk ahead of the movement
	 * first and the entered chunk second. An unchanged player, a player seen for the first time and a player who
	 * changed dimension contribute nothing.
	 */
	public List<Seed> entered(List<Standing> players) {
		Objects.requireNonNull(players, "players");
		var seeds = new LinkedHashSet<Seed>();
		for (var player : players) {
			var current = new ChunkPos(((int) Math.floor(player.x())) >> 4, ((int) Math.floor(player.z())) >> 4);
			var previous = lastChunk.put(player.playerId(), current);
			var previousDimension = lastDimension.put(player.playerId(), player.dimension());
			if (previous == null || !player.dimension().equals(previousDimension)) continue;
			if (previous.equals(current)) continue;
			int stepX = Integer.signum(current.x() - previous.x());
			int stepZ = Integer.signum(current.z() - previous.z());
			if (stepX == 0 && stepZ == 0) continue;
			seeds.add(new Seed(player.dimension(), new ChunkPos(current.x() + stepX, current.z() + stepZ)));
			seeds.add(new Seed(player.dimension(), current));
		}
		return List.copyOf(seeds);
	}

	/** Forget a player that left, so a later join is a join and not a movement from where they stood before. */
	public void forget(UUID playerId) {
		if (playerId == null) return;
		lastChunk.remove(playerId);
		lastDimension.remove(playerId);
	}

	/** Forget every player, for a server that stopped ticking the ownership spine. */
	public void clear() {
		lastChunk.clear();
		lastDimension.clear();
	}

	/** How many players this trigger is tracking, for a test and for a shutdown report. */
	public int tracked() {
		return lastChunk.size();
	}

	/** The seeds for a round over one dimension, with the movement's own seeds ranked before the captured ones. */
	public static List<Seed> priority(List<Seed> captured, List<Seed> moved) {
		Objects.requireNonNull(captured, "captured");
		Objects.requireNonNull(moved, "moved");
		if (moved.isEmpty()) return List.copyOf(captured);
		var merged = new LinkedHashSet<Seed>();
		var seen = new LinkedHashSet<ChunkPos>();
		for (var seed : moved) {
			if (seen.add(seed.member())) merged.add(seed);
		}
		for (var seed : captured) {
			if (seen.add(seed.member())) merged.add(seed);
		}
		return new ArrayList<>(merged);
	}
}
