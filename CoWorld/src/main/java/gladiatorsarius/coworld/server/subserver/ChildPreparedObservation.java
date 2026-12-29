package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.cyclesync.UnitHistory;
import gladiatorsarius.coworld.common.protocol.ConsolidationPackets;
import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * What this child prepared for one consolidation hold, as the observation the real server asks for.
 *
 * <p>docs/redstone.md's preparation transport starts with a request: the real server names the hold's chunks and the
 * source answers with the boundary it staged the destination at. This builds that answer from the only facts a source
 * has - the units it owns, the generation each is held at, and the completed tick and version each of their chunks
 * reached. Nothing is invented: a chunk the child does not own, a unit with no generation, a member with no completed
 * boundary, or members of one history that disagree about their tick all refuse the whole observation, because a
 * partial answer would claim a boundary the child never reached.
 *
 * <p>It reads and changes nothing: no ticket, no simulation, no ownership. Child server thread only, like the two
 * books it reads.
 */
public final class ChildPreparedObservation {
    private ChildPreparedObservation() {
    }

    /**
     * The observation for exactly these chunks in this dimension, or empty when this child cannot attest it whole.
     *
     * @param requested every chunk the hold covers, as the request named them
     */
    public static Optional<ConsolidationPackets.Prepared> of(Identifier dimension, Set<ChunkPos> requested,
                                                              SubServerOwnership ownership,
                                                              SubServerChunkVersions versions) {
        if (dimension == null || requested == null || requested.isEmpty() || ownership == null || versions == null) {
            return Optional.empty();
        }
        var units = new ArrayList<TransferUnit>();
        Set<ChunkPos> covered = new HashSet<>();
        for (var unit : ownership.units()) {
            if (!unit.dimension().equals(dimension)) continue;
            var members = new HashSet<ChunkPos>();
            for (var chunk : requested) {
                if (unit.chunks().contains(chunk)) members.add(chunk);
            }
            if (members.isEmpty()) continue;
            if (!covered.addAll(members)) return Optional.empty();
            units.add(unit);
        }
        if (!covered.equals(requested)) return Optional.empty();

        var histories = new ArrayList<ConsolidationPackets.History>(units.size());
        for (var unit : units) {
            var generation = ownership.generation(unit);
            if (generation.isEmpty()) return Optional.empty();
            var history = UnitHistory.of(unit);
            Map<ChunkPos, Long> versionsByChunk = new HashMap<>();
            long tick = -1;
            for (var chunk : unit.chunks()) {
                if (!requested.contains(chunk)) continue;
                var boundary = versions.boundary(dimension, chunk);
                if (boundary.isEmpty()) return Optional.empty();
                if (tick < 0) {
                    tick = boundary.get().completedTick();
                } else if (tick != boundary.get().completedTick()) {
                    // One history reports one completed tick; members that disagree are not one observation.
                    return Optional.empty();
                }
                versionsByChunk.put(chunk, boundary.get().version());
            }
            if (versionsByChunk.isEmpty()) return Optional.empty();
            histories.add(new ConsolidationPackets.History(dimension, history.id(), tick, versionsByChunk));
        }
        return Optional.of(new ConsolidationPackets.Prepared(List.copyOf(histories)));
    }
}
