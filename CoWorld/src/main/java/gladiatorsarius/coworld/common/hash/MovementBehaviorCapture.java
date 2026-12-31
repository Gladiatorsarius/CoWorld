package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.hash.AdapterAccessor.FieldAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.behavior.MoveToTargetSink;
import net.minecraft.world.level.pathfinder.Path;

import java.util.Collection;
import java.util.Map;

final class MovementBehaviorCapture {
	private static FieldAccessor behaviors;
	private static FieldAccessor status;
	private static FieldAccessor end;
	private static FieldAccessor cooldown;
	private static FieldAccessor path;
	private static FieldAccessor target;
	private static FieldAccessor speed;

	private MovementBehaviorCapture() {
	}

	static void verifySites() throws AdapterAccessor.Mismatch {
		int site = EntityCapture.NAVIGATION_SITE;
		behaviors = AdapterAccessor.field(site, Brain.class, "availableBehaviorsByPriority", Map.class);
		status = AdapterAccessor.field(site, Behavior.class, "status", Behavior.Status.class);
		end = AdapterAccessor.field(site, Behavior.class, "endTimestamp", long.class);
		cooldown = AdapterAccessor.field(site, MoveToTargetSink.class, "remainingCooldown", int.class);
		path = AdapterAccessor.field(site, MoveToTargetSink.class, "path", Path.class);
		target = AdapterAccessor.field(site, MoveToTargetSink.class, "lastTargetPos", BlockPos.class);
		speed = AdapterAccessor.field(site, MoveToTargetSink.class, "speedModifier", float.class);
	}

	@SuppressWarnings("removal") // FloatTag.valueOf folds negative zero.
	static CompoundTag capture(Brain<?> brain, Path brainPath) {
		MoveToTargetSink sink = find(brain);
		for (BehaviorControl<?> running : brain.getRunningBehaviors()) {
			if (running != sink && !TimedBehaviorCapture.supports(running) && !CompositeBehaviorCapture.supports(running)
				&& !OneShotCapture.supports(running)) throw invalid();
		}
		if (sink == null) return null;
		Path sinkPath = (Path) path.get(sink);
		if (sinkPath != null && sinkPath != brainPath) throw invalid();
		CompoundTag result = new CompoundTag();
		result.putBoolean("running", sink.getStatus() == Behavior.Status.RUNNING);
		result.putLong("end_timestamp", (long) end.get(sink));
		result.putInt("remaining_cooldown", (int) cooldown.get(sink));
		result.putBoolean("uses_brain_path", sinkPath != null);
		result.put("speed_modifier", new FloatTag((float) speed.get(sink)));
		if (target.get(sink) instanceof BlockPos pos) {
			result.putIntArray("last_target_pos", new int[]{pos.getX(), pos.getY(), pos.getZ()});
		}
		return result;
	}

	static Runnable prepare(Brain<?> brain, Tag tag, Path brainPath) {
		MoveToTargetSink sink = find(brain);
		if (tag == null && sink == null) return () -> {};
		if (sink == null || !(tag instanceof CompoundTag state)
			|| state.size() != (state.contains("last_target_pos") ? 6 : 5)
			|| !(state.get("end_timestamp") instanceof LongTag timestamp)
			|| !(state.get("remaining_cooldown") instanceof IntTag remaining)
			|| !(state.get("speed_modifier") instanceof FloatTag modifier)) throw invalid();
		boolean running = flag(state, "running");
		boolean shared = flag(state, "uses_brain_path");
		if (shared && brainPath == null) throw invalid();
		BlockPos lastTarget = position(state.get("last_target_pos"));
		return () -> {
			status.set(sink, running ? Behavior.Status.RUNNING : Behavior.Status.STOPPED);
			end.set(sink, timestamp.value());
			cooldown.set(sink, remaining.value());
			path.set(sink, shared ? brainPath : null);
			target.set(sink, lastTarget);
			speed.set(sink, modifier.value());
		};
	}

	static Map<?, ?> registrations(Brain<?> brain) {
		return (Map<?, ?>) behaviors.get(brain);
	}

	private static MoveToTargetSink find(Brain<?> brain) {
		MoveToTargetSink sink = null;
		for (Object byActivity : registrations(brain).values()) {
			for (Object group : ((Map<?, ?>) byActivity).values()) {
				for (Object candidate : (Collection<?>) group) {
					if (candidate.getClass() != MoveToTargetSink.class
						&& !candidate.getClass().getName().equals("net.minecraft.world.entity.animal.armadillo.ArmadilloAi$1")) {
						continue;
					}
					if (sink != null && sink != candidate) throw invalid();
					sink = (MoveToTargetSink) candidate;
				}
			}
		}
		return sink;
	}

	private static BlockPos position(Tag tag) {
		if (tag == null) return null;
		if (!(tag instanceof IntArrayTag pos) || pos.getAsIntArray().length != 3) throw invalid();
		int[] coordinates = pos.getAsIntArray();
		return new BlockPos(coordinates[0], coordinates[1], coordinates[2]);
	}

	private static boolean flag(CompoundTag state, String key) {
		if (state.get(key) instanceof ByteTag value && (value.value() == 0 || value.value() == 1)) {
			return value.value() == 1;
		}
		throw invalid();
	}

	private static IllegalStateException invalid() {
		return new IllegalStateException("unmapped or invalid movement behavior");
	}
}
