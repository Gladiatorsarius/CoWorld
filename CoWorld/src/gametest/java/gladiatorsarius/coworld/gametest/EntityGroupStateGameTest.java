package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath;
import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Group;
import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Riding;
import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.CanonicalWriter;
import gladiatorsarius.coworld.common.hash.CanonicalNbt;
import gladiatorsarius.coworld.common.hash.EntityRestoreCore;
import gladiatorsarius.coworld.common.hash.EntityStateBytes;
import gladiatorsarius.coworld.common.protocol.GroupPackets;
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

	private static final CanonicalReader.Limits LIMITS = new CanonicalReader.Limits(16 * 1024 * 1024, 32, 4_000_000);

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
	 * #102 in a live level: a payload that names a player is refused before anything is created, so a player never
	 * becomes a member of a group and never rides a member's vehicle. The state is a real one with its type rewritten,
	 * which is the only way a payload can name a player at all: the source roster keeps players out of every group.
	 */
	@GameTest(maxTicks = 200)
	public void aPayloadThatNamesAPlayerIsRefusedBeforeAnythingIsCreated(GameTestHelper helper) {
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
				var state = EntityStateBytes.capture(stand);
				var data = EntityStateBytes.decode(state, LIMITS);
				data.putString("id", "minecraft:player");
				var writer = new CanonicalWriter().rootCompound();
				CanonicalNbt.putAll(data, writer);
				var forged = writer.end().toByteArray();
				stand.discard();
				var slots = new ServerEntityGroupSlots(level, LIMITS);
				try {
					slots.install(List.of(new GroupPackets.Member(member, forged)));
					result.set("a player was installed as a group member");
				} catch (RuntimeException refused) {
					var said = String.valueOf(refused.getMessage());
					if (!said.contains("a player is not a group member")) {
						result.set("refused for another reason: " + said);
						return;
					}
					result.set(level.getEntity(member) == null ? "refused"
						: "refused but something was created");
				}
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
		});

		helper.succeedWhen(() -> helper.assertTrue("refused".equals(result.get()),
			"a payload naming a player was not refused cleanly: " + result.get()));
	}

	/**
	 * #99 in a live level: the group's authority is the chunk of its lead's position, and a member that lies in another
	 * chunk is still part of the same group. The boat carries two passengers, one beside it and one forty blocks away, so
	 * the second is a trailing member in a different chunk.
	 */
	@GameTest(maxTicks = 200)
	public void theLeadChunkDecidesTheOwnerEvenWhenAMemberLiesElsewhere(GameTestHelper helper) {
		var origin = helper.absolutePos(new BlockPos(2, 1, 2));
		var result = new AtomicReference<String>();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (result.get() != null) return;
			try {
				var level = helper.getLevel();
				var boat = EntityTypes.OAK_BOAT.create(level, EntitySpawnReason.STRUCTURE);
				var beside = EntityTypes.ARMOR_STAND.create(level, EntitySpawnReason.STRUCTURE);
				var trailing = EntityTypes.ARMOR_STAND.create(level, EntitySpawnReason.STRUCTURE);
				if (boat == null || beside == null || trailing == null) {
					result.set("could not create the group");
					return;
				}
				boat.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
				beside.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
				trailing.setPos(origin.getX() + 40.5, origin.getY(), origin.getZ() + 0.5);
				if (!level.addFreshEntity(boat) || !level.addFreshEntity(beside) || !level.addFreshEntity(trailing)) {
					result.set("level refused the group");
					return;
				}
				if (!beside.startRiding(boat) || !trailing.startRiding(boat)) {
					result.set("a passenger refused the boat");
					return;
				}
				var boatId = boat.getUUID();
				var positions = new java.util.HashMap<UUID, EntityGroupMath.Position>();
				for (var entity : List.of(boat, beside, trailing)) {
					positions.put(entity.getUUID(), new EntityGroupMath.Position(entity.getX(), entity.getZ()));
				}
				var topology = EntityGroupMath.resolve(positions, Set.of(),
					List.of(new Riding(boatId, List.of(beside.getUUID(), trailing.getUUID()))), List.of());
				var group = topology.groups().get(boatId);
				if (group == null) {
					result.set("the boat does not lead the group");
					return;
				}
				var leadChunk = new ChunkPos(origin.getX() >> 4, origin.getZ() >> 4);
				var trailingChunk = new ChunkPos((origin.getX() + 40) >> 4, origin.getZ() >> 4);
				if (leadChunk.equals(trailingChunk)) {
					result.set("the trailing member is not in another chunk");
					return;
				}
				if (!group.chunk().equals(leadChunk)) {
					result.set("the group's chunk is not its lead's: " + group.chunk());
					return;
				}
				if (group.members().size() != 3) {
					result.set("the trailing member is not in the group: " + group.members().size());
					return;
				}
				result.set("lead chunk");
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
		});

		helper.succeedWhen(() -> helper.assertTrue("lead chunk".equals(result.get()),
			"the group's owner is not its lead's chunk: " + result.get()));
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

}
