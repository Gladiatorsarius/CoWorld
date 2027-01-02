package gladiatorsarius.coworld.server.redstone.capture;

import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Position;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Status;
import gladiatorsarius.coworld.server.redstone.VanillaPistonMoveFootprint.Refused;
import gladiatorsarius.coworld.server.redstone.VanillaPistonMoveFootprint.Result;
import gladiatorsarius.coworld.server.redstone.capture.NativePistonProposalAdapter.Proposal;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;

import java.util.function.BooleanSupplier;

/** No-load position coverage for one native piston proposal, corroborated by the updating holder. */
public final class ResidentPositionCoverage {
    private ResidentPositionCoverage() {}

    /**
     * Read-only, non-reentrant proof for one exact pending operation, never coordinates or game time alone.
     * Checks can repeat. They must not read world blocks or block entities, load chunks or add tickets.
     */
    public interface Proof {
        /** Verify the operation by identity and that its resolver proposal is still current in this level. */
        boolean isCurrentOperation(ServerLevel level, Object operation);

        /**
         * Independently verify that the exact native object is still resident for this operation.
         * Reusing the same getChunkNow result is not proof of current residency.
         */
        boolean isCurrentResident(ServerLevel level, Object operation, Chunk chunk, LevelChunk resident);
    }

    static Result preflight(ServerLevel level, Object operation, Proof proof, Proposal proposal) {
        var server = level.getServer();
        BooleanSupplier levelCurrent = () -> ResidentCapture.isCurrentLevel(server.isSameThread(), level,
                () -> server.getLevel(level.dimension()));
        if (!levelCurrent.getAsBoolean()) return new Refused(Status.STALE, null);
        int minY = level.getMinY();
        long maxY = (long) minY + level.getHeight();
        if (maxY <= minY || maxY > Integer.MAX_VALUE) return new Refused(Status.UNSUPPORTED, proposal.base());
        int maxYExclusive = (int) maxY;
        var cache = level.getChunkSource();
        var chunkMap = cache.chunkMap;
        // 26.3 getChunkNow consults only the FULL cache and a visible holder's completed FULL result;
        // the updating map's own holder must carry that same object. Both are main-thread-only map
        // reads that neither create a ticket nor wait for or load a chunk.
        return ResidentCapture.capture(proposal.positions(), minY, maxYExclusive,
                () -> levelCurrent.getAsBoolean() && proof.isCurrentOperation(level, operation),
                chunk -> cache.getChunkNow(chunk.x(), chunk.z()),
                chunk -> heldChunk(chunkMap, chunk),
                (chunk, resident) -> matches(level, chunk, resident)
                        && proof.isCurrentResident(level, operation, chunk, resident),
                coverage -> proposal.preflight(minY, maxYExclusive, coverage));
    }

    // 26.3 getUpdatingChunkIfPresent is a plain map read on the updating map, and getChunkIfPresent(FULL)
    // checks the holder's allowed status before reading its completed result with CompletableFuture.getNow.
    private static LevelChunk heldChunk(ChunkMap chunkMap, Chunk chunk) {
        var holder = chunkMap.getUpdatingChunkIfPresent(ChunkPos.pack(chunk.x(), chunk.z()));
        return holder != null && holder.getChunkIfPresent(ChunkStatus.FULL) instanceof LevelChunk held ? held : null;
    }

    private static boolean matches(ServerLevel level, Chunk chunk, LevelChunk resident) {
        var position = resident.getPos();
        return resident.getLevel() == level && position.x() == chunk.x() && position.z() == chunk.z()
                && resident.getFullStatus().isOrAfter(FullChunkStatus.FULL);
    }
}
