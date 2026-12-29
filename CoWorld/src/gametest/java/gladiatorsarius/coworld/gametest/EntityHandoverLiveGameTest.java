package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Leash;
import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.protocol.GroupPackets;
import gladiatorsarius.coworld.server.entity.EntityGroupInstalls;
import gladiatorsarius.coworld.server.entity.EntityGroupStateProducer;
import gladiatorsarius.coworld.server.entity.EntityTickGate;
import gladiatorsarius.coworld.server.entity.ServerEntityGroupRecovery;
import gladiatorsarius.coworld.server.entity.ServerEntityStates;
import gladiatorsarius.coworld.server.entity.ServerEntityTopology;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import gladiatorsarius.coworld.server.subserver.SubServerChunkVersions;
import gladiatorsarius.coworld.server.subserver.SubServerGroupInstall;
import gladiatorsarius.coworld.server.subserver.SubServerOffers;
import gladiatorsarius.coworld.server.subserver.SubServerOwnership;
import gladiatorsarius.coworld.server.subserver.SubServerSnapshotInstall;
import gladiatorsarius.coworld.server.subserver.SubServerTail;
import gladiatorsarius.coworld.common.types.TransferUnit;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EntitySpawnReason;

import java.util.ArrayList;
import java.util.Collections;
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
	private static final CanonicalReader.Limits LIMITS = new CanonicalReader.Limits(8 * 1024 * 1024, 32, 4_000_000);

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

	/** The state kept when a group is sent away is enough to install it again, which is what a lost session needs. */
	@GameTest(maxTicks = 200)
	public void aGroupAwayComesBackWhenItsSessionIsGone(GameTestHelper helper) {
		var origin = helper.absolutePos(new BlockPos(2, 2, 2));
		var result = new AtomicReference<String>();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (result.get() != null) return;
			try {
				var level = helper.getLevel();
				var dimension = level.dimension().identifier();
				var boat = EntityTypes.OAK_BOAT.create(level, EntitySpawnReason.STRUCTURE);
				if (boat == null) {
					result.set("could not create the member");
					return;
				}
				boat.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
				if (!level.addFreshEntity(boat)) {
					result.set("the level refused the member");
					return;
				}
				var lead = boat.getUUID();
				var group = ServerEntityTopology.of(level, List.of(boat)).groups().get(lead);
				var produced = EntityGroupStateProducer.produce(group, List.of(), List.of(),
					new ServerEntityStates(level)).orElseThrow(() -> new IllegalStateException("refused"));
				var session = new SubServer(UUID.randomUUID());
				var recovery = new ServerEntityGroupRecovery();
				recovery.remember(new EntityGroupInstalls.GroupKey(dimension, lead),
					new ServerEntityGroupRecovery.Baseline(1L, dimension, lead, 2L, 100L, produced.members(), session));
				// The group lives on the session now, so the real server holds no instance of it.
				var slots = new gladiatorsarius.coworld.server.entity.ServerEntityGroupSlots(level, LIMITS);
				for (var member : produced.members()) slots.remove(member.uuid());
				var lost = recovery.lost(session);
				if (lost.size() != 1) {
					result.set("the lost session gave back " + lost.size() + " groups");
					return;
				}
				if (!recovery.install(level, lost.getFirst())) {
					result.set("the kept state did not install");
					return;
				}
				result.set(level.getEntity(lead) == null ? "the member is not back" : "ok");
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
		});

		helper.succeedWhen(() -> helper.assertTrue("ok".equals(result.get()),
			"a group away must come back from the state the real server kept: " + result.get()));
	}

	/** A group whose lead left the child's chunks goes back once, and its instances leave when the answer arrives. */
	@GameTest(maxTicks = 200)
	public void aGroupWhoseLeadLeftIsSentBackAndDroppedOnTheAnswer(GameTestHelper helper) {
		var origin = helper.absolutePos(new BlockPos(2, 2, 2));
		var result = new AtomicReference<String>();
		var sent = Collections.synchronizedList(new ArrayList<net.minecraft.network.protocol.common.custom.CustomPacketPayload>());
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (result.get() != null) return;
			try {
				var level = helper.getLevel();
				var dimension = level.dimension().identifier();
				var boat = EntityTypes.OAK_BOAT.create(level, EntitySpawnReason.STRUCTURE);
				if (boat == null) {
					result.set("could not create the member");
					return;
				}
				boat.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
				if (!level.addFreshEntity(boat)) {
					result.set("the level refused the member");
					return;
				}
				var lead = boat.getUUID();
				var group = ServerEntityTopology.of(level, List.of(boat)).groups().get(lead);
				var produced = EntityGroupStateProducer.produce(group, List.of(), List.of(),
					new ServerEntityStates(level)).orElseThrow(() -> new IllegalStateException("refused"));
				var child = new SubServerGroupInstall(
					key -> key.equals(dimension) ? level : null, sent::add, LIMITS, 8);
				child.accept(new GroupPackets.EntityGroupState(1L, dimension, lead, 2L, 100L, produced.members()));
				child.drain();
				if (child.held() != 1 || level.getEntity(lead) == null) {
					result.set("the group was not installed: held=" + child.held());
					return;
				}
				// No chunk of this child holds the lead, so the group belongs somewhere else now.
				child.returning((key, chunk) -> false, 100L);
				GroupPackets.EntityGroupState back = null;
				for (var payload : sent) {
					if (payload instanceof GroupPackets.EntityGroupState state) back = state;
				}
				if (back == null) {
					result.set("the group was not sent back");
					return;
				}
				child.confirmed(new GroupPackets.EntityGroupInstalled(back.attemptId(), dimension, lead, 2L, 100L, true));
				result.set(child.held() == 0 && level.getEntity(lead) == null ? "ok"
					: "the answer did not drop the instances: held=" + child.held());
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
		});

		helper.succeedWhen(() -> helper.assertTrue("ok".equals(result.get()),
			"a group whose lead left must go back once and drop its instances on the answer: " + result.get()));
	}

	/**
	 * The child's own tail installs a group with no snapshot waiting, which is what a settled child looks like: the
	 * group work is not behind the snapshot guard, so a group that arrives on an idle child is still installed before
	 * its members would tick.
	 */
	@GameTest(maxTicks = 200)
	public void aGroupInstallsWithNoSnapshotPending(GameTestHelper helper) {
		var origin = helper.absolutePos(new BlockPos(2, 2, 2));
		var result = new AtomicReference<String>();
		var sent = Collections.synchronizedList(new ArrayList<CustomPacketPayload>());
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (result.get() != null) return;
			try {
				var level = helper.getLevel();
				var dimension = level.dimension().identifier();
				var boat = EntityTypes.OAK_BOAT.create(level, EntitySpawnReason.STRUCTURE);
				if (boat == null) {
					result.set("could not create the member");
					return;
				}
				boat.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
				if (!level.addFreshEntity(boat)) {
					result.set("the level refused the member");
					return;
				}
				var lead = boat.getUUID();
				var group = ServerEntityTopology.of(level, List.of(boat)).groups().get(lead);
				var produced = EntityGroupStateProducer.produce(group, List.of(), List.of(),
					new ServerEntityStates(level)).orElseThrow(() -> new IllegalStateException("refused"));
				var groups = new SubServerGroupInstall(key -> key.equals(dimension) ? level : null, sent::add, LIMITS, 8);
				var snapshots = new SubServerSnapshotInstall.Intake(
					new SubServerOwnership(new SubServerOwnership.Tickets() {
						@Override
						public void retain(TransferUnit unit) {
						}

						@Override
						public void release(TransferUnit unit) {
						}
					}), new SubServerOffers(), new SubServerChunkVersions(), 8);
				var tail = new SubServerTail(snapshots, groups, (snapshot, session) -> null, state -> null,
					attempt -> {
					});
				if (snapshots.waiting() != 0) {
					result.set("the fixture has a snapshot pending");
					return;
				}
				groups.accept(new GroupPackets.EntityGroupState(1L, dimension, lead, 2L, 100L, produced.members()));
				// 101 is not a return boundary, so this case is only about the install.
				tail.tail(101L, (key, chunk) -> false);
				if (groups.held() != 1) {
					result.set("the group was not installed with no snapshot pending: held=" + groups.held());
					return;
				}
				if (level.getEntity(lead) == null) {
					result.set("the member is not in the level");
					return;
				}
				var answers = 0;
				for (var payload : sent) {
					if (payload instanceof GroupPackets.EntityGroupInstalled installed && installed.accepted()) answers++;
				}
				result.set(answers == 1 ? "ok" : "the install was answered " + answers + " times");
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
		});

		helper.succeedWhen(() -> helper.assertTrue("ok".equals(result.get()),
			"a group must install on a settled child, with no snapshot pending: " + result.get()));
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
							EntityTickGate.release(holds);
							result.set("the member is gone");
							return;
						}
						if (boat.tickCount != before.get()) {
							EntityTickGate.release(holds);
							result.set("a held member ticked: " + before.get() + " -> " + boat.tickCount);
							return;
						}
						holds.release(held.get(), 1, heldAt.get());
						EntityTickGate.release(holds);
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
				EntityTickGate.release(holds);
				result.set("failed: " + failed);
			}
		});

		helper.succeedWhen(() -> helper.assertTrue("ok".equals(result.get()),
			"a member of a group mid-transfer must not tick, and must tick again once released: " + result.get()));
	}
}
