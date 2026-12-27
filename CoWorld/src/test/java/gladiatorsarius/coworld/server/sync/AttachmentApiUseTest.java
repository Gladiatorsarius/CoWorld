package gladiatorsarius.coworld.server.sync;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets.ManifestEntry;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets.ModStateVerdict;
import gladiatorsarius.coworld.common.sync.ExecutionRoot;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AttachmentApiUseTest {
    private static final String REGISTRY = "net/fabricmc/fabric/api/attachment/v1/AttachmentRegistry";

    @TempDir
    Path mods;

    @Test
    void aModThatRegistersATypeIsNeverCertifiable() throws IOException {
        var jar = jar("attaching.jar", classEntry("example/Mod.class", REGISTRY + " createPersistent"));
        var table = ModStateTable.parse("""
            {"mods": [{"sha256": "%s", "behaviors": {"chunk-simulation": "TRANSFERABLE_SIMULATION"}}]}
            """.formatted(digest(jar)));

        var verdict = TableModStateEvidence.of(table, List.of(mod("attaching.jar", jar)), mods)
            .verdict(UUID.randomUUID());

        assertEqualsVetoed(verdict, "an entry must not certify a mod that would lose its attachments");
    }

    @Test
    void shippingTheApiIsNotUsingIt() throws IOException {
        // A bundle carries the module as a nested jar; that is a dependency, not this mod's own code.
        var jar = jar("bundle.jar",
            nested("META-INF/jars/fabric-data-attachment-api-v1.jar", classEntry("api/Impl.class", REGISTRY + " create")));
        var table = ModStateTable.parse("""
            {"mods": [{"sha256": "%s", "behaviors": {"library": "HOST_ONLY_SERVICE"}}]}
            """.formatted(digest(jar)));

        var verdict = TableModStateEvidence.of(table, List.of(mod("bundle.jar", jar)), mods)
            .verdict(UUID.randomUUID());

        assertEquals(ModStateVerdict.COMPATIBLE, verdict, "a nested module is not the mod using the API");
    }

    @Test
    void aModThatOnlyReadsAnAttachmentIsNotTreatedAsRegisteringOne() throws IOException {
        var jar = jar("reading.jar", classEntry("example/Reads.class", REGISTRY + " getAttached"));

        assertFalse(AttachmentApiUse.registersTypes(jar));
    }

    private static void assertEqualsVetoed(ModStateVerdict verdict, String message) {
        org.junit.jupiter.api.Assertions.assertEquals(ModStateVerdict.VETOED, verdict, message);
    }

    private static void assertEquals(ModStateVerdict expected, ModStateVerdict actual, String message) {
        org.junit.jupiter.api.Assertions.assertEquals(expected, actual, message);
    }

    private ManifestEntry mod(String path, Path jar) throws IOException {
        return new ManifestEntry(ExecutionRoot.MODS, path, Files.size(jar), sha(jar));
    }

    private String digest(Path jar) throws IOException {
        return java.util.HexFormat.of().formatHex(sha(jar));
    }

    private static byte[] sha(Path jar) throws IOException {
        try {
            return java.security.MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(jar));
        } catch (java.security.NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private record Entry(String name, byte[] bytes) {
    }

    private static Entry classEntry(String name, String... strings) {
        var text = String.join(" ", strings);
        return new Entry(name, text.getBytes(StandardCharsets.ISO_8859_1));
    }

    private static Entry nested(String name, Entry inner) {
        return new Entry(name, inner.bytes());
    }

    private Path jar(String name, Entry... entries) throws IOException {
        Path file = mods.resolve(name);
        try (OutputStream out = Files.newOutputStream(file); ZipOutputStream zip = new ZipOutputStream(out)) {
            for (var entry : entries) {
                zip.putNextEntry(new ZipEntry(entry.name()));
                zip.write(entry.bytes());
                zip.closeEntry();
            }
        }
        return file;
    }
}
