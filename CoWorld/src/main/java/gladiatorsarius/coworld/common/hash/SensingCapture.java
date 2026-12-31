package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.hash.AdapterAccessor.FieldAccessor;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.ai.sensing.Sensing;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.IntFunction;

final class SensingCapture {
	private static FieldAccessor seen;
	private static FieldAccessor unseen;

	private SensingCapture() {
	}

	static void verifySites() throws AdapterAccessor.Mismatch {
		seen = AdapterAccessor.field(EntityCapture.NAVIGATION_SITE, Sensing.class, "seen", IntSet.class);
		unseen = AdapterAccessor.field(EntityCapture.NAVIGATION_SITE, Sensing.class, "unseen", IntSet.class);
	}

	static CompoundTag capture(Sensing sensing, IntFunction<UUID> lookup) {
		CompoundTag result = new CompoundTag();
		Set<UUID> visited = new HashSet<>();
		result.put("seen", encode((IntSet) seen.get(sensing), lookup, visited));
		result.put("unseen", encode((IntSet) unseen.get(sensing), lookup, visited));
		return result;
	}

	static Runnable prepare(Sensing sensing, CompoundTag snapshot, Function<UUID, OptionalInt> lookup) {
		if (snapshot.size() != 2) throw invalid();
		Set<UUID> visited = new HashSet<>();
		IntSet confirmed = decode(snapshot.get("seen"), lookup, visited);
		IntSet occluded = decode(snapshot.get("unseen"), lookup, visited);
		for (int id : confirmed) {
			if (occluded.contains(id)) throw invalid();
		}
		return () -> {
			replace((IntSet) seen.get(sensing), confirmed);
			replace((IntSet) unseen.get(sensing), occluded);
		};
	}

	private static ListTag encode(IntSet cache, IntFunction<UUID> lookup, Set<UUID> visited) {
		var ids = new ArrayList<UUID>(cache.size());
		for (var it = cache.iterator(); it.hasNext();) {
			UUID id = lookup.apply(it.nextInt());
			if (id == null) continue;
			if (!visited.add(id)) throw invalid();
			ids.add(id);
		}
		ids.sort(EntityCapture.UNSIGNED_UUID);
		ListTag result = new ListTag();
		for (UUID id : ids) result.add(EntityCapture.uuidTag(id));
		return result;
	}

	private static IntSet decode(Tag tag, Function<UUID, OptionalInt> lookup, Set<UUID> visited) {
		if (!(tag instanceof ListTag values)) throw invalid();
		IntSet ids = new IntOpenHashSet(values.size());
		UUID previous = null;
		for (Tag value : values) {
			UUID id = EntityCapture.readUuid(value);
			if (!visited.add(id) || (previous != null && EntityCapture.UNSIGNED_UUID.compare(previous, id) >= 0)) throw invalid();
			OptionalInt resolved = lookup.apply(id);
			if (resolved.isPresent() && !ids.add(resolved.getAsInt())) throw invalid();
			previous = id;
		}
		return ids;
	}

	private static void replace(IntSet target, IntSet values) {
		target.clear();
		target.addAll(values);
	}

	private static IllegalStateException invalid() {
		return new IllegalStateException("invalid sensing cache");
	}
}
