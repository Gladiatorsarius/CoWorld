package gladiatorsarius.coworld.server.entity;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServerEntityRosterClassificationTest {
	private record Fake(UUID uuid, boolean player, boolean removed, double x, double z, List<UUID> passengers,
			UUID leashHolder) implements ServerEntityRoster.View {
	}

	private static Fake nonPlayer(UUID uuid, double x, double z) {
		return new Fake(uuid, false, false, x, z, List.of(), null);
	}

	@Test
	void playersAreClassifiedApartFromTheEntitiesThatCarryPositions() {
		var player = UUID.randomUUID();
		var horse = UUID.randomUUID();
		var roster = ServerEntityRoster.of(List.of(player),
			List.of(new Fake(player, true, false, 0.0, 0.0, List.of(), null), nonPlayer(horse, 16.0, 32.0)));

		assertEquals(java.util.Set.of(player), roster.players(), "the player was not classified as a player");
		assertEquals(java.util.Set.of(horse), roster.nonPlayers().keySet(),
			"the non-player set is not exactly the entities that are not players");
		assertEquals(16.0, roster.nonPlayers().get(horse).x());
		assertEquals(32.0, roster.nonPlayers().get(horse).z());
	}

	@Test
	void aRemovedEntityIsInNeitherSetAndCarriesNoLink() {
		var gone = UUID.randomUUID();
		var kept = UUID.randomUUID();
		var roster = ServerEntityRoster.of(List.of(),
			List.of(new Fake(gone, false, true, 0.0, 0.0, List.of(kept), kept), nonPlayer(kept, 1.0, 1.0)));

		assertTrue(roster.nonPlayers().keySet().equals(java.util.Set.of(kept)), "a removed entity was kept");
		assertTrue(roster.riding().isEmpty(), "a removed entity's passengers were recorded");
		assertTrue(roster.leashes().isEmpty(), "a removed entity's leash was recorded");
	}

	@Test
	void aRidingLinkKeepsOnlyThePassengersThisLevelHoldsAndDropsALinkWithNone() {
		var horse = UUID.randomUUID();
		var held = UUID.randomUUID();
		var elsewhere = UUID.randomUUID();
		var lone = UUID.randomUUID();
		var rider = UUID.randomUUID();
		var roster = ServerEntityRoster.of(List.of(rider),
			List.of(new Fake(horse, false, false, 0.0, 0.0, List.of(held, elsewhere), null),
				new Fake(lone, false, false, 0.0, 0.0, List.of(elsewhere), null),
				nonPlayer(held, 1.0, 1.0)));

		assertEquals(List.of(new gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Riding(horse,
			List.of(held))), roster.riding(),
			"a riding link kept a passenger this level does not hold, or dropped one it does");
	}

	@Test
	void aLeashLinkIsKeptOnlyWhenItsHolderIsHeldAndAPlayerHolderCounts() {
		var wolf = UUID.randomUUID();
		var knot = UUID.randomUUID();
		var player = UUID.randomUUID();
		var away = UUID.randomUUID();
		var lost = UUID.randomUUID();
		var roster = ServerEntityRoster.of(List.of(player),
			List.of(new Fake(wolf, false, false, 0.0, 0.0, List.of(), knot),
				new Fake(lost, false, false, 0.0, 0.0, List.of(), away),
				nonPlayer(knot, 4.0, 4.0)));

		assertEquals(List.of(new gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Leash(wolf, knot)),
			roster.leashes(), "a leash to a fence knot this level holds was dropped, or one to a missing holder kept");

		var toPlayer = ServerEntityRoster.of(List.of(player),
			List.of(new Fake(wolf, false, false, 0.0, 0.0, List.of(), player)));
		assertEquals(List.of(new gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Leash(wolf, player)),
			toPlayer.leashes(), "a leash held by a player of this level was dropped");
	}
}
