package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.EntityRestoreCore;
import gladiatorsarius.coworld.common.hash.EntityStateBytes;
import gladiatorsarius.coworld.gametest.support.TickProbe;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.FollowFlockLeaderGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.animal.fish.AbstractSchoolingFish;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Objects;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * A school captured while a follower follows, installed into a live level and left to tick.
 *
 * <p>The leader of a school is not part of the follow goal: vanilla keeps it on the mob, and the goal's {@code stop()}
 * reaches it through {@code mob.stopFollowing()}. A restore that brought the goal back running would therefore stop on
 * a leader the install never had, which is what killed a child server on a restored school (client-gametest run
 * 52971264153, NPE in {@code AbstractSchoolingFish.stopFollowing}). This fixture builds the dangerous shape on purpose
 * - the follower holds a leader and its goal is running - installs it, and lets the level tick, so a restore that
 * brings the goal back running fails here instead of in a child.
 */
public final class FlockLeaderRestoreGameTest {
	private static final CanonicalReader.Limits LIMITS = CanonicalReader.SNAPSHOT_LIMITS;
	private static final int MAX_TICKS = 200;
	/** Ticks the restored school gets to tick its goals before the verdict, which is the point of the test. */
	private static final int TICKS_BEFORE_VERDICT = 10;

	@GameTest(maxTicks = MAX_TICKS)
	public void aRestoredSchoolTicksWithoutARunningFollowGoalThatHasNoLeader(GameTestHelper helper) {
		var origin = helper.absolutePos(new BlockPos(2, 2, 2));
		var result = new AtomicReference<String>();
		var installed = new AtomicInteger();
		var ticks = new AtomicInteger();
		var leaderId = new AtomicReference<UUID>();
		var followerId = new AtomicReference<UUID>();
		var probe = TickProbe.open(MAX_TICKS, server -> {
			if (result.get() != null) return true;
			try {
				var level = helper.getLevel();
				if (installed.getAndIncrement() == 0) {
					AbstractSchoolingFish leader = EntityTypes.COD.create(level, EntitySpawnReason.STRUCTURE);
					AbstractSchoolingFish follower = EntityTypes.COD.create(level, EntitySpawnReason.STRUCTURE);
					if (leader == null || follower == null) {
						result.set("could not create the fish");
						return true;
					}
					leader.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
					follower.setPos(origin.getX() + 1.5, origin.getY(), origin.getZ() + 0.5);
					// No player stands near the fixture, so a fish that is allowed to despawn leaves before the verdict
					// (it did: "the restored leader left the level"). Persistence is saved data, so the restore carries
					// it back and the fish stays for the ticks this test needs.
					leader.setPersistenceRequired();
					follower.setPersistenceRequired();
					if (!level.addFreshEntity(leader) || !level.addFreshEntity(follower)) {
						result.set("the level refused the school");
						return true;
					}
					follower.startFollowing(leader);
					var follow = followGoal(follower);
					if (follow == null) {
						result.set("the cod carries no flock follow goal");
						return true;
					}
					// The selector would do this itself; starting it here keeps the captured shape the dangerous one.
					follow.start();
					if (!follow.isRunning() || !follower.isFollower()) {
						result.set("the fixture never made a running follower");
						return true;
					}
					var leaderState = EntityStateBytes.capture(leader);
					var followerState = EntityStateBytes.capture(follower);
					leaderId.set(leader.getUUID());
					followerId.set(follower.getUUID());
					leader.discard();
					follower.discard();
					if (restore(level, leaderId.get(), leaderState) == null
						|| restore(level, followerId.get(), followerState) == null) {
						result.set("the school could not be restored");
						return true;
					}
					// The install recaptures the row it just installed and refuses the chunk when the two differ, so the
					// row a restore produces has to be the row the snapshot carried, byte for byte.
					var difference = difference(followerState, EntityStateBytes.capture(level.getEntity(followerId.get())));
					if (difference != null) {
						result.set(difference);
						return true;
					}
					return false;
				}
				if (ticks.incrementAndGet() < TICKS_BEFORE_VERDICT) return false;
				if (level.getEntity(leaderId.get()) == null) {
					result.set("the restored leader left the level");
					return true;
				}
				if (!(level.getEntity(followerId.get()) instanceof AbstractSchoolingFish follower)) {
					result.set("the restored follower left the level");
					return true;
				}
				var follow = followGoal(follower);
				result.set(follow != null && follow.isRunning() && !follower.isFollower()
					? "the follow goal runs without a leader"
					: "ok");
				return true;
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
				return true;
			}
		});
		helper.succeedWhen(() -> {
			probe.assertNoFailure(helper);
			helper.assertTrue("ok".equals(result.get()),
				"a restored school did not survive its own tick: " + result.get());
		});
	}

	private static Entity restore(ServerLevel level, UUID member, byte[] state) {
		var data = EntityRestoreCore.withoutPassengers(EntityStateBytes.decode(state, LIMITS));
		Entity restored = EntityRestoreCore.create(level, member, Identifier.parse("minecraft:cod"), data).orElse(null);
		if (restored == null || !level.addFreshEntity(restored)) return null;
		return restored;
	}

	/** What the install's own check asks: the installed row has to capture back to the row it came from. */
	private static String difference(byte[] snapshot, byte[] recaptured) {
		if (Arrays.equals(snapshot, recaptured)) return null;
		var want = CanonicalReader.decodeRoot(snapshot, LIMITS);
		var have = CanonicalReader.decodeRoot(recaptured, LIMITS);
		var keys = new TreeSet<String>(want.keySet());
		keys.addAll(have.keySet());
		var differ = new ArrayList<String>();
		for (String key : keys) {
			if (!Objects.equals(want.get(key), have.get(key))) differ.add(key);
		}
		return "the restored follower does not capture back to its snapshot: " + differ;
	}

	private static WrappedGoal followGoal(Mob mob) {
		for (WrappedGoal wrapped : mob.getGoalSelector().getAvailableGoals()) {
			if (wrapped.getGoal() instanceof FollowFlockLeaderGoal) return wrapped;
		}
		return null;
	}
}
