package gladiatorsarius.coworld.server.playerborder;

import java.util.Objects;

/** Predicts the first ownership border on a straight horizontal path. It never moves ownership. */
public final class CrossingPredictor {
    private static final int MAX_BORDER_STEPS = 256;

    private CrossingPredictor() {
    }

    @FunctionalInterface
    public interface OwnerLookup<T> {
        /** Returns the committed assignment, including the real server as an explicit owner. */
        Assignment<T> assignmentAt(String dimension, int chunkX, int chunkZ);

        /**
         * How many times committed ownership has moved, or -1 when this lookup cannot say. A caller may keep an answer
         * it already read while this number does not move: nothing else can change a chunk's committed owner or its
         * generation, so a second read at the same chunk would answer the first.
         */
        default long commits() {
            return -1;
        }
    }

    /** Generation changes when that chunk is reassigned, even if it returns to the same simulator. */
    public record Assignment<T>(T owner, long generation) {
        public Assignment {
            Objects.requireNonNull(owner);
        }
    }

    public record Position(String dimension, double x, double z) {
        public Position {
            Objects.requireNonNull(dimension);
            checkCoordinate(x);
            checkCoordinate(z);
        }

        public int chunkX() {
            return chunk(x);
        }

        public int chunkZ() {
            return chunk(z);
        }
    }

    /**
     * Returns the first different owner at or within the horizon, or null if none is predicted.
     * This advisory search stops after 256 boundary points; out-of-range projections skip warmup.
     */
    public static <T> T destination(Position position, double velocityX, double velocityZ,
                                    int predictionTicks, T currentOwner, OwnerLookup<T> owners) {
        if (predictionTicks < 0 || !Double.isFinite(velocityX) || !Double.isFinite(velocityZ)) {
            throw new IllegalArgumentException("Invalid prediction horizon or velocity");
        }
        if (predictionTicks == 0) {
            return null;
        }
        double endX = Math.fma(velocityX, predictionTicks, position.x());
        double endZ = Math.fma(velocityZ, predictionTicks, position.z());
        if (!validCoordinate(endX) || !validCoordinate(endZ)) {
            return null;
        }
        int x = position.chunkX();
        int z = position.chunkZ();
        int lastX = chunk(endX);
        int lastZ = chunk(endZ);
        int stepX = Integer.compare(lastX, x);
        int stepZ = Integer.compare(lastZ, z);
        for (int steps = 0; steps < MAX_BORDER_STEPS && (x != lastX || z != lastZ); steps++) {
            double crossX = x == lastX ? Double.POSITIVE_INFINITY : time(position.x(), velocityX, x, stepX);
            double crossZ = z == lastZ ? Double.POSITIVE_INFINITY : time(position.z(), velocityZ, z, stepZ);
            if (crossX == crossZ && stepX != stepZ) {
                // At a mixed-direction corner, the exact point includes only the increasing axis's step.
                T atCorner = assignmentAt(owners, position.dimension(), x + Math.max(stepX, 0), z + Math.max(stepZ, 0)).owner();
                if (!currentOwner.equals(atCorner)) {
                    return atCorner;
                }
            }
            if (crossX <= crossZ) {
                x += stepX;
            }
            if (crossZ <= crossX) {
                z += stepZ;
            }
            T owner = assignmentAt(owners, position.dimension(), x, z).owner();
            if (!currentOwner.equals(owner)) {
                return owner;
            }
        }
        return null;
    }

    /** The chunk is the one the coordinate is in and the direction is Integer.compare's -1 or 1, never 0 or a delta. */
    private static double time(double coordinate, double velocity, int chunk, int direction) {
        long edge = 16L * (direction == 1 ? chunk + 1L : chunk);
        return (edge - coordinate) / velocity;
    }

    private static int chunk(double coordinate) {
        return (int) (((long) Math.floor(coordinate)) >> 4);
    }

    private static void checkCoordinate(double coordinate) {
        if (!validCoordinate(coordinate)) {
            throw new IllegalArgumentException("Position is outside the chunk coordinate range");
        }
    }

    private static boolean validCoordinate(double coordinate) {
        return coordinate >= 16L * Integer.MIN_VALUE && coordinate < 16L * (Integer.MAX_VALUE + 1L);
    }

    static <T> Assignment<T> assignmentAt(OwnerLookup<T> owners, String dimension, int x, int z) {
        return Objects.requireNonNull(owners.assignmentAt(dimension, x, z), "Missing committed chunk assignment");
    }
}
