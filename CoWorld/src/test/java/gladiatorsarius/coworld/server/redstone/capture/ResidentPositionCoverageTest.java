package gladiatorsarius.coworld.server.redstone.capture;

import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Position;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Status;
import gladiatorsarius.coworld.server.redstone.VanillaPistonMoveFootprint.Footprint;
import gladiatorsarius.coworld.server.redstone.VanillaPistonMoveFootprint.Refused;
import gladiatorsarius.coworld.server.redstone.VanillaPistonMoveFootprint.Result;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.fail;

class ResidentPositionCoverageTest {
    private static final Position BASE = new Position(-17, -64, -24);
    private static final Position HEAD = new Position(-16, -64, -24);
    private static final Position SAME_CHUNK = new Position(-16, 319, -24);
    private static final Chunk WEST = new Chunk(-2, -2);
    private static final Chunk EAST = new Chunk(-1, -2);
    private static final Object WEST_RESIDENT = new Object();
    private static final Object EAST_RESIDENT = new Object();

    @Test
    void returnsOnlyListedPositionsAndChecksEachDistinctChunkTwice() {
        var lookups = new AtomicInteger();
        var holders = new AtomicInteger();
        var chunks = Map.of(WEST, WEST_RESIDENT, EAST, EAST_RESIDENT);
        var accepted = new Footprint(BASE, HEAD, List.of(), List.of(), Map.of());

        Result result = ResidentPositionCoverage.capture(List.of(BASE, HEAD, SAME_CHUNK, HEAD), -64, 320,
                () -> true, chunk -> { lookups.incrementAndGet(); return chunks.get(chunk); },
                chunk -> { holders.incrementAndGet(); return chunks.get(chunk); },
                (chunk, resident) -> chunks.get(chunk) == resident, coverage -> {
                    assertEquals(Map.of(BASE, Status.RESOLVED, HEAD, Status.RESOLVED,
                            SAME_CHUNK, Status.RESOLVED), coverage);
                    return accepted;
                });

        assertEquals(accepted, result);
        assertEquals(4, lookups.get());
        assertEquals(4, holders.get());
    }

    @Test
    void refusesAnUnloadedNeighborWithoutProducingPartialCoverage() {
        var chunks = Map.of(WEST, WEST_RESIDENT);

        var result = ResidentPositionCoverage.capture(List.of(BASE, HEAD), -64, 320,
                () -> true, chunks::get, chunks::get, (chunk, resident) -> true,
                ignored -> fail("partial coverage escaped"));

        assertEquals(new Refused(Status.MISSING, HEAD), result);
    }

    @Test
    void refusesAnUnloadedChunkBeforeConsultingItsUpdatingHolder() {
        var result = ResidentPositionCoverage.capture(List.of(BASE), -64, 320,
                () -> true, ignored -> null, ignored -> fail("consulted a holder for an unloaded chunk"),
                (chunk, resident) -> true, ignored -> fail("coverage escaped for an unloaded chunk"));

        assertEquals(new Refused(Status.MISSING, BASE), result);
    }

    @Test
    void refusesACandidateTheUpdatingHolderDoesNotCarry() {
        var result = ResidentPositionCoverage.capture(List.of(BASE), -64, 320,
                () -> true, ignored -> WEST_RESIDENT, ignored -> null, (chunk, resident) -> true,
                ignored -> fail("coverage escaped without an updating holder"));

        assertEquals(new Refused(Status.STALE, BASE), result);
    }

    @Test
    void refusesAHolderCarryingADifferentChunkObject() {
        var other = new Object();

        var result = ResidentPositionCoverage.capture(List.of(BASE), -64, 320,
                () -> true, ignored -> WEST_RESIDENT, ignored -> other, (chunk, resident) -> true,
                ignored -> fail("coverage escaped for a holder carrying another object"));

        assertEquals(new Refused(Status.STALE, BASE), result);
    }

    @Test
    void refusesThePositionWhoseUpdatingHolderIsMissing() {
        var chunks = Map.of(WEST, WEST_RESIDENT, EAST, EAST_RESIDENT);
        var holders = Map.of(WEST, WEST_RESIDENT);

        var result = ResidentPositionCoverage.capture(List.of(BASE, HEAD), -64, 320,
                () -> true, chunks::get, holders::get, (chunk, resident) -> true,
                ignored -> fail("coverage escaped for a missing holder"));

        assertEquals(new Refused(Status.STALE, HEAD), result);
    }

    @Test
    void rejectsAReplacedHolderWithinTheSameCapture() {
        var holders = new AtomicInteger();
        var replacement = new Object();

        var result = ResidentPositionCoverage.capture(List.of(BASE), -64, 320,
                () -> true, ignored -> WEST_RESIDENT,
                ignored -> holders.getAndIncrement() == 0 ? WEST_RESIDENT : replacement,
                (chunk, resident) -> true, ignored -> fail("coverage escaped across a holder replacement"));

        assertEquals(new Refused(Status.STALE, BASE), result);
    }

    @Test
    void rejectsAHolderThatStopsCarryingTheChunkWithinTheSameCapture() {
        var holders = new AtomicInteger();

        var result = ResidentPositionCoverage.capture(List.of(BASE), -64, 320,
                () -> true, ignored -> WEST_RESIDENT,
                ignored -> holders.getAndIncrement() == 0 ? WEST_RESIDENT : null,
                (chunk, resident) -> true, ignored -> fail("coverage escaped after the holder dropped the chunk"));

        assertEquals(new Refused(Status.STALE, BASE), result);
    }

