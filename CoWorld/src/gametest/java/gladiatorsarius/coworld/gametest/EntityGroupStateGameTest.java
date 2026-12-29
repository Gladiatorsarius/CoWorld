package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Group;
import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Riding;
import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.EntityStateBytes;
import gladiatorsarius.coworld.common.protocol.GroupPackets;
import gladiatorsarius.coworld.server.subserver.SubServerAgent;
import gladiatorsarius.coworld.server.subserver.SubServerGroupInstall;
import gladiatorsarius.coworld.server.entity.EntityGroupInstall;
import gladiatorsarius.coworld.server.entity.EntityGroupStateProducer;
import gladiatorsarius.coworld.server.entity.ServerEntityGroupSlots;
import gladiatorsarius.coworld.server.entity.ServerEntityStates;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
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
	/**
	 * The non-player entities the level itself holds in this chunk. The install no longer asks for this - a group
	 * replaces only the members it carries - so the test asks the level directly, which is the view an install must
	 * leave alone.
	 */
	private static Set<java.util.UUID> chunkResidents(net.minecraft.server.level.ServerLevel level, ChunkPos chunk) {
		var residents = new java.util.HashSet<java.util.UUID>();
		var box = new net.minecraft.world.phys.AABB(chunk.getMinBlockX(), level.getMinY(), chunk.getMinBlockZ(),
			chunk.getMaxBlockX() + 1.0, level.getMaxY() + 1.0, chunk.getMaxBlockZ() + 1.0);
		for (var entity : level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(Entity.class), box,
				entity -> entity.chunkPosition().equals(chunk))) {
			if (entity instanceof net.minecraft.server.level.ServerPlayer) continue;
			residents.add(entity.getUUID());
		}
		return residents;
	}

	private static final CanonicalReader.Limits LIMITS = new CanonicalReader.Limits(16 * 1024 * 1024, 32, 4_000_000);

	@GameTest(maxTicks = 200)
	public void aBoatAndItsRiderTravelAsOneGroup(GameTestHelper helper) {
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
				var boatId = boat.getUUID();
				var riderId = rider.getUUID();
				var states = new ServerEntityStates(level);
				var group = new Group(boatId, new ChunkPos(origin.getX() >> 4, origin.getZ() >> 4),
					Set.of(boatId, riderId));
				var produced = EntityGroupStateProducer.produce(group, List.of(new Riding(boatId, List.of(riderId))),
					List.of(), states).orElseThrow(() -> new IllegalStateException("the group could not be read"));
				if (!produced.members().getFirst().uuid().equals(boatId)) {
					result.set("the boat is not first in the payload");
					return;
				}
				var boatData = EntityStateBytes.decode(produced.members().getFirst().data(), LIMITS);
				if (!boatData.getStringOr("id", "").equals("minecraft:oak_boat")) {
					result.set("the boat's state does not name a boat: " + boatData.getStringOr("id", ""));
					return;
				}
				if (!gladiatorsarius.coworld.common.hash.EntityRestoreCore.passengersOf(boatData).contains(riderId)) {
					result.set("the boat's state does not name its rider: fields=" + boatData.keySet());
					return;
				}
				// The group is the authority: the originals leave before the payload's members arrive.
				var slots = new ServerEntityGroupSlots(level, LIMITS);
				slots.remove(riderId);
				slots.remove(boatId);
				var outcome = EntityGroupInstall.install(slots, produced.members(), Set.of());
				if (outcome != EntityGroupInstall.Outcome.INSTALLED) {
					result.set("install refused: " + outcome);
					return;
				}
				var backBoat = level.getEntity(boatId);
				var backRider = level.getEntity(riderId);
				if (backBoat == null || backRider == null) {
					result.set("a member did not come back: " + (backBoat == null) + "/" + (backRider == null));
					return;
				}
				Entity vehicle = backRider.getVehicle();
				if (vehicle == null || !vehicle.getUUID().equals(boatId)) {
					result.set("the rider came back detached: vehicle=" + vehicle
						+ " riding=" + backRider.isPassenger() + " boatPassengers=" + backBoat.getPassengers().size());
					return;
				}
				result.set("installed");
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
		});

		helper.succeedWhen(() -> helper.assertTrue("installed".equals(result.get()),
			"the group did not travel: " + result.get()));
	}

	@GameTest(maxTicks = 200)
	public void aMemberTheLevelNoLongerHoldsIsNotRead(GameTestHelper helper) {
		var origin = helper.absolutePos(new BlockPos(6, 1, 6));
		var result = new AtomicReference<String>();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (result.get() != null) return;
			try {
				var level = helper.getLevel();
				var stand = EntityTypes.ARMOR_STAND.create(level, EntitySpawnReason.STRUCTURE);
				if (stand == null) {
					result.set("could not create the member");
					return;
				}
				stand.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
				if (!level.addFreshEntity(stand)) {
					result.set("level refused the member");
					return;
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
		});

		helper.succeedWhen(() -> helper.assertTrue("refused".equals(result.get()),
			"a missing member was not refused: " + result.get()));
	}

	@GameTest(maxTicks = 200)
	public void aRelayedGroupInstallsAtTheTailThroughTheIntake(GameTestHelper helper) {
		var origin = helper.absolutePos(new BlockPos(10, 1, 10));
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
				if (!level.addFreshEntity(boat) || !level.addFreshEntity(rider) || !rider.startRiding(boat)) {
					result.set("level refused the group");
					return;
				}
				var boatId = boat.getUUID();
				var riderId = rider.getUUID();
				var chunk = new ChunkPos(origin.getX() >> 4, origin.getZ() >> 4);
				var produced = EntityGroupStateProducer.produce(
					new Group(boatId, chunk, Set.of(boatId, riderId)),
					List.of(new Riding(boatId, List.of(riderId))), List.of(), new ServerEntityStates(level))
					.orElseThrow(() -> new IllegalStateException("the group could not be read"));
				// The group is the authority: the originals leave before the relayed payload is installed.
				var slots = new ServerEntityGroupSlots(level, LIMITS);
				slots.remove(riderId);
				slots.remove(boatId);
				var payload = new GroupPackets.EntityGroupState(1L, level.dimension().identifier(), boatId, chunk, 0L,
					100L, produced.members());
				var intake = new SubServerGroupInstall(4);
				if (!intake.accept(payload)) {
					result.set("the intake refused a group with room");
					return;
				}
				var outcomes = intake.drainAtTickTail(group -> EntityGroupInstall.install(
						new ServerEntityGroupSlots(level, LIMITS), group.members(), Set.of())
					== EntityGroupInstall.Outcome.INSTALLED
					? SubServerGroupInstall.Outcome.INSTALLED : SubServerGroupInstall.Outcome.FAILED);
				if (outcomes.size() != 1 || outcomes.getFirst() != SubServerGroupInstall.Outcome.INSTALLED) {
					result.set("the intake did not install the group: " + outcomes);
					return;
				}
				var backRider = level.getEntity(riderId);
				var backBoat = level.getEntity(boatId);
				if (backRider == null || backBoat == null) {
					result.set("a member did not come back");
					return;
				}
				var vehicle = backRider.getVehicle();
				if (vehicle == null || !vehicle.getUUID().equals(boatId)) {
					result.set("the rider came back detached");
					return;
				}
				result.set("installed");
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
		});

		helper.succeedWhen(() -> helper.assertTrue("installed".equals(result.get()),
			"the relayed group did not install: " + result.get()));
	}

	@GameTest(maxTicks = 200)
	public void theLevelsOwnViewOfALeadChunkHoldsAnEntityUntilItIsDiscarded(GameTestHelper helper) {
		var origin = helper.absolutePos(new BlockPos(14, 1, 14));
		var result = new AtomicReference<String>();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (result.get() != null) return;
			try {
				var level = helper.getLevel();
				var stand = EntityTypes.ARMOR_STAND.create(level, EntitySpawnReason.STRUCTURE);
				if (stand == null) {
					result.set("could not create the resident");
					return;
				}
				stand.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
				if (!level.addFreshEntity(stand)) {
					result.set("level refused the resident");
					return;
				}
				var resident = stand.getUUID();
				var chunk = new ChunkPos(origin.getX() >> 4, origin.getZ() >> 4);
				if (!chunkResidents(level, chunk).contains(resident)) {
					result.set("the resident of the chunk is not in it");
					return;
				}
				stand.discard();
				result.set(chunkResidents(level, chunk).contains(resident)
					? "a removed entity is still a resident" : "residents");
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
		});

		helper.succeedWhen(() -> helper.assertTrue("residents".equals(result.get()),
			"the resident set is not the chunk's entities: " + result.get()));
	}
}
