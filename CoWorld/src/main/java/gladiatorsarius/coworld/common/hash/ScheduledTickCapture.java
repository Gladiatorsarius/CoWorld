package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.hash.AdapterAccessor.FieldAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.ticks.LevelChunkTicks;
import net.minecraft.world.ticks.SavedTick;
import net.minecraft.world.ticks.ScheduledTick;
import net.minecraft.world.ticks.TickPriority;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.function.Function;

/**
 * Capture of {@code block_ticks} and {@code fluid_ticks}, per adapter.md. Reads the runtime queue
 * because saved NBT drops {@code subTickOrder}. Snapshot-time only.
 */
public final class ScheduledTickCapture {
	public static final int SITE = 4;

	private static FieldAccessor tickQueue;
	private static FieldAccessor pendingTicks;
	private static FieldAccessor ticksPerPosition;
	private static AdapterAccessor.MethodAccessor unpackTicks;
	private static volatile boolean verified;

	private ScheduledTickCapture() {
	}

	public static synchronized void verify() throws AdapterAccessor.Mismatch {
		if (verified) return;
		tickQueue = AdapterAccessor.field(SITE, LevelChunkTicks.class, "tickQueue", Queue.class);
		pendingTicks = AdapterAccessor.field(SITE, LevelChunkTicks.class, "pendingTicks", List.class);
		ticksPerPosition = AdapterAccessor.field(SITE, LevelChunkTicks.class, "ticksPerPosition", Set.class);
		unpackTicks = unpackAccessor();
		verified = true;
	}

	public static int captureBlockTicks(LevelChunk chunk, long captureTick, CanonicalWriter writer) {
		return capture("block_ticks", (LevelChunkTicks<Block>) chunk.getBlockTicks(), captureTick,
			ScheduledTickCapture::blockId, writer);
	}

	public static int captureFluidTicks(LevelChunk chunk, long captureTick, CanonicalWriter writer) {
		return capture("fluid_ticks", (LevelChunkTicks<Fluid>) chunk.getFluidTicks(), captureTick,
			ScheduledTickCapture::fluidId, writer);
	}

	public static LevelChunkTicks<Block> restoreBlockTicks(ChunkPos chunk, ListTag snapshot) {
		return restore(chunk, snapshot, id -> BuiltInRegistries.BLOCK.getOptional(id).orElse(null));
	}

	public static LevelChunkTicks<Fluid> restoreFluidTicks(ChunkPos chunk, ListTag snapshot) {
		return restore(chunk, snapshot, id -> BuiltInRegistries.FLUID.getOptional(id).orElse(null));
	}

	static <T> LevelChunkTicks<T> restore(ChunkPos chunk, ListTag snapshot, Function<Identifier, T> resolve) {
		LevelChunkTicks<T> restored = new LevelChunkTicks<>();
		for (Tag node : snapshot) {
			if (!(node instanceof CompoundTag tag) || tag.size() != 7
				|| !(tag.get("target") instanceof StringTag id)
				|| !(tag.get("x") instanceof IntTag x)
				|| !(tag.get("y") instanceof IntTag y)
				|| !(tag.get("z") instanceof IntTag z)
				|| !(tag.get("due_tick") instanceof LongTag due)
				|| !(tag.get("priority") instanceof IntTag priority)
				|| !(tag.get("order") instanceof LongTag order)) {
				throw new IllegalArgumentException("invalid scheduled tick fields");
			}
			Identifier target = Identifier.tryParse(id.value());
			if (target == null || !target.toString().equals(id.value())) {
				throw new IllegalArgumentException("invalid scheduled tick target");
			}
			T type = resolve.apply(target);
			if (type == null) throw new IllegalArgumentException("unknown scheduled tick target");
			TickPriority resolvedPriority = TickPriority.byValue(priority.value());
			if (resolvedPriority.getValue() != priority.value()) {
				throw new IllegalArgumentException("invalid scheduled tick priority");
			}
			schedule(chunk, restored, new ScheduledTick<>(type, new BlockPos(x.value(), y.value(), z.value()),
				due.value(), resolvedPriority, order.value()));
		}
		return restored;
	}

	public static <T> LevelChunkTicks<T> restore(ChunkPos chunk, List<ScheduledTick<T>> snapshot) {
		LevelChunkTicks<T> restored = new LevelChunkTicks<>();
		for (ScheduledTick<T> tick : snapshot) schedule(chunk, restored, tick);
		return restored;
	}

	private static <T> void schedule(ChunkPos chunk, LevelChunkTicks<T> restored, ScheduledTick<T> tick) {
		if (!BlockEventCapture.inChunk(tick.pos(), chunk.x(), chunk.z())) {
			throw new IllegalArgumentException("scheduled tick outside destination chunk");
		}
		if (restored.hasScheduledTick(tick.pos(), tick.type())) {
			throw new IllegalArgumentException("duplicate scheduled tick");
		}
		restored.schedule(tick);
	}

