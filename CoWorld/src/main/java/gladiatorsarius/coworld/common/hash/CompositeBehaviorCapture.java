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
import net.minecraft.world.entity.ai.behavior.OneShot;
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
	private static FieldAccessor triggerStatus;

	private CompositeBehaviorCapture() {
	}

	static void verify() throws AdapterAccessor.Mismatch {
		int site = EntityCapture.NAVIGATION_SITE;
		list = AdapterAccessor.field(site, GateBehavior.class, "behaviors", ShufflingList.class);
		entries = AdapterAccessor.field(site, ShufflingList.class, "entries", List.class);
		random = AdapterAccessor.field(site, ShufflingList.class, "random", RandomSource.class);
		status = AdapterAccessor.field(site, GateBehavior.class, "status", Behavior.Status.class);
		triggerStatus = AdapterAccessor.field(site, OneShot.class, "status", Behavior.Status.class);
	}

	static boolean supports(BehaviorControl<?> behavior) {
		return behavior.getClass() == GateBehavior.class || behavior.getClass() == RunOne.class
			|| isTriggerGate(behavior);
	}

	static String key(BehaviorControl<?> behavior) {
		return isTriggerGate(behavior) ? "trigger_gate" : "gate";
	}

	private static boolean isTriggerGate(BehaviorControl<?> behavior) {
		return behavior instanceof OneShot<?> && behavior instanceof TriggerGateAccess trigger
			&& trigger.coworld$triggerGate() != null;
	}

	static List<?> initialOrder(BehaviorControl<?> behavior) {
		if (behavior instanceof CompositeBehaviorAccess bridge && bridge.coworld$initialBehaviorOrder() != null) {
			return bridge.coworld$initialBehaviorOrder();
		}
		throw invalid();
	}

	static CompoundTag capture(BehaviorControl<?> gate, List<?> initial) {
		var nativeEntries = entries(gate);
		var byChild = index(nativeEntries, initial);
		int[] order = new int[nativeEntries.size()];
		for (int i = 0; i < order.length; i++) order[i] = byChild.get(nativeEntries.get(i).getData());
		var original = inOriginalOrder(nativeEntries, byChild);
		ListTag children = new ListTag();
		for (var entry : original) {
			if (!(entry.getData() instanceof BehaviorControl<?> child)) throw invalid();
			CompoundTag state = new CompoundTag();
			state.putString("class", child.getClass().getName());
			state.putInt("weight", entry.getWeight());
			if (supports(child)) {
				state.put(key(child), capture(child, initialOrder(child)));
			} else if (OneShotCapture.supports(child)) {
				state.put(OneShotCapture.key(child), OneShotCapture.capture(child));
			} else if (TimedBehaviorCapture.hasPersistentTimer(child)) {
				state.put("persistent_timer", TimedBehaviorCapture.capturePersistent(child));
			} else if (TimedBehaviorCapture.supports(child)) {
				if (child.getStatus() == Behavior.Status.RUNNING) {
					state.putLong("end_timestamp", TimedBehaviorCapture.deadline(child));
				}
			} else if (child.getStatus() != Behavior.Status.RUNNING) {
				// A child this build has no mapping for is skipped while it is not running: its entry names the class
				// and the weight and claims nothing about its state, and restore leaves the destination's own instance
				// as its brain built it. Declining here declined the whole chunk for a child that may well carry
				// nothing - and on a child server that stalled every unit the session owned. A running one still
				// declines: its state exists, cannot be carried, and a destination that ran it on invented state
				// would be a different world.
			} else {
				// Running right now, so its state exists and cannot be carried this tick; the next tail may find it idle,
				// which is why this one stays retryable.
				throw runningUnmapped(child);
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

	static Runnable prepare(BehaviorControl<?> gate, List<?> initial, Tag tag) {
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
			if (!(entry.getData() instanceof BehaviorControl<?> child)) throw invalid();
			if (!(children.get(i) instanceof CompoundTag childState)
				|| !StringTag.valueOf(child.getClass().getName()).equals(childState.get("class"))
				|| !IntTag.valueOf(entry.getWeight()).equals(childState.get("weight"))) throw invalid();
			if (supports(child) && childState.size() == 3) {
				restores.add(prepare(child, initialOrder(child), childState.get(key(child))));
			} else if (OneShotCapture.supports(child) && childState.size() == 3) {
				restores.add(OneShotCapture.prepare(child, childState.get(OneShotCapture.key(child))));
			} else if (TimedBehaviorCapture.hasPersistentTimer(child) && childState.size() == 3) {
				restores.add(TimedBehaviorCapture.preparePersistent(child, childState.get("persistent_timer")));
			} else if (TimedBehaviorCapture.supports(child) && !TimedBehaviorCapture.hasPersistentTimer(child)) {
				if (childState.size() == 3 && childState.get("end_timestamp") instanceof LongTag end) {
					restores.add(TimedBehaviorCapture.resume(child, end.value()));
				} else if (childState.size() != 2 || childState.contains("end_timestamp")) throw invalid();
			} else if (unmapped(child) && childState.size() == 2) {
				// A child this build has no mapping for, captured while it was not running: the entry names the class
				// and the weight and carries no state, so there is nothing to restore. An entry that carries one is
				// refused below, because this build could not have written it.
			} else {
				throw invalid(child);
			}
		}
		return () -> {
			RngCapture.restore(destinationRandom, rng);
			for (int i = 0; i < count; i++) nativeEntries.set(i, reordered.get(i));
			restores.forEach(Runnable::run);
			(isTriggerGate(gate) ? triggerStatus : status).set(gate,
				running.value() == 1 ? Behavior.Status.RUNNING : Behavior.Status.STOPPED);
		};
	}

	/** Whether no capture path covers this child, which is what restore reads to skip a stopped one's entry. */
	private static boolean unmapped(BehaviorControl<?> child) {
		return !supports(child) && !OneShotCapture.supports(child) && !TimedBehaviorCapture.hasPersistentTimer(child)
			&& !TimedBehaviorCapture.supports(child);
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
	private static List<ShufflingList.WeightedEntry<?>> entries(BehaviorControl<?> gate) {
		return (List<ShufflingList.WeightedEntry<?>>) entries.get(shuffleList(gate));
	}

	private static RandomSource random(BehaviorControl<?> gate) {
		return (RandomSource) random.get(shuffleList(gate));
	}

	private static Object shuffleList(BehaviorControl<?> gate) {
		return isTriggerGate(gate) ? ((TriggerGateAccess) gate).coworld$triggerGate() : list.get(gate);
	}

	private static AdapterStateUnmapped invalid() {
		return new AdapterStateUnmapped("invalid or unmapped composite brain behavior");
	}

	/**
	 * The same refusal for the one case that names the behavior: a gate child the mapping has no entry for. Without the
	 * class the line says a chunk could not be captured and nothing says which behavior the adapter is missing.
	 */
	private static AdapterStateUnmapped invalid(BehaviorControl<?> child) {
		return new AdapterStateUnmapped("invalid or unmapped composite brain behavior: "
			+ child.getClass().getName());
	}

	/**
	 * The refusal for a child the mapping has no entry for that is running at this tail, so its state exists and cannot
	 * be carried. It is not {@link AdapterStateUnmapped}: an idle child with no entry is skipped rather than refused, and
	 * the same child may be idle at the next tail, so this refusal can clear and a destination must keep the unit
	 * offerable rather than ending the attempt on it.
	 */
	private static IllegalStateException runningUnmapped(BehaviorControl<?> child) {
		return new IllegalStateException("invalid or unmapped composite brain behavior: " + child.getClass().getName());
	}
}
