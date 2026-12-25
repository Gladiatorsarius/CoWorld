package gladiatorsarius.coworld.common.hash;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.item.ItemEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

import static net.minecraft.world.entity.ai.memory.MemoryModuleType.*;

final class EntityMemoryCapture {
	private static final List<Binding> BINDINGS = List.of(
		new Binding(NEAREST_LIVING_ENTITIES, LivingEntity.class, true),
		new Binding(VISIBLE_VILLAGER_BABIES, LivingEntity.class, true),
		new Binding(NEAREST_PLAYERS, Player.class, true),
		new Binding(NEAREST_VISIBLE_PLAYER, Player.class, false),
		new Binding(NEAREST_VISIBLE_ATTACKABLE_PLAYER, Player.class, false),
		new Binding(NEAREST_VISIBLE_ATTACKABLE_PLAYERS, Player.class, true),
		new Binding(INTERACTION_TARGET, LivingEntity.class, false),
		new Binding(BREED_TARGET, AgeableMob.class, false),
		new Binding(HURT_BY_ENTITY, LivingEntity.class, false),
		new Binding(AVOID_TARGET, LivingEntity.class, false),
		new Binding(NEAREST_HOSTILE, LivingEntity.class, false),
		new Binding(NEAREST_ATTACKABLE, LivingEntity.class, false),
		new Binding(NEAREST_VISIBLE_ADULT, LivingEntity.class, false),
		new Binding(TEMPTING_PLAYER, Player.class, false),
		new Binding(NEAREST_TARGETABLE_PLAYER_NOT_WEARING_GOLD, Player.class, false),
		new Binding(NEAREST_VISIBLE_ZOMBIFIED, LivingEntity.class, false),
		new Binding(NEAREST_VISIBLE_NEMESIS, Mob.class, false),
		new Binding(NEAREST_VISIBLE_HUNTABLE_HOGLIN, Hoglin.class, false),
		new Binding(NEAREST_VISIBLE_BABY_HOGLIN, Hoglin.class, false),
		new Binding(NEARBY_ADULT_PIGLINS, AbstractPiglin.class, true),
		new Binding(NEAREST_VISIBLE_ADULT_PIGLINS, AbstractPiglin.class, true),
		new Binding(NEAREST_VISIBLE_WANTED_ITEM, ItemEntity.class, false),
		new Binding(NEAREST_PLAYER_HOLDING_WANTED_ITEM, Player.class, false),
		new Binding(ROAR_TARGET, LivingEntity.class, false));

	private record Binding(MemoryModuleType<?> type, Class<? extends Entity> entityType, boolean list) {
		String key() {
			return BuiltInRegistries.MEMORY_MODULE_TYPE.getResourceKey(type)
				.orElseThrow(EntityMemoryCapture::invalid).identifier().toString();
		}
	}

	private EntityMemoryCapture() {
	}

	static boolean capture(CompoundTag memories, MemoryModuleType<?> type, Object value, long ttl) {
		for (Binding binding : BINDINGS) {
			if (binding.type() != type) continue;
			CompoundTag entry = new CompoundTag();
			entry.put("value", encode(binding, value));
			entry.putLong("ttl", ttl);
			memories.put(binding.key(), entry);
			return true;
		}
		return false;
	}

	static Runnable prepare(Brain<?> brain, Tag tag, Function<UUID, ? extends Entity> lookup) {
		if (tag != null && !(tag instanceof CompoundTag)) throw invalid();
		CompoundTag memories = tag == null ? new CompoundTag() : (CompoundTag) tag;
		var commits = new ArrayList<Runnable>();
		int decoded = 0;
		for (Binding binding : BINDINGS) {
			Tag raw = memories.get(binding.key());
			boolean registered = brain.checkMemory(binding.type(), MemoryStatus.REGISTERED);
			if (raw == null) {
				if (registered) commits.add(() -> brain.eraseMemory(binding.type()));
				continue;
			}
			if (!registered || !(raw instanceof CompoundTag entry) || entry.size() != 2
				|| !(entry.get("ttl") instanceof LongTag lifetime)) throw invalid();
			Object value = decode(binding, entry.get("value"), lookup);
			commits.add(() -> install(brain, binding.type(), value, lifetime.value()));
			decoded++;
		}
		if (decoded != memories.size()) throw invalid();
		return () -> commits.forEach(Runnable::run);
	}

	private static Tag encode(Binding binding, Object value) {
		if (!binding.list()) return EntityCapture.uuidTag(binding.entityType().cast(value).getUUID());
		ListTag ids = new ListTag();
		for (Object item : (List<?>) value) ids.add(EntityCapture.uuidTag(binding.entityType().cast(item).getUUID()));
		return ids;
	}

	private static Object decode(Binding binding, Tag value, Function<UUID, ? extends Entity> lookup) {
		if (!binding.list()) return resolve(binding, value, lookup);
		if (!(value instanceof ListTag ids) || ids.isEmpty()) throw invalid();
		var entities = new ArrayList<Entity>(ids.size());
		for (Tag id : ids) entities.add(resolve(binding, id, lookup));
		return List.copyOf(entities);
	}

	private static Entity resolve(Binding binding, Tag value, Function<UUID, ? extends Entity> lookup) {
		Entity entity = EntityCapture.resolveEntityReference(value, lookup);
		if (!binding.entityType().isInstance(entity)) throw invalid();
		return entity;
	}

	@SuppressWarnings("unchecked") // The declared binding validates the concrete element type before restore.
	private static <T> void install(Brain<?> brain, MemoryModuleType<T> type, Object value, long ttl) {
		brain.setMemoryWithExpiry(type, (T) value, ttl);
	}

	private static IllegalStateException invalid() {
		return new IllegalStateException("invalid entity brain memory");
	}
}
