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
 * <p>Three cases, all through the real restore: a target the destination level holds, a target that is another member
 * of the same attempt (staged, not yet in the level when the second member is created), and a target nothing holds,
 * which must still decline.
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

				// Two: the target is another member of the same attempt, staged but not yet added to the level. The
				// lookup is the staged list, exactly what the chunk restore builds while it creates its members.
				var staged = List.of(restored);
				var second = EntityRestoreCore.create(level, new java.util.UUID(0L, 0x5150L), type,
					EntityRestoreCore.withoutPassengers(data),
					lookupId -> {
						for (Entity member : staged) {
							if (member.getUUID().equals(lookupId)) return member;
						}
						return null;
					});
				if (second.isEmpty()) {
					problem.set("a staged member was not resolved");
					return;
				}
				// Three: a target nothing holds still declines, which is the rule the fix must not lose.
				try {
					EntityRestoreCore.create(level, new java.util.UUID(0L, 0x5151L), type,
						EntityRestoreCore.withoutPassengers(data), lookupId -> null);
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
}
