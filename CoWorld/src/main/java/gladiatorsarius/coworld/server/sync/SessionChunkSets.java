package gladiatorsarius.coworld.server.sync;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * The two chunk sets one session's snapshots are ordered from: the chunks it already owns and the chunks in its view.
 *
 * <p>{@code docs/sync.md} orders snapshots by class first - ownership chunks, then view chunks, then background - and by
 * the nearest-ring/movement-facing tuple inside each class. This class supplies the first two classes for one session
 * at one centre: every chunk of the requested ownership radius whose committed owner is this session, and every chunk
 * of the view radius. A chunk in both appears once, in the ownership set, because the ordering queue keeps the first
 * class a chunk is offered in.
 *
 * <p>Background chunks are not included: they are existing stored world chunks outside both squares, which needs the
 * store rather than the ledger, and the docs forbid generating terrain to fill the cache. An empty background set is a
 * smaller cache, not a wrong order.
 *
 * <p>It reads ownership and nothing else: it does not claim, reserve or decide that a chunk may transfer.
 */
public final class SessionChunkSets {
	/** Which session owns one chunk, if any. */
	public interface Owners {
		Optional<UUID> ownerSessionOf(Identifier dimension, ChunkPos position);
	}

	/** The two ordered classes this session's snapshots start from. */
	public record Sets(List<ChunkPos> ownership, List<ChunkPos> view) {
		public Sets {
			ownership = List.copyOf(ownership);
			view = List.copyOf(view);
		}
	}

	private SessionChunkSets() {
	}

	/**
	 * The ownership and view squares around one centre.
	 *
	 * @param ownershipRadius the session's requested ownership radius
	 * @param viewRadius the session's view radius
	 */
	public static Sets around(Identifier dimension, ChunkPos center, int ownershipRadius, int viewRadius,
			UUID session, Owners owners) {
		Objects.requireNonNull(dimension, "dimension");
		Objects.requireNonNull(center, "center");
		Objects.requireNonNull(session, "session");
		Objects.requireNonNull(owners, "owners");
		if (ownershipRadius < 0 || viewRadius < 0) throw new IllegalArgumentException("negative radius");
		var ownership = new ArrayList<ChunkPos>();
		var view = new ArrayList<ChunkPos>();
		int reach = Math.max(ownershipRadius, viewRadius);
		for (int dx = -reach; dx <= reach; dx++) {
			for (int dz = -reach; dz <= reach; dz++) {
				var position = new ChunkPos(center.x() + dx, center.z() + dz);
				boolean inOwnership = Math.max(Math.abs(dx), Math.abs(dz)) <= ownershipRadius;
				if (inOwnership && owners.ownerSessionOf(dimension, position).filter(session::equals).isPresent()) {
					ownership.add(position);
				} else if (Math.max(Math.abs(dx), Math.abs(dz)) <= viewRadius) {
					view.add(position);
				}
			}
		}
		return new Sets(ownership, view);
	}
}
