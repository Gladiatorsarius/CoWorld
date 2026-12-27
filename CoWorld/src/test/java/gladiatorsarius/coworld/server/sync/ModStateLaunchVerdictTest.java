package gladiatorsarius.coworld.server.sync;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets.ModStateVerdict;
import gladiatorsarius.coworld.server.sync.ModStateClassifier.Classified;
import gladiatorsarius.coworld.server.sync.ModStateClassifier.Declined;
import gladiatorsarius.coworld.server.sync.ModStateClassifier.Revision;
import org.junit.jupiter.api.Test;

class ModStateLaunchVerdictTest {
    private static final Revision REVISION = new Revision("test-mod", "0".repeat(64));

    @Test
    void noEvidenceRefusesTheLaunch() {
        assertEquals(ModStateVerdict.UNVERIFIED, ModStateLaunchVerdict.forLaunch(Optional.empty()));
    }

    @Test
    void aDeclinedClassificationVetoesTheLaunch() {
        assertEquals(ModStateVerdict.VETOED,
            ModStateLaunchVerdict.forLaunch(Optional.of(new Declined(REVISION, Optional.empty()))));
    }

    @Test
    void onlyACompleteClassificationPermitsTheLaunch() {
        assertEquals(ModStateVerdict.COMPATIBLE,
            ModStateLaunchVerdict.forLaunch(Optional.of(new Classified(Set.of(), Map.of()))));
    }

    @Test
    void aServerWithoutEvidenceAnswersUnverifiedForEverySession() {
        assertEquals(ModStateVerdict.UNVERIFIED, ModStateEvidence.NONE.verdict(UUID.randomUUID()));
        assertEquals(false, ModStateEvidence.NONE.verdict(UUID.randomUUID()).permitsLaunch(),
            "an absent verdict must never permit a launch");
    }
}