    @Test
    void rejectsAHolderObjectThatOnlyMatchesByValue() {
        record Resident(String id) {}
        var candidate = new Resident("west");
        var equalButDistinct = new Resident("west");

        var result = ResidentPositionCoverage.capture(List.of(BASE), -64, 320,
                () -> true, ignored -> candidate, ignored -> equalButDistinct, (chunk, resident) -> true,
                ignored -> fail("coverage escaped for a holder matching only by value"));

        assertEquals(new Refused(Status.STALE, BASE), result);
    }

    @Test
    void checksTheUpdatingHolderBeforeTheCallerResidencyProof() {
        var result = ResidentPositionCoverage.capture(List.of(BASE), -64, 320,
                () -> true, ignored -> WEST_RESIDENT, ignored -> null,
                (chunk, resident) -> { fail("ran the residency proof first"); return false; },
                ignored -> fail("coverage escaped without a holder"));

        assertEquals(new Refused(Status.STALE, BASE), result);
    }

    @Test
    void rejectsAReplacedLevelEvenIfItsValueMatches() {
        record LevelKey(String dimension) {}
        var original = new LevelKey("test:level");
        var replacement = new LevelKey("test:level");
        var reads = new AtomicInteger();

        var result = ResidentPositionCoverage.capture(List.of(BASE), -64, 320,
                () -> ResidentPositionCoverage.isCurrentLevel(true, original, () -> replacement),
                ignored -> { reads.incrementAndGet(); return WEST_RESIDENT; },
                ignored -> WEST_RESIDENT, (chunk, resident) -> true,
                ignored -> fail("coverage escaped for a replaced level"));

        assertEquals(new Refused(Status.STALE, null), result);
        assertEquals(0, reads.get());
    }

    @Test
    void rejectsWrongThreadBeforeReadingLevelRegistration() {
        var level = new Object();

        assertFalse(ResidentPositionCoverage.isCurrentLevel(false, level,
                () -> fail("read level registration on the wrong thread")));
    }

    @Test
    void rejectsUpperHeightLimitBeforeLookingUpAnyChunk() {
        var outside = new Position(HEAD.x(), 320, HEAD.z());

        var result = ResidentPositionCoverage.capture(List.of(BASE, outside), -64, 320,
                () -> true, ignored -> fail("searched for an out-of-height proposal"),
                ignored -> fail("searched a holder for an out-of-height proposal"),
                (chunk, resident) -> true, ignored -> fail("out-of-height coverage escaped"));

        assertEquals(new Refused(Status.UNSUPPORTED, outside), result);
    }

    @Test
    void rejectsBelowBuildHeightBeforeLookingUpAnyChunk() {
        var outside = new Position(BASE.x(), -65, BASE.z());

        var result = ResidentPositionCoverage.capture(List.of(outside), -64, 320,
                () -> true, ignored -> fail("searched below build height"),
                ignored -> fail("searched a holder below build height"),
                (chunk, resident) -> true, ignored -> fail("out-of-height coverage escaped"));

        assertEquals(new Refused(Status.UNSUPPORTED, outside), result);
    }

    @Test
    void refusesAResidentWithoutExplicitCallerProof() {
        var result = ResidentPositionCoverage.capture(List.of(BASE), -64, 320,
                () -> true, ignored -> WEST_RESIDENT, ignored -> WEST_RESIDENT, (chunk, resident) -> false,
                ignored -> fail("coverage escaped without caller proof"));

        assertEquals(new Refused(Status.STALE, BASE), result);
    }

    @Test
    void rejectsAReplacementResidentWithinTheSameCapture() {
        var lookups = new AtomicInteger();
        var replacement = new Object();

        var result = ResidentPositionCoverage.capture(List.of(BASE), -64, 320,
                () -> true, ignored -> lookups.getAndIncrement() == 0 ? WEST_RESIDENT : replacement,
                ignored -> WEST_RESIDENT, (chunk, resident) -> true,
                ignored -> fail("coverage escaped across resident replacement"));

        assertEquals(new Refused(Status.STALE, BASE), result);
    }

    @Test
    void rejectsWhenCallerResidencyProofExpiresDespiteTheSameNativeObject() {
        var checks = new AtomicInteger();

        var result = ResidentPositionCoverage.capture(List.of(BASE), -64, 320,
                () -> true, ignored -> WEST_RESIDENT, ignored -> WEST_RESIDENT,
                (chunk, resident) -> checks.getAndIncrement() == 0,
                ignored -> fail("coverage escaped after the residency proof expired"));

        assertEquals(new Refused(Status.STALE, BASE), result);
    }

    @Test
    void rejectsWhenThePendingOperationChangesWithinTheSameCapture() {
        var operationCurrent = new AtomicBoolean(true);

        var result = ResidentPositionCoverage.capture(List.of(BASE), -64, 320, operationCurrent::get,
                ignored -> { operationCurrent.set(false); return WEST_RESIDENT; },
                ignored -> WEST_RESIDENT, (chunk, resident) -> true,
                ignored -> fail("coverage escaped after the operation changed"));

        assertEquals(new Refused(Status.STALE, null), result);
    }
}
