package gladiatorsarius.coworld.server.sync;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.sync.ModStateClassifier.Classified;
import gladiatorsarius.coworld.server.sync.ModStateClassifier.Declined;
import gladiatorsarius.coworld.server.sync.ModStateClassifier.Policy;
import gladiatorsarius.coworld.server.sync.ModStateClassifier.RequiredMod;
import gladiatorsarius.coworld.server.sync.ModStateClassifier.Revision;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ModStateClassifierTest {
	private static final Revision SELECTED = new Revision("example", "a".repeat(64));
	private static final Revision OTHER = new Revision("other", "b".repeat(64));
	private static final TransferUnit UNIT = new TransferUnit(Identifier.withDefaultNamespace("overworld"),
		Set.of(new ChunkPos(3, 4), new ChunkPos(4, 4)));
	private static final TransferUnit ELSEWHERE = new TransferUnit(Identifier.withDefaultNamespace("the_nether"),
		Set.of(new ChunkPos(3, 4)));

	@Test
	void keepsDistinctPoliciesForRequiredBehaviorsOfTheSameMod() {
		var required = new RequiredMod(SELECTED, Map.of("machine", Set.of(UNIT), "index", Set.of(),
			"partition", Set.of(), "audit", Set.of()));
		var policy = Map.of("machine", Policy.TRANSFERABLE_SIMULATION,
			"index", Policy.AUTHORITATIVE_ORDERED_INPUTS_RESULTS, "partition", Policy.AUTHORITATIVE_PARTITION_TRANSFER,
			"audit", Policy.HOST_ONLY_SERVICE);

		var result = ModStateClassifier.classify(List.of(required), Map.of(SELECTED, policy));

		assertEquals(new Classified(Set.of(), Map.of(SELECTED, policy)), result);
	}

	@Test
	void pinsOnlyUnitsAffectedByAnUnclassifiedBehavior() {
		var required = new RequiredMod(SELECTED, Map.of("machine", Set.of(UNIT), "crop", Set.of(ELSEWHERE)));
		var policy = Map.of("crop", Policy.TRANSFERABLE_SIMULATION);

		var result = ModStateClassifier.classify(List.of(required), Map.of(SELECTED, policy));

		assertEquals(new Classified(Set.of(UNIT), Map.of(SELECTED, policy)), result);
	}

	@Test
	void pinsEveryLocalizedUnitForAnExplicitlyUnsupportedBehavior() {
		var required = new RequiredMod(SELECTED, Map.of("machine", Set.of(UNIT, ELSEWHERE)));

		var result = ModStateClassifier.classify(List.of(required), Map.of(SELECTED,
			Map.of("machine", Policy.UNSUPPORTED)));

		assertEquals(new Classified(Set.of(UNIT, ELSEWHERE), Map.of()), result);
	}

	@Test
	void ignoresDeclarationForDifferentBytesUnderTheSameModId() {
		var required = new RequiredMod(SELECTED, Map.of("machine", Set.of(UNIT)));
		var stale = new Revision(SELECTED.modId(), "c".repeat(64));

		var result = ModStateClassifier.classify(List.of(required), Map.of(stale,
			Map.of("machine", Policy.TRANSFERABLE_SIMULATION)));

		assertEquals(new Classified(Set.of(UNIT), Map.of()), result);
	}

	@Test
	void ignoresDeclarationForDifferentModIdEvenWithTheSameBytes() {
		var required = new RequiredMod(SELECTED, Map.of("machine", Set.of(UNIT)));
		var sibling = new Revision("sibling", SELECTED.contentSha256());

		var result = ModStateClassifier.classify(List.of(required), Map.of(sibling,
			Map.of("machine", Policy.TRANSFERABLE_SIMULATION)));

		assertEquals(new Classified(Set.of(UNIT), Map.of()), result);
	}

	@Test
	void declinesWhenAnUnknownBehaviorCannotBeLocalized() {
		var local = new RequiredMod(SELECTED, Map.of("machine", Set.of(UNIT)));
		var world = new RequiredMod(OTHER, Map.of("state", Set.of()));

		var result = ModStateClassifier.classify(List.of(local, world), Map.of());

		assertEquals(new Declined(OTHER, Optional.of("state")), result);
	}

	@Test
	void anEmptyDeclarationDoesNotCertifyAnUnlocalizedRequiredBehavior() {
		var world = new RequiredMod(SELECTED, Map.of("state", Set.of()));

		var result = ModStateClassifier.classify(List.of(world), Map.of(SELECTED, Map.of()));

		assertEquals(new Declined(SELECTED, Optional.of("state")), result);
	}

	@Test
	void ignoresPoliciesForBehaviorsNotInTheRequiredInventory() {
		var required = new RequiredMod(SELECTED, Map.of("machine", Set.of(UNIT)));

		var result = ModStateClassifier.classify(List.of(required), Map.of(SELECTED,
			Map.of("machine", Policy.TRANSFERABLE_SIMULATION, "unrelated", Policy.HOST_ONLY_SERVICE)));

		assertEquals(new Classified(Set.of(), Map.of(SELECTED, Map.of("machine", Policy.TRANSFERABLE_SIMULATION))), result);
	}

	@Test
	void rejectsAmbiguousSelectedRevisionsForOneModId() {
		var first = new RequiredMod(SELECTED, Map.of("machine", Set.of(UNIT)));
		var second = new RequiredMod(new Revision(SELECTED.modId(), "c".repeat(64)),
			Map.of("machine", Set.of(UNIT)));

		assertThrows(IllegalArgumentException.class, () ->
			ModStateClassifier.classify(List.of(first, second), Map.of()));
	}

	@Test
	void declinesWhenTheRequiredModHasNoGroundedInventory() {
		var required = new RequiredMod(SELECTED, Map.of());

		var result = ModStateClassifier.classify(List.of(required), Map.of(SELECTED,
			Map.of("machine", Policy.TRANSFERABLE_SIMULATION)));

		assertEquals(new Declined(SELECTED, Optional.empty()), result);
	}

	@Test
	void rejectsANameOrVersionInPlaceOfTheContentDigest() {
		assertThrows(IllegalArgumentException.class, () -> new Revision("example", "example-1.0.jar"));
	}
}
