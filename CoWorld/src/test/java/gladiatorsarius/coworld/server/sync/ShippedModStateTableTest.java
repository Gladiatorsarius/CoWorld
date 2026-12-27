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

        assertEquals(2, table.size(), "this mod's own jar and the one Fabric API build that was audited");
        var own = table.find("coworld-0.117.0-alpha.jar", "0".repeat(64));
        assertTrue(own.isPresent(), "the own-jar entry matches by prefix, whatever the build's hash");
        assertEquals(Policy.TRANSFERABLE_SIMULATION, own.get().behaviors().get("chunk-simulation"));
        assertEquals(Policy.HOST_ONLY_SERVICE, own.get().behaviors().get("loopback-link"));
        var fabricApi = table.find("fabric-api-0.167.0+26.3.jar",
            "ec6c9dbd884d68ae071fdc96cbdd91f2a5256bf3085a3b457e475827b31cad19");
        assertTrue(fabricApi.isPresent(), "the audited Fabric API build is pinned");
        assertTrue(fabricApi.get().noSimulationState(), "it is certified as a library with no simulation behavior");
        assertTrue(table.find("fabric-api-0.168.0+26.3.jar", "1".repeat(64)).isEmpty(),
            "another Fabric API build is not covered by the pin");
    }

    @Test
    void thisModAloneIsCompatibleAndAnyOtherFileIsNot() throws IOException {
        var table = shipped();

        assertEquals(ModStateVerdict.COMPATIBLE,
            TableModStateEvidence.of(table, List.of(mod("coworld-0.117.0-alpha.jar"))).verdict(UUID.randomUUID()));
        assertEquals(ModStateVerdict.VETOED,
            TableModStateEvidence.of(table, List.of(mod("coworld-0.117.0-alpha.jar"), mod("some-other-mod.jar")))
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
