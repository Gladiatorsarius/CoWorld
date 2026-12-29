package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath;
import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Group;
import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Riding;
import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.EntityStateBytes;
import gladiatorsarius.coworld.server.entity.EntityGroupInstall;
import gladiatorsarius.coworld.server.entity.EntityGroupInstalls;
import gladiatorsarius.coworld.server.entity.EntityGroupStateProducer;
import gladiatorsarius.coworld.server.entity.EntityGroupTransfers;
import gladiatorsarius.coworld.server.entity.EntityOwnershipTracker;
import gladiatorsarius.coworld.server.entity.ServerEntityGroupSlots;
import gladiatorsarius.coworld.server.entity.ServerEntityStates;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Ownership;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.ChunkPos;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Entity handover on a running server: a real riding group read out of a live level, the real planner over the real
 * ledger's committed owners, the real tick gate, and the real install back into that level.
 *
 * <p>{@code docs/entity-handover.md} is the contract. The group is built from entities this test spawns in the test
 * level and the links the level itself reports, so the topology comes from the same riding data the server reads. The
 * owners are committed through the ledger's real offer, readiness, stop and install phases, and the install writes
 * through {@link ServerEntityGroupSlots} into the level, which is what makes a restored entity a real one.
 *
 * <p>Each case runs inside the end-of-tick event, where the level is not handling a tick, for the same reason
 * {@link EntityGroupStateGameTest} does: creating and removing entities in a level that is mid-tick is not safe.
 */
public final class EntityHandoverGameTest {
	private static final CanonicalReader.Limits LIMITS = new CanonicalReader.Limits(16 * 1024 * 1024, 32, 4_000_000);
	/** The session that owns the lead's chunk in every case. */
	private static final UUID LEAD_SESSION = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
	/** The session that owns the trailing member's chunk, which must not become the group's destination. */
	private static final UUID MEMBER_SESSION = UUID.fromString("00000000-0000-0000-0000-0000000000a2");
	private static final long COMPLETED_TICK = 42;

	/**
	 * "A singleton's authoritative owner is the owner of the chunk containing its position... A trailing member can
	 * lie in another owner's chunk without changing the group's entity authority."
	 */
	@GameTest(maxTicks = 200)
	public void aGroupFollowsItsLeadsChunkNotTheChunkOfATrailingMember(GameTestHelper helper) {
		var origin = helper.absolutePos(new BlockPos(2, 2, 2));
		var result = new AtomicReference<String>();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (result.get() != null) return;
			try {
				var fixture = fixture(helper.getLevel(), server, origin);
				var group = fixture.topology().groups().get(fixture.boat());
				var candidate = fixture.plan().transfers().get(fixture.boat());
				var expected = new SubServer(LEAD_SESSION);
				if (!group.members().equals(Set.of(fixture.boat(), fixture.rider()))) {
					result.set("the riding pair is not one group: " + group);
					return;
				}
				if (!fixture.boat().equals(group.lead())) {
					result.set("the vehicle that carries a non-player rider leads the group: " + group);
					return;
				}
				if (fixture.plan().transfers().size() != 1) {
					result.set("one crossing group is one transfer, got " + fixture.plan().transfers().keySet());
					return;
				}
				if (candidate == null || !expected.equals(candidate.destination().owner())) {
					result.set("the group's destination is the lead's chunk owner " + expected + ", got "
						+ (candidate == null ? "none" : candidate.destination().owner())
						+ " for lead chunk " + group.chunk() + " and member chunk " + fixture.riderChunk());
					return;
				}
				result.set("ok");
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
		});

