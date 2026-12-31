package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.EntityRestoreCore;
import gladiatorsarius.coworld.common.hash.EntityStateBytes;
import gladiatorsarius.coworld.gametest.support.HeldChunk;
import gladiatorsarius.coworld.gametest.support.TickProbe;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.FollowFlockLeaderGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.animal.fish.AbstractSchoolingFish;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Objects;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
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
 *
 * <p>The school lives in a held chunk 48 chunks from this plot, so no neighbouring plot's test shares it, and the hold
 * takes the entity-ticking level itself: a school that never ticks would prove nothing.
 */
public final class FlockLeaderRestoreGameTest {
	private static final CanonicalReader.Limits LIMITS = CanonicalReader.SNAPSHOT_LIMITS;
	private static final int MAX_TICKS = 200;
	/** Ticks the restored school gets to tick its goals before the verdict, which is the point of the test. */
	private static final int TICKS_BEFORE_VERDICT = 10;
	/**
	 * The level a hold needs for its entities to tick: {@code HeldChunk.HOLD}'s own radius one stops at block ticking,
	 * and the entity loop asks for one level closer, which is radius two.
	 */
	private static final int ENTITY_TICKING_RADIUS = 2;

	@GameTest(maxTicks = MAX_TICKS)
	public void aRestoredSchoolTicksWithoutARunningFollowGoalThatHasNoLeader(GameTestHelper helper) {
		var held = HeldChunk.of(helper);
		var result = new AtomicReference<String>();
		var installedAt = new AtomicLong(-1);
		var leaderId = new AtomicReference<UUID>();
		var followerId = new AtomicReference<UUID>();
		var restoredLeader = new AtomicReference<Entity>();
		var restoredFollower = new AtomicReference<Entity>();
		var probe = TickProbe.open(MAX_TICKS, server -> {
			if (result.get() != null) return true;
			try {
				var level = helper.getLevel();
				if (installedAt.get() < 0) {
					var ready = held.at(level);
					if (ready.problem() != null) {
						result.set(ready.problem());
						return true;
					}
					if (ready.chunk() == null) return false;
					level.getChunkSource().addTicketWithRadius(HeldChunk.HOLD, ready.chunk().getPos(),
						ENTITY_TICKING_RADIUS);
					// The hold left the chunk at the level it asked for, block ticking, and the radius-two ticket is
					// what puts the entity loop's range over it. The level's entity storage keys a chunk's section on
					// that status, so a member added while the chunk still sits at the hold's level is added to a
					// section the next status update replaces. The install waits for the level it needs instead of
					// racing the update that gives it.
					if (!ready.chunk().getFullStatus().isOrAfter(FullChunkStatus.ENTITY_TICKING)) return false;
					var problem = install(level, held, ready.chunk().getPos(), leaderId, followerId,
						restoredLeader, restoredFollower);
					if (problem != null) {
						result.set(problem);
						return true;
					}
					installedAt.set(level.getGameTime());
					return false;
				}
				if (level.getGameTime() - installedAt.get() < TICKS_BEFORE_VERDICT) return false;
				if (level.getEntity(leaderId.get()) == null) {
					result.set("the restored leader left the level: " + where(level, held.position(),
						followerId.get(), restoredLeader.get()));
					return true;
				}
				if (!(level.getEntity(followerId.get()) instanceof AbstractSchoolingFish follower)) {
					result.set("the restored follower left the level: " + where(level, held.position(),
						leaderId.get(), restoredFollower.get()));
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

	/** Captures a running school in the held chunk, installs it back, and answers what went wrong. */
	private static String install(ServerLevel level, HeldChunk held, ChunkPos chunk, AtomicReference<UUID> leaderId,
			AtomicReference<UUID> followerId, AtomicReference<Entity> restoredLeaderRef,
			AtomicReference<Entity> restoredFollowerRef) {
		var leaderOrigin = new BlockPos(chunk.getMinBlockX() + 3, held.ground(3, 3) + 1, chunk.getMinBlockZ() + 3);
		var followerOrigin = new BlockPos(chunk.getMinBlockX() + 4, held.ground(4, 4) + 1, chunk.getMinBlockZ() + 4);
		AbstractSchoolingFish leader = EntityTypes.COD.create(level, EntitySpawnReason.STRUCTURE);
		AbstractSchoolingFish follower = EntityTypes.COD.create(level, EntitySpawnReason.STRUCTURE);
		if (leader == null || follower == null) return "could not create the fish";
		leader.setPos(leaderOrigin.getX() + 0.5, leaderOrigin.getY(), leaderOrigin.getZ() + 0.5);
		follower.setPos(followerOrigin.getX() + 0.5, followerOrigin.getY(), followerOrigin.getZ() + 0.5);
		// No player stands near the fixture, so a fish that is allowed to despawn leaves before the verdict. Persistence
		// is saved data, so the restore carries it back and the fish stays for the ticks this test needs.
		leader.setPersistenceRequired();
		follower.setPersistenceRequired();
		// The hold validates the ground as dry, not as harmless, and the run puts its test area somewhere else in a
		// fresh world every time: a cactus, a magma block, a campfire or a fire under the column kills a cod of three
		// health in as many ticks, and the school then fails the verdict for a reason that has nothing to do with the
		// restore. The members are the shape the restore is tested on, not the thing under test, so neither may be
		// killed out from under it. Both flags are saved data, so the capture carries them and the restore brings them
		// back; the leader also stops moving, so it cannot walk off the block it was placed on.
		leader.setPermanentlyInvulnerable(true);
		leader.setNoAi(true);
		follower.setPermanentlyInvulnerable(true);
		if (!level.addFreshEntity(leader) || !level.addFreshEntity(follower)) return "the level refused the school";
		follower.startFollowing(leader);
		var follow = followGoal(follower);
		if (follow == null) return "the cod carries no flock follow goal";
		// The selector would do this itself; starting it here keeps the captured shape the dangerous one.
		follow.start();
		if (!follow.isRunning() || !follower.isFollower()) return "the fixture never made a running follower";
		var leaderState = EntityStateBytes.capture(leader);
		var followerState = EntityStateBytes.capture(follower);
		leaderId.set(leader.getUUID());
		followerId.set(follower.getUUID());
		leader.discard();
		follower.discard();
		// The chunk reports its status the moment it is promoted, while the level's entity manager learns it from a
		// notification the promotion only queues: an add that lands between the two goes into a section the manager
		// does not treat as accessible, and the level then holds the member where its own lookup cannot find it. The
		// wait above is for the chunk's status; this makes the manager's record of it agree, which is what the
		// product's chunk install does: once at the top of SnapshotEntityRestore's replace, before anything is read
		// from the chunk, and again in EntityRestoreCore.addVehiclesFirst before a chunk's first member is added.
		EntityRestoreCore.reconcileVisibility(level, chunk);
		var restoredLeader = restore(level, leaderId.get(), leaderState);
		var restoredFollower = restore(level, followerId.get(), followerState);
		if (restoredLeader == null || restoredFollower == null) return "the school could not be restored";
		if (level.getEntity(leaderId.get()) != restoredLeader || level.getEntity(followerId.get()) != restoredFollower) {
			return "the level did not take the restored school into its lookup: "
				+ where(level, chunk, followerId.get(), restoredLeader);
		}
		restoredLeaderRef.set(restoredLeader);
		restoredFollowerRef.set(restoredFollower);
		// The install recaptures the row it just installed and refuses the chunk when the two differ, so the row a
		// restore produces has to be the row the snapshot carried, byte for byte. The row is read off the object the
		// restore returned: an addition is in the level at the next tail, not at this one.
		return difference(followerState, EntityStateBytes.capture(restoredFollower));
	}

	/**
	 * What the school's chunk looks like when a member of it is gone, so a failure says whether the hold lost the
	 * chunk or only the member left it. A member that is gone while its chunk is still loaded was removed; a member
	 * that is gone with the chunk points at the hold instead.
	 */
	private static String where(ServerLevel level, ChunkPos chunk, UUID other, Entity member) {
		var loaded = level.getChunkSource().getChunkNow(chunk.x(), chunk.z());
		return "the held chunk " + chunk + " is "
			+ (loaded == null ? "not loaded" : loaded.getFullStatus().toString())
			+ ", the member " + (member == null ? "was never returned"
				: member.isRemoved() ? "was removed: " + member.getRemovalReason() : "was not removed")
			+ ", the other member " + (level.getEntity(other) == null ? "is gone too" : "is still there");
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
