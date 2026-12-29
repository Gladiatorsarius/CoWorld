package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.gametest.support.TickProbe;
import gladiatorsarius.coworld.server.entity.EntityGroupInstalls;
import gladiatorsarius.coworld.server.entity.EntityTickHold;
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
 * production gate - the same objects the mixin consults - against a real entity in a real level.
 *
 * <p>The steps run from the shared {@link TickProbe}, which is the one end-of-tick registration the run has, so this
 * test leaves no listener behind for the next one. It arms the gate for its own installs object, so it puts back
 * whatever the server had armed before it, on the failing path too.
 */
public final class EntityTickHoldGameTest {
	/** The probe tick the member is checked on while it is held. */
	private static final int HELD_PHASE = 6;
	/** The probe tick the member is checked on once the transfer has let it go. */
	private static final int RELEASED_PHASE = 12;
	private static final int MAX_TICKS = 200;

	@GameTest(maxTicks = MAX_TICKS)
	public void aHeldMemberDoesNotTickUntilTheTransferLetsItGo(GameTestHelper helper) {
		var origin = helper.absolutePos(new BlockPos(2, 2, 2));
		var result = new AtomicReference<String>();
		var previous = new AtomicReference<EntityGroupInstalls>();
		var phase = new AtomicInteger();
		var installs = new EntityGroupInstalls();
		var memberId = new AtomicReference<UUID>();
		var key = new AtomicReference<EntityGroupInstalls.GroupKey>();
		var heldAt = new AtomicLong();
		var before = new AtomicInteger();
		var released = new AtomicInteger();
		var probe = TickProbe.open(MAX_TICKS, server -> {
			if (result.get() != null) return true;
			try {
				var level = helper.getLevel();
				switch (phase.getAndIncrement()) {
					case 0 -> {
						// What the server had armed is saved before anything here can fail: the test puts it back in
						// its finally, and a test that failed early must not leave the production gate cleared.
						previous.set(EntityTickHold.armed());
						var member = EntityTypes.OAK_BOAT.create(level, EntitySpawnReason.STRUCTURE);
						if (member == null) {
							result.set("could not create the member");
							return true;
						}
						member.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
						if (!level.addFreshEntity(member)) {
							result.set("the level refused the member");
							return true;
						}
						var id = member.getUUID();
						var group = new EntityGroupInstalls.GroupKey(level.dimension().identifier(), id);
						heldAt.set(server.getTickCount());
						installs.expect(group, 1, heldAt.get(), Set.of(id));
						EntityTickHold.arm(installs);
						memberId.set(id);
						key.set(group);
						before.set(member.tickCount);
					}
					case HELD_PHASE -> {
						var member = level.getEntity(memberId.get());
						if (member == null) {
							result.set("the member is gone");
							return true;
						}
						if (member.tickCount != before.get()) {
							result.set("a held member ticked: " + before.get() + " -> " + member.tickCount
								+ " on tick " + server.getTickCount());
							return true;
						}
						installs.release(key.get(), 1, heldAt.get());
						released.set(member.tickCount);
					}
					case RELEASED_PHASE -> {
						var member = level.getEntity(memberId.get());
						result.set(member != null && member.tickCount > released.get() ? "ok"
							: "a released member did not tick again");
						return true;
					}
					default -> {
					}
				}
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
				return true;
			}
			return false;
		});

		try {
			helper.succeedWhen(() -> {
				probe.assertNoFailure(helper);
				helper.assertTrue("ok".equals(result.get()),
					"a member of a group in flight must not tick, and must tick once it is released: " + result.get());
			});
		} finally {
			// Cleared on the failing path too: a gate this test left armed would decide the next test's answer.
			var armed = previous.get();
			if (armed == null) {
				EntityTickHold.clear();
			} else {
				EntityTickHold.arm(armed);
			}
		}
	}
}
