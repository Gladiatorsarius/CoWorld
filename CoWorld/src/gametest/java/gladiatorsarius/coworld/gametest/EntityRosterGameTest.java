package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Riding;
import gladiatorsarius.coworld.server.entity.ServerEntityRoster;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * The entity roster of a live level: the real group rules' input, read from entities that really exist.
 *
 * <p>A unit test can hand {@code EntityGroupMath} a map it made up; only a running level can say whether the roster
 * reads a real vehicle, its real passenger, and each entity's own position out of the world. This spawns a boat and a
 * rider, makes the rider board, and asks the roster what it saw.
 */
public final class EntityRosterGameTest {
	@GameTest(maxTicks = 200)
	public void theRosterReadsARealRidingGroupAndItsPositions(GameTestHelper helper) {
		var origin = helper.absolutePos(new BlockPos(2, 1, 2));
		var result = new AtomicReference<String>();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (result.get() != null) return;
			try {
				var level = helper.getLevel();
				var boat = EntityTypes.OAK_BOAT.create(level, EntitySpawnReason.STRUCTURE);
				var rider = EntityTypes.ARMOR_STAND.create(level, EntitySpawnReason.STRUCTURE);
				if (boat == null || rider == null) {
					result.set("could not create the group");
					return;
				}
				boat.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
				rider.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
				if (!level.addFreshEntity(boat) || !level.addFreshEntity(rider)) {
					result.set("level refused the group");
					return;
				}
				if (!rider.startRiding(boat)) {
					result.set("the rider refused the boat");
					return;
				}
				var roster = ServerEntityRoster.of(level);
				var boatPosition = roster.nonPlayers().get(boat.getUUID());
				if (boatPosition == null) {
					result.set("the boat is not in the roster's non-players");
					return;
				}
				if (Math.abs(boatPosition.x() - boat.getX()) > 1.0e-6 || Math.abs(boatPosition.z() - boat.getZ()) > 1.0e-6) {
					result.set("the roster's position is not the boat's: " + boatPosition);
					return;
				}
				var riding = new Riding(boat.getUUID(), List.of(rider.getUUID()));
				if (!roster.riding().contains(riding)) {
					result.set("the roster does not link the boat to its rider: " + roster.riding());
					return;
				}
				result.set("read");
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
		});

		helper.runAfterDelay(4, () -> {
			helper.assertTrue("read".equals(result.get()),
				"the live entity roster did not read the group: " + result.get());
			helper.succeed();
		});
	}
}
