package gladiatorsarius.coworld.server.ownership;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.Objects;

/**
 * Who owns one chunk, read from the ledger, in the form the rest of the server asks the question.
 *
 * <p>Two rules depend on this answer and must not derive it twice: the real server simulates a chunk only while
 * it owns it, and a boundary whose two sides have one owner cannot create an ownership edge. Both read the
 * committed owner here, so a chunk cannot be simulated by the real server and by a sub-server at the same time
 * because two callers disagreed about the ledger.
 *
 * <p>An unowned chunk belongs to the real server, which is where every chunk starts. A reservation is not
 * ownership: while a transfer is prepared the committed owner stays the source, so a prepared transfer neither
 * changes who simulates a chunk nor lets a third party in.
 *
 * <p>Server thread only, like the ledger it reads.
 */
public final class ChunkOwnership {
    private final OwnershipLedger ledger;

    public ChunkOwnership(OwnershipLedger ledger) {
        this.ledger = Objects.requireNonNull(ledger);
    }

    /** The committed owner of a chunk. */
    public OwnershipLedger.Owner owner(Identifier dimension, ChunkPos position) {
        return ledger.ownership(dimension, position).owner();
    }

    /** Whether a sub-server currently owns this chunk, so the real server must not simulate it. */
    public boolean subServerOwned(Identifier dimension, ChunkPos position) {
        return owner(dimension, position) instanceof OwnershipLedger.SubServer;
    }

    /** Whether the real server is the chunk's committed owner and so ticks it. */
    public boolean realServerOwned(Identifier dimension, ChunkPos position) {
        return owner(dimension, position) == OwnershipLedger.RealServer.INSTANCE;
    }

    /**
     * Whether a boundary between two chunks can carry an ownership edge: only two different owners can, so a
     * boundary inside one owner's chunks is not captured on a schedule.
     */
    public boolean crossesOwners(Identifier dimension, ChunkPos first, ChunkPos second) {
        return !owner(dimension, first).equals(owner(dimension, second));
    }
}
