package gladiatorsarius.coworld.server.entity;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The order a group restore works in, and the undo it owes when a step fails. Both are about what a restore does, not
 * about the level it does it in, so they are proved over the seam instead of in a game.
 */
class ServerEntityGroupSlotsRestoreTest {
	private static final UUID VEHICLE = new UUID(0L, 0x11);
	private static final UUID RIDER = new UUID(0L, 0x22);

	private static Map<UUID, byte[]> states() {
		var states = new LinkedHashMap<UUID, byte[]>();
		states.put(VEHICLE, new byte[] {1});
		states.put(RIDER, new byte[] {2});
		return states;
	}

	/** Every step the restore takes, in the order it takes them, with a way to refuse one of them. */
	private static final class Steps implements ServerEntityGroupSlots.RestoreSteps {
		private final List<String> took = new ArrayList<>();
		private final List<UUID> discarded = new ArrayList<>();
		private UUID refuseRestore;
		private UUID refuseLink;

		@Override
		public boolean restore(UUID member, byte[] state) {
			took.add("restore " + member);
			return !member.equals(refuseRestore);
		}

		@Override
		public boolean link(UUID passenger, UUID vehicle) {
			took.add("link " + passenger + " to " + vehicle);
			return !passenger.equals(refuseLink);
		}

		@Override
		public void discard(UUID member) {
			discarded.add(member);
		}
	}

	@Test
	void everyMemberIsRestoredBeforeAnyLinkIsAttached() {
		var steps = new Steps();
		var links = new LinkedHashMap<UUID, UUID>();
		links.put(RIDER, VEHICLE);

		ServerEntityGroupSlots.restoreEvery(states(), links, steps);

		assertEquals(List.of("restore " + VEHICLE, "restore " + RIDER, "link " + RIDER + " to " + VEHICLE),
			steps.took, "a link attached before its vehicle is in the level does not stay attached");
		assertTrue(steps.discarded.isEmpty());
	}

	@Test
	void aMemberTheLevelRefusesLeavesNoHalfGroupBehind() {
		var steps = new Steps();
		steps.refuseRestore = RIDER;

		var failure = assertThrows(IllegalStateException.class,
			() -> ServerEntityGroupSlots.restoreEvery(states(), Map.of(), steps));

		assertTrue(failure.getMessage().contains(RIDER.toString()));
		assertEquals(List.of(VEHICLE), steps.discarded, "the member that came back is taken out again");
	}

	@Test
	void aLinkThatIsRefusedLeavesNoHalfGroupBehind() {
		var steps = new Steps();
		steps.refuseLink = RIDER;
		var links = new LinkedHashMap<UUID, UUID>();
		links.put(RIDER, VEHICLE);

		assertThrows(IllegalStateException.class, () -> ServerEntityGroupSlots.restoreEvery(states(), links, steps));

		assertEquals(List.of(RIDER, VEHICLE), steps.discarded, "both members leave, newest first");
	}

	@Test
	void aLinkWithNeitherEndRestoredIsDroppedRatherThanRefused() {
		var steps = new Steps();
		var links = new LinkedHashMap<UUID, UUID>();
		links.put(new UUID(0L, 0x33), new UUID(0L, 0x44));

		ServerEntityGroupSlots.restoreEvery(states(), links, steps);

		assertEquals(List.of("restore " + VEHICLE, "restore " + RIDER), steps.took);
		assertTrue(steps.discarded.isEmpty());
	}
}
