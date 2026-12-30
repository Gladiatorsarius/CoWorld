package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.server.log.CoWorldLog;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets.ManifestEntry;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets.ModStateVerdict;
import gladiatorsarius.coworld.server.sync.ModStateClassifier.Policy;
import gladiatorsarius.coworld.server.sync.ModStateClassifier.RequiredMod;
import gladiatorsarius.coworld.server.sync.ModStateClassifier.Revision;

import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.nio.file.Path;
import java.util.UUID;

/**
 * The launch verdict this server derives from its selected mod files and the curated table.
 *
 * <p>The table is read once, when the server's selected mods root has been hashed. A file with an entry
 * contributes its declared behaviors; a file without one contributes an empty inventory, which the classifier
 * declines, which vetoes the launch. An empty mods root classifies as complete with nothing to veto, because
 * there is no mod behavior to offload.
 *
 * <p>The evidence is fixed for the server's lifetime: the selected mod files do not change under a running
 * server, so every session of this server gets the same answer.
 */
public final class TableModStateEvidence implements ModStateEvidence {
    private final ModStateVerdict verdict;

    private TableModStateEvidence(ModStateVerdict verdict) {
        this.verdict = verdict;
    }

    /** The evidence for one hashed mods root, with the root's path so each mod's own classes can be read. */
    public static TableModStateEvidence of(ModStateTable table, List<ManifestEntry> mods, Path modsRoot) {
        Objects.requireNonNull(modsRoot, "mods root");
        return of(table, mods, path -> modsRoot.resolve(path));
    }

    /** The evidence for one hashed mods root. A root that cannot be hashed is the caller's fail-closed NONE. */
    public static TableModStateEvidence of(ModStateTable table, List<ManifestEntry> mods) {
        return of(table, mods, path -> null);
    }

    static TableModStateEvidence of(ModStateTable table, List<ManifestEntry> mods,
                                    java.util.function.Function<String, Path> file) {
        Objects.requireNonNull(table, "table");
        Objects.requireNonNull(mods, "mods");
        var selected = new ArrayList<RequiredMod>(mods.size());
        var declarations = new LinkedHashMap<Revision, Map<String, Policy>>();
        for (var mod : mods) {
            var digest = HexFormat.of().formatHex(mod.sha256());
            var revision = new Revision(mod.path(), digest);
            var jar = file.apply(mod.path());
            if (jar != null && AttachmentApiUse.registersTypes(jar)) {
                // This mod registers attachment types, which the V1 snapshot cannot carry, so it can never be
                // certified: a child would drop them. An empty inventory is what the classifier declines.
                selected.add(new RequiredMod(revision, Map.of()));
                continue;
            }
            var entry = table.find(mod.path(), digest);
            if (entry.isEmpty()) {
                // Unknown behavior: an empty inventory is what the classifier declines.
                selected.add(new RequiredMod(revision, Map.of()));
                continue;
            }
            if (entry.get().noSimulationState()) {
                // A file with no simulation behavior of its own - a library - has nothing to classify and nothing
                // to carry, so it neither contributes requirements nor needs a policy.
                continue;
            }
            var behaviors = new LinkedHashMap<String, java.util.Set<gladiatorsarius.coworld.common.types.TransferUnit>>();
            for (var behavior : entry.get().behaviors().keySet()) {
                behaviors.put(behavior, java.util.Set.of());
            }
            selected.add(new RequiredMod(revision, behaviors));
            declarations.put(revision, entry.get().behaviors());
        }
        var decision = ModStateClassifier.classify(selected, declarations);
        if (decision instanceof ModStateClassifier.Declined) {
            // The verdict alone says a launch is refused; this says which mod refused it and which behavior it could not
            // ground, which is the difference between a pin that no longer matches and a file the table does not know.
            var declined = (ModStateClassifier.Declined) decision;
            CoWorldLog.debug("[handshake] mod-state declined mod={} behavior={}",
                declined.revision().modId(), declined.behavior().orElse("none"));
        }
        return new TableModStateEvidence(ModStateLaunchVerdict.forLaunch(java.util.Optional.of(decision)));
    }

    @Override
    public ModStateVerdict verdict(UUID sessionId) {
        return verdict;
    }

    /** For a startup line: the verdict and how many mod files it was decided from. */
    public ModStateVerdict verdict() {
        return verdict;
    }
}
