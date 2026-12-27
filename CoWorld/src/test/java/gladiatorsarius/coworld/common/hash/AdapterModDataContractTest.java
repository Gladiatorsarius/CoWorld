package gladiatorsarius.coworld.common.hash;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.TreeSet;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

/**
 * The shipped adapter manifest keeps {@code mod_data} empty, which is what makes a mod attachment
 * uncarriable rather than silently dropped. This test pins that contract where the manifest lives, so a
 * change that starts writing mod data has to say so here and bump the schema with it.
 */
class AdapterModDataContractTest {
    @Test
    void theShippedManifestDeclaresNineRootsAndAnEmptyModDataRoot() throws IOException {
        var manifest = shipped();

        var roots = new TreeSet<String>();
        for (var element : manifest.getAsJsonArray("entries")) {
            var entry = element.getAsJsonObject();
            if ("root".equals(entry.get("kind").getAsString())) {
                roots.add(entry.get("target").getAsString());
            }
        }
        assertEquals(new TreeSet<>(Set.of("blocks", "block_entities", "entities", "block_ticks", "fluid_ticks",
            "redstone", "random", "mod_data", "extra")), roots);

        var modData = root(manifest, "mod_data");
        assertEquals(0, modData.getAsJsonArray("fields").size(),
            "V1 keeps mod_data empty; a non-empty mod_data needs a versioned mod adapter and a schema bump");
        assertTrue(modData.get("fail_closed").getAsBoolean(),
            "an unsupported mod attachment declines rather than dropping");

        var redstone = root(manifest, "redstone");
        assertEquals(0, redstone.getAsJsonArray("fields").size(),
            "the redstone root stays empty because the band capture carries the topology");
    }

    private static com.google.gson.JsonObject root(com.google.gson.JsonObject manifest, String target) {
        for (var element : manifest.getAsJsonArray("entries")) {
            var entry = element.getAsJsonObject();
            if ("root".equals(entry.get("kind").getAsString()) && target.equals(entry.get("target").getAsString())) {
                return entry;
            }
        }
        throw new AssertionError("no root entry for " + target);
    }

    private static com.google.gson.JsonObject shipped() throws IOException {
        try (InputStream stream = AdapterModDataContractTest.class
                .getResourceAsStream("/coworld/adapter-manifest.json")) {
            assertTrue(stream != null, "the adapter manifest is missing from the jar");
            return JsonParser.parseString(new String(stream.readAllBytes(), StandardCharsets.UTF_8))
                .getAsJsonObject();
        }
    }
}
