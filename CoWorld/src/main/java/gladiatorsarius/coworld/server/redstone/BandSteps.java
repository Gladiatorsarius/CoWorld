package gladiatorsarius.coworld.server.redstone;

import net.minecraft.core.Direction;

import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Bands;
import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Position;

/** One face-adjacent step inside the paired bands, shared by every rule family. */
final class BandSteps {
    /** The adjacent cell inside the paired bands, or null when the step leaves them. */
    static Position inside(Bands bands, Position origin, Direction face) {
        var target = adjacent(bands, origin, face);
        if (target.y() < bands.minY() || target.y() >= bands.maxYExclusive()) return null;
        var boundary = bands.boundary();
        return boundary.includes(boundary.first(), target) || boundary.includes(boundary.second(), target)
                ? target : null;
    }

    /**
     * The adjacent cell of the paired bands, refusing when they do not cover it: an uncovered position
     * cannot be proven, so a notification into it must not be shortened away.
     */
    static Position covered(Bands bands, Position origin, Direction face) {
        var target = adjacent(bands, origin, face);
        bands.stateAt(target);
        return target;
    }

    /**
     * The adjacent cell, refusing a wrapped coordinate. The caller's band read refuses a position the
     * bands do not cover, so a rule that needs the step to stay inside asks {@link #inside}.
     */
    static Position adjacent(Bands bands, Position origin, Direction face) {
        var target = new Position(origin.x() + face.getStepX(), origin.y() + face.getStepY(),
                origin.z() + face.getStepZ());
        if (!origin.isFaceAdjacent(target)) throw bands.unsupported();
        return target;
    }

    private BandSteps() {}
}