		helper.succeedWhen(() -> helper.assertTrue("ok".equals(result.get()),
			"entity authority must follow the lead's chunk, not the chunk of a trailing member: " + result.get()));
	}

	/**
	 * "The destination installs that final state before starting logical tick N+1... There must be no duplicate
	 * authoritative tick and no skipped logical tick."
	 */
	@GameTest(maxTicks = 200)
	public void aGroupIsHeldUntilItsWholeInstallLands(GameTestHelper helper) {
		var origin = helper.absolutePos(new BlockPos(2, 2, 2));
		var result = new AtomicReference<String>();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (result.get() != null) return;
			try {
				var fixture = fixture(helper.getLevel(), server, origin);
				var candidate = fixture.plan().transfers().get(fixture.boat());
				if (candidate == null) {
					result.set("the fixture produced no transfer to hold");
					return;
				}
				var transfers = new EntityGroupTransfers(new EntityGroupInstalls());
				var key = new EntityGroupInstalls.GroupKey(fixture.dimension(), fixture.boat());
				transfers.begin(fixture.dimension(), COMPLETED_TICK, candidate);
				if (transfers.mayTick(fixture.boat()) || transfers.mayTick(fixture.rider())) {
					result.set("a member of a group mid-transfer must not tick");
					return;
				}
				if (transfers.release(key, candidate.destination().generation(), COMPLETED_TICK - 1)) {
					result.set("a superseded attempt must not release the group");
					return;
				}
				if (!transfers.release(key, candidate.destination().generation(), COMPLETED_TICK)) {
					result.set("the attempt that holds the group must end it");
					return;
				}
				if (!transfers.mayTick(fixture.boat()) || !transfers.mayTick(fixture.rider())) {
					result.set("both members tick once the whole group is installed");
					return;
				}
				result.set("ok");
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
		});

		helper.succeedWhen(() -> helper.assertTrue("ok".equals(result.get()),
			"no member of a group may tick before the whole group is installed: " + result.get()));
	}

	/** "Complete state means restoring the same entity, not spawning a fresh default mob with only its location." */
	@GameTest(maxTicks = 200)
	public void theDestinationInstallsTheCompleteStateNotADefaultEntity(GameTestHelper helper) {
		var origin = helper.absolutePos(new BlockPos(2, 2, 2));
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
				stand.setYRot(45.0F);
				stand.setXRot(12.0F);
				if (!level.addFreshEntity(stand)) {
					result.set("the level refused the member");
					return;
				}
				var id = stand.getUUID();
				var source = rotation(EntityStateBytes.decode(EntityStateBytes.capture(stand), LIMITS));
				var group = new Group(id, new EntityGroupMath.Position(stand.getX(), stand.getZ()).chunk(), Set.of(id));
				var produced = EntityGroupStateProducer.produce(group, List.of(), List.of(),
					new ServerEntityStates(level)).orElseThrow(() -> new IllegalStateException("the group was refused"));
				var slots = new ServerEntityGroupSlots(level, LIMITS);
				slots.remove(id);
				if (!stand.isRemoved()) {
					result.set("the source's instance must leave before the destination installs");
					return;
				}
				var outcome = EntityGroupInstall.install(slots, produced.members(), Set.of());
				if (outcome != EntityGroupInstall.Outcome.INSTALLED) {
					result.set("the destination refused the install: " + outcome);
					return;
				}
				Entity restored = level.getEntity(id);
				if (restored == null || restored.isRemoved()) {
					result.set("the member did not come back");
					return;
				}
				var installed = rotation(EntityStateBytes.decode(EntityStateBytes.capture(restored), LIMITS));
				if (!source.equals(installed)) {
					result.set("the destination holds rotation " + installed + ", the source sent " + source);
					return;
				}
				result.set("ok");
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
		});

		helper.succeedWhen(() -> helper.assertTrue("ok".equals(result.get()),
			"a transferred entity keeps its complete state, not a default one: " + result.get()));
	}

	/** A riding group with its lead in one chunk and its trailing member standing in the next chunk. */
	private record Fixture(Identifier dimension, UUID boat, UUID rider, ChunkPos riderChunk,
			EntityGroupMath.Topology topology, EntityOwnershipTracker.Plan plan) {
	}

	private static Fixture fixture(ServerLevel level, MinecraftServer server, BlockPos origin) {
		var boat = EntityTypes.OAK_BOAT.create(level, EntitySpawnReason.STRUCTURE);
		var rider = EntityTypes.ARMOR_STAND.create(level, EntitySpawnReason.STRUCTURE);
		if (boat == null || rider == null) throw new IllegalStateException("could not create the group");
		boat.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
		rider.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
		if (!level.addFreshEntity(boat) || !level.addFreshEntity(rider)) {
			throw new IllegalStateException("the level refused the group");
		}
		if (!rider.startRiding(boat)) throw new IllegalStateException("the rider refused the boat");
		var leadChunk = new EntityGroupMath.Position(boat.getX(), boat.getZ()).chunk();
		// The trailing member stands in the next chunk: a passenger is not moved by its vehicle's position here.
		rider.setPos((leadChunk.x() + 1) * 16 + 0.5, boat.getY(), boat.getZ());
		var riderChunk = new EntityGroupMath.Position(rider.getX(), rider.getZ()).chunk();

		var nonPlayers = new HashMap<UUID, EntityGroupMath.Position>();
		nonPlayers.put(boat.getUUID(), new EntityGroupMath.Position(boat.getX(), boat.getZ()));
		nonPlayers.put(rider.getUUID(), new EntityGroupMath.Position(rider.getX(), rider.getZ()));
		var riding = List.of(new Riding(boat.getUUID(),
			boat.getPassengers().stream().map(Entity::getUUID).toList()));
		var topology = EntityGroupMath.resolve(nonPlayers, playerIds(server), riding, List.of());
		var group = topology.groups().get(boat.getUUID());
		var committed = Map.of(leadChunk, new Ownership(new SubServer(LEAD_SESSION), 7),
			riderChunk, new Ownership(new SubServer(MEMBER_SESSION), 3));
		var roster = List.of(new EntityOwnershipTracker.CompletedGroup(boat.getUUID(), group.members(),
			RealServer.INSTANCE));
		var plan = EntityOwnershipTracker.plan(level.dimension().identifier(), COMPLETED_TICK, committed, roster,
			topology);
		return new Fixture(level.dimension().identifier(), boat.getUUID(), rider.getUUID(), riderChunk, topology, plan);
	}

	private static Set<UUID> playerIds(MinecraftServer server) {
		var ids = new HashSet<UUID>();
		for (var player : server.getPlayerList().getPlayers()) ids.add(player.getUUID());
		return ids;
	}

	/** The saved yaw and pitch of one entity's complete state. */
	private static List<Float> rotation(CompoundTag data) {
		if (!(data.get("Rotation") instanceof ListTag rotation) || rotation.size() != 2) {
			throw new IllegalStateException("saved state carries no rotation: " + data.keySet());
		}
		if (!(rotation.get(0) instanceof FloatTag yaw) || !(rotation.get(1) instanceof FloatTag pitch)) {
			throw new IllegalStateException("saved rotation is not two floats");
		}
		return List.of(yaw.value(), pitch.value());
	}
}
