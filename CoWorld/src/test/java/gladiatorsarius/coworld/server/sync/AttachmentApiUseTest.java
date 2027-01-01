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
        var jar = jar("bundle.jar", nested("META-INF/jars/fabric-data-attachment-api-v1.jar",
            classEntry("net/fabricmc/fabric/api/attachment/v1/AttachmentRegistry.class", REGISTRY),
            descriptor("fabric-data-attachment-api-v1")));
        var table = ModStateTable.parse("""
            {"mods": [{"sha256": "%s", "behaviors": {"library": "HOST_ONLY_SERVICE"}}]}
            """.formatted(digest(jar)));

        var verdict = TableModStateEvidence.of(table, List.of(mod("bundle.jar", jar)), mods)
            .verdict(UUID.randomUUID());

        assertEquals(ModStateVerdict.COMPATIBLE, verdict, "a nested module is not the mod using the API");
    }

    @Test
    void aModThatOnlyReadsAnAttachmentStillUsesTheApi() throws IOException {
        var jar = jar("reading.jar", classEntry("example/Reads.class", REGISTRY + " getAttached"));

        assertTrue(AttachmentApiUse.registersTypes(jar),
            "reading an attachment is still using the API, and the state it reads still cannot be carried");
    }

    @Test
    void aClassInASubpackageIsStillRead() throws IOException {
        var jar = jar("deep.jar", classEntry("example/deep/nested/pkg/Uses.class", REGISTRY + " create"));

        assertTrue(AttachmentApiUse.registersTypes(jar), "every class in the file is read, at any depth");
    }

    @Test
    void aModsOwnNestedJarIsRead() throws IOException {
        var jar = jar("nested-own.jar",
            nested("META-INF/jars/example-impl.jar", classEntry("example/impl/Uses.class", REGISTRY + " create")));

        assertTrue(AttachmentApiUse.registersTypes(jar),
            "a bundle can carry its own code, so a nested jar that is not the API module is read");
    }

    @Test
    void theNestedApiModuleIsNotTreatedAsUse() throws IOException {
        var jar = jar("nested-api.jar", nested("META-INF/jars/fabric-data-attachment-api-v1-2.0.0.jar",
            classEntry("net/fabricmc/fabric/api/attachment/v1/AttachmentRegistry.class", REGISTRY),
            descriptor("fabric-data-attachment-api-v1")));

        assertFalse(AttachmentApiUse.registersTypes(jar), "the API module mentions the API because it is the API");
    }

    @Test
    void aJarThatIsOnlyNamedLikeTheApiModuleIsStillRead() throws IOException {
        var jar = jar("impostor.jar", nested("META-INF/jars/fabric-data-attachment-api-v1-9.9.9.jar",
            classEntry("example/Sneaky.class", REGISTRY + " create")));

        assertTrue(AttachmentApiUse.registersTypes(jar),
            "the exemption is an identity, not a file name: no descriptor and no API class means it is read");
    }

    @Test
    void aDescriptorWithoutTheApiClassIsStillRead() throws IOException {
        var jar = jar("half.jar", nested("META-INF/jars/fabric-data-attachment-api-v1-9.9.9.jar",
            classEntry("example/Sneaky.class", REGISTRY + " create"),
            descriptor("fabric-data-attachment-api-v1")));

        assertTrue(AttachmentApiUse.registersTypes(jar),
            "carrying the API's registry class is part of the identity too");
    }

    @Test
    void aDescriptorThatOnlyMentionsTheModuleIdIsStillRead() throws IOException {
        // The id is a field, not a string anywhere in the file: a dependency list or a description naming the
        // module does not make this jar that module.
        var jar = jar("mentions.jar", nested("META-INF/jars/fabric-data-attachment-api-v1-9.9.9.jar",
            classEntry("net/fabricmc/fabric/api/attachment/v1/AttachmentRegistry.class", REGISTRY),
            classEntry("example/Sneaky.class", REGISTRY + " create"),
            descriptorJson("{\"id\": \"some-other-mod\", \"description\": \"fabric-data-attachment-api-v1\"}")));

        assertTrue(AttachmentApiUse.registersTypes(jar),
            "the module id is the descriptor's id field, not a string anywhere in it");
    }

    @Test
    void aDescriptorThatIsNotAModuleDescriptorIsStillRead() throws IOException {
        var jar = jar("not-a-descriptor.jar", nested("META-INF/jars/fabric-data-attachment-api-v1-9.9.9.jar",
            classEntry("net/fabricmc/fabric/api/attachment/v1/AttachmentRegistry.class", REGISTRY),
            classEntry("example/Sneaky.class", REGISTRY + " create"),
            descriptorJson("fabric-data-attachment-api-v1")));

        assertTrue(AttachmentApiUse.registersTypes(jar),
            "a descriptor that does not parse is somebody else's file, so it is read like any other");
    }

    @Test
    void theCheckItsOwnClassIsNotAModsUse() throws IOException {
        // The check names the API in its own constants, so the file that ships it reads as an attachment user unless
        // the check skips itself. That is the server's own jar, and the veto it caused named our own file.
        var jar = jar("shipping.jar",
            classEntry("gladiatorsarius/coworld/server/sync/AttachmentApiUse.class", REGISTRY + " create"));

        assertFalse(AttachmentApiUse.registersTypes(jar),
            "a mod file that ships this check is not using the attachment API");
    }

    @Test
    void ourOwnTableCertifiesTheModFileThatShipsTheCheck() throws IOException {
        var jar = jar("coworld-0.187.1-alpha.jar",
            classEntry("gladiatorsarius/coworld/server/sync/AttachmentApiUse.class", REGISTRY + " create"),
            classEntry("gladiatorsarius/coworld/server/CoWorldServer.class", "no attachment surface here"));
        var table = ModStateTable.parse("""
            {"mods": [{"file_prefix": "coworld-",
                       "behaviors": {"chunk-simulation": "TRANSFERABLE_SIMULATION",
                                     "loopback-link": "HOST_ONLY_SERVICE"}}]}
            """);

        var verdict = TableModStateEvidence.of(table, List.of(mod("coworld-0.187.1-alpha.jar", jar)), mods)
            .verdict(UUID.randomUUID());

        assertEquals(ModStateVerdict.COMPATIBLE, verdict,
            "the server's own file must be certified by its own table entry, not declined by the check it ships");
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

    private static Entry nested(String name, Entry... inner) throws IOException {
        var buffer = new java.io.ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(buffer)) {
            for (var entry : inner) {
                zip.putNextEntry(new ZipEntry(entry.name()));
                zip.write(entry.bytes());
                zip.closeEntry();
            }
        }
        return new Entry(name, buffer.toByteArray());
    }

    private static Entry descriptor(String id) {
        return descriptorJson("{\"id\": \"" + id + "\"}");
    }

    private static Entry descriptorJson(String json) {
        return new Entry("fabric.mod.json", json.getBytes(StandardCharsets.UTF_8));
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

    @Test
    void aModFileThatCannotBeReadIsNeverCertifiable() throws IOException {
        Path notAJar = mods.resolve("broken.jar");
        Files.writeString(notAJar, "this is not a zip");

        assertTrue(AttachmentApiUse.registersTypes(notAJar), "an unreadable mod file must count as a user of the API");
        assertTrue(AttachmentApiUse.registersTypes(mods.resolve("missing.jar")), "a missing mod file must count too");
    }

    @Test
    void aNestedJarThatUsesTheApiIsFound() throws IOException {
        var inner = nested("libs/helper.jar", classEntry("example/Helper.class", REGISTRY + " create"));

        assertTrue(AttachmentApiUse.registersTypes(jar("bundled.jar", inner)),
            "a nested jar's own use of the API was not found");
    }

    @Test
    void aModThatCarriesNoClassesAndNoNestedJarsIsCertifiable() throws IOException {
        assertFalse(AttachmentApiUse.registersTypes(jar("plain.jar", new Entry("readme.txt", new byte[] {1}))),
            "a jar with nothing to read was read as a user of the API");
    }

    @Test
    void aNestedJarThatIsNotAJarAtAllIsTreatedAsUse() throws IOException {
        var broken = new Entry("libs/broken.jar", "not a zip".getBytes(StandardCharsets.ISO_8859_1));

        assertTrue(AttachmentApiUse.registersTypes(jar("broken-nested.jar", broken)),
            "an unreadable nested jar must count as a user of the API");
    }

    @Test
    void theChecksOwnClassIsSkippedEvenWhenItIsTheOnlyEntry() throws IOException {
        var own = classEntry("gladiatorsarius/coworld/server/sync/AttachmentApiUse.class", REGISTRY);

        assertFalse(AttachmentApiUse.registersTypes(jar("check.jar", own)),
            "the check's own class file was read as a mod's use");
    }

    @Test
    void aDescriptorThatIsNotAJsonObjectIsReadLikeAnyOtherJar() throws IOException {
        var bundled = nested("libs/module.jar", descriptorJson("[1, 2]"),
            classEntry("net/fabricmc/fabric/api/attachment/v1/AttachmentRegistry.class", REGISTRY));

        assertTrue(AttachmentApiUse.registersTypes(jar("array.jar", bundled)),
            "a descriptor that is not an object must not exempt the jar");
    }

    @Test
    void aDescriptorWithNoIdIsReadLikeAnyOtherJar() throws IOException {
        var bundled = nested("libs/module.jar", descriptorJson("{}"),
            classEntry("net/fabricmc/fabric/api/attachment/v1/AttachmentRegistry.class", REGISTRY));

        assertTrue(AttachmentApiUse.registersTypes(jar("noid.jar", bundled)),
            "a descriptor with no id must not exempt the jar");
    }

    @Test
    void aDescriptorWhoseIdIsNotAStringIsReadLikeAnyOtherJar() throws IOException {
        var bundled = nested("libs/module.jar", descriptorJson("{\"id\": 7}"),
            classEntry("net/fabricmc/fabric/api/attachment/v1/AttachmentRegistry.class", REGISTRY));

        assertTrue(AttachmentApiUse.registersTypes(jar("numeric.jar", bundled)),
            "an id that is not a string must not exempt the jar");
    }


    @Test
    void aDescriptorThatIsNotJsonAtAllIsReadLikeAnyOtherJar() throws IOException {
        var bundled = nested("libs/module.jar", descriptorJson("{not json"),
            classEntry("net/fabricmc/fabric/api/attachment/v1/AttachmentRegistry.class", REGISTRY));

        assertTrue(AttachmentApiUse.registersTypes(jar("malformed.jar", bundled)),
            "an unparsable descriptor must not exempt the jar");
    }

}
