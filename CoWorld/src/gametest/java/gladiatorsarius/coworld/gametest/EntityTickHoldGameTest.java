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
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * A member of a group in flight does not tick, and ticks again once the transfer lets it go.
 *
 * <p>{@code docs/entity-handover.md}: the source stops every member after its final tick N and the destination installs
 * the whole group before any member starts N+1, so nothing may tick in between. This drives the production hold and the
 * production gate - the same objects the mixin consults - against a real entity in a real level, and it is the case the
 * document names as not met while no tick gate consulted the hold.
 */
public final class EntityTickHoldGameTest {
	private static final int HELD_PHASE = 6;
	private static final int RELEASED_PHASE = 12;

	@GameTest(maxTicks = 200)
	public void aHeldMemberDoesNotTickUntilTheTransferLetsItGo(GameTestHelper helper) {
		var origin = helper.absolutePos(new BlockPos(2, 2, 2));
		var result = new AtomicReference<String>();
		var phase = new AtomicInteger();
		var installs = new EntityGroupInstalls();
		var boatId = new AtomicReference<UUID>();
		var key = new AtomicReference<EntityGroupInstalls.GroupKey>();
		var heldAt = new AtomicLong();
		var before = new AtomicInteger();
		var released = new AtomicInteger();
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
						boat.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
						if (!level.addFreshEntity(boat)) {
							result.set("the level refused the member");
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
							EntityTickHold.clear();
							result.set("the member is gone");
							return;
						}
						if (boat.tickCount != before.get()) {
							EntityTickHold.clear();
							result.set("a held member ticked: " + before.get() + " -> " + boat.tickCount
								+ " on tick " + server.getTickCount());
							return;
						}
						installs.release(key.get(), 1, heldAt.get());
						EntityTickHold.release(installs);
						released.set(boat.tickCount);
					}
					case RELEASED_PHASE -> {
						var boat = level.getEntity(boatId.get());
						result.set(boat != null && boat.tickCount > released.get() ? "ok"
							: "a released member did not tick again");
					}
					default -> {
					}
				}
			} catch (RuntimeException failed) {
				EntityTickHold.clear();
				result.set("failed: " + failed);
			}
		});

		helper.succeedWhen(() -> helper.assertTrue("ok".equals(result.get()),
			"a member of a group in flight must not tick, and must tick once it is released: " + result.get()));
	}
}
