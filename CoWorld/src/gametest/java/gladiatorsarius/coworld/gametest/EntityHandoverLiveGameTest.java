package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Leash;
import gladiatorsarius.coworld.server.entity.EntityGroupInstalls;
import gladiatorsarius.coworld.server.entity.EntityTickGate;
import gladiatorsarius.coworld.server.entity.ServerEntityTopology;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EntitySpawnReason;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Entity handover against a live level: the group a real leash and a real riding link produce, and the tick gate that
 * keeps a group out of the tick while its transfer is in flight.
 *
 * <p>{@code docs/entity-handover.md} is the contract. The entities are the test's, the links are the level's own, and
 * the gate is the production {@link EntityTickGate} the mixin consults, so a case fails if either the membership read
 * or the hold is wrong. Every case runs inside the end-of-tick event, where the level is not handling a tick.
 */
public final class EntityHandoverLiveGameTest {
	@GameTest(maxTicks = 200)
	public void aLeashedMemberTravelsWithItsGroup(GameTestHelper helper) {
		var origin = helper.absolutePos(new BlockPos(2, 2, 2));
		var result = new AtomicReference<String>();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (result.get() != null) return;
			try {
				var level = helper.getLevel();
				var boat = EntityTypes.OAK_BOAT.create(level, EntitySpawnReason.STRUCTURE);
				var rider = EntityTypes.ARMOR_STAND.create(level, EntitySpawnReason.STRUCTURE);
				var cow = EntityTypes.COW.create(level, EntitySpawnReason.STRUCTURE);
				if (boat == null || rider == null || cow == null) {
					result.set("could not create the group");
					return;
				}
				boat.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
				rider.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
				cow.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
				if (!level.addFreshEntity(boat) || !level.addFreshEntity(rider) || !level.addFreshEntity(cow)) {
					result.set("the level refused the group");
					return;
				}
				if (!rider.startRiding(boat)) {
					result.set("the rider refused the boat");
					return;
				}
				cow.setLeashedTo(boat, true);
				var topology = ServerEntityTopology.of(level, List.of(cow));
				if (topology == null) {
					result.set("the leashed group could not be resolved");
					return;
				}
				var group = topology.groups().get(boat.getUUID());
				if (group == null) {
					result.set("no group is led by the boat: " + topology.groups().keySet());
					return;
				}
				if (!group.members().equals(Set.of(boat.getUUID(), rider.getUUID(), cow.getUUID()))) {
					result.set("the group is not all three members: " + group.members());
					return;
				}
				if (!topology.leashes().contains(new Leash(cow.getUUID(), boat.getUUID()))) {
					result.set("the leash link is not in the topology: " + topology.leashes());
					return;
				}
				result.set("ok");
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
		});

		helper.succeedWhen(() -> helper.assertTrue("ok".equals(result.get()),
			"a leashed member must travel with the group its holder belongs to: " + result.get()));
	}

	@GameTest(maxTicks = 400)
	public void aHeldMemberDoesNotTickUntilItIsReleased(GameTestHelper helper) {
		var origin = helper.absolutePos(new BlockPos(2, 2, 2));
		var result = new AtomicReference<String>();
		var phase = new AtomicInteger();
		var boatId = new AtomicReference<UUID>();
		var held = new AtomicReference<EntityGroupInstalls.GroupKey>();
		var heldAt = new AtomicLong();
		var before = new AtomicInteger();
		var released = new AtomicInteger();
		var holds = new EntityGroupInstalls();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (result.get() != null) return;
			try {
				var level = helper.getLevel();
				switch (phase.getAndIncrement()) {
					case 0 -> {
						var boat = EntityTypes.OAK_BOAT.create(level, EntitySpawnReason.STRUCTURE);
						if (boat == null) {
							result.set("could not create the member");
							return;
						}
						boat.setPos(origin.getX() + 0.5, origin.getY() + 2, origin.getZ() + 0.5);
						if (!level.addFreshEntity(boat)) {
							result.set("the level refused the member");
							return;
						}
						var key = new EntityGroupInstalls.GroupKey(level.dimension().identifier(), boat.getUUID());
						heldAt.set(server.getTickCount());
						holds.expect(key, 1, heldAt.get(), Set.of(boat.getUUID()));
						EntityTickGate.install(holds);
						boatId.set(boat.getUUID());
						held.set(key);
						before.set(boat.tickCount);
					}
					case 6 -> {
						var boat = level.getEntity(boatId.get());
						if (boat == null) {
							EntityTickGate.clear();
							result.set("the member is gone");
							return;
						}
						if (boat.tickCount != before.get()) {
							EntityTickGate.clear();
							result.set("a held member ticked: " + before.get() + " -> " + boat.tickCount);
							return;
						}
						holds.release(held.get(), 1, heldAt.get());
						EntityTickGate.clear();
						released.set(boat.tickCount);
					}
					case 12 -> {
						var boat = level.getEntity(boatId.get());
						result.set(boat != null && boat.tickCount > released.get() ? "ok"
							: "a released member did not tick again");
					}
					default -> {
					}
				}
			} catch (RuntimeException failed) {
				EntityTickGate.clear();
				result.set("failed: " + failed);
			}
		});

		helper.succeedWhen(() -> helper.assertTrue("ok".equals(result.get()),
			"a member of a group mid-transfer must not tick, and must tick again once released: " + result.get()));
	}
}
