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
 * <p>A chunk the session holds an active offer for comes first of all. The destination can prepare nothing until its
 * snapshot arrives, so a unit that waits behind the view square waits for as long as that square takes - and the offer
 * timeout does not care how long the queue is.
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

	/** The chunks a session is preparing under an active offer, which its snapshots have to start with. */
	public interface Preparing {
		/** No session is preparing anything. */
		Preparing NONE = (dimension, session) -> List.of();

		List<ChunkPos> chunks(Identifier dimension, UUID session);
	}

	/** The two ordered classes this session's snapshots start from, and the unit it is preparing ahead of both. */
	public record Sets(List<ChunkPos> preparing, List<ChunkPos> ownership, List<ChunkPos> view) {
		public Sets {
			preparing = List.copyOf(preparing);
			ownership = List.copyOf(ownership);
			view = List.copyOf(view);
		}

		/** The sets of a session that is preparing nothing. */
		public Sets(List<ChunkPos> ownership, List<ChunkPos> view) {
			this(List.of(), ownership, view);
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
		return around(dimension, center, ownershipRadius, viewRadius, session, owners, Preparing.NONE);
	}

	/**
	 * The ownership and view squares around one centre, with the chunks this session is preparing ahead of both.
	 *
	 * @param preparing the units this session holds an active offer for, which come first whatever the squares hold
	 */
	public static Sets around(Identifier dimension, ChunkPos center, int ownershipRadius, int viewRadius,
			UUID session, Owners owners, Preparing preparing) {
		Objects.requireNonNull(dimension, "dimension");
		Objects.requireNonNull(center, "center");
		Objects.requireNonNull(session, "session");
		Objects.requireNonNull(owners, "owners");
		Objects.requireNonNull(preparing, "preparing");
		if (ownershipRadius < 0 || viewRadius < 0) throw new IllegalArgumentException("negative radius");
		var offeredUnits = new ArrayList<ChunkPos>();
		var ownership = new ArrayList<ChunkPos>();
		var view = new ArrayList<ChunkPos>();
		var offered = new java.util.HashSet<ChunkPos>();
		for (var position : preparing.chunks(dimension, session)) {
			if (position == null || !offered.add(position)) continue;
			offeredUnits.add(position);
		}
		int reach = Math.max(ownershipRadius, viewRadius);
		int originX = center.x();
		int originZ = center.z();
		for (int x = originX - reach; x <= originX + reach; x++) {
			for (int z = originZ - reach; z <= originZ + reach; z++) {
				var position = new ChunkPos(x, z);
				if (offered.contains(position)) continue; // A unit being prepared is offered once, first.
				// A square, not a circle: the further of the two offsets is what puts a chunk in the radius.
				int distance = Math.max(Math.abs(x - originX), Math.abs(z - originZ));
				if (distance <= ownershipRadius
						&& owners.ownerSessionOf(dimension, position).filter(session::equals).isPresent()) {
					ownership.add(position);
				} else if (distance <= viewRadius) {
					view.add(position);
				}
			}
		}
		return new Sets(offeredUnits, ownership, view);
	}
}
