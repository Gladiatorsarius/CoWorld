package gladiatorsarius.coworld.server.sync;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets.ManifestEntry;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets.ModStateVerdict;
import gladiatorsarius.coworld.common.sync.ExecutionRoot;
import gladiatorsarius.coworld.logcapture.CapturedLog;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import org.junit.jupiter.api.Test;

class ModStateTableTest {
    private static final UUID SESSION = UUID.randomUUID();
    private static final String DIGEST = "a".repeat(64);
    private static final String OTHER = "b".repeat(64);

    @Test
    void anEmptyTableRefusesAModItDoesNotKnow() {
        var evidence = TableModStateEvidence.of(ModStateTable.empty(), List.of(mod("sodium.jar", DIGEST)));

        assertEquals(ModStateVerdict.VETOED, evidence.verdict(SESSION));
    }

    @Test
    void anEmptyModsRootHasNothingToVeto() {
        var evidence = TableModStateEvidence.of(ModStateTable.empty(), List.of());

        assertEquals(ModStateVerdict.COMPATIBLE, evidence.verdict(SESSION),
            "with no mod files there is no mod behavior to offload");
    }

    @Test
    void anExactEntryPermitsTheLaunch() {
        var table = ModStateTable.parse("""
            {"mods": [{"sha256": "%s", "behaviors": {"block-ticks": "TRANSFERABLE_SIMULATION"}}]}
            """.formatted(DIGEST));

        assertEquals(ModStateVerdict.COMPATIBLE,
            TableModStateEvidence.of(table, List.of(mod("sodium.jar", DIGEST))).verdict(SESSION));
    }

    @Test
    void aDifferentRevisionOfAKnownFileIsRefused() {
        var table = ModStateTable.parse("""
            {"mods": [{"sha256": "%s", "behaviors": {"block-ticks": "TRANSFERABLE_SIMULATION"}}]}
            """.formatted(DIGEST));

        assertEquals(ModStateVerdict.VETOED,
            TableModStateEvidence.of(table, List.of(mod("sodium.jar", OTHER))).verdict(SESSION),
            "a pin is exact, so another revision of the same file is unknown");
    }

    @Test
    void aPrefixEntryCoversThisModsOwnJar() {
        var table = ModStateTable.parse("""
            {"mods": [{"file_prefix": "coworld-", "behaviors": {"chunk-simulation": "TRANSFERABLE_SIMULATION"}}]}
            """);

        assertEquals(ModStateVerdict.COMPATIBLE,
            TableModStateEvidence.of(table, List.of(mod("coworld-1.0.0.jar", OTHER))).verdict(SESSION));
    }

    @Test
    void oneUnknownFileVetoesTheLaunchEvenBesideAKnownOne() {
        var table = ModStateTable.parse("""
            {"mods": [{"sha256": "%s", "behaviors": {"block-ticks": "TRANSFERABLE_SIMULATION"}}]}
            """.formatted(DIGEST));

        assertEquals(ModStateVerdict.VETOED,
            TableModStateEvidence.of(table, List.of(mod("known.jar", DIGEST), mod("unknown.jar", OTHER)))
                .verdict(SESSION));
    }

    @Test
    void aLibraryEntryDeclaresNoSimulationStateAndIsSkipped() {
        var table = ModStateTable.parse("""
            {"mods": [{"sha256": "%s", "simulation_state": "none"}]}
            """.formatted(DIGEST));

        assertEquals(ModStateVerdict.COMPATIBLE,
            TableModStateEvidence.of(table, List.of(mod("library.jar", DIGEST))).verdict(SESSION),
            "a file with no simulation behavior has nothing to carry and nothing to veto");
        assertEquals(ModStateVerdict.VETOED,
            TableModStateEvidence.of(table, List.of(mod("library.jar", DIGEST), mod("unknown.jar", OTHER)))
                .verdict(SESSION),
            "a library entry does not make another file known");
    }

    @Test
    void anEntryCannotDeclareBehaviorsAndNoSimulationStateAtOnce() {
        assertThrows(IllegalArgumentException.class, () -> ModStateTable.parse("""
            {"mods": [{"sha256": "%s", "simulation_state": "none", "behaviors": {"x": "HOST_ONLY_SERVICE"}}]}
            """.formatted(DIGEST)));
        assertThrows(IllegalArgumentException.class, () -> ModStateTable.parse("""
            {"mods": [{"sha256": "%s", "simulation_state": "some"}]}
            """.formatted(DIGEST)));
    }

    @Test
    void aMalformedTableIsRefusedRatherThanGuessed() {
        assertThrows(IllegalArgumentException.class, () -> ModStateTable.parse("{\"mods\": [{\"sha256\": \"%s\"}]}".formatted(DIGEST)));
        assertThrows(IllegalArgumentException.class, () -> ModStateTable.parse("""
            {"mods": [{"sha256": "%s", "behaviors": {"x": "MAKE_IT_WORK"}}]}
            """.formatted(DIGEST)));
        assertThrows(IllegalArgumentException.class, () -> ModStateTable.parse("{\"mods\": [{\"sha256\": \"%s\", \"file_prefix\": \"a\"}]}".formatted(DIGEST)));
        assertThrows(IllegalArgumentException.class, () -> ModStateTable.parse("{}"));
        assertThrows(IllegalArgumentException.class, () -> ModStateTable.parse("not json"));
    }

    /** A manifest entry whose hex digest is exactly the one the table pins. */
    private static ManifestEntry mod(String path, String digest) {
        return new ManifestEntry(ExecutionRoot.MODS, path, 1, java.util.HexFormat.of().parseHex(digest));
    }

    @Test
    void aPrefixEntryMatchesTheFileItNamesAndNothingElse() {
        var table = ModStateTable.parse("""
            {"mods": [{"file_prefix": "coworld", "behaviors": {"block-ticks": "TRANSFERABLE_SIMULATION"}}]}
            """);

        assertEquals(ModStateVerdict.COMPATIBLE,
            TableModStateEvidence.of(table, List.of(mod("coworld-1.2.3.jar", OTHER))).verdict(SESSION),
            "a file the prefix names was not matched by it");
        assertEquals(ModStateVerdict.VETOED,
            TableModStateEvidence.of(table, List.of(mod("sodium.jar", OTHER))).verdict(SESSION),
            "a file the prefix does not name was matched anyway");
    }

    @Test
    void theStartupVerdictIsTheSessionsVerdict() {
        var evidence = TableModStateEvidence.of(ModStateTable.empty(), List.of(mod("sodium.jar", DIGEST)));

        assertEquals(evidence.verdict(SESSION), evidence.verdict(),
            "the startup line's verdict disagrees with the session's");
    }

    @Test
    void aDeclinedLaunchNamesTheModAndTheBehaviorItCouldNotGround() {
        CoWorldLog.configure("debug");
        try (var capture = CapturedLog.attach("CoWorldServer")) {
            var evidence = TableModStateEvidence.of(ModStateTable.empty(), List.of(mod("sodium.jar", DIGEST)));

            assertEquals(ModStateVerdict.VETOED, evidence.verdict(SESSION));

            assertEquals(1, capture.lines().size(), "one line about the decline: " + capture.lines());
            assertTrue(capture.lines().getFirst().message().contains("mod-state declined"), capture.lines().toString());
            assertTrue(capture.lines().getFirst().message().contains("sodium"), capture.lines().toString());
        } finally {
            CoWorldLog.configure("normal");
        }
    }

}