	/**
	 * The bundle's own method that turns a freshly loaded chunk's packed ticks into live rows.
	 *
	 * <p>One declared member, named by the accessor, and the site is fail-closed: a bundle that renames it leaves this
	 * resolver with nothing to bind and the store refuses at start rather than replacing a queue whose packed ticks
	 * were never unpacked. The two spellings are the ones this member has carried; a third would be a new decision,
	 * not a fallback.
	 */
	private static AdapterAccessor.MethodAccessor unpackAccessor() throws AdapterAccessor.Mismatch {
		AdapterAccessor.Mismatch missing = null;
		for (var name : List.of("unpackTicks", "unpack")) {
			try {
				return AdapterAccessor.method(SITE, LevelChunkTicks.class, name, void.class, long.class);
			} catch (AdapterAccessor.Mismatch mismatch) {
				missing = mismatch;
			}
		}
		if (missing != null) throw missing;
		throw new IllegalStateException("no unpack member on LevelChunkTicks");
	}

	/**
	 * Unpacks the packed ticks a chunk still carries from its save, at the paused tail it is restored on.
	 *
	 * <p>A chunk the server has not ticked yet keeps its scheduled ticks packed, and the native dedup index only
	 * describes live rows, so a replacement proved against that index cannot start while ticks are still packed. This
	 * is the vanilla unpack, called at the moment vanilla would have called it, and it changes nothing the replacement
	 * then does not overwrite.
	 */
	static void unpack(LevelChunkTicks<?> container, long currentTick) {
		ensureVerified();
		unpackTicks.invoke(container, currentTick);
	}

	static void requireNoPending(LevelChunkTicks<?> container) {
		ensureVerified();
		var pending = (List<?>) pendingTicks.get(container);
		if (pending != null && !pending.isEmpty()) {
			throw new IllegalStateException("native scheduled queue has packed ticks not yet unpacked");
		}
	}

	private record TickIdentity(BlockPos position, Object target) {}

	/** Resident, unpacked queues need a one-to-one match between active rows and the native dedup index. */
	static <T> void requireDedupIndex(LevelChunkTicks<T> container, List<ScheduledTick<T>> rows) {
		ensureVerified();
		if (((Set<?>) ticksPerPosition.get(container)).size() != rows.size()) {
			throw new IllegalStateException("native scheduled dedup index size does not match active queue");
		}
		var keys = new HashSet<TickIdentity>();
		for (var tick : rows) {
			if (!keys.add(new TickIdentity(tick.pos(), tick.type())) || !container.hasScheduledTick(tick.pos(), tick.type())) {
				throw new IllegalStateException("native scheduled dedup index does not match active queue");
			}
		}
	}

	@SuppressWarnings("unchecked")
	static <T> int capture(String root, LevelChunkTicks<T> ticks, long captureTick,
							Function<T, String> target, CanonicalWriter writer) {
		ensureVerified();
		List<ScheduledTick<T>> all = new ArrayList<>((Queue<ScheduledTick<T>>) tickQueue.get(ticks));
		addPending(all, (List<SavedTick<T>>) pendingTicks.get(ticks), captureTick);
		return write(root, all, target, writer);
	}

	static <T> void addPending(List<ScheduledTick<T>> out, List<SavedTick<T>> pending,
							   long captureTick) {
		if (pending == null) return;
		int order = -pending.size();
		for (SavedTick<T> saved : pending) {
			out.add(saved.unpack(captureTick, order++));
		}
	}

	static <T> int write(String root, List<ScheduledTick<T>> ticks, Function<T, String> target,
						  CanonicalWriter writer) {
		sort(ticks);
		writer.beginList(root);
		for (ScheduledTick<T> tick : ticks) {
			String id = target.apply(tick.type());
			if (id == null) throw new IllegalStateException("tick target not registered");
			writeEntry(writer, id, tick);
		}
		writer.end();
		return ticks.size();
	}

	static void writeEntry(CanonicalWriter writer, String target, ScheduledTick<?> tick) {
		BlockPos pos = tick.pos();
		writer.addCompound();
		writer.putString("target", target)
			.putInt("x", pos.getX())
			.putInt("y", pos.getY())
			.putInt("z", pos.getZ())
			.putLong("due_tick", tick.triggerTick())
			.putInt("priority", tick.priority().getValue())
			.putLong("order", tick.subTickOrder());
		writer.end();
	}

	static <T> void sort(List<ScheduledTick<T>> ticks) {
		ticks.sort(ScheduledTick.DRAIN_ORDER);
	}

	private static String blockId(Block block) {
		return BuiltInRegistries.BLOCK.getResourceKey(block)
			.map(ResourceKey::identifier).map(Object::toString).orElse(null);
	}

	private static String fluidId(Fluid fluid) {
		return BuiltInRegistries.FLUID.getResourceKey(fluid)
			.map(ResourceKey::identifier).map(Object::toString).orElse(null);
	}

	private static void ensureVerified() {
		if (verified) return;
		try {
			verify();
		} catch (AdapterAccessor.Mismatch mismatch) {
			throw new IllegalStateException("accessor mismatch site=" + mismatch.site()
				+ " target=" + mismatch.target() + " member=" + mismatch.member(), mismatch);
		}
	}
}
