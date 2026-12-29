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
import gladiatorsarius.coworld.gametest.support.TickProbe;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Leashable;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * A leashed member read out of a live level, carried with its group and leashed again at the destination.
 *
 * <p>{@code docs/entity-handover.md} makes riding/passenger and leash links undirected edges of one transfer unit and
 * has the source send the leash relationship with the group. The roster reads the link; what this proves is that the
 * leash survives the round trip, because a member that comes back loose has been transferred as a different animal.
 *
 * <p>Every step runs from the shared end-of-tick probe, where the level is not handling a tick: the read side asks the
 * level for entities and the write side creates them. The probe is the one registration the whole run shares, so this
 * test leaves no listener behind for the next one.
 */
public final class EntityLeashHandoverGameTest {
	private static final CanonicalReader.Limits LIMITS = new CanonicalReader.Limits(16 * 1024 * 1024, 32, 4_000_000);
	/** The tick this case checks the link again on, once the level has had a chance to settle it. */
	private static final int SETTLED_PHASE = 3;

	@GameTest(maxTicks = 200)
	public void aLeashedMemberTravelsWithItsGroupAndStaysLeashed(GameTestHelper helper) {
		var origin = helper.absolutePos(new BlockPos(2, 1, 2));
		var result = new AtomicReference<String>();
		var phase = new AtomicInteger();
		var trace = new StringBuilder();
		var payloadLeash = new AtomicReference<String>("not read");
		var holderId = new AtomicReference<UUID>();
		var cowId = new AtomicReference<UUID>();
		ServerTickEvents.START_SERVER_TICK.register(server -> {
			if (cowId.get() == null || result.get() != null) return;
			var member = helper.getLevel().getEntity(cowId.get());
			var data = member instanceof Leashable linked ? linked.getLeashData() : null;
			trace.append(" <start age=").append(member == null ? -1 : member.tickCount)
				.append(" leashed=").append(member instanceof Leashable l2 && l2.isLeashed())
				.append(" data=").append(data == null ? "none" : "holder=" + data.leashHolder)
				.append(">");
		});
		var probe = TickProbe.open(200, server -> {
			if (result.get() != null) return true;
			var step = phase.getAndIncrement();
			try {
				var level = helper.getLevel();
				switch (step) {
					case 0 -> {
						var holderEntity = EntityTypes.COW.create(level, EntitySpawnReason.STRUCTURE);
						var cow = EntityTypes.COW.create(level, EntitySpawnReason.STRUCTURE);
						if (holderEntity == null || cow == null) {
							result.set("could not create the group");
							return true;
						}
						holderEntity.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
						cow.setPos(origin.getX() + 1.5, origin.getY(), origin.getZ() + 0.5);
						if (!level.addFreshEntity(holderEntity) || !level.addFreshEntity(cow)) {
							result.set("the level refused the group");
							return true;
						}
						cow.setLeashedTo(holderEntity, true);
						var holderUuid = holderEntity.getUUID();
						var cowUuid = cow.getUUID();
						holderId.set(holderUuid);
						cowId.set(cowUuid);

						// The production read: the level's own roster, resolved the way the coordinator resolves it.
						var roster = ServerEntityRoster.of(level);
						var topology = EntityGroupMath.resolve(roster.nonPlayers(), roster.players(), roster.riding(),
							roster.leashes());
						// The group's lead is whichever member sorts first, so the pair is found by what it holds.
						var group = topology.groups().values().stream()
							.filter(candidate -> candidate.members().containsAll(Set.of(holderUuid, cowUuid)))
							.findFirst().orElse(null);
						if (group == null) {
							result.set("the leashed pair is not one group led by the holder: "
								+ topology.groups().keySet());
							return true;
						}
						if (!group.members().equals(Set.of(holderUuid, cowUuid))) {
							result.set("the group is not both members: " + group.members());
							return true;
						}
						if (!topology.leashes().contains(new Leash(cowUuid, holderUuid))) {
							result.set("the leash link is not in the topology: " + topology.leashes());
							return true;
						}

						var produced = EntityGroupStateProducer.produce(group, topology.riding(), topology.leashes(),
							new ServerEntityStates(level)).orElseThrow(() -> new IllegalStateException("refused"));
						var cowData = produced.members().stream().filter(member -> member.uuid().equals(cowUuid))
							.findFirst().orElseThrow(() -> new IllegalStateException("no cow")).data();
						var payloadHolder = EntityRestoreCore_leash(cowData);
						payloadLeash.set(String.valueOf(payloadHolder));
						if (payloadHolder == null) {
							result.set("the cow's state does not carry its leash: leash="
								+ EntityStateBytes.decode(cowData, LIMITS).get("leash") + " fields="
								+ EntityStateBytes.decode(cowData, LIMITS).keySet());
							return true;
						}

						gladiatorsarius.coworld.server.entity.LeashTickTrace.watch(cowUuid);
						gladiatorsarius.coworld.server.entity.LeashTickTrace.watch(holderUuid);

						// The group is the authority: the originals leave before the payload's members arrive.
						var slots = new ServerEntityGroupSlots(level, LIMITS);
						slots.remove(cowUuid);
						slots.remove(holderUuid);
						var outcome = EntityGroupInstall.install(slots, produced.members());
						if (outcome != EntityGroupInstall.Outcome.INSTALLED) {
							result.set("install refused: " + outcome);
							return true;
						}
						var backHolder = level.getEntity(holderUuid);
						var backCow = level.getEntity(cowUuid);
						if (backHolder == null || backCow == null) {
							result.set("a member did not come back: " + (backHolder == null) + "/"
								+ (backCow == null));
							return true;
						}
						var holder = backCow instanceof Leashable leashable && leashable.isLeashed()
							? leashable.getLeashHolder() : null;
						if (holder == null || !holder.getUUID().equals(holderUuid)) {
							result.set("the cow came back loose: leashed="
								+ (backCow instanceof Leashable leashable && leashable.isLeashed())
								+ " holder=" + holder);
							return true;
						}
					}
					case SETTLED_PHASE -> {
						// The same check a few ticks later, once the level has settled the link.
						var cow = level.getEntity(cowId.get());
						var holderInLevel = level.getEntity(holderId.get());
						var leashData = cow instanceof Leashable leashable ? leashable.getLeashData() : null;
						var holder = cow instanceof Leashable leashable && leashable.isLeashed()
							? leashable.getLeashHolder() : null;
						if (holder == null || !holder.getUUID().equals(holderId.get())) {
							// Every fact the drop could come from, because a red that only says "loose" costs a run
							// to explain: which ends the level still has, whether they may interact with it, and
							// what the member's leash data holds now.
							result.set("the cow came loose after the install: holder=" + holder
								+ " holderInLevel=" + (holderInLevel != null)
								+ " cowRemoved=" + (cow == null || cow.isRemoved())
								+ " cowCanInteract=" + (cow != null && cow.canInteractWithLevel())
								+ " holderCanInteract=" + (holderInLevel != null && holderInLevel.canInteractWithLevel())
								+ " leashData=" + (leashData == null ? "none"
									: "holder=" + leashData.leashHolder + " delayed=" + leashData.delayedLeashInfo)
								+ " payloadLeash=" + payloadLeash.get() + trace);
							return true;
						}
						result.set("ok");
					}
					default -> {
					}
				}
			} catch (RuntimeException failed) {
				result.set("failed: " + failed + trace);
				return true;
			}
			// The link on every probe tick, so a drop names the tick it happened on rather than the tick it was
			// noticed on.
			var member = helper.getLevel().getEntity(cowId.get());
			var data = member instanceof Leashable linked ? linked.getLeashData() : null;
			trace.append(" [p").append(step)
				.append(" age=").append(member == null ? -1 : member.tickCount)
				.append(" leashed=").append(member instanceof Leashable leashable && leashable.isLeashed())
				.append(" data=").append(data == null ? "none"
					: "holder=" + data.leashHolder + " delayed=" + data.delayedLeashInfo)
				.append("]");
			return "ok".equals(result.get());
		});

		helper.succeedWhen(() -> {
			probe.assertNoFailure(helper);
			helper.assertTrue("ok".equals(result.get()),
				"a leashed member must travel with its group and stay leashed: " + result.get());
		});
	}

	/** The leash the captured state names, or null when it names none. */
	private static UUID EntityRestoreCore_leash(byte[] data) {
		return gladiatorsarius.coworld.common.hash.EntityRestoreCore
			.leashHolderOf(EntityStateBytes.decode(data, LIMITS)).orElse(null);
	}
}
