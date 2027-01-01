package gladiatorsarius.coworld.gametest;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.EntityRestoreCore;
import gladiatorsarius.coworld.common.hash.EntityStateBytes;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;

/**
 * A mob's saved target is resolved against the members staged in the attempt and the destination entities that are
 * staying - and a target that is not there declines the install rather than binding to nothing.
 *
 * <p>docs/adapter.md's rule: "Resolve it against staged or available destination entities before applying the overlay. A
 * missing referenced target declines the install." The restore used to be handed a lookup that answered nothing for
 * every identity, so every mob that was chasing something when it was captured refused the chunk it stood in (run
 * 53199731515: `[install] section refused chunk=... section=entities reason=java.lang.IllegalStateException: unresolved
 * mob target UUID` on four chunks).
 *
 * <p>Five cases, all through the real restore: a target the destination level holds, a target that is another member
 * of the same attempt (staged, not yet in the level when the second member is created), a target the snapshot could not
 * carry, which restores the member without the reference, a target nothing holds that the caller does not call
 * not-carried, which still declines, and a pair of mobs that target each other, which the overlay order decides.
 */
public final class MobTargetLookupGameTest {
	private static final CanonicalReader.Limits LIMITS = CanonicalReader.SNAPSHOT_LIMITS;

	@GameTest(maxTicks = 200)
	public void aSavedTargetResolvesAgainstStagedMembersAndStayingEntities(GameTestHelper helper) {
		var problem = new AtomicReference<String>();
		var resolved = new AtomicBoolean();
		var declined = new AtomicBoolean();
		var finished = new AtomicBoolean();
		var tick = new AtomicInteger();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (finished.get() || problem.get() != null) return;
			try {
				var level = helper.getLevel();
				var spot = helper.absolutePos(new BlockPos(2, 2, 2));
				if (tick.incrementAndGet() != 2) return;
				// The entity that stays: a villager the level holds, which is what a destination lookup must find.
				var prey = EntityTypes.VILLAGER.create(level, EntitySpawnReason.STRUCTURE);
				if (prey == null || !level.addFreshEntity(prey)) {
					problem.set("the level took no villager");
					return;
				}
				var hunter = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.STRUCTURE);
				if (!(hunter instanceof Mob mob)) {
					problem.set("the level took no zombie");
					return;
				}
				mob.setPos(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
				mob.setTarget(prey);
				if (!level.addFreshEntity(mob)) {
					problem.set("the level refused the hunter");
					return;
				}
				CompoundTag data = EntityStateBytes.decode(EntityStateBytes.capture(mob), LIMITS);
				var id = mob.getUUID();
				var type = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
				mob.discard();

				// One: the target is an entity the destination level holds.
				var restored = EntityRestoreCore.create(level, id, type,
					EntityRestoreCore.withoutPassengers(data), level::getEntity)
					.orElseThrow(() -> new IllegalStateException("the restore created nothing"));
				if (!(restored instanceof Mob restoredMob) || restoredMob.getTarget() != prey) {
					problem.set("a target the level holds was not resolved: target=" + (restored instanceof Mob m
						? String.valueOf(m.getTarget()) : "not a mob"));
					return;
				}
				resolved.set(true);

				// Two: the target is another member of the same attempt, staged and not added to the level. Both mobs
				// are real, because a member's saved data names its own identity and the restore refuses to create a
				// member under an identity its data does not claim: a member forged with a made-up uuid comes back
				// empty here for that reason, not because of its target.
				var companion = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.STRUCTURE);
				if (!(companion instanceof Mob companionMob)) {
					problem.set("the level took no companion");
					return;
				}
				companionMob.setPos(spot.getX() + 2.5, spot.getY(), spot.getZ() + 0.5);
				if (!level.addFreshEntity(companionMob)) {
					problem.set("the level refused the companion");
					return;
				}
				// The companion chases the restored copy, which is in no level: its saved target names a member of the
				// attempt, which is exactly the reference the staged lookup has to answer.
				companionMob.setTarget(restoredMob);
				var companionData = EntityStateBytes.decode(EntityStateBytes.capture(companionMob), LIMITS);
				var companionId = companionMob.getUUID();
				var companionType = BuiltInRegistries.ENTITY_TYPE.getKey(companionMob.getType());
				companionMob.discard();
				var stagedCompanion = EntityRestoreCore.stage(level, companionId, companionType,
					EntityRestoreCore.withoutPassengers(companionData));
				if (stagedCompanion.isEmpty()) {
					problem.set("the companion could not be staged");
					return;
				}
				EntityRestoreCore.applyOverlay(companionData, stagedCompanion.get(), lookupId -> {
					for (Entity member : List.of(restored, stagedCompanion.get())) {
						if (member.getUUID().equals(lookupId)) return member;
					}
					return level.getEntity(lookupId);
				});
				if (!(stagedCompanion.get() instanceof Mob companionRestored)
					|| companionRestored.getTarget() != restoredMob) {
					problem.set("a staged member was not resolved: target="
						+ (stagedCompanion.get() instanceof Mob companionRestoredMob
							? String.valueOf(companionRestoredMob.getTarget()) : "not a mob"));
					return;
				}
				// Three: a target the snapshot could not carry - nothing holds it and the caller's own rule says so -
				// does not refuse the chunk. The member comes back without the target and its AI re-acquires one; a
				// refusal here made any unit holding a mob that chased something across its edge uncommittable.
				var carried = EntityRestoreCore.create(level, id, type, EntityRestoreCore.withoutPassengers(data),
					lookupId -> null, lookupId -> true);
				if (carried.isEmpty() || !(carried.get() instanceof Mob withoutTarget)
					|| withoutTarget.getTarget() != null) {
					problem.set("a target the snapshot could not carry was not left out: "
						+ carried.map(one -> String.valueOf(one)).orElse("nothing was created"));
					return;
				}
				// Four: a reference that should have been there still declines. The member keeps its own identity and
				// the caller does not call the target not-carried, so an empty answer is a defect rather than a gap.
				try {
					EntityRestoreCore.create(level, id, type, EntityRestoreCore.withoutPassengers(data),
						lookupId -> null, lookupId -> false);
					problem.set("a target nothing holds was accepted");
					return;
				} catch (IllegalStateException refused) {
					declined.set(true);
				}
				finished.set(true);
			} catch (RuntimeException failed) {
				problem.set(String.valueOf(failed));
			}
		});

		helper.succeedWhen(() -> {
			helper.assertTrue(problem.get() == null, String.valueOf(problem.get()));
			helper.assertTrue(finished.get(), "the case never reached its last check");
			helper.assertTrue(resolved.get(), "a target the destination holds was not resolved");
			helper.assertTrue(declined.get(), "a target nothing holds did not decline");
		});
	}

	/**
	 * Two mobs that were chasing each other, restored in one attempt: each one's target is the other's staged copy.
	 *
	 * <p>This is the case the overlay order decides. A member's overlay used to be applied as that member was created,
	 * so the first of the pair named a member that did not exist yet, the restore declined, and the chunk was offered
	 * again with the same pair every {@code RESEND_TICKS} for as long as the two kept their targets. The restore now
	 * stages every member first and applies the overlays afterwards, which is the order this case drives.
	 */
	@GameTest(maxTicks = 200)
	public void mobsThatTargetEachOtherBothResolve(GameTestHelper helper) {
		var problem = new AtomicReference<String>();
		var mutual = new AtomicBoolean();
		var finished = new AtomicBoolean();
		var tick = new AtomicInteger();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (finished.get() || problem.get() != null) return;
			try {
				var level = helper.getLevel();
				var spot = helper.absolutePos(new BlockPos(4, 2, 4));
				if (tick.incrementAndGet() != 2) return;
				if (!(EntityTypes.ZOMBIE.create(level, EntitySpawnReason.STRUCTURE) instanceof Mob first)
					|| !(EntityTypes.ZOMBIE.create(level, EntitySpawnReason.STRUCTURE) instanceof Mob second)) {
					problem.set("the level took no pair of zombies");
					return;
				}
				first.setPos(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
				second.setPos(spot.getX() + 2.5, spot.getY(), spot.getZ() + 0.5);
				if (!level.addFreshEntity(first) || !level.addFreshEntity(second)) {
					problem.set("the level refused a zombie");
					return;
				}
				// Each chases the other, which is what a saved pair carries: both targets name a member of the attempt.
				first.setTarget(second);
				second.setTarget(first);
				var firstData = EntityStateBytes.decode(EntityStateBytes.capture(first), LIMITS);
				var secondData = EntityStateBytes.decode(EntityStateBytes.capture(second), LIMITS);
				var firstId = first.getUUID();
				var secondId = second.getUUID();
				var type = BuiltInRegistries.ENTITY_TYPE.getKey(first.getType());
				first.discard();
				second.discard();

				// The restore's own order: every member staged, then every overlay, with the lookup over the whole
				// attempt - the staged members first, then what the level holds.
				var stagedFirst = EntityRestoreCore.stage(level, firstId, type,
					EntityRestoreCore.withoutPassengers(firstData))
					.orElseThrow(() -> new IllegalStateException("the first zombie could not be staged"));
				var stagedSecond = EntityRestoreCore.stage(level, secondId, type,
					EntityRestoreCore.withoutPassengers(secondData))
					.orElseThrow(() -> new IllegalStateException("the second zombie could not be staged"));
				var staged = List.of(stagedFirst, stagedSecond);
				java.util.function.Function<java.util.UUID, Entity> targets = lookupId -> {
					for (Entity member : staged) {
						if (member.getUUID().equals(lookupId)) return member;
					}
					return level.getEntity(lookupId);
				};
				EntityRestoreCore.applyOverlay(firstData, stagedFirst, targets);
				EntityRestoreCore.applyOverlay(secondData, stagedSecond, targets);
				if (!(stagedFirst instanceof Mob restoredFirst) || !(stagedSecond instanceof Mob restoredSecond)) {
					problem.set("a staged zombie came back as something that cannot hold a target");
					return;
				}
				if (restoredFirst.getTarget() != stagedSecond) {
					problem.set("the first mob's target is not the other staged member: " + restoredFirst.getTarget());
					return;
				}
				if (restoredSecond.getTarget() != stagedFirst) {
					problem.set("the second mob's target is not the other staged member: " + restoredSecond.getTarget());
					return;
				}
				mutual.set(true);
				finished.set(true);
			} catch (RuntimeException failed) {
				problem.set(String.valueOf(failed));
			}
		});

		helper.succeedWhen(() -> {
			helper.assertTrue(problem.get() == null, String.valueOf(problem.get()));
			helper.assertTrue(finished.get(), "the case never reached its last check");
			helper.assertTrue(mutual.get(), "two mobs that target each other did not both resolve");
		});
	}
}
