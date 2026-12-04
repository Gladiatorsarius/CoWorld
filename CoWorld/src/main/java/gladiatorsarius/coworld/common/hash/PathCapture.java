package gladiatorsarius.coworld.common.hash;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

final class PathCapture {
	private static final Map<String, PathType> TYPES = pathTypes();

	private PathCapture() {
	}

	@SuppressWarnings("removal") // FloatTag.valueOf folds negative zero.
	static CompoundTag capture(Path path) {
		Node end = path.getEndNode();
		float distance = end == null ? Float.MAX_VALUE : end.distanceManhattan(path.getTarget());
		if (path.getDistToTarget() != distance || path.getNextNodeIndex() < 0
			|| path.getNextNodeIndex() > path.getNodeCount()) throw invalid();

		ListTag nodes = new ListTag();
		for (int index = 0; index < path.getNodeCount(); index++) {
			Node node = path.getNode(index);
			if (node.getClass() != Node.class || node.type == null) throw invalid();
			CompoundTag entry = new CompoundTag();
			entry.put("pos", position(node.x, node.y, node.z));
			entry.putString("type", name(node.type));
			entry.put("cost_malus", new FloatTag(node.costMalus));
			nodes.add(entry);
		}
		BlockPos target = path.getTarget();
		CompoundTag data = new CompoundTag();
		data.put("nodes", nodes);
		data.put("target", position(target.getX(), target.getY(), target.getZ()));
		data.putInt("next_node_index", path.getNextNodeIndex());
		data.putBoolean("reached", path.canReach());
		return data;
	}

	static Path read(Tag tag) {
		if (!(tag instanceof CompoundTag data) || data.size() != 4
			|| !(data.get("nodes") instanceof ListTag nodes)
			|| !(data.get("next_node_index") instanceof IntTag index)
			|| index.value() < 0 || index.value() > nodes.size()
			|| !(data.get("reached") instanceof ByteTag reached)
			|| (reached.value() != 0 && reached.value() != 1)) throw invalid();
		BlockPos target = readPosition(data.get("target"));
		var decoded = new ArrayList<Node>(nodes.size());
		for (Tag element : nodes) {
			if (!(element instanceof CompoundTag node) || node.size() != 3
				|| !(node.get("type") instanceof StringTag type)
				|| !(node.get("cost_malus") instanceof FloatTag cost)) throw invalid();
			PathType pathType = TYPES.get(type.value());
			if (pathType == null) throw invalid();
			BlockPos pos = readPosition(node.get("pos"));
			Node result = new Node(pos.getX(), pos.getY(), pos.getZ());
			result.type = pathType;
			result.costMalus = cost.value();
			decoded.add(result);
		}
		Path path = new Path(decoded, target, reached.value() == 1);
		path.setNextNodeIndex(index.value());
		return path;
	}

	private static IntArrayTag position(int x, int y, int z) {
		return new IntArrayTag(new int[]{x, y, z});
	}

	private static BlockPos readPosition(Tag tag) {
		if (!(tag instanceof IntArrayTag pos)) throw invalid();
		int[] coordinates = pos.getAsIntArray();
		if (coordinates.length != 3) throw invalid();
		return new BlockPos(coordinates[0], coordinates[1], coordinates[2]);
	}

	private static Map<String, PathType> pathTypes() {
		var types = new HashMap<String, PathType>();
		for (PathType type : PathType.values()) types.put(name(type), type);
		return Map.copyOf(types);
	}

	private static String name(PathType type) {
		return "minecraft:" + type.name().toLowerCase(Locale.ROOT);
	}

	private static IllegalStateException invalid() {
		return new IllegalStateException("invalid brain path");
	}
}
