package gladiatorsarius.coworld.server.sync;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import gladiatorsarius.coworld.common.protocol.SyncPackets;
import gladiatorsarius.coworld.common.sync.SyncIdentity;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.sync.ModStateClassifier.Policy;
import gladiatorsarius.coworld.server.sync.ModStateClassifier.RequiredMod;
import gladiatorsarius.coworld.server.sync.ModStateClassifier.Revision;
import gladiatorsarius.coworld.server.sync.ModStateVetoEvidence.Applicability;
import gladiatorsarius.coworld.server.sync.ModStateVetoEvidence.Scope;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModStateVetoEvidenceTest {
	private static final UUID SERVER = UUID.fromString("00000000-0000-4000-8000-000000000001");
	private static final UUID WORLD = UUID.fromString("00000000-0000-4000-8000-000000000002");
	private static final UUID OTHER = UUID.fromString("00000000-0000-4000-8000-000000000003");
	private static final SyncIdentity IDENTITY = new SyncIdentity(SERVER, WORLD);
	private static final Identifier OVERWORLD = Identifier.withDefaultNamespace("overworld");
	private static final Identifier NETHER = Identifier.withDefaultNamespace("the_nether");
	private static final ChunkPos PINNED = new ChunkPos(3, 4);
	private static final ChunkPos FREE = new ChunkPos(4, 4);
	private static final Revision MOD = new Revision("example", "a".repeat(64));
	private static final RequiredMod LOCAL = new RequiredMod(MOD,
		Map.of("simulation", Set.of(new TransferUnit(OVERWORLD, Set.of(PINNED)))));
	private static final Map<Revision, Map<String, Policy>> SUPPORTED =
		Map.of(MOD, Map.of("simulation", Policy.TRANSFERABLE_SIMULATION));
	private static final TransferUnit CANDIDATE = new TransferUnit(OVERWORLD, Set.of(FREE));
	private final Applicability applicability = new Applicability();
	private final Scope current = scope(IDENTITY, 1, applicability);

	@Test
	void vetoesWithoutClassificationEvenWithCurrentScope() {
		assertTrue(ModStateVetoEvidence.vetoes(null, current, CANDIDATE));
	}

	@Test
	void vetoesWithoutCurrentScope() {
		var evidence = ModStateVetoEvidence.classify(current, List.of(LOCAL), SUPPORTED);

		assertTrue(ModStateVetoEvidence.vetoes(evidence, null, CANDIDATE));
	}

	@Test
	void vetoesWithoutAWholeCandidate() {
		var evidence = ModStateVetoEvidence.classify(current, List.of(LOCAL), SUPPORTED);

		assertTrue(ModStateVetoEvidence.vetoes(evidence, current, null));
	}

	@Test
	void vetoesDifferentServerWithMatchingRevisionBytes() {
		var evidence = ModStateVetoEvidence.classify(current, List.of(LOCAL), SUPPORTED);
		var otherServer = scope(new SyncIdentity(OTHER, WORLD), 1, applicability);

		assertTrue(ModStateVetoEvidence.vetoes(evidence, otherServer, CANDIDATE));
	}

	@Test
	void vetoesDifferentWorldWithMatchingRevisionBytes() {
		var evidence = ModStateVetoEvidence.classify(current, List.of(LOCAL), SUPPORTED);
		var otherWorld = scope(new SyncIdentity(SERVER, OTHER), 1, applicability);

		assertTrue(ModStateVetoEvidence.vetoes(evidence, otherWorld, CANDIDATE));
	}

	@Test
	void vetoesOlderExecutionRevisionInTheSameScope() {
		var evidence = ModStateVetoEvidence.classify(scope(IDENTITY, 0, applicability), List.of(LOCAL), SUPPORTED);

		assertTrue(ModStateVetoEvidence.vetoes(evidence, current, CANDIDATE));
	}

	@Test
	void vetoesStaleApplicabilityDespiteIdenticalExecutionBytesAndWorld() {
		var evidence = ModStateVetoEvidence.classify(current, List.of(LOCAL), SUPPORTED);
		var changedPolicyOrLocalization = scope(IDENTITY, 1, new Applicability());

		assertTrue(ModStateVetoEvidence.vetoes(evidence, changedPolicyOrLocalization, CANDIDATE));
	}

	@Test
	void checksRevisionByValueWithoutRetainingTheCallersArray() {
		byte[] original = revision(1);
		var evidence = ModStateVetoEvidence.classify(new Scope(IDENTITY, original, applicability), List.of(LOCAL), SUPPORTED);
		original[0] = 2;

		assertFalse(ModStateVetoEvidence.vetoes(evidence, current, CANDIDATE));
	}

	@Test
	void vetoesAWholeCandidateWithOnePinnedMemberWhenEvidenceMatches() {
		var evidence = ModStateVetoEvidence.classify(current, List.of(LOCAL), Map.of());
		var wholeUnit = new TransferUnit(OVERWORLD, Set.of(PINNED, FREE));

		assertTrue(ModStateVetoEvidence.vetoes(evidence, current, wholeUnit));
	}

	@Test
	void doesNotVetoMatchingCoordinatesInADifferentDimensionWhenEvidenceMatches() {
		var evidence = ModStateVetoEvidence.classify(current, List.of(LOCAL), Map.of());
		var otherDimension = new TransferUnit(NETHER, Set.of(PINNED));

		assertFalse(ModStateVetoEvidence.vetoes(evidence, current, otherDimension));
	}

	@Test
	void vetoesAnyCandidateWhenCurrentClassificationDeclines() {
		var unknown = new RequiredMod(MOD, Map.of());
		var evidence = ModStateVetoEvidence.classify(current, List.of(unknown), SUPPORTED);

		assertTrue(ModStateVetoEvidence.vetoes(evidence, current, CANDIDATE));
	}

	private static Scope scope(SyncIdentity identity, int value, Applicability applicability) {
		return new Scope(identity, revision(value), applicability);
	}

	private static byte[] revision(int value) {
		byte[] revision = new byte[SyncPackets.HASH_BYTES];
		revision[0] = (byte) value;
		return revision;
	}
}
