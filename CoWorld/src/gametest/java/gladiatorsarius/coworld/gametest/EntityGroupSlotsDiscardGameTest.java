package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.server.entity.ServerEntityGroupSlots;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Removing a group from the source level: what leaves, what stays, and what is not reported.
 *
 * <p>{@code docs/entity-handover.md} has the old owner remove its authoritative entity instance once the destination
 * installs the group. The answer has to say what actually left, because only the members that left may have their
 * authority moved: a member the level does not hold at that moment, or one kept because a player is riding it, is still
 * the source's, and settling it on the destination would leave a copy ticking where it stands.
 */
public final class EntityGroupSlotsDiscardGameTest {

	@GameTest(maxTicks = 200)
	public void aGroupTheLevelHoldsLeavesAndIsReported(GameTestHelper helper) {
		run(helper, "a plain group leaves", (level, origin) -> {
			var boat = EntityTypes.OAK_BOAT.create(level, EntitySpawnReason.STRUCTURE);
			var cow = EntityTypes.COW.create(level, EntitySpawnReason.STRUCTURE);
			if (boat == null || cow == null) return "could not create the group";
			boat.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
			cow.setPos(origin.getX() + 1.5, origin.getY(), origin.getZ() + 0.5);
			if (!level.addFreshEntity(boat) || !level.addFreshEntity(cow)) return "the level refused the group";
			var members = Set.of(boat.getUUID(), cow.getUUID());

			var removed = ServerEntityGroupSlots.discard(level, members);

			if (!removed.equals(members)) return "the group did not all leave: " + removed;
			for (var member : members) {
				if (level.getEntity(member) != null) return "a member is still in the level: " + member;
			}
			return "ok";
		});
	}

	@GameTest(maxTicks = 200)
	public void aMountWithAPlayerOnItStays(GameTestHelper helper) {
		run(helper, "a mount with a player stays", (level, origin) -> {
			ServerPlayer player = gladiatorsarius.coworld.server.playerborder.GametestPlayers.unregistered(helper);
			var boat = EntityTypes.OAK_BOAT.create(level, EntitySpawnReason.STRUCTURE);
			if (boat == null) return "could not create the mount";
			boat.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
			if (!level.addFreshEntity(boat)) return "the level refused the mount";
			if (!player.startRiding(boat)) return "the player refused the mount";
			var members = Set.of(boat.getUUID());

			var removed = ServerEntityGroupSlots.discard(level, members);

			if (!removed.isEmpty()) return "the mount left with a player on it: " + removed;
			if (level.getEntity(boat.getUUID()) == null) return "the mount left the level";
			if (!player.isPassenger()) return "the player was thrown off";
			return "ok";
		});
	}

	@GameTest(maxTicks = 200)
	public void aMemberTheLevelDoesNotHoldIsNotReported(GameTestHelper helper) {
		run(helper, "an absent member is not reported", (level, origin) -> {
			var absent = UUID.randomUUID();

			var removed = ServerEntityGroupSlots.discard(level, Set.of(absent));

			return removed.isEmpty() ? "ok" : "an absent member was reported as removed: " + removed;
		});
	}

	/** One case inside the end-of-tick event, where the level is not handling a tick. */
	private static void run(GameTestHelper helper, String what,
			java.util.function.BiFunction<net.minecraft.server.level.ServerLevel, BlockPos, String> caseBody) {
		var origin = helper.absolutePos(new BlockPos(2, 2, 2));
		var result = new AtomicReference<String>();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (result.get() != null) return;
			try {
				result.set(caseBody.apply(helper.getLevel(), origin));
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
		});
		helper.succeedWhen(() -> helper.assertTrue("ok".equals(result.get()), what + ": " + result.get()));
	}
}
