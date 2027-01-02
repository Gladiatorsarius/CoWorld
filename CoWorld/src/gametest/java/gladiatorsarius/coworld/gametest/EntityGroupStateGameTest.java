package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Group;
import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Riding;
import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.CanonicalWriter;
import gladiatorsarius.coworld.common.hash.CanonicalNbt;
import gladiatorsarius.coworld.common.hash.EntityRestoreCore;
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
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

/**
 * A riding group read out of a live level and installed back into it.
 *
 * <p>A unit test cannot reach this: the read side asks the level for an entity, and the write side creates entities in
 * it, which only happens on the server thread. Every case runs inside the end-of-tick event, where the level is not
 * handling a tick.
 */
public final class EntityGroupStateGameTest {
	private static final CanonicalReader.Limits LIMITS = CanonicalReader.SNAPSHOT_LIMITS;

	/**
	 * #102's other half in a live level: an AI reference to a block is a dimension and a block position in the mob's own
	 * state, so it survives the capture and the restore unchanged - the block itself does not travel with the entity.
	 */
	@GameTest(maxTicks = 200)
	public void aMobKeepsItsBlockReferenceAcrossACaptureAndRestore(GameTestHelper helper) {
		var origin = helper.absolutePos(new BlockPos(4, 1, 4));
		var result = new AtomicReference<String>();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (result.get() != null) return;
			try {
				var level = helper.getLevel();
				var villager = EntityTypes.VILLAGER.create(level, EntitySpawnReason.STRUCTURE);
				if (villager == null) {
					result.set("could not create the mob");
					return;
				}
				villager.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
				if (!level.addFreshEntity(villager)) {
					result.set("level refused the mob");
					return;
				}
				var remembered = net.minecraft.core.GlobalPos.of(level.dimension(),
					new BlockPos(origin.getX() + 6, origin.getY(), origin.getZ() + 6));
				villager.getBrain().setMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.HOME, remembered);
				var member = villager.getUUID();
				var state = EntityStateBytes.capture(villager);
				villager.discard();
				var data = EntityRestoreCore.withoutPassengers(EntityStateBytes.decode(state, LIMITS));
				var restored = EntityRestoreCore.create(level, member, Identifier.parse("minecraft:villager"), data)
					.orElse(null);
				if (restored == null) {
					result.set("the mob could not be restored");
					return;
				}
				var memory = ((net.minecraft.world.entity.npc.villager.Villager) restored).getBrain()
					.getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.HOME);
				result.set(memory.isPresent() && memory.get().equals(remembered) ? "block reference"
					: "the block reference was lost: " + memory);
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
		});

		helper.succeedWhen(() -> helper.assertTrue("block reference".equals(result.get()),
			"a mob lost its block reference across a capture and a restore: " + result.get()));
	}

	/**
	 * #102 in a live level: a group that names a player is refused before anything is created. The group has two
	 * members - a real mob first, a forged player second - so the refusal has to leave the mob out of the level too,
	 * and it goes through the seam the production path uses, which answers FAILED rather than throwing.
	 */
	@GameTest(maxTicks = 200)
	public void aGroupThatNamesAPlayerIsRefusedBeforeAnythingIsCreated(GameTestHelper helper) {
		var origin = helper.absolutePos(new BlockPos(2, 1, 2));
		var result = new AtomicReference<String>();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (result.get() != null) return;
			try {
				var level = helper.getLevel();
				var stand = EntityTypes.ARMOR_STAND.create(level, EntitySpawnReason.STRUCTURE);
				if (stand == null) {
					result.set("could not create the mob member");
					return;
				}
				stand.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
				if (!level.addFreshEntity(stand)) {
					result.set("level refused the mob member");
					return;
				}
				var mob = stand.getUUID();
				var mobState = EntityStateBytes.capture(stand);
				var forgedData = EntityStateBytes.decode(mobState, LIMITS);
				forgedData.putString("id", "minecraft:player");
				var writer = new CanonicalWriter().rootCompound();
				CanonicalNbt.putAll(forgedData, writer);
				var forgedPlayer = writer.end().toByteArray();
				stand.discard();
				var slots = new ServerEntityGroupSlots(level, LIMITS);
				var members = List.of(new GroupPackets.Member(mob, mobState),
					new GroupPackets.Member(new UUID(0, 4242), forgedPlayer));
				var outcome = EntityGroupInstall.install(slots, members);
				if (outcome != EntityGroupInstall.Outcome.FAILED) {
					result.set("the group was " + outcome + ", not refused");
					return;
				}
				if (level.getEntity(mob) != null) {
					result.set("the mob was created before the refusal");
					return;
				}
				// The seam answers FAILED without the reason, so the reason is asked of the slot directly: nothing is
				// created for a refused group, so asking twice cannot leave anything behind.
				try {
					slots.install(members, slots.admit(members));
					result.set("the refusal threw nothing when asked directly");
				} catch (IllegalStateException refused) {
					var said = String.valueOf(refused.getMessage());
					result.set(said.contains("a player is not a group member") ? "refused" : "refused for another reason: " + said);
				}
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
		});

		helper.succeedWhen(() -> helper.assertTrue("refused".equals(result.get()),
			"a group naming a player was not refused cleanly: " + result.get()));
	}

	/**
	 * The destination's own member survives a payload that names a player, through the same installAt the intake calls.
	 * The install refuses the player member, and the member this destination already held comes back from the restore a
	 * failed install already uses. The hole this covers is the removal happening before the refusal: a payload carrying
	 * a real player's identity took the player out of the level with nothing that could put it back.
	 */
	@GameTest(maxTicks = 200)
	public void aHeldMemberSurvivesAPayloadThatNamesAPlayer(GameTestHelper helper) {
		var origin = helper.absolutePos(new BlockPos(2, 1, 2));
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
				var member = stand.getUUID();
				var data = EntityStateBytes.decode(EntityStateBytes.capture(stand), LIMITS);
				data.putString("id", "minecraft:player");
				var writer = new CanonicalWriter().rootCompound();
				CanonicalNbt.putAll(data, writer);
				var forged = writer.end().toByteArray();

				var slots = new ServerEntityGroupSlots(level, LIMITS);
				var outcome = SubServerAgent.installAt(slots, List.of(new GroupPackets.Member(member, forged)));
				if (outcome == EntityGroupInstall.Outcome.INSTALLED) {
					result.set("a group naming a player was installed");
					return;
				}
				var after = level.getEntity(member);
				result.set(after != null && !after.isRemoved() ? "survived"
					: "the member the level held was taken out and not put back");
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
		});

		helper.succeedWhen(() -> helper.assertTrue("survived".equals(result.get()),
			"a payload naming a player took the level's own member with it: " + result.get()));
	}

	/**
	 * The rule installAt asks of the destination, run against the real slots in a live level rather than a fake: a
	 * member the level holds answers present and is not a player, a player the level holds is not a member, and a group
	 * that would remove that player is refused with the player still in the level.
	 */
	@GameTest(maxTicks = 200)
	public void aPlayerTheLevelHoldsIsNotAMemberAndIsNeverRemoved(GameTestHelper helper) {
		var origin = helper.absolutePos(new BlockPos(2, 1, 2));
		// A player the level holds is the only way to reach the two answers a player gets, so this case registers one
		// instead of standing in for it.
		var player = helper.makeMockServerPlayerInLevel();
		var playerId = player.getUUID();
		var result = new AtomicReference<String>();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (result.get() != null) return;
			try {
				var level = helper.getLevel();
				var slots = new ServerEntityGroupSlots(level, LIMITS);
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
				var member = stand.getUUID();
				if (!slots.holds(member)) {
					result.set("a member the level holds was not reported present");
					return;
				}
				if (slots.holdsPlayer(member)) {
					result.set("a member the level holds was reported as a player");
					return;
				}
				if (slots.holds(playerId)) {
					result.set("a player the level holds was reported as a member");
					return;
				}
				if (!slots.holdsPlayer(playerId)) {
					result.set("a player the level holds was not reported as one");
					return;
				}
				var state = EntityStateBytes.capture(stand);
				var outcome = SubServerAgent.installAt(slots,
					List.of(new GroupPackets.Member(member, state), new GroupPackets.Member(playerId, state)));
				if (outcome != EntityGroupInstall.Outcome.FAILED) {
					result.set("a group that would remove a player was not refused: " + outcome);
					return;
				}
				if (level.getEntity(playerId) == null) {
					result.set("the player was removed");
					return;
				}
				result.set("ok");
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
		});

		helper.succeedWhen(() -> helper.assertTrue("ok".equals(result.get()),
			"the destination's player rule: " + result.get()));
	}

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
				var outcome = EntityGroupInstall.install(slots, produced.members());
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
						new ServerEntityGroupSlots(level, LIMITS), group.members())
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

	/**
	 * Two mobs that target each other, put back by the rollback path: restoreAll stages every member before it applies
	 * any overlay, so each one's saved target resolves against the other's staged copy. Creating and overlaying a
	 * member in one pass left the first of the pair with nothing to bind to, and a rollback that throws restores
	 * nothing at all.
	 */
	@GameTest(maxTicks = 200)
	public void aRollbackRestoresTwoMobsThatTargetEachOther(GameTestHelper helper) {
		var origin = helper.absolutePos(new BlockPos(4, 1, 4));
		var result = new AtomicReference<String>();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (result.get() != null) return;
			try {
				var level = helper.getLevel();
				if (!(EntityTypes.ZOMBIE.create(level, EntitySpawnReason.STRUCTURE) instanceof net.minecraft.world.entity.Mob first)
					|| !(EntityTypes.ZOMBIE.create(level, EntitySpawnReason.STRUCTURE)
						instanceof net.minecraft.world.entity.Mob second)) {
					result.set("the level took no pair of zombies");
					return;
				}
				first.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
				second.setPos(origin.getX() + 2.5, origin.getY(), origin.getZ() + 0.5);
				if (!level.addFreshEntity(first) || !level.addFreshEntity(second)) {
					result.set("the level refused a zombie");
					return;
				}
				first.setTarget(second);
				second.setTarget(first);
				var firstId = first.getUUID();
				var secondId = second.getUUID();
				var firstState = EntityStateBytes.capture(first);
				var secondState = EntityStateBytes.capture(second);
				first.discard();
				second.discard();

				new ServerEntityGroupSlots(level, LIMITS).restoreAll(Map.of(firstId, firstState, secondId, secondState));

				var backFirst = level.getEntity(firstId);
				var backSecond = level.getEntity(secondId);
				if (!(backFirst instanceof net.minecraft.world.entity.Mob restoredFirst)
					|| !(backSecond instanceof net.minecraft.world.entity.Mob restoredSecond)) {
					result.set("a member did not come back: " + backFirst + ", " + backSecond);
					return;
				}
				if (restoredFirst.getTarget() != backSecond || restoredSecond.getTarget() != backFirst) {
					result.set("the pair came back with its targets unresolved: " + restoredFirst.getTarget() + ", "
						+ restoredSecond.getTarget());
					return;
				}
				result.set("restored");
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
		});

		helper.succeedWhen(() -> helper.assertTrue("restored".equals(result.get()),
			"the rollback did not restore two mobs that target each other: " + result.get()));
	}
}
