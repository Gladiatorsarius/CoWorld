package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets.ModStateVerdict;
import gladiatorsarius.coworld.server.sync.ModStateClassifier.Classified;
import gladiatorsarius.coworld.server.sync.ModStateClassifier.Decision;
import gladiatorsarius.coworld.server.sync.ModStateClassifier.Declined;

import java.util.Objects;
import java.util.Optional;

/**
 * Turns a classification into the launch verdict the client is told, and records the rule it follows.
 *
 * <p>Fail closed: no evidence is {@link ModStateVerdict#UNVERIFIED}, a declined classification is
 * {@link ModStateVerdict#VETOED}, and only a complete classification is {@link ModStateVerdict#COMPATIBLE}. A
 * launch is never permitted by the absence of a veto, because an absence proves nothing about the mod state the
 * child would simulate.
 */
public final class ModStateLaunchVerdict {
    private ModStateLaunchVerdict() {
    }

    /** The verdict for this evidence, or UNVERIFIED when there is none. */
    static ModStateVerdict forLaunch(Optional<Decision> decision) {
        Objects.requireNonNull(decision, "decision");
        if (decision.isEmpty()) {
            return ModStateVerdict.UNVERIFIED;
        }
        return switch (decision.get()) {
            case Declined ignored -> ModStateVerdict.VETOED;
            case Classified ignored -> ModStateVerdict.COMPATIBLE;
        };
    }
}
