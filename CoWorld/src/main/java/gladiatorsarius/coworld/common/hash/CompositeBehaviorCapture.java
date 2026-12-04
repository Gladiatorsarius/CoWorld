package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.hash.AdapterAccessor.FieldAccessor;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.behavior.GateBehavior;
import net.minecraft.world.entity.ai.behavior.RunOne;
import net.minecraft.world.entity.ai.behavior.ShufflingList;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

final class CompositeBehaviorCapture {
	private static FieldAccessor list;
	private static FieldAccessor entries;
	private static FieldAccessor random;
	private static FieldAccessor status;

	private CompositeBehaviorCapture() {
	}

	static void verify() throws AdapterAccessor.Mismatch {
		int site = EntityCapture.NAVIGATION_SITE;
		list = AdapterAccessor.field(site, GateBehavior.class, "behaviors", ShufflingList.class);
		entries = AdapterAccessor.field(site, ShufflingList.class, "entries", List.class);
		random = AdapterAccessor.field(site, ShufflingList.class, "random", RandomSource.class);
		status = AdapterAccessor.field(site, GateBehavior.class, "status", Behavior.Status.class);
	}

	static boolean supports(BehaviorControl<?> behavior) {
		return behavior.getClass() == GateBehavior.class || behavior.getClass() == RunOne.class;
	}

	static List<?> initialOrder(BehaviorControl<?> behavior) {
		if (behavior instanceof CompositeBehaviorAccess bridge && bridge.coworld$initialBehaviorOrder() != null) {
			return bridge.coworld$initialBehaviorOrder();
		}
		throw invalid();
	}

	static CompoundTag capture(GateBehavior<?> gate, List<?> initial) {
		var nativeEntries = entries(gate);
		var byChild = index(nativeEntries, initial);
		int[] order = new int[nativeEntries.size()];
		for (int i = 0; i < order.length; i++) order[i] = byChild.get(nativeEntries.get(i).getData());
		var original = inOriginalOrder(nativeEntries, byChild);
		ListTag children = new ListTag();
		for (var entry : original) {
			BehaviorControl<?> child = (BehaviorControl<?>) entry.getData();
			CompoundTag state = new CompoundTag();
			state.putString("class", child.getClass().getName());
			state.putInt("weight", entry.getWeight());
			if (supports(child)) {
				state.put("gate", capture((GateBehavior<?>) child, initialOrder(child)));
			} else if (PoiStrollCapture.supports(child)) {
				state.put("poi_stroll", PoiStrollCapture.capture(child));
			} else if (TimedBehaviorCapture.supports(child)) {
				if (child.getStatus() == Behavior.Status.RUNNING) {
					state.putLong("end_timestamp", TimedBehaviorCapture.deadline(child));
				}
			} else {
				throw invalid();
			}
			children.add(state);
		}
		CompoundTag state = new CompoundTag();
		state.putBoolean("running", gate.getStatus() == Behavior.Status.RUNNING);
		CompoundTag rng = new CompoundTag();
		RngCapture.capture(random(gate)).orElseThrow(CompositeBehaviorCapture::invalid).writeTo(rng);
		state.put("random", rng);
		state.putIntArray("order", order);
		state.put("children", children);
		return state;
	}

	static Runnable prepare(GateBehavior<?> gate, List<?> initial, Tag tag) {
		if (!(tag instanceof CompoundTag state) || state.size() != 4
			|| !(state.get("running") instanceof ByteTag running) || (running.value() != 0 && running.value() != 1)
			|| !(state.get("random") instanceof CompoundTag randomTag)
			|| !(state.get("order") instanceof IntArrayTag order)
			|| !(state.get("children") instanceof ListTag children)) throw invalid();
		List<ShufflingList.WeightedEntry<?>> nativeEntries = entries(gate);
		var original = inOriginalOrder(nativeEntries, index(nativeEntries, initial));
		int[] indices = order.getAsIntArray();
		int count = original.size();
		if (indices.length != count || children.size() != count) throw invalid();
		var reordered = new ArrayList<ShufflingList.WeightedEntry<?>>(count);
		boolean[] used = new boolean[count];
		for (int index : indices) {
			if (index < 0 || index >= count || used[index]) throw invalid();
			used[index] = true;
			reordered.add(original.get(index));
		}
		RandomSource destinationRandom = random(gate);
		RngCapture.State rng = RngCapture.State.read(randomTag);
		if (!RngCapture.capture(destinationRandom).orElseThrow(CompositeBehaviorCapture::invalid).kind().equals(rng.kind())) {
			throw invalid();
		}
		List<Runnable> restores = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			var entry = original.get(i);
			BehaviorControl<?> child = (BehaviorControl<?>) entry.getData();
			if (!(children.get(i) instanceof CompoundTag childState)
				|| !StringTag.valueOf(child.getClass().getName()).equals(childState.get("class"))
				|| !IntTag.valueOf(entry.getWeight()).equals(childState.get("weight"))) throw invalid();
			if (supports(child) && childState.size() == 3) {
				restores.add(prepare((GateBehavior<?>) child, initialOrder(child), childState.get("gate")));
			} else if (PoiStrollCapture.supports(child) && childState.size() == 3) {
				restores.add(PoiStrollCapture.prepare(child, childState.get("poi_stroll")));
			} else if (TimedBehaviorCapture.supports(child)) {
				if (childState.size() == 3 && childState.get("end_timestamp") instanceof LongTag end) {
					restores.add(TimedBehaviorCapture.resume(child, end.value()));
				} else if (childState.size() != 2 || childState.contains("end_timestamp")) throw invalid();
			} else {
				throw invalid();
			}
		}
		return () -> {
			RngCapture.restore(destinationRandom, rng);
			for (int i = 0; i < count; i++) nativeEntries.set(i, reordered.get(i));
			restores.forEach(Runnable::run);
			status.set(gate, running.value() == 1 ? Behavior.Status.RUNNING : Behavior.Status.STOPPED);
		};
	}

	private static Map<Object, Integer> index(List<ShufflingList.WeightedEntry<?>> nativeEntries, List<?> initial) {
		if (nativeEntries.size() != initial.size()) throw invalid();
		Map<Object, Integer> indexes = new IdentityHashMap<>();
		for (int i = 0; i < initial.size(); i++) {
			if (indexes.put(initial.get(i), i) != null) throw invalid();
		}
		for (var entry : nativeEntries) {
			if (!indexes.containsKey(entry.getData())) throw invalid();
		}
		return indexes;
	}

	private static List<ShufflingList.WeightedEntry<?>> inOriginalOrder(
		List<ShufflingList.WeightedEntry<?>> runtime, Map<Object, Integer> indexes) {
		var result = new ArrayList<>(runtime);
		for (var entry : runtime) result.set(indexes.get(entry.getData()), entry);
		return result;
	}

	@SuppressWarnings("unchecked")
	private static List<ShufflingList.WeightedEntry<?>> entries(GateBehavior<?> gate) {
		return (List<ShufflingList.WeightedEntry<?>>) entries.get(list.get(gate));
	}

	private static RandomSource random(GateBehavior<?> gate) {
		return (RandomSource) random.get(list.get(gate));
	}

	private static IllegalStateException invalid() {
		return new IllegalStateException("invalid or unmapped composite brain behavior");
	}
}
