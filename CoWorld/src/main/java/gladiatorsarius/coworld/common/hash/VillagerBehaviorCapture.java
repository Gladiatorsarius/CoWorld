package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.hash.AdapterAccessor.FieldAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.behavior.GiveGiftToHero;
import net.minecraft.world.entity.ai.behavior.HarvestFarmland;
import net.minecraft.world.entity.ai.behavior.JumpOnBed;
import net.minecraft.world.entity.ai.behavior.TradeWithVillager;
import net.minecraft.world.entity.ai.behavior.UseBonemeal;
import net.minecraft.world.item.Item;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static gladiatorsarius.coworld.common.hash.VillagerBehaviorCapture.Kind.*;

/** Extra continuation state for named villager behaviors. */
final class VillagerBehaviorCapture {
	private record Member(String key, FieldAccessor field, Kind kind) {}

	enum Kind {
		INT(int.class), LONG(long.class), POSITION(BlockPos.class), OPTIONAL_POSITION(Optional.class),
		POSITION_LIST(List.class), ITEM_SET(Set.class);

		final Class<?> fieldType;

		Kind(Class<?> fieldType) {
			this.fieldType = fieldType;
		}
	}

	private static Map<Class<?>, List<Member>> models;

	private VillagerBehaviorCapture() {}

	static void verifySites() throws AdapterAccessor.Mismatch {
		var jump = JumpOnBed.class;
		var harvest = HarvestFarmland.class;
		var bone = UseBonemeal.class;
		var trade = TradeWithVillager.class;
		models = Map.of(jump, List.of(
			member(jump, "target_bed", "targetBed", POSITION),
			member(jump, "reach_time", "remainingTimeToReachBed", INT),
			member(jump, "jumps", "remainingJumps", INT),
			member(jump, "jump_cooldown", "remainingCooldownUntilNextJump", INT)),
			harvest, List.of(
				member(harvest, "target", "aboveFarmlandPos", POSITION),
				member(harvest, "next_start", "nextOkStartTime", LONG),
				member(harvest, "time_worked", "timeWorkedSoFar", INT),
				member(harvest, "candidates", "validFarmlandAroundVillager", POSITION_LIST)),
			bone, List.of(
				member(bone, "crop", "cropPos", OPTIONAL_POSITION),
				member(bone, "next_work", "nextWorkCycleTime", LONG),
				member(bone, "last_session", "lastBonemealingSession", LONG),
				member(bone, "time_worked", "timeWorkedSoFar", INT)),
			trade, List.of(member(trade, "items", "trades", ITEM_SET)),
			GiveGiftToHero.class, List.of(member(GiveGiftToHero.class, "gift_cooldown", "timeUntilNextGift", INT)));
	}

	private static Member member(Class<?> owner, String key, String field, Kind kind) throws AdapterAccessor.Mismatch {
		return new Member(key, AdapterAccessor.field(EntityCapture.NAVIGATION_SITE, owner, field, kind.fieldType), kind);
	}

	static boolean supports(BehaviorControl<?> behavior) {
		return models.containsKey(behavior.getClass());
	}

	static CompoundTag capture(BehaviorControl<?> behavior) {
		var state = new CompoundTag();
		for (Member member : models.get(behavior.getClass())) {
			state.put(member.key(), encode(member.kind(), member.field().get(behavior)));
		}
		return state;
	}

	static Runnable prepare(BehaviorControl<?> behavior, Tag value) {
		var members = models.get(behavior.getClass());
		if (!(value instanceof CompoundTag state) || state.size() != members.size()) throw invalid();
		var changes = new ArrayList<Runnable>(members.size());
		for (Member member : members) {
			Object decoded = decode(member.kind(), state.get(member.key()));
			changes.add(member.kind() == POSITION_LIST
				? replacePositions(member.field().get(behavior), decoded)
				: () -> member.field().set(behavior, decoded));
		}
		return () -> changes.forEach(Runnable::run);
	}

	@SuppressWarnings("unchecked")
	private static Runnable replacePositions(Object destination, Object decoded) {
		var target = (List<BlockPos>) destination;
		var positions = (List<BlockPos>) decoded;
		return () -> {
			target.clear();
			target.addAll(positions);
		};
	}

	private static Tag encode(Kind kind, Object value) {
		return switch (kind) {
			case INT -> IntTag.valueOf((int) value);
			case LONG -> LongTag.valueOf((long) value);
			case POSITION -> position((BlockPos) value);
			case OPTIONAL_POSITION -> position((BlockPos) ((Optional<?>) value).orElse(null));
			case POSITION_LIST -> {
				var tags = new ListTag();
				for (Object point : (List<?>) value) tags.add(position((BlockPos) point));
				yield tags;
			}
			case ITEM_SET -> {
				var tags = new ListTag();
				((Set<?>) value).stream().map(item -> BuiltInRegistries.ITEM.getKey((Item) item))
					.map(Identifier::toString).sorted().map(StringTag::valueOf).forEach(tags::add);
				yield tags;
			}
		};
	}

	private static Object decode(Kind kind, Tag value) {
		return switch (kind) {
			case INT -> {
				if (!(value instanceof IntTag number)) throw invalid();
				yield number.value();
			}
			case LONG -> {
				if (!(value instanceof LongTag number)) throw invalid();
				yield number.value();
			}
			case POSITION -> readPosition(value, true);
			case OPTIONAL_POSITION -> Optional.ofNullable(readPosition(value, true));
			case POSITION_LIST -> {
				if (!(value instanceof ListTag tags)) throw invalid();
				var positions = new ArrayList<BlockPos>(tags.size());
				for (Tag item : tags) positions.add(readPosition(item, false));
				yield positions;
			}
			case ITEM_SET -> {
				if (!(value instanceof ListTag tags)) throw invalid();
				Set<Item> items = new LinkedHashSet<>();
				String previous = null;
				for (Tag item : tags) {
					if (!(item instanceof StringTag name) || previous != null && previous.compareTo(name.value()) >= 0) throw invalid();
					var id = Identifier.tryParse(name.value());
					if (id == null || !id.toString().equals(name.value())) throw invalid();
					items.add(BuiltInRegistries.ITEM.getOptional(id).orElseThrow(VillagerBehaviorCapture::invalid));
					previous = name.value();
				}
				yield items;
			}
		};
	}

	private static IntArrayTag position(BlockPos point) {
		return new IntArrayTag(point == null ? new int[0] : new int[]{point.getX(), point.getY(), point.getZ()});
	}

	private static BlockPos readPosition(Tag value, boolean nullable) {
		if (value instanceof IntArrayTag coordinates) {
			int[] xyz = coordinates.getAsIntArray();
			if (nullable && xyz.length == 0) return null;
			if (xyz.length == 3) return new BlockPos(xyz[0], xyz[1], xyz[2]);
		}
		throw invalid();
	}

	private static IllegalStateException invalid() {
		return new IllegalStateException("invalid villager behavior continuation state");
	}
}
