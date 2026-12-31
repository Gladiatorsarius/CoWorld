package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.hash.AdapterAccessor.FieldAccessor;
import it.unimi.dsi.fastutil.longs.Long2LongMap;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.behavior.OneShot;
import net.minecraft.world.entity.ai.behavior.SetEntityLookTargetSometimes.Ticker;
import net.minecraft.world.level.pathfinder.Node;

import java.util.Arrays;
import java.util.Set;

final class OneShotCapture {
	private static FieldAccessor status;
	private static FieldAccessor ticksUntilNextStart;
	private static final Set<String> STATELESS_FACTORIES = Set.of("interact_with", "baby_follow_adult",
		"random_stroll", "walk_from_look_target", "entity_look_target", "piglin_conditional_walk",
		"walk_from_block_memory", "village_random_stroll", "socialize_at_bell", "inside_brownian_walk", "go_to_closest_village");

	private OneShotCapture() {
	}

	static void verifySites() throws AdapterAccessor.Mismatch {
		status = AdapterAccessor.field(EntityCapture.NAVIGATION_SITE, OneShot.class, "status", Behavior.Status.class);
		ticksUntilNextStart = AdapterAccessor.field(EntityCapture.NAVIGATION_SITE, Ticker.class, "ticksUntilNextStart", int.class);
	}

	static boolean supports(BehaviorControl<?> behavior) {
		return behavior instanceof OneShot<?> && behavior instanceof OneShotAccess state
			&& state.coworld$oneShotKind() != null
			&& (state.coworld$oneShotCooldown() != null || state.coworld$lookTicker() != null
				|| state.coworld$doorInteraction() != null || state.coworld$ticksHidden() != null
				|| STATELESS_FACTORIES.contains(state.coworld$oneShotKind()));
	}

	static String key(BehaviorControl<?> behavior) {
		OneShotAccess state = (OneShotAccess) behavior;
		if (state.coworld$homeCache() != null) return "home_search";
		return state.coworld$oneShotCooldown() == null ? "one_shot" : "poi_stroll";
	}

	static CompoundTag capture(BehaviorControl<?> behavior) {
		OneShotAccess state = (OneShotAccess) behavior;
		if (!state.coworld$canSnapshotOneShot()) throw invalid();
		CompoundTag snapshot = new CompoundTag();
		snapshot.putString("kind", state.coworld$oneShotKind());
		snapshot.putBoolean("running", behavior.getStatus() == Behavior.Status.RUNNING);
		if (state.coworld$oneShotCooldown() != null) snapshot.putLong("cooldown", state.coworld$oneShotCooldown().longValue());
		if (state.coworld$lookTicker() != null) snapshot.putInt("ticks_until_next_start", (int) ticksUntilNextStart.get(state.coworld$lookTicker()));
		var hidden = state.coworld$ticksHidden();
		if (hidden != null) snapshot.putInt("ticks_hidden", hidden.intValue());
		var door = state.coworld$doorInteraction();
		if (door != null) {
			Node node = door.lastNode().getValue();
			if (node != null && node.getClass() != Node.class) throw invalid();
			snapshot.putIntArray("last_checked_node", node == null ? new int[0] : new int[]{node.x, node.y, node.z});
			snapshot.putInt("remaining_cooldown", door.cooldown().intValue());
		}
		Long2LongMap cache = state.coworld$homeCache();
		if (cache != null) {
			long[] positions = cache.keySet().toLongArray();
			Arrays.sort(positions);
			long[] pairs = new long[positions.length * 2];
			for (int i = 0; i < positions.length; i++) {
				pairs[i * 2] = positions[i];
				pairs[i * 2 + 1] = cache.get(positions[i]);
			}
			snapshot.putLongArray("recent_homes", pairs);
		}
		return snapshot;
	}

	static Runnable prepare(BehaviorControl<?> behavior, Tag tag) {
		OneShotAccess target = (OneShotAccess) behavior;
		if (!target.coworld$canSnapshotOneShot()) throw invalid();
		boolean hasCooldown = target.coworld$oneShotCooldown() != null;
		Long2LongMap homeCache = target.coworld$homeCache();
		Ticker ticker = target.coworld$lookTicker();
		var door = target.coworld$doorInteraction();
		var hidden = target.coworld$ticksHidden();
		int fields = 2 + (hasCooldown ? 1 : 0) + (ticker != null ? 1 : 0) + (homeCache != null ? 1 : 0)
			+ (door != null ? 2 : 0) + (hidden != null ? 1 : 0);
		if (!(tag instanceof CompoundTag state) || state.size() != fields
			|| !StringTag.valueOf(target.coworld$oneShotKind()).equals(state.get("kind"))
			|| !(state.get("running") instanceof ByteTag running) || (running.value() != 0 && running.value() != 1)
			|| (hasCooldown && !(state.get("cooldown") instanceof LongTag))
			|| (ticker != null && !(state.get("ticks_until_next_start") instanceof IntTag))
			|| (hidden != null && !(state.get("ticks_hidden") instanceof IntTag))) {
			throw invalid();
		}
		long cooldown = hasCooldown ? ((LongTag) state.get("cooldown")).value() : 0L;
		int ticks = ticker == null ? 0 : ((IntTag) state.get("ticks_until_next_start")).value();
		long[] pairs = homeCache == null ? null : readHomeCache(state.get("recent_homes"));
		Runnable restoreDoor = door == null ? null : prepareDoor(door, state);
		int hiddenTicks = hidden == null ? 0 : ((IntTag) state.get("ticks_hidden")).value();
		return () -> {
			if (restoreDoor != null) restoreDoor.run();
			if (hidden != null) hidden.setValue(hiddenTicks);
			if (ticker != null) ticksUntilNextStart.set(ticker, ticks);
			if (hasCooldown) target.coworld$oneShotCooldown().setValue(cooldown);
			if (homeCache != null) {
				homeCache.clear();
				for (int i = 0; i < pairs.length; i += 2) homeCache.put(pairs[i], pairs[i + 1]);
			}
			status.set(behavior, running.value() == 1 ? Behavior.Status.RUNNING : Behavior.Status.STOPPED);
		};
	}

	private static Runnable prepareDoor(OneShotAccess.DoorInteraction door, CompoundTag state) {
		if (!(state.get("remaining_cooldown") instanceof IntTag cooldown)
			|| !(state.get("last_checked_node") instanceof IntArrayTag position)
			|| position.size() != 0 && position.size() != 3) throw invalid();
		int[] xyz = position.getAsIntArray();
		// Vanilla only compares this cached node by coordinate equality.
		Node node = xyz.length == 0 ? null : new Node(xyz[0], xyz[1], xyz[2]);
		return () -> {
			door.lastNode().setValue(node);
			door.cooldown().setValue(cooldown.value());
		};
	}

	private static long[] readHomeCache(Tag tag) {
		if (!(tag instanceof LongArrayTag cache)) throw invalid();
		long[] pairs = cache.getAsLongArray();
		if ((pairs.length & 1) != 0) throw invalid();
		for (int i = 2; i < pairs.length; i += 2) {
			if (pairs[i] <= pairs[i - 2]) throw invalid();
		}
		return pairs.clone();
	}

	private static IllegalStateException invalid() {
		return new IllegalStateException("invalid one-shot behavior state");
	}
}
