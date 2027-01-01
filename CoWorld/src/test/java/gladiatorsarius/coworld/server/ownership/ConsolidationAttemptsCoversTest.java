package gladiatorsarius.coworld.server.ownership;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.server.ownership.ConsolidationAttempts.Scope;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.HeldMember;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Ownership;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConsolidationAttemptsCoversTest {
    private static final Identifier WORLD = Identifier.withDefaultNamespace("overworld");
    private static final ChunkPos A = new ChunkPos(0, 0);
    private static final History HISTORY = new History(WORLD.toString(), new UUID(0, 1));
    private static final SubServer ALICE = new SubServer(new UUID(0, 1));

    private static CompletedCycles.Frontier frontier(long tick) {
        return new CompletedCycles.Frontier(1, tick,
                Map.of(new CompletedCycles.Chunk(WORLD.toString(), A.x(), A.z()), new CompletedCycles.Boundary(3, 0)),
                Set.of());
    }

    private static Scope scope(long tick) {
        return new Scope(Map.of(HISTORY, frontier(tick)), Set.of());
    }

    private static final Map<ChunkPos, HeldMember> HELD = Map.of(A, new HeldMember(new Ownership(ALICE, 1), null));

    @Test
    void aWholeHistoryAtAPlainTickCoversTheHeldMembers() {
        assertTrue(ConsolidationAttempts.covers(WORLD.toString(), HELD, scope(7), null),
            "the fixture itself does not cover the held members, so the boundary below proves nothing");
    }

    @Test
    void aTickAtTheEndOfTheRangeIsRefusedRatherThanOverflowing() {
        assertFalse(ConsolidationAttempts.covers(WORLD.toString(), HELD, scope(Long.MAX_VALUE - 1), null),
            "a frontier one tick short of the end of the range was accepted");
        assertFalse(ConsolidationAttempts.covers(WORLD.toString(), HELD, scope(Long.MAX_VALUE), null),
            "a frontier at the end of the range was accepted");
    }
}
