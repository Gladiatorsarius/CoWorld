package gladiatorsarius.coworld.server.redstone.capture;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.ArrayList;
import java.util.List;

import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Boundary;
import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Position;

/**
 * Marks a boundary dirty when something inside one of its bands changed, so the capture driver re-reads that
 * band instead of every band on a schedule.
 *
 * <p>The trigger is deliberately narrow: it names the boundaries a changed cell belongs to and hands them to
 * the driver. A cell in the interior of a chunk belongs to no band, and a change there cannot alter what a
 * band shows, so it marks nothing. The four band columns of a chunk are the cells at local {@code 0}, {@code
 * 1}, {@code 14} and {@code 15} on each axis, which is exactly what {@link Boundary#includes} answers.
 *
 * <p>Two native entry points feed it, both on the server thread: a block state change inside a resident
 * chunk and a block event at a cell (a block entity whose shape changed without a block-state change). A
 * resolved piston proposal is not one of them: no block has changed yet, so {@link PistonProposalHold} holds
 * the boundaries the move is about to change instead of marking them. Marking a boundary that turns out not
 * to matter costs one budgeted capture and never a wrong verdict.
 *
 * <p>The static entry points exist because the mixins that call them cannot hold an instance. They do
 * nothing until {@link #install} runs and nothing again after {@link #clear}.
 */
public final class BandChangeTrigger {
    private static volatile BandChangeTrigger installed;

    private final BorderBandCaptureDriver driver;

    public BandChangeTrigger(BorderBandCaptureDriver driver) {
        this.driver = driver;
    }

    /** Makes the native entry points report to this driver. Call once the driver exists. */
    public static void install(BorderBandCaptureDriver driver) {
        installed = new BandChangeTrigger(driver);
    }

    /** Stops reporting, so a stopped server marks nothing. */
    public static void clear() {
        installed = null;
    }

    /** A block state change in a resident chunk: a placement, a break, a shape or a support change. */
    public static void onStateChanged(LevelChunk chunk, BlockPos pos, boolean changed) {
        var trigger = installed;
        if (trigger == null || !changed) {
            return;
        }
        trigger.changed(dimension(chunk.getLevel()), chunk.getPos().x(), chunk.getPos().z(),
                pos.getX(), pos.getY(), pos.getZ());
    }

    /** A block event at a cell: the one native signal a block entity's shape change gives without a state. */
    public static void onBlockEvent(Level level, BlockPos pos) {
        var trigger = installed;
        if (trigger == null) {
            return;
        }
        trigger.changed(dimension(level), pos.getX() >> 4, pos.getZ() >> 4, pos.getX(), pos.getY(), pos.getZ());
    }

    void changed(String dimension, int chunkX, int chunkZ, int x, int y, int z) {
        var chunk = new Chunk(chunkX, chunkZ);
        var cell = new Position(x, y, z);
        // A cell in the chunk interior belongs to no band, so nothing it changes can alter what a band shows.
        // Revising the chunk for it would drop this chunk's side of all four boundaries with nothing to mark
        // them, which leaves every component around the chunk unresolvable until some unrelated change lands.
        if (touched(chunk, cell).isEmpty()) {
            return;
        }
        // The revision is per chunk, so revising it drops this chunk's side of all four boundaries, not only the
        // ones this cell belongs to. Every side the revision drops has to be marked: a sibling boundary left with
        // a dropped side and no mark never resolves again, because nothing about it changed to mark it later.
        driver.revise(dimension, chunk);
        for (var boundary : Boundary.around(chunk)) {
            driver.markDirty(dimension, boundary);
        }
    }

    /** The boundaries whose band holds this cell, in boundary order. */
    static List<Boundary> touched(Chunk chunk, Position position) {
        var boundaries = new ArrayList<Boundary>(2);
        for (var boundary : Boundary.around(chunk)) {
            if (boundary.includes(chunk, position)) {
                boundaries.add(boundary);
            }
        }
        return List.copyOf(boundaries);
    }

    private static String dimension(Level level) {
        return level.dimension().identifier().toString();
    }
}
