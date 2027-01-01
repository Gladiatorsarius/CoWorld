package gladiatorsarius.coworld.server.ownership;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import gladiatorsarius.coworld.common.config.OffloadLevel;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter.Claimant;
import gladiatorsarius.coworld.server.ownership.LiveClaimFacts.Standing;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

class LiveClaimFactsTest {
    private static final Identifier WORLD = Identifier.withDefaultNamespace("overworld");
    private static final Identifier NETHER = Identifier.withDefaultNamespace("the_nether");
    private static final ChunkPos MEMBER = new ChunkPos(-2, -2);
    private static final TransferUnit UNIT = new TransferUnit(WORLD, Set.of(MEMBER));
    private static final UUID PLAYER = UUID.fromString("00000000-0000-0000-0000-0000000000aa");
    private static final UUID OTHER = UUID.fromString("00000000-0000-0000-0000-0000000000bb");
    private static final UUID SESSION = UUID.fromString("00000000-0000-0000-0000-0000000000cc");

    private final OwnershipSessions sessions = new OwnershipSessions();

    @Test
    void onlyAModdedPlayerWithABoundSessionIsACandidate() {
        sessions.bind(PLAYER, SESSION);

        var facts = facts(List.of(player(PLAYER, true), player(OTHER, false)), (session, unit) -> true);

        assertEquals(List.of(new Claimant(SESSION, PLAYER,
                new gladiatorsarius.coworld.server.arbitration.ClaimArbiter.Position(WORLD, -24, -24), 8, true, true)),
            facts.candidates());
    }

    @Test
    void anUnmoddedPlayerInAMemberOccupiesItAndAModdedOneDoesNot() {
        sessions.bind(PLAYER, SESSION);

        assertTrue(facts(List.of(player(OTHER, false)), (session, unit) -> true).occupiedByVanillaPlayer(UNIT, MEMBER));
        assertFalse(facts(List.of(player(PLAYER, true)), (session, unit) -> true).occupiedByVanillaPlayer(UNIT, MEMBER));
    }

    @Test
    void aPlayerInAnotherDimensionOccupiesNothingHere() {
        var elsewhere = new Standing() {
            @Override
            public UUID playerId() {
                return OTHER;
            }

            @Override
            public Identifier dimension() {
                return NETHER;
            }

            @Override
            public double x() {
                return -24;
            }

            @Override
            public double z() {
                return -24;
            }

            @Override
            public boolean modded() {
                return false;
            }
        };

        assertFalse(facts(List.of(elsewhere), (session, unit) -> true).occupiedByVanillaPlayer(UNIT, MEMBER));
    }

    @Test
    void answersTheOwnerPositionOfABoundSessionAndNothingForAnUnknownOne() {
        sessions.bind(PLAYER, SESSION);
        var facts = facts(List.of(player(PLAYER, true)), (session, unit) -> true);

        assertEquals(new gladiatorsarius.coworld.server.arbitration.ClaimArbiter.Position(WORLD, -24, -24),
            facts.ownerPosition(SESSION));
        assertNull(facts.ownerPosition(UUID.randomUUID()));
    }

    @Test
    void delegatesReadinessToTheSeam() {
        assertFalse(facts(List.of(player(PLAYER, true)), (session, unit) -> false).caughtUp(SESSION, UNIT));
        assertTrue(facts(List.of(player(PLAYER, true)), (session, unit) -> true).caughtUp(SESSION, UNIT));
    }

    private LiveClaimFacts facts(List<Standing> standing, SessionReadiness readiness) {
        return new LiveClaimFacts(standing, sessions, readiness, session -> 8, session -> true);
    }

    @Test
    void aSessionWhoseChildIsNotRunningIsNotACandidate() {
        sessions.bind(PLAYER, SESSION);

        var facts = new LiveClaimFacts(List.of(player(PLAYER, true)), sessions, (session, unit) -> true,
            session -> 8, session -> false);

        assertTrue(facts.candidates().isEmpty());
    }

    @Test
    void theEffectiveClaimReachIsTheReducedOwnershipRadiusCappedByTheRedstoneReach() {
        var manager = new gladiatorsarius.coworld.server.handshake.SessionManager(2);
        var sessionId = manager.acceptSession(12, 8);
        var reach = LiveClaimFacts.effective(manager, 8);

        assertEquals(8, reach.radiusOf(sessionId));

        manager.session(sessionId).applyReduction(5);

        assertEquals(3, reach.radiusOf(sessionId), "a reduction shrinks what the session may claim next");
        assertEquals(8, reach.radiusOf(OTHER), "a session the manager does not know keeps the configured reach");
    }

    @Test
    void aZeroRadiusClaimsNothing() {
        var manager = new gladiatorsarius.coworld.server.handshake.SessionManager(2);
        var sessionId = manager.acceptSession(12, 3);
        manager.session(sessionId).applyReduction(3);

        assertEquals(0, LiveClaimFacts.effective(manager, 8).radiusOf(sessionId));
    }

