package gladiatorsarius.coworld.server.redstone;

import gladiatorsarius.coworld.common.redstone.ModSetIdentity;
import gladiatorsarius.coworld.common.sync.ExecutionRoot;
import gladiatorsarius.coworld.common.sync.ManifestBuilder;
import gladiatorsarius.coworld.common.sync.SyncFailure;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import gladiatorsarius.coworld.server.sync.ServerSyncCoordinator;
import net.minecraft.server.MinecraftServer;

import java.io.IOException;

/**
 * The family gate of docs/redstone.md: one dependency-rule registry for this server, built once at server
 * start from the vanilla rule set and the identity the execution manifest gives.
 *
 * <p>The mod-set identity is derived, never declared. It is a hash of the {@code mods} entries the server
 * hashes for its own execution manifest, taken through the same builder, so a band summary this server
 * captures carries the identity the manifest of that revision carries and the two sides can compare them.
 * Nothing here reads a JAR name, a folder listing, a loader mod list or a config file.
 *
 * <p>A registry that cannot be built leaves every boundary unresolved, which is the same state a partial
 * registry has: no set is offloaded and no summary is published. The failure is logged once at start rather
 * than repeated per chunk.
 */
public final class RedstoneRuleGate {
    private static volatile VanillaRuleRegistry rules;
    private static volatile DependencyRuleRegistry registry;

    private RedstoneRuleGate() {}

    /**
     * Builds the registry for this server. Call once at server start, before any chunk is observed: the
     * mods root is hashed here, so a caller must not hold the server tick.
     */
    public static void start(MinecraftServer server) {
        stop();
        long started = System.nanoTime();
        VanillaRuleRegistry ruleSet = VanillaRuleRegistry.vanilla();
        try {
            String gameVersion = ServerSyncCoordinator.minecraftVersion();
            var mods = new ManifestBuilder().entries(
                    ServerSyncCoordinator.selectedRoots(server).root(ExecutionRoot.MODS));
            var bound = ruleSet.registry(gameVersion, ModSetIdentity.of(mods));
            rules = ruleSet;
            registry = bound;
            CoWorldLog.debug("[redstone] rule registry game={} mods={} rule_version={} coverage={} entries={} elapsed_us={}",
                    bound.identity().gameVersion(), bound.identity().modSetIdentity(),
                    bound.identity().ruleVersion(), bound.coverage(), mods.size(),
                    (System.nanoTime() - started) / 1_000L);
        } catch (IOException | SyncFailure | IllegalArgumentException | SecurityException exception) {
            CoWorldLog.warn("[redstone] rule registry unavailable reason={}", exception.getMessage());
        }
    }

    /** Drops the registry, so a restarted server derives it again instead of reusing another run's mods. */
    public static void stop() {
        rules = null;
        registry = null;
    }

    /** The bound registry, or null while this server has none. */
    public static DependencyRuleRegistry registry() {
        return registry;
    }

    /** The rule set behind the bound registry, including the token codec a capture writes. */
    public static VanillaRuleRegistry rules() {
        return rules;
    }
}
