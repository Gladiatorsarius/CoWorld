package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.hash.AdapterAccessor.FieldAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.phys.Vec3;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

final class NavigationCapture {
	private static List<Field> fields;

	private record Field(String key, Class<?> owner, Class<?> type, FieldAccessor accessor) {}

	private NavigationCapture() {
	}

	static void verifySites() throws AdapterAccessor.Mismatch {
		fields = List.of(
			field("tick", "tick", int.class),
			field("last_stuck_check", "lastStuckCheck", int.class),
			field("last_stuck_check_pos", "lastStuckCheckPos", Vec3.class),
			field("timeout_cached_node", "timeoutCachedNode", Vec3i.class),
			field("timeout_timer", "timeoutTimer", long.class),
			field("last_timeout_check", "lastTimeoutCheck", long.class),
			field("timeout_limit", "timeoutLimit", double.class),
			field("max_distance_to_waypoint", "maxDistanceToWaypoint", float.class),
			field("has_delayed_recomputation", "hasDelayedRecomputation", boolean.class),
			field("time_last_recompute", "timeLastRecompute", long.class),
			field("target_pos", "targetPos", BlockPos.class),
			field("reach_range", "reachRange", int.class),
			field("is_stuck", "isStuck", boolean.class),
			field("required_path_length", "requiredPathLength", float.class),
			field("max_visited_nodes_multiplier", "maxVisitedNodesMultiplier", float.class),
			field("avoid_sun", GroundPathNavigation.class, "avoidSun", boolean.class),
			field("can_path_to_targets_below_surface", GroundPathNavigation.class, "canPathToTargetsBelowSurface", boolean.class),
			field("wall_climb_target", WallClimberNavigation.class, "pathToPosition", BlockPos.class));
	}

	private static Field field(String key, String member, Class<?> type) throws AdapterAccessor.Mismatch {
		return field(key, PathNavigation.class, member, type);
	}

	private static Field field(String key, Class<? extends PathNavigation> owner, String member, Class<?> type)
		throws AdapterAccessor.Mismatch {
		return new Field(key, owner, type, AdapterAccessor.field(EntityCapture.NAVIGATION_SITE, owner, member, type));
	}

	static CompoundTag captureLive(PathNavigation navigation) {
		CompoundTag data = new CompoundTag();
		for (Field field : fields) {
			if (!field.owner().isInstance(navigation)) continue;
			Object value = field.accessor().get(navigation);
			if (value == null && field.type() == BlockPos.class) continue;
			data.put(field.key(), encode(value));
		}
		return data;
	}

	static Consumer<PathNavigation> prepare(CompoundTag data, Class<? extends PathNavigation> type) {
		Map<String, Object> values = decode(data, type);
		List<Field> bindings = fields;
		return navigation -> {
			for (Field field : bindings) {
				if (field.owner().isInstance(navigation)) field.accessor().set(navigation, values.get(field.key()));
			}
		};
	}

	static Map<String, Object> decode(CompoundTag data, Class<? extends PathNavigation> type) {
		Map<String, Object> values = new LinkedHashMap<>();
		for (Field field : fields) {
			if (!field.owner().isAssignableFrom(type)) continue;
			Tag tag = data.get(field.key());
			if (tag == null && field.type() == BlockPos.class) continue;
			values.put(field.key(), decode(field, tag));
		}
		if (data.size() != values.size()) throw invalid("field count");
		return values;
	}

	@SuppressWarnings("removal") // The factories fold negative zero.
	private static Tag encode(Object value) {
		return switch (value) {
			case Integer number -> IntTag.valueOf(number);
			case Long number -> LongTag.valueOf(number);
			case Float number -> new FloatTag(number);
			case Double number -> new DoubleTag(number);
			case Boolean flag -> ByteTag.valueOf(flag);
			case Vec3i pos -> new IntArrayTag(new int[]{pos.getX(), pos.getY(), pos.getZ()});
			case Vec3 pos -> {
				ListTag coordinates = new ListTag();
				coordinates.add(new DoubleTag(pos.x()));
				coordinates.add(new DoubleTag(pos.y()));
				coordinates.add(new DoubleTag(pos.z()));
				yield coordinates;
			}
			case null, default -> throw invalid("value type");
		};
	}

	private static Object decode(Field field, Tag tag) {
		Class<?> type = field.type();
		if (type == int.class && tag instanceof IntTag value) return value.value();
		if (type == long.class && tag instanceof LongTag value) return value.value();
		if (type == float.class && tag instanceof FloatTag value) return value.value();
		if (type == double.class && tag instanceof DoubleTag value) return value.value();
		if (type == boolean.class && tag instanceof ByteTag value && (value.value() == 0 || value.value() == 1)) {
			return value.value() == 1;
		}
		if ((type == BlockPos.class || type == Vec3i.class) && tag instanceof IntArrayTag value) {
			int[] pos = value.getAsIntArray();
			if (pos.length == 3) return new BlockPos(pos[0], pos[1], pos[2]);
		}
		if (type == Vec3.class && tag instanceof ListTag pos && pos.size() == 3
			&& pos.get(0) instanceof DoubleTag x && pos.get(1) instanceof DoubleTag y
			&& pos.get(2) instanceof DoubleTag z) return new Vec3(x.value(), y.value(), z.value());
		throw invalid(field.key());
	}

	private static IllegalStateException invalid(String field) {
		return new IllegalStateException("invalid navigation runtime " + field);
	}
}