    private static Standing player(UUID playerId, boolean modded) {
        return new Standing() {
            @Override
            public UUID playerId() {
                return playerId;
            }

            @Override
            public Identifier dimension() {
                return WORLD;
            }

            @Override
            public double x() {
                return -24;
            }

            @Override
            public double z() {
                return -24;
            }

            @Override
            public boolean modded() {
                return modded;
            }
        };
    }

    @Test
    void aUnitAModdedSessionStandsNearIsNotAwayFromEverySession() {
        sessions.bind(PLAYER, SESSION);

        assertFalse(maximum(List.of(player(PLAYER, true)), (session, unit) -> true).awayFromEverySession(UNIT),
            "the chunk the session's own player stands in is near it");
        assertTrue(maximum(List.of(player(PLAYER, true)), (session, unit) -> true)
                .awayFromEverySession(new TransferUnit(WORLD, Set.of(new ChunkPos(40, 40)))),
            "a loaded chunk no session stands near is away from every session");
    }

    @Test
    void aUnitOnlyAnUnmoddedPlayerStandsNearIsAwayFromEverySession() {
        assertTrue(maximum(List.of(player(OTHER, false)), (session, unit) -> true).awayFromEverySession(UNIT),
            "a player without the mod loads its chunks but cannot claim them");
    }

    @Test
    void aUnitInAnotherDimensionIsAwayFromASessionStandingHere() {
        sessions.bind(PLAYER, SESSION);

        assertTrue(maximum(List.of(player(PLAYER, true)), (session, unit) -> true)
                .awayFromEverySession(new TransferUnit(NETHER, Set.of(MEMBER))),
            "a session standing in the overworld does not stand near a nether chunk");
    }

    @Test
    void theDefaultLevelAsksNothingAboutAwayAndSoNoUnitIsAway() {
        sessions.bind(PLAYER, SESSION);
        var far = new TransferUnit(WORLD, Set.of(new ChunkPos(40, 40)));

        assertFalse(facts(List.of(player(PLAYER, true)), (session, unit) -> true).awayFromEverySession(far),
            "offload_level=default ranks no away claim, so the answer is no before any player is read");
        assertTrue(maximum(List.of(player(PLAYER, true)), (session, unit) -> true).awayFromEverySession(far),
            "at maximum the same unit no session stands near is away from every session");
    }

    @Test
    void theDefaultLevelNeverClaimsAway() {
        sessions.bind(PLAYER, SESSION);

        assertFalse(facts(List.of(player(PLAYER, true)), (session, unit) -> true).mayClaimAway(SESSION),
            "offload_level=default keeps every claim inside the session's own square");
    }

    @Test
    void theMaximumLevelClaimsAwayOnlyWhileThePingIsAtOrBelowTheCap() {
        sessions.bind(PLAYER, SESSION);
        var clear = new LiveClaimFacts(List.of(player(PLAYER, true)), sessions, (session, unit) -> true,
            session -> 8, session -> true, OffloadLevel.MAXIMUM, session -> true);
        var above = new LiveClaimFacts(List.of(player(PLAYER, true)), sessions, (session, unit) -> true,
            session -> 8, session -> true, OffloadLevel.MAXIMUM, session -> false);

        assertTrue(clear.mayClaimAway(SESSION));
        assertFalse(above.mayClaimAway(SESSION),
            "an unmeasured or high ping carries nothing away from the session's own player");
    }

    @Test
    void theMaximumLevelTakesNothingNewAwayOnceTheSubServerFellBelowItsFloor() {
        var manager = new gladiatorsarius.coworld.server.handshake.SessionManager(2);
        var sessionId = manager.acceptSession(12, 8);
        sessions.bind(PLAYER, sessionId);
        var facts = new LiveClaimFacts(List.of(player(PLAYER, true)), sessions, (session, unit) -> true,
            LiveClaimFacts.effective(manager, 8), session -> true, OffloadLevel.MAXIMUM, session -> true);

        assertTrue(facts.mayClaimAway(sessionId));
        manager.session(sessionId).applyReduction(1);
        assertFalse(facts.mayClaimAway(sessionId), "a failed TPS window takes the session below its own floor");
    }

    private LiveClaimFacts maximum(List<Standing> standing, SessionReadiness readiness) {
        return new LiveClaimFacts(standing, sessions, readiness, session -> 8, session -> true,
            OffloadLevel.MAXIMUM, session -> true);
    }

    @Test
    void aReachOfZeroIsAllowedAndClaimsNothing() {
        var manager = new gladiatorsarius.coworld.server.handshake.SessionManager(2);

        var reach = LiveClaimFacts.effective(manager, 0);

        assertEquals(0, reach.radiusOf(OTHER), "a configured reach of zero was refused or answered something");
    }
}
