package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.server.entity.EntityGroupInstalls;
import gladiatorsarius.coworld.server.entity.EntityTickHold;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * A member of a group in flight does not tick, and ticks again once the transfer lets it go.
 *
 * <p>{@code docs/entity-handover.md}: the source stops every member after its final tick N and the destination installs
 * the whole group before any member starts N+1, so nothing may tick in between. This drives the production hold and the
 * production gate - the same objects the mixin consults - against a real entity in a real level.
 *
 * <p>It arms the gate for its own installs object, so it puts back whatever the server had armed before it, and its
 * listener goes quiet once it has an outcome: a test that left the production gate holding its own object would decide
 * the next test's answer.
 */
public final class EntityTickHoldGameTest {
	private static final int HELD_PHASE = 6;
	private static final int RELEASED_PHASE = 12;

	@GameTest(maxTicks = 200)
	public void aHeldMemberDoesNotTickUntilTheTransferLetsItGo(GameTestHelper helper) {
		var origin = helper.absolutePos(new BlockPos(2, 2, 2));
		var result = new AtomicReference<String>();
		var done = new AtomicBoolean();
		var previous = new AtomicReference<EntityGroupInstalls>();
		var listener = new AtomicReference<ServerTickEvents.EndTick>();
		var phase = new AtomicInteger();
		var installs = new EntityGroupInstalls();
		var boatId = new AtomicReference<UUID>();
		var key = new AtomicReference<EntityGroupInstalls.GroupKey>();
		var heldAt = new AtomicLong();
		var before = new AtomicInteger();
		var released = new AtomicInteger();
		ServerTickEvents.EndTick tick = server -> {
			if (done.get()) return;
			try {
				var level = helper.getLevel();
				switch (phase.getAndIncrement()) {
					case 0 -> {
						// What the server had armed is saved before anything here can fail: the failure paths put it
						// back, and a test that failed early must not leave the production gate cleared.
						previous.set(EntityTickHold.armed());
						var boat = EntityTypes.OAK_BOAT.create(level, EntitySpawnReason.STRUCTURE);
						if (boat == null) {
							finish("could not create the member", result, done, previous, listener);
							return;
						}
						boat.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
						if (!level.addFreshEntity(boat)) {
							finish("the level refused the member", result, done, previous, listener);
							return;
						}
						var id = boat.getUUID();
						var group = new EntityGroupInstalls.GroupKey(level.dimension().identifier(), id);
						heldAt.set(server.getTickCount());
						installs.expect(group, 1, heldAt.get(), Set.of(id));
						EntityTickHold.arm(installs);
						boatId.set(id);
						key.set(group);
						before.set(boat.tickCount);
					}
					case HELD_PHASE -> {
						var boat = level.getEntity(boatId.get());
						if (boat == null) {
							finish("the member is gone", result, done, previous, listener);
							return;
						}
						if (boat.tickCount != before.get()) {
							finish("a held member ticked: " + before.get() + " -> " + boat.tickCount + " on tick "
								+ server.getTickCount(), result, done, previous, listener);
							return;
						}
						installs.release(key.get(), 1, heldAt.get());
						released.set(boat.tickCount);
					}
					case RELEASED_PHASE -> {
						var boat = level.getEntity(boatId.get());
						finish(boat != null && boat.tickCount > released.get() ? "ok"
							: "a released member did not tick again", result, done, previous, listener);
					}
					default -> {
					}
				}
			} catch (RuntimeException failed) {
				finish("failed: " + failed, result, done, previous, listener);
			}
		};
		listener.set(tick);
		ServerTickEvents.END_SERVER_TICK.register(tick);

		helper.succeedWhen(() -> helper.assertTrue("ok".equals(result.get()),
			"a member of a group in flight must not tick, and must tick once it is released: " + result.get()));
	}

	/** Put back the gate this test found, stop listening, and only then let the helper see the outcome. */
	private static void finish(String outcome, AtomicReference<String> result, AtomicBoolean done,
		AtomicReference<EntityGroupInstalls> previous, AtomicReference<ServerTickEvents.EndTick> listener) {
		if (!done.compareAndSet(false, true)) return;
		var armed = previous.get();
		if (armed == null) {
			EntityTickHold.clear();
		} else {
			EntityTickHold.arm(armed);
		}
		// Fabric events cannot be unregistered, so the listener stays registered for the run and answers nothing once
		// this flag is set: it never touches the level, the gate or the result again.
		result.set(outcome);
	}
}
