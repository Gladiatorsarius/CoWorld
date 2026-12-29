package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath;
import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Leash;
import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.EntityStateBytes;
import gladiatorsarius.coworld.server.entity.EntityGroupInstall;
import gladiatorsarius.coworld.server.entity.EntityGroupStateProducer;
import gladiatorsarius.coworld.server.entity.ServerEntityGroupSlots;
import gladiatorsarius.coworld.server.entity.ServerEntityRoster;
import gladiatorsarius.coworld.server.entity.ServerEntityStates;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.level.ChunkPos;

import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

/**
 * A leashed member read out of a live level, carried with its group and leashed again at the destination.
 *
 * <p>{@code docs/entity-handover.md} makes riding/passenger and leash links undirected edges of one transfer unit, has
 * the source send the leash relationship with the group, and has the destination install the whole group before any
 * member ticks. The roster reads the link and the order puts the holder in first; what this proves is that the leash
 * survives the round trip, because a member that comes back loose has been transferred as a different animal.
 *
 * <p>Every case runs inside the end-of-tick event, where the level is not handling a tick: the read side asks the
 * level for entities and the write side creates them.
 */
public final class EntityLeashHandoverGameTest {
	private static final CanonicalReader.Limits LIMITS = new CanonicalReader.Limits(16 * 1024 * 1024, 32, 4_000_000);

	@GameTest(maxTicks = 200)
	public void aLeashedMemberTravelsWithItsGroupAndStaysLeashed(GameTestHelper helper) {
		var origin = helper.absolutePos(new BlockPos(2, 1, 2));
		var result = new AtomicReference<String>();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (result.get() != null) return;
			try {
				var level = helper.getLevel();
				var boat = EntityTypes.OAK_BOAT.create(level, EntitySpawnReason.STRUCTURE);
				var cow = EntityTypes.COW.create(level, EntitySpawnReason.STRUCTURE);
				if (boat == null || cow == null) {
					result.set("could not create the group");
					return;
				}
				boat.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
				cow.setPos(origin.getX() + 1.5, origin.getY(), origin.getZ() + 0.5);
				if (!level.addFreshEntity(boat) || !level.addFreshEntity(cow)) {
					result.set("the level refused the group");
					return;
				}
				cow.setLeashedTo(boat, true);
				var boatId = boat.getUUID();
				var cowId = cow.getUUID();

				// The production read: the level's own roster, resolved the way the coordinator resolves it.
				var roster = ServerEntityRoster.of(level);
				var topology = EntityGroupMath.resolve(roster.nonPlayers(), roster.players(), roster.riding(),
					roster.leashes());
				var group = topology.groups().get(boatId);
				if (group == null) {
					result.set("the leashed pair is not one group led by the boat: " + topology.groups().keySet());
					return;
				}
				if (!group.members().equals(Set.of(boatId, cowId))) {
					result.set("the group is not both members: " + group.members());
					return;
				}
				if (!topology.leashes().contains(new Leash(cowId, boatId))) {
					result.set("the leash link is not in the topology: " + topology.leashes());
					return;
				}

				var produced = EntityGroupStateProducer.produce(group, topology.riding(), topology.leashes(),
					new ServerEntityStates(level)).orElseThrow(() -> new IllegalStateException("the group was refused"));
				if (!produced.members().getFirst().uuid().equals(boatId)) {
					result.set("the leash holder is not first in the payload");
					return;
				}
				var cowData = produced.members().stream().filter(member -> member.uuid().equals(cowId)).findFirst()
					.orElseThrow(() -> new IllegalStateException("the cow is not in the payload")).data();
				if (EntityStateBytes.decode(cowData, LIMITS).get("leash") == null) {
					result.set("the cow's state does not carry its leash: fields="
						+ EntityStateBytes.decode(cowData, LIMITS).keySet());
					return;
				}

				// The group is the authority: the originals leave before the payload's members arrive.
				var slots = new ServerEntityGroupSlots(level, LIMITS);
				slots.remove(cowId);
				slots.remove(boatId);
				var outcome = EntityGroupInstall.install(slots, produced.members());
				if (outcome != EntityGroupInstall.Outcome.INSTALLED) {
					result.set("install refused: " + outcome);
					return;
				}
				var backBoat = level.getEntity(boatId);
				var backCow = level.getEntity(cowId);
				if (backBoat == null || backCow == null) {
					result.set("a member did not come back: " + (backBoat == null) + "/" + (backCow == null));
					return;
				}
				Entity holder = backCow instanceof Leashable leashable && leashable.isLeashed()
					? leashable.getLeashHolder() : null;
				if (holder == null || !holder.getUUID().equals(boatId)) {
					result.set("the cow came back loose: leashed=" + (backCow instanceof Leashable leashable
						&& leashable.isLeashed()) + " holder=" + holder);
					return;
				}
				result.set("installed");
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
		});

		helper.succeedWhen(() -> helper.assertTrue("installed".equals(result.get()),
			"a leashed member must travel with its group and stay leashed: " + result.get()));
	}
}
