package gladiatorsarius.coworld.server.sync;

import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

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
    private static final String API_MODULE = "fabric-data-attachment-api-v1";
    private static final String API_REGISTRY_CLASS =
        "net/fabricmc/fabric/api/attachment/v1/AttachmentRegistry.class";

    private static final String[] API = {
        "net/fabricmc/fabric/api/attachment/v1/AttachmentRegistry",
        "net/fabricmc/fabric/api/attachment/v1/AttachmentTarget",
        "net/fabricmc/fabric/api/attachment/v1/AttachmentType",
    };

    /**
     * This check's own class file. It names the API in its constants, so the mod file that ships this check - the
     * server's own jar does - read as an attachment user and was declined by itself, vetoing every launch of a server
     * the table certifies. The check's own bytecode is not a mod's use of the API.
     */
    private static final String OWN_CLASS = "gladiatorsarius/coworld/server/sync/AttachmentApiUse.class";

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
                try (InputStream stream = zip.getInputStream(entry)) {
                    var nested = stream.readAllBytes();
                    if (isAttachmentApiModule(nested)) {
                        continue;
                    }
                    if (usesApi(nested)) {
                        return true;
                    }
                }
                continue;
            }
            if (!entry.getName().endsWith(".class")) {
                continue;
            }
            if (OWN_CLASS.equals(entry.getName())) {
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

    /**
     * Whether this nested jar is the attachment API module itself, decided by what it is rather than by what it is
     * called: its own module descriptor must name that module and it must carry the API's registry class. A jar
     * with a matching file name and no descriptor is somebody else's code and is read like any other.
     */
    private static boolean isAttachmentApiModule(byte[] nestedJar) {
        var file = writeTemp(nestedJar);
        if (file == null) {
            return false;
        }
        try (ZipFile zip = new ZipFile(file.toFile())) {
            ZipEntry descriptor = zip.getEntry("fabric.mod.json");
            ZipEntry registry = zip.getEntry(API_REGISTRY_CLASS);
            if (descriptor == null || registry == null) {
                return false;
            }
            try (InputStream stream = zip.getInputStream(descriptor)) {
                var json = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
                return API_MODULE.equals(moduleId(json));
            }
        } catch (IOException | RuntimeException unreadable) {
            return false;
        } finally {
            deleteQuietly(file);
        }
    }

    /**
     * The descriptor's own {@code id} field, or null when this is not a module descriptor at all.
     *
     * <p>The id is a field, not a string somewhere in the file: a descriptor that merely mentions the module id, in
     * a description or a dependency list, is not that module. Anything unparsable is somebody else's file, so it is
     * read like any other jar rather than exempted.
     */
    private static String moduleId(String json) {
        try {
            var element = JsonParser.parseString(json);
            if (!element.isJsonObject()) {
                return null;
            }
            var id = element.getAsJsonObject().get("id");
            if (id == null || !id.isJsonPrimitive() || !id.getAsJsonPrimitive().isString()) {
                return null;
            }
            return id.getAsString();
        } catch (JsonParseException | IllegalStateException malformed) {
            return null;
        }
    }

    /** A nested jar is read the same way, through a temporary file, because a zip cannot be opened in memory here. */
    private static boolean usesApi(byte[] nestedJar) {
        var file = writeTemp(nestedJar);
        if (file == null) {
            return true;
        }
        try (ZipFile zip = new ZipFile(file.toFile())) {
            return scan(zip);
        } catch (IOException | RuntimeException unreadable) {
            return true;
        } finally {
            deleteQuietly(file);
        }
    }

    private static Path writeTemp(byte[] nestedJar) {
        try {
            var file = Files.createTempFile("coworld-nested", ".jar");
            Files.write(file, nestedJar);
            return file;
        } catch (IOException unwritable) {
            return null;
        }
    }

    private static void deleteQuietly(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException ignored) {
            // A leftover temporary file is not a reason to change the verdict.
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
