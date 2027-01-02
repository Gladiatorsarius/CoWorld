package gladiatorsarius.coworld.server.ownership;

import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * The real server's answer to what it holds one chunk at, asked from the border path on every changed block.
 *
 * <p>That path asks about a chunk twice: whether a unit of this server simulates it, which the graph's seam rule needs,
 * and what generation it is held at, which every revision is stamped with. Both are the ledger's one committed
 * ownership of that chunk, so this answers both from one read. It also keeps the parsed dimension key: rendering the
 * identifier on every changed block allocated a key for a dimension that changes at most once per pass, and the parse
 * was the whole cost of the answer besides the map lookup.
 *
 * <p>Server thread only, like the ledger it reads.
 */
public final class CommittedOwnership {
    /** What one chunk is held at: whether a unit simulates it, and the generation of its committed ownership. */
    public record Answer(boolean ownedElsewhere, long generation) {
        /** A chunk no unit has ever taken: the real server owns it at generation zero. */
        public static final Answer REAL_SERVER = new Answer(false, 0L);
    }

    private final Supplier<OwnershipSpine> spine;
    private String cachedDimension;
    private Identifier cachedKey;

    public CommittedOwnership(Supplier<OwnershipSpine> spine) {
        this.spine = Objects.requireNonNull(spine);
    }

    /** Whether a unit of this server simulates this chunk, which makes its seams unreadable on the real server. */
    public boolean ownedElsewhere(String dimension, Chunk chunk) {
        return answer(dimension, chunk).ownedElsewhere();
    }

    /**
     * The generation the ledger holds this chunk at, which every topology revision of it is stamped with. Zero when no
     * ledger exists - offloading disabled, or a sub-server process - because no chunk has ever moved then.
     */
    public long generation(String dimension, Chunk chunk) {
        return answer(dimension, chunk).generation();
    }

    private Answer answer(String dimension, Chunk chunk) {
        var spine = this.spine.get();
        if (spine == null) {
            return Answer.REAL_SERVER;
        }
        var key = key(dimension);
        if (key == null) {
            return Answer.REAL_SERVER;
        }
        var ownership = spine.ledger().ownership(key, new ChunkPos(chunk.x(), chunk.z()));
        return new Answer(ownership.owner() instanceof OwnershipLedger.SubServer, ownership.generation());
    }

    /**
     * The parsed key of this dimension, remembered for the next question. A pass asks about one dimension at a time, so
     * one remembered key is enough, and the answer is the same key the identifier renders to.
     */
    private Identifier key(String dimension) {
        if (!dimension.equals(cachedDimension)) {
            cachedDimension = dimension;
            cachedKey = Identifier.tryParse(dimension);
        }
        return cachedKey;
    }
}
