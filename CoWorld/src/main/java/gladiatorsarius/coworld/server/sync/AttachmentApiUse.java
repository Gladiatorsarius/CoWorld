package gladiatorsarius.coworld.server.sync;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Whether one mod file registers Fabric data attachment types of its own.
 *
 * <p>A data attachment cannot be carried by the V1 snapshot, and Fabric's API cannot enumerate a target's
 * attachments, so a chunk from a mod that registers attachment types can be offloaded only by losing them. Such a
 * mod is therefore never certifiable: the verdict declines it whatever the table says.
 *
 * <p>Shipping the attachment API is not using it. Only the mod's own top-level classes are read; the nested module
 * jars inside a bundle are its dependencies, and a class there that mentions the API is the API's own code. A mod
 * is treated as registering a type when one of its own classes references the registry and the word {@code create},
 * which is conservative on purpose: a class that only reads an attachment mentions the registry without creating
 * one, and a false positive costs an offload rather than a silent loss of state.
 */
public final class AttachmentApiUse {
    private static final String REGISTRY = "net/fabricmc/fabric/api/attachment/v1/AttachmentRegistry";
    private static final String CREATE = "create";

    private AttachmentApiUse() {
    }

    /** Whether this mod file registers attachment types in its own classes, or cannot be read at all. */
    public static boolean registersTypes(Path jar) {
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            for (var entries = zip.entries(); entries.hasMoreElements(); ) {
                ZipEntry entry = entries.nextElement();
                if (entry.isDirectory() || !entry.getName().endsWith(".class")) {
                    // A nested module jar is a dependency, not this mod's own code.
                    continue;
                }
                try (InputStream stream = zip.getInputStream(entry)) {
                    byte[] bytes = stream.readAllBytes();
                    if (contains(bytes, REGISTRY) && contains(bytes, CREATE)) {
                        return true;
                    }
                }
            }
            return false;
        } catch (IOException | RuntimeException unreadable) {
            return true;
        }
    }

    private static boolean contains(byte[] haystack, String needle) {
        return new String(haystack, StandardCharsets.ISO_8859_1).contains(needle);
    }
}
