package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.gametest.support.TickProbe;

import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Group;
import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Riding;
import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.EntityStateBytes;
import gladiatorsarius.coworld.server.entity.EntityGroupInstall;
import gladiatorsarius.coworld.server.entity.EntityGroupStateProducer;
import gladiatorsarius.coworld.server.entity.ServerEntityGroupSlots;
import gladiatorsarius.coworld.server.entity.ServerEntityStates;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.ChunkPos;

import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

/**
 * A riding group read out of a live level and installed back into it.
 *
 * <p>A unit test cannot reach this: the read side asks the level for an entity, and the write side creates entities in
 * it, which only happens on the server thread. Every case runs inside the end-of-tick event, where the level is not
 * handling a tick.
 */
public final class EntityGroupStateGameTest {
	/** The install verdict bound the tests wait on. */
	private static final int VERDICT_TICKS = 200;

	private static final CanonicalReader.Limits LIMITS = new CanonicalReader.Limits(16 * 1024 * 1024, 32, 4_000_000);

	@GameTest(maxTicks = VERDICT_TICKS)
	public void aBoatAndItsRiderTravelAsOneGroup(GameTestHelper helper) {
		var origin = helper.absolutePos(new BlockPos(2, 1, 2));
		var result = new AtomicReference<String>();
		var probe = TickProbe.open(VERDICT_TICKS, server -> {
			if (result.get() != null) return true;
			try {
				var level = helper.getLevel();
				var boat = EntityTypes.OAK_BOAT.create(level, EntitySpawnReason.STRUCTURE);
				var rider = EntityTypes.ARMOR_STAND.create(level, EntitySpawnReason.STRUCTURE);
				if (boat == null || rider == null) {
					result.set("could not create the group");
					return true;
				}
				boat.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
				rider.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
				if (!level.addFreshEntity(boat) || !level.addFreshEntity(rider)) {
					result.set("level refused the group");
					return true;
				}
				if (!rider.startRiding(boat)) {
					result.set("the rider refused the boat");
					return true;
				}
				var boatId = boat.getUUID();
				var riderId = rider.getUUID();
				var states = new ServerEntityStates(level);
				var group = new Group(boatId, new ChunkPos(origin.getX() >> 4, origin.getZ() >> 4),
					Set.of(boatId, riderId));
				var produced = EntityGroupStateProducer.produce(group, List.of(new Riding(boatId, List.of(riderId))),
					List.of(), states).orElseThrow(() -> new IllegalStateException("the group could not be read"));
				if (!produced.members().getFirst().uuid().equals(boatId)) {
					result.set("the boat is not first in the payload");
					return true;
				}
				var boatData = EntityStateBytes.decode(produced.members().getFirst().data(), LIMITS);
				if (!boatData.getStringOr("id", "").equals("minecraft:oak_boat")) {
					result.set("the boat's state does not name a boat: " + boatData.getStringOr("id", ""));
					return true;
				}
				if (!gladiatorsarius.coworld.common.hash.EntityRestoreCore.passengersOf(boatData).contains(riderId)) {
					result.set("the boat's state does not name its rider: fields=" + boatData.keySet());
					return true;
				}
				// The group is the authority: the originals leave before the payload's members arrive.
				var slots = new ServerEntityGroupSlots(level, LIMITS);
				slots.remove(riderId);
				slots.remove(boatId);
				var outcome = EntityGroupInstall.install(slots, produced.members(), Set.of());
				if (outcome != EntityGroupInstall.Outcome.INSTALLED) {
					result.set("install refused: " + outcome);
					return true;
				}
				var backBoat = level.getEntity(boatId);
				var backRider = level.getEntity(riderId);
				if (backBoat == null || backRider == null) {
					result.set("a member did not come back: " + (backBoat == null) + "/" + (backRider == null));
					return true;
				}
				Entity vehicle = backRider.getVehicle();
				if (vehicle == null || !vehicle.getUUID().equals(boatId)) {
					result.set("the rider came back detached: vehicle=" + vehicle
						+ " riding=" + backRider.isPassenger() + " boatPassengers=" + backBoat.getPassengers().size());
					return true;
				}
				result.set("installed");
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
			return true;
		});

		helper.succeedWhen(() -> {
			probe.assertNoFailure(helper);
			helper.assertTrue("installed".equals(result.get()),
				"the group did not travel: " + result.get());
		});
	}

	@GameTest(maxTicks = VERDICT_TICKS)
	public void aMemberTheLevelNoLongerHoldsIsNotRead(GameTestHelper helper) {
		var origin = helper.absolutePos(new BlockPos(6, 1, 6));
		var result = new AtomicReference<String>();
		var probe = TickProbe.open(VERDICT_TICKS, server -> {
			if (result.get() != null) return true;
			try {
				var level = helper.getLevel();
				var stand = EntityTypes.ARMOR_STAND.create(level, EntitySpawnReason.STRUCTURE);
				if (stand == null) {
					result.set("could not create the member");
					return true;
				}
				stand.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
				if (!level.addFreshEntity(stand)) {
					result.set("level refused the member");
					return true;
				}
				var id = stand.getUUID();
				stand.discard();
				var group = new Group(id, new ChunkPos(origin.getX() >> 4, origin.getZ() >> 4), Set.of(id));
				var produced = EntityGroupStateProducer.produce(group, List.of(), List.of(),
					new ServerEntityStates(level));
				result.set(produced.isEmpty() ? "refused" : "read a member that is gone");
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
			return true;
		});

		helper.succeedWhen(() -> {
			probe.assertNoFailure(helper);
			helper.assertTrue("refused".equals(result.get()),
				"a missing member was not refused: " + result.get());
		});
	}
}
