package gladiatorsarius.coworld.server.sync;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.sync.ModStateClassifier.Classified;
import gladiatorsarius.coworld.server.sync.ModStateClassifier.Declined;
import gladiatorsarius.coworld.server.sync.ModStateClassifier.Policy;
import gladiatorsarius.coworld.server.sync.ModStateClassifier.Revision;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModStateTransferVetoTest {
	private static final Identifier OVERWORLD = Identifier.withDefaultNamespace("overworld");
	private static final Identifier NETHER = Identifier.withDefaultNamespace("the_nether");
	private static final Revision MOD = new Revision("example", "a".repeat(64));
	private static final TransferUnit PIN = new TransferUnit(OVERWORLD, Set.of(new ChunkPos(3, 4)));

	@Test
	void vetoesAnyCandidateAfterAGlobalDecline() {
		var decision = new Declined(MOD, Optional.of("global state"));
		var candidate = new TransferUnit(NETHER, Set.of(new ChunkPos(20, 30)));

		assertTrue(ModStateTransferVeto.vetoes(decision, candidate));
	}

	@Test
	void vetoesAfterADeclineWithoutABehaviorInventory() {
		var decision = new Declined(MOD, Optional.empty());

		assertTrue(ModStateTransferVeto.vetoes(decision, PIN));
	}

	@Test
	void vetoesAnExactPin() {
		var decision = new Classified(Set.of(PIN), Map.of());

		assertTrue(ModStateTransferVeto.vetoes(decision, PIN));
	}

	@Test
	void vetoesAWholeTopologyExpandedCandidateWithOnePinnedMember() {
		var decision = new Classified(Set.of(PIN), Map.of());
		var candidate = new TransferUnit(OVERWORLD, Set.of(new ChunkPos(3, 4), new ChunkPos(4, 4)));

		assertTrue(ModStateTransferVeto.vetoes(decision, candidate));
	}

	@Test
	void vetoesAPartialOverlapBetweenMultiChunkUnits() {
		var pin = new TransferUnit(OVERWORLD, Set.of(new ChunkPos(2, 4), new ChunkPos(3, 4)));
		var decision = new Classified(Set.of(pin), Map.of());
		var candidate = new TransferUnit(OVERWORLD, Set.of(new ChunkPos(3, 4), new ChunkPos(4, 4)));

		assertTrue(ModStateTransferVeto.vetoes(decision, candidate));
	}

	@Test
	void doesNotVetoDisjointChunksInTheSameDimension() {
		var decision = new Classified(Set.of(PIN), Map.of());
		var candidate = new TransferUnit(OVERWORLD, Set.of(new ChunkPos(4, 4)));

		assertFalse(ModStateTransferVeto.vetoes(decision, candidate));
	}

	@Test
	void doesNotVetoMatchingCoordinatesInAnotherDimension() {
		var decision = new Classified(Set.of(PIN), Map.of());
		var candidate = new TransferUnit(NETHER, PIN.chunks());

		assertFalse(ModStateTransferVeto.vetoes(decision, candidate));
	}

	@Test
	void doesNotVetoWhenTheClassificationHasNoPins() {
		var decision = new Classified(Set.of(), Map.of(MOD, Map.of("audit", Policy.HOST_ONLY_SERVICE)));

		assertFalse(ModStateTransferVeto.vetoes(decision, PIN));
	}
}
