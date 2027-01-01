package gladiatorsarius.coworld.server.ownership;

import static gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer.INSTANCE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

import gladiatorsarius.coworld.common.handover.control.SourceHandoverFence;
import gladiatorsarius.coworld.common.handover.control.SourceHandoverFence.Attempt;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Offer;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

class StopAttemptBindingTest {
	private static final Identifier OVERWORLD = Identifier.withDefaultNamespace("overworld");
	private static final ChunkPos WEST = new ChunkPos(-1, 4);
	private static final ChunkPos EAST = new ChunkPos(0, 4);
	private static final TransferUnit UNIT = new TransferUnit(OVERWORLD, Set.of(WEST, EAST));
	private static final SubServer ALICE = new SubServer(new UUID(0, 1));
	private static final long EPOCH = 5;
	private static final Map<ChunkPos, Long> GENERATIONS = Map.of(WEST, 4L, EAST, 7L);
	private static final Offer OFFER = new Offer(3, UNIT, INSTANCE, ALICE, GENERATIONS, 100);

	@Test
	void bindsTheExactOfferIntoATypedAttempt() {
		var binding = StopAttemptBinding.bind(OFFER, EPOCH).orElseThrow();

		assertEquals(OFFER, binding.offer());
		assertEquals(new Attempt(EPOCH, 3, UNIT, GENERATIONS), binding.attempt());
	}

	@Test
	void refusesAMissingOffer() {
		assertTrue(StopAttemptBinding.bind(null, EPOCH).isEmpty());
	}

	@Test
	void refusesAnOfferWithoutAUnit() {
		assertTrue(StopAttemptBinding.bind(new Offer(3, null, INSTANCE, ALICE, GENERATIONS, 100), EPOCH).isEmpty());
	}

	@Test
	void refusesANegativeEpoch() {
		assertTrue(StopAttemptBinding.bind(OFFER, -1).isEmpty());
	}

	@Test
	void refusesANonPositiveOfferId() {
		assertTrue(StopAttemptBinding.bind(new Offer(0, UNIT, INSTANCE, ALICE, GENERATIONS, 100), EPOCH).isEmpty());
	}

	@Test
	void refusesGenerationsThatMissAUnitMember() {
		var offer = new Offer(3, UNIT, INSTANCE, ALICE, Map.of(WEST, 4L), 100);

		assertTrue(StopAttemptBinding.bind(offer, EPOCH).isEmpty());
	}

	@Test
	void refusesGenerationsOutsideTheUnit() {
		var offer = new Offer(3, new TransferUnit(OVERWORLD, Set.of(WEST)), INSTANCE, ALICE, GENERATIONS, 100);

		assertTrue(StopAttemptBinding.bind(offer, EPOCH).isEmpty());
	}

	@Test
	void refusesANegativeGeneration() {
		var offer = new Offer(3, UNIT, INSTANCE, ALICE, Map.of(WEST, 4L, EAST, -1L), 100);

		assertTrue(StopAttemptBinding.bind(offer, EPOCH).isEmpty());
	}

	@Test
	void boundAttemptIsAcceptedByTheSourceFence() {
		var fence = new SourceHandoverFence(2);
		assertTrue(fence.openEpoch(EPOCH));
		var binding = StopAttemptBinding.bind(OFFER, EPOCH).orElseThrow();

		assertTrue(fence.register(binding.attempt()));
	}

	@Test
	void epochZeroIsARealEpochAndBinds() {
		var binding = StopAttemptBinding.bind(OFFER, 0).orElseThrow();

		assertEquals(new Attempt(0, 3, UNIT, GENERATIONS), binding.attempt());
	}
}
