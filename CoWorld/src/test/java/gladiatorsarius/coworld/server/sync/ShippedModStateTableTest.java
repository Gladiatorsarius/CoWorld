package gladiatorsarius.coworld.server.sync;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets.ManifestEntry;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets.ModStateVerdict;
import gladiatorsarius.coworld.common.sync.ExecutionRoot;
import gladiatorsarius.coworld.server.sync.ModStateClassifier.Policy;
import org.junit.jupiter.api.Test;

/** The table that actually ships, so a broken or empty one is caught here instead of at server start. */
class ShippedModStateTableTest {
    @Test
    void theShippedTableParsesAndCertifiesOnlyThisModsOwnJar() throws IOException {
        var table = shipped();

        assertEquals(1, table.size(), "one entry, for this mod's own jar");
        var own = table.find("coworld-0.117.0-alpha.jar", "0".repeat(64));
        assertTrue(own.isPresent(), "the own-jar entry matches by prefix, whatever the build's hash");
        assertEquals(Policy.TRANSFERABLE_SIMULATION, own.get().behaviors().get("chunk-simulation"));
        assertEquals(Policy.HOST_ONLY_SERVICE, own.get().behaviors().get("loopback-link"));
        assertTrue(table.find("fabric-api-0.1.0.jar", "0".repeat(64)).isEmpty(),
            "no third-party mod is certified");
    }

    @Test
    void thisModAloneIsCompatibleAndAnyOtherFileIsNot() throws IOException {
        var table = shipped();

        assertEquals(ModStateVerdict.COMPATIBLE,
            TableModStateEvidence.of(table, List.of(mod("coworld-0.117.0-alpha.jar"))).verdict(UUID.randomUUID()));
        assertEquals(ModStateVerdict.VETOED,
            TableModStateEvidence.of(table, List.of(mod("coworld-0.117.0-alpha.jar"), mod("fabric-api.jar")))
                .verdict(UUID.randomUUID()));
    }

    private static ModStateTable shipped() throws IOException {
        try (InputStream stream = ShippedModStateTableTest.class.getResourceAsStream("/coworld-modstate.json")) {
            assertTrue(stream != null, "the shipped mod-state table is missing from the jar");
            return ModStateTable.parse(new String(stream.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    private static ManifestEntry mod(String path) {
        return new ManifestEntry(ExecutionRoot.MODS, path, 1, new byte[32]);
    }
}
