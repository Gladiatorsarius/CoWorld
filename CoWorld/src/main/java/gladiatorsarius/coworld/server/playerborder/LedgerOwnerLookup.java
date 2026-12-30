package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.playerborder.CrossingPredictor.Assignment;
import gladiatorsarius.coworld.server.playerborder.CrossingPredictor.OwnerLookup;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/** Read-only player policy input. Use on the ledger's serialized server thread. */
public final class LedgerOwnerLookup implements OwnerLookup<OwnershipLedger.Owner> {
    private final OwnershipLedger ledger;
    private final Function<String, Identifier> dimensions;
    /**
     * The identifier each dimension name resolves to. A level is created once and never replaced while the server runs,
     * so a name that resolved once resolves to the same identifier for the rest of the run; resolving it again is a
     * parse, a key allocation and a level lookup on a path that reads one chunk per standing player per tick.
     */
    private final Map<String, Identifier> resolved = new HashMap<>();

    /**
     * The trusted resolver maps a known dimension key to its ledger identifier and returns null
     * for unknown or invalid keys. Parsing an identifier alone does not establish a known dimension.
     */
    public LedgerOwnerLookup(OwnershipLedger ledger, Function<String, Identifier> dimensions) {
        this.ledger = Objects.requireNonNull(ledger);
        this.dimensions = Objects.requireNonNull(dimensions);
    }

    @Override
    public Assignment<OwnershipLedger.Owner> assignmentAt(String dimension, int chunkX, int chunkZ) {
        var resolved = dimension == null ? null : known(dimension);
        if (resolved == null) {
            throw new IllegalArgumentException("Unknown or invalid player dimension");
        }
        var committed = ledger.ownership(resolved, new ChunkPos(chunkX, chunkZ));
        return new Assignment<>(committed.owner(), committed.generation());
    }

    /** The identifier a dimension name resolves to, resolved once per name and remembered for the server's run. */
    private Identifier known(String dimension) {
        var known = resolved.get(dimension);
        if (known != null) return known;
        var identifier = dimensions.apply(dimension);
        if (identifier != null) resolved.put(dimension, identifier);
        return identifier;
    }

    /**
     * The ledger's count of committed ownership moves, which is the only thing that can change an answer here, so a
     * reader can keep the assignment it already read while this number stands still.
     */
    @Override
    public long commits() {
        return ledger.commits();
    }
}
