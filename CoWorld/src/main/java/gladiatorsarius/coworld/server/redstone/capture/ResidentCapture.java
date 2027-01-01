package gladiatorsarius.coworld.server.redstone.capture;

import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Position;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Status;
import gladiatorsarius.coworld.server.redstone.VanillaPistonMoveFootprint.Refused;
import gladiatorsarius.coworld.server.redstone.VanillaPistonMoveFootprint.Result;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * The half of {@link ResidentPositionCoverage} that decides without reading the world: the chunks one proposal's
 * positions name, whether every one of them still answers with the same resident object on the second look, and whether
 * the caller's own thread and operation checks still hold between the two passes.
 *
 * <p>The other half of the proof reads a real {@code ServerLevel}, its chunk source's FULL cache and the updating map's
 * holder, which no unit test can reach; it stays in {@link ResidentPositionCoverage} with the rest of the live seam.
 * Everything here takes the lookups as functions, so a test supplies them and the decision is stated where numbers can
 * be given.
 */
final class ResidentCapture {
    private ResidentCapture() {}

    static <T> boolean isCurrentLevel(boolean ownerThread, T level, Supplier<T> registered) {
        return ownerThread && registered.get() == level;
    }

    private record Candidate<T>(Position first, T resident) {}

    static <T> Result capture(List<Position> positions, int minY, int maxYExclusive, BooleanSupplier current,
                              Function<Chunk, T> lookup, Function<Chunk, T> holder,
                              BiPredicate<Chunk, T> verified,
                              Function<Map<Position, Status>, Result> preflight) {
        if (!current.getAsBoolean()) return new Refused(Status.STALE, null);
        for (var position : positions) {
            if (position.y() < minY || position.y() >= maxYExclusive) return new Refused(Status.UNSUPPORTED, position);
        }

        var candidates = new LinkedHashMap<Chunk, Candidate<T>>();
        for (var position : positions) {
            var chunk = new Chunk(position.x() >> 4, position.z() >> 4);
            if (candidates.containsKey(chunk)) continue;
            var resident = lookup.apply(chunk);
            if (resident == null) return new Refused(Status.MISSING, position);
            if (holder.apply(chunk) != resident || !verified.test(chunk, resident)) {
                return new Refused(Status.STALE, position);
            }
            candidates.put(chunk, new Candidate<>(position, resident));
        }
        if (!current.getAsBoolean()) return new Refused(Status.STALE, null);
        for (var entry : candidates.entrySet()) {
            var chunk = entry.getKey();
            var candidate = entry.getValue();
            if (lookup.apply(chunk) != candidate.resident() || holder.apply(chunk) != candidate.resident()
                    || !verified.test(chunk, candidate.resident())) {
                return new Refused(Status.STALE, candidate.first());
            }
        }
        if (!current.getAsBoolean()) return new Refused(Status.STALE, null);

        var coverage = new HashMap<Position, Status>();
        for (var position : positions) coverage.put(position, Status.RESOLVED);
        return preflight.apply(coverage);
    }
}
