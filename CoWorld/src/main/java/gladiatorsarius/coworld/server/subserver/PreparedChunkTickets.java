package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

/**
 * The chunks a child keeps loaded while it prepares a unit, and the tickets that keep them there.
 *
 * <p>{@link PreparationHolds} decides which chunks are held; this class is the one place a ticket is taken and given
 * back, so the server thread's level stays behind {@link Tickets} and every release path can be driven in a test
 * without a level. A hold taken twice applies one ticket, and a release on a path the unit never took gives nothing
 * back.
 */
public final class PreparedChunkTickets {
	/** The tickets themselves. Production resolves the level on the server thread; a test records the calls. */
	public interface Tickets {
		void take(Identifier dimension, ChunkPos position);

		void give(Identifier dimension, ChunkPos position);
	}

	private final PreparationHolds holds;
	private final Tickets tickets;

	public PreparedChunkTickets(Tickets tickets) {
		this(tickets, new PreparationHolds());
	}

	PreparedChunkTickets(Tickets tickets, PreparationHolds holds) {
		this.tickets = java.util.Objects.requireNonNull(tickets, "tickets");
		this.holds = java.util.Objects.requireNonNull(holds, "holds");
	}

	/** Holds one chunk of a unit being prepared. A chunk installed again on the resend window takes no second ticket. */
	public void hold(Identifier dimension, ChunkPos position) {
		if (holds.hold(dimension, position)) tickets.take(dimension, position);
	}

	/**
	 * Gives back every hold the unit has. Called on every path that ends its preparation: a commit, an abort, and the
	 * terminal refusal that ends the attempt on this side.
	 */
	public void release(TransferUnit unit) {
		if (unit == null) return;
		for (ChunkPos position : unit.chunks()) {
			if (holds.release(unit.dimension(), position)) tickets.give(unit.dimension(), position);
		}
	}

	/** Gives back every hold a stopping child still has. */
	public void releaseAll() {
		for (var held : holds.clear()) {
			tickets.give(held.dimension(), held.position());
		}
	}

	/** How many chunks are held. A child that stopped with this above zero leaked a ticket into the next process. */
	public int held() {
		return holds.size();
	}
}
