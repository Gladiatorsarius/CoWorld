package gladiatorsarius.coworld.server.entity;

import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The tick gate is one slot, and a transfer may only lift the hold it put there itself.
 *
 * <p>Clearing the gate whenever a transfer finished left every other hold lifted, which is what let a held member tick
 * while its group was still on its way. These cases pin the difference between releasing a gate and clearing the slot.
 */
class EntityTickGateTest {
	private static final Identifier OVERWORLD = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final UUID MEMBER = new UUID(0L, 0x21L);

	@AfterEach
	void disarm() {
		EntityTickGate.clear();
	}

	@Test
	void aGateArmedByOneTransferSurvivesAnothersRelease() {
		EntityTickGate.install(holding(MEMBER));

		EntityTickGate.release(new EntityGroupInstalls());

		assertTrue(EntityTickGate.blocks(MEMBER), "another transfer's release must leave this hold in place");
	}

	@Test
	void releasingTheArmedGateLiftsTheHold() {
		var mine = holding(MEMBER);
		EntityTickGate.install(mine);
		assertTrue(EntityTickGate.blocks(MEMBER), "an armed gate holds its member");

		EntityTickGate.release(mine);

		assertFalse(EntityTickGate.blocks(MEMBER), "releasing the armed gate lets its member tick again");
	}

	@Test
	void clearingDisarmsWhateverIsArmed() {
		EntityTickGate.install(holding(MEMBER));

		EntityTickGate.clear();

		assertFalse(EntityTickGate.blocks(MEMBER), "a stopped server holds nothing");
	}

	private static EntityGroupInstalls holding(UUID member) {
		var holds = new EntityGroupInstalls();
		holds.expect(new EntityGroupInstalls.GroupKey(OVERWORLD, member), 1, 7, Set.of(member));
		return holds;
	}
}
