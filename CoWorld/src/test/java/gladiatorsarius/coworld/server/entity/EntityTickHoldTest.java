package gladiatorsarius.coworld.server.entity;

import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EntityTickHoldTest {
	private static final Identifier OVERWORLD = Identifier.parse("minecraft:overworld");
	private static final UUID LEAD = new UUID(0L, 0x11);
	private static final UUID PASSENGER = new UUID(0L, 0x22);

	@AfterEach
	void disarm() {
		EntityTickHold.clear();
	}

	@Test
	void nothingBlocksWhileNothingIsArmed() {
		EntityTickHold.clear();

		assertFalse(EntityTickHold.blocks(LEAD), "an unarmed hold blocked an entity");
		assertNull(EntityTickHold.armed(), "an unarmed hold reports what is armed");
	}

	@Test
	void anArmedHoldBlocksOnlyTheMembersOfAGroupOnItsWay() {
		var installs = new EntityGroupInstalls();
		installs.expect(new EntityGroupInstalls.GroupKey(OVERWORLD, LEAD), 4L, 100L, Set.of(LEAD, PASSENGER));
		EntityTickHold.arm(installs);

		assertTrue(EntityTickHold.blocks(LEAD), "a member of a group on its way was allowed to tick");
		assertTrue(EntityTickHold.blocks(PASSENGER), "a passenger of a group on its way was allowed to tick");
		assertFalse(EntityTickHold.blocks(new UUID(0L, 0x33)), "an entity no group holds was blocked");
		assertEquals(installs, EntityTickHold.armed(), "the armed holds are not the ones that were armed");
	}

	@Test
	void clearingStopsAnsweringFromTheHoldsItHad() {
		var installs = new EntityGroupInstalls();
		installs.expect(new EntityGroupInstalls.GroupKey(OVERWORLD, LEAD), 4L, 100L, Set.of(LEAD));
		EntityTickHold.arm(installs);

		EntityTickHold.clear();

		assertNull(EntityTickHold.armed(), "a cleared hold still reports what is armed");
		assertFalse(EntityTickHold.blocks(LEAD), "a cleared hold still blocked a member");
	}
}
