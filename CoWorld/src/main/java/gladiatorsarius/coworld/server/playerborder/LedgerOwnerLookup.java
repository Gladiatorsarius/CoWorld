package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.playerborder.CrossingPredictor.Assignment;
import gladiatorsarius.coworld.server.playerborder.CrossingPredictor.OwnerLookup;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.Objects;
import java.util.function.Function;

/** Read-only player policy input. Use on the ledger's serialized server thread. */
public final class LedgerOwnerLookup implements OwnerLookup<OwnershipLedger.Owner> {
    private final OwnershipLedger ledger;
    private final Function<String, Identifier> dimensions;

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
        var resolved = dimension == null ? null : dimensions.apply(dimension);
        if (resolved == null) {
            throw new IllegalArgumentException("Unknown or invalid player dimension");
        }
        var committed = ledger.ownership(resolved, new ChunkPos(chunkX, chunkZ));
        return new Assignment<>(committed.owner(), committed.generation());
    }
}
