package gladiatorsarius.coworld.server.rejoin;

import java.util.Objects;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

/** Current-dimension cache coverage, not a request to tick or transfer ownership. */
public record ActiveCacheArea(Identifier dimension, ChunkPos center, int baseOwnershipRadius, int viewRadius) {
	public ActiveCacheArea {
		Objects.requireNonNull(dimension, "dimension");
		Objects.requireNonNull(center, "center");
		if (baseOwnershipRadius < 0 || viewRadius < 0) throw new IllegalArgumentException("negative cache radius");
	}

	/** Use unreduced distances. Recompute when the player's dimension, chunk or either distance changes. */
	public static ActiveCacheArea around(Identifier dimension, double x, double z,
			int simulationDistance, int maxOwnershipRadius, int viewDistance, int serverViewCap) {
		return new ActiveCacheArea(dimension, new ChunkPos(chunkCoordinate(x), chunkCoordinate(z)),
			Math.min(simulationDistance, maxOwnershipRadius), Math.min(viewDistance, serverViewCap));
	}

	public boolean contains(Identifier chunkDimension, ChunkPos position) {
		if (!dimension.equals(chunkDimension)) return false;
		// The two inclusive squares share a center, so their union is the larger square.
		int radius = Math.max(baseOwnershipRadius, viewRadius);
		return Math.abs((long) position.x() - center.x()) <= radius
			&& Math.abs((long) position.z() - center.z()) <= radius;
	}

	private static int chunkCoordinate(double blocks) {
		double chunk = Math.floor(Math.floor(blocks) / 16.0);
		if (!Double.isFinite(chunk) || chunk < Integer.MIN_VALUE || chunk > Integer.MAX_VALUE) {
			throw new IllegalArgumentException("position outside chunk coordinate range");
		}
		return (int) chunk;
	}
}
