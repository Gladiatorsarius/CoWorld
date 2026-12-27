package gladiatorsarius.coworld.server.sync;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Whether one mod file uses Fabric's data attachment API.
 *
 * <p>A data attachment cannot be carried by the V1 snapshot, and Fabric's API cannot enumerate a target's
 * attachments, so a chunk from a mod that uses attachments could be offloaded only by losing them. Such a mod is
 * never certifiable: the verdict declines it whatever the table says.
 *
 * <p>Any use of the surface counts, not only registering a type: a mod can attach a value to a type another mod
 * declared, which reaches a chunk just the same. Every class in the file is read, at any package depth, and so is
 * every nested jar except the attachment API's own module, because a bundle can carry its own code and that module
 * mentions the API for the only innocent reason there is.
 *
 * <p>Conservative on purpose: a false positive costs an offload, a false negative loses state. Two ways to use the
 * API still escape it - a shaded copy of the API under another package, and reflective access - so the check is a
 * guard against ordinary use, not a proof.
 */
public final class AttachmentApiUse {
    private static final String API_MODULE = "fabric-data-attachment-api";

    private static final String[] API = {
        "net/fabricmc/fabric/api/attachment/v1/AttachmentRegistry",
        "net/fabricmc/fabric/api/attachment/v1/AttachmentTarget",
        "net/fabricmc/fabric/api/attachment/v1/AttachmentType",
    };

    private AttachmentApiUse() {
    }

    /** Whether this mod file uses the API in its own classes or a nested jar, or cannot be read at all. */
    public static boolean registersTypes(Path jar) {
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            return scan(zip);
        } catch (IOException | RuntimeException unreadable) {
            return true;
        }
    }

    private static boolean scan(ZipFile zip) throws IOException {
        for (var entries = zip.entries(); entries.hasMoreElements(); ) {
            ZipEntry entry = entries.nextElement();
            if (entry.isDirectory()) {
                continue;
            }
            if (entry.getName().endsWith(".jar")) {
                if (entry.getName().contains(API_MODULE)) {
                    continue;
                }
                try (InputStream stream = zip.getInputStream(entry)) {
                    if (usesApi(stream.readAllBytes())) {
                        return true;
                    }
                }
                continue;
            }
            if (!entry.getName().endsWith(".class")) {
                continue;
            }
            try (InputStream stream = zip.getInputStream(entry)) {
                if (mentionsApi(stream.readAllBytes())) {
                    return true;
                }
            }
        }
        return false;
    }

    /** A nested jar is read the same way, through a temporary file, because a zip cannot be opened in memory here. */
    private static boolean usesApi(byte[] nestedJar) {
        Path file = null;
        try {
            file = Files.createTempFile("coworld-nested", ".jar");
            Files.write(file, nestedJar);
            try (ZipFile zip = new ZipFile(file.toFile())) {
                return scan(zip);
            }
        } catch (IOException | RuntimeException unreadable) {
            return true;
        } finally {
            if (file != null) {
                try {
                    Files.deleteIfExists(file);
                } catch (IOException ignored) {
                    // A leftover temporary file is not a reason to change the verdict.
                }
            }
        }
    }

    private static boolean mentionsApi(byte[] bytes) {
        for (var type : API) {
            if (contains(bytes, type)) {
                return true;
            }
        }
        return false;
    }

    private static boolean contains(byte[] haystack, String needle) {
        return new String(haystack, StandardCharsets.ISO_8859_1).contains(needle);
    }
}
