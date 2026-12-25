package gladiatorsarius.coworld.common.hash;

import it.unimi.dsi.fastutil.objects.Object2BooleanMap;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.memory.NearestVisibleLivingEntities;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

final class VisibilityMemoryCapture {
	private VisibilityMemoryCapture() {
	}

	static CompoundTag capture(NearestVisibleLivingEntities memory) {
		CompoundTag result = new CompoundTag();
		ListTag nearby = new ListTag();
		ListTag cached = new ListTag();
		if (memory != NearestVisibleLivingEntities.empty()) {
			var cache = cache(memory);
			int captured = 0;
			for (LivingEntity entity : memory.nearbyEntities()) {
				nearby.add(EntityCapture.uuidTag(entity.getUUID()));
				if (!cache.containsKey(entity)) continue;
				CompoundTag entry = new CompoundTag();
				entry.put("uuid", EntityCapture.uuidTag(entity.getUUID()));
				entry.putBoolean("visible", cache.getBoolean(entity));
				cached.add(entry);
				captured++;
			}
			if (captured != cache.size()) throw invalid();
		}
		result.put("nearby", nearby);
		result.put("cached", cached);
		return result;
	}

	static NearestVisibleLivingEntities read(Tag tag, LivingEntity owner, Function<UUID, ? extends Entity> lookup) {
		if (!(tag instanceof CompoundTag state) || state.size() != 2
			|| !(state.get("nearby") instanceof ListTag nearby)
			|| !(state.get("cached") instanceof ListTag cached)) throw invalid();
		if (nearby.isEmpty() && cached.isEmpty()) return NearestVisibleLivingEntities.empty();
		Map<UUID, Integer> positions = new LinkedHashMap<>();
		for (Tag entry : nearby) {
			if (positions.putIfAbsent(EntityCapture.readUuid(entry), positions.size()) != null) throw invalid();
		}
		Map<UUID, Boolean> visibility = new LinkedHashMap<>();
		int previous = -1;
		for (Tag element : cached) {
			if (!(element instanceof CompoundTag entry) || entry.size() != 2
				|| !(entry.get("visible") instanceof ByteTag flag) || (flag.value() != 0 && flag.value() != 1)) throw invalid();
			UUID id = EntityCapture.readUuid(entry.get("uuid"));
			Integer position = positions.get(id);
			if (position == null || position <= previous) throw invalid();
			visibility.put(id, flag.value() == 1);
			previous = position;
		}
		if (owner == null || !(owner.level() instanceof ServerLevel level)) throw invalid();
		var entities = new ArrayList<LivingEntity>(positions.size());
		for (Tag id : nearby) entities.add(EntityCapture.resolveTarget(id, lookup));
		var restored = new NearestVisibleLivingEntities(level, owner, List.copyOf(entities));
		var cache = cache(restored);
		visibility.forEach((id, visible) -> cache.put(entities.get(positions.get(id)), visible.booleanValue()));
		return restored;
	}

	private static Object2BooleanMap<LivingEntity> cache(NearestVisibleLivingEntities memory) {
		if (memory instanceof VisibilityMemoryAccess bridge && bridge.coworld$visibilityCache() != null) {
			return bridge.coworld$visibilityCache();
		}
		throw invalid();
	}

	private static IllegalStateException invalid() {
		return new IllegalStateException("invalid or unmapped visibility memory cache");
	}
}
