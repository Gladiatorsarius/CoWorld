package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.hash.AdapterAccessor.FieldAccessor;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockEventData;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/**
 * Capture of {@code extra.block_events}, per adapter.md. Site category 3 reads the boundary
 * queues. A non-empty reschedule queue is a boundary violation and fails closed.
 */
public final class BlockEventCapture {
	public static final int SITE = 3;
	/**
	 * The most boundary block events one unit may carry. The queue is level-global and dispatched on the next tick, and
	 * the install path is fed by relayed sub-server snapshots, so an uncapped list would let a modified client queue an
	 * unbounded amount of work for the whole level. A chunk that legitimately needs more than this is a bug, not a
	 * snapshot.
	 */
	static final int MAX_EVENTS = 256;

	private static FieldAccessor blockEvents;
	private static FieldAccessor blockEventsToReschedule;
	private static volatile boolean verified;

	private BlockEventCapture() {
	}

	public static synchronized void verify() throws AdapterAccessor.Mismatch {
		if (verified) return;
		blockEvents = AdapterAccessor.field(SITE, ServerLevel.class, "blockEvents",
			ObjectLinkedOpenHashSet.class);
		blockEventsToReschedule = AdapterAccessor.field(SITE, ServerLevel.class,
			"blockEventsToReschedule", List.class);
		verified = true;
	}

	@SuppressWarnings("unchecked")
	public static void capture(Level level, ChunkPos chunk, CanonicalWriter writer) {
		if (!(level instanceof ServerLevel server)) {
			// Client levels execute block events immediately and keep no boundary queue.
			writer.beginList("block_events").end();
			return;
		}
		ensureVerified();
		requireEmptyReschedule((List<BlockEventData>) blockEventsToReschedule.get(server));
		write((Set<BlockEventData>) blockEvents.get(server), chunk.x(), chunk.z(),
			event -> blockId(event.block()), writer);
	}

	/**
	 * Replaces the native ordered block events of one resident singleton at the caller-owned pause and completed
	 * tail. The caller must establish the current attempt and keep simulation paused if replacement fails.
	 * Other chunks retain their relative event order; the wire field does not preserve interleaving with them.
	 * This neither installs other snapshot state nor grants permission to tick.
	 */
	@SuppressWarnings("unchecked")
	public static void replaceAtPausedTickTail(ServerLevel level, LevelChunk target, SnapshotEnvelopeBatch batch) {
		var position = target.getPos();
		if (!level.getServer().isSameThread() || level.isHandlingTick() || target.getLevel() != level
			|| level.getChunkSource().getChunkNow(position.x(), position.z()) != target) {
			throw new IllegalStateException("not the resident destination chunk at its paused block-event boundary");
		}
		if (!batch.unit().dimension().equals(level.dimension().identifier()) || !batch.unit().chunks().equals(Set.of(position))) {
			throw new IllegalArgumentException("native block event restore requires the exact singleton unit");
		}
		var snapshot = batch.copyBlockEventRows(position);
		if (snapshot.completedTick() != level.getGameTime()) throw new IllegalArgumentException("native block event restore tick mismatch");
		if (SnapshotAdapter.load().isEmpty()) throw new IllegalStateException("snapshot adapter unavailable");
		var reschedule = (List<BlockEventData>) blockEventsToReschedule.get(level);
		requireEmptyReschedule(reschedule);
		var queue = (ObjectLinkedOpenHashSet<BlockEventData>) blockEvents.get(level);
		// Nothing to do, and nothing to allocate: no rows to add and no queued event in this chunk.
		if (snapshot.events().isEmpty()
			&& queue.stream().noneMatch(event -> inChunk(event.pos(), position.x(), position.z()))) {
			return;
		}
		var incoming = decode(snapshot.events(), id -> BuiltInRegistries.BLOCK.getOptional(id).orElse(null));
		var original = List.copyOf(queue);
		var expected = replacementOrder(original, position, incoming);
		if (original.equals(expected)) return;
		try {
			queue.removeIf(event -> inChunk(event.pos(), position.x(), position.z()));
			// The queue is written directly rather than through level.blockEvent(). That call does queue a row whose
			// block state does not match - it is dropped later, at dispatch - so it would not lose the event here, but
			// it would queue it outside this chunk's own rows: adapter.md requires only that chunk's events to be
			// replaced, and a level-wide call cannot promise that.
			queue.addAll(incoming);
			requireQueue(queue, reschedule, expected);
		} catch (RuntimeException failure) {
			try {
				queue.clear();
				queue.addAll(original);
				requireQueue(queue, reschedule, original);
			} catch (RuntimeException rollback) {
				failure.addSuppressed(rollback);
				throw new IllegalStateException("native block event rollback failed; keep the destination paused", failure);
			}
			throw new IllegalStateException("native block event replacement failed and was rolled back", failure);
		}
	}

	private static void requireQueue(ObjectLinkedOpenHashSet<BlockEventData> queue, List<BlockEventData> reschedule,
			List<BlockEventData> expected) {
		requireEmptyReschedule(reschedule);
		if (!List.copyOf(queue).equals(expected)) throw new IllegalStateException("native block event queue does not match expected order");
	}

	static void requireEmptyReschedule(List<BlockEventData> reschedule) {
		// A reschedule queue is a refusal of the snapshot, not a failure of the write: nothing has been written when the
		// capture or the validation sees it, so it is an IllegalArgumentException and the install logs it as a refusal.
		if (!reschedule.isEmpty()) throw new IllegalArgumentException("block events to reschedule");
	}

	static List<BlockEventData> decode(ListTag snapshot, Function<Identifier, Block> resolve) {
		if (snapshot.size() > MAX_EVENTS) {
			throw new IllegalArgumentException(
				"too many boundary block events: " + snapshot.size() + " over " + MAX_EVENTS);
		}
		List<BlockEventData> events = new ArrayList<>(snapshot.size());
		for (Tag node : snapshot) {
			if (!(node instanceof CompoundTag tag) || tag.size() != 6
				|| !(tag.get("block") instanceof StringTag id)
				|| !(tag.get("x") instanceof IntTag x)
				|| !(tag.get("y") instanceof IntTag y)
				|| !(tag.get("z") instanceof IntTag z)
				|| !(tag.get("param_a") instanceof IntTag a)
				|| !(tag.get("param_b") instanceof IntTag b)) {
				throw new IllegalArgumentException("invalid block event fields");
			}
			Identifier target = Identifier.tryParse(id.value());
			if (target == null || !target.toString().equals(id.value())) {
				throw new IllegalArgumentException("invalid block event id");
			}
			Block block = resolve.apply(target);
			if (block == null) throw new IllegalArgumentException("unknown block event block");
			events.add(new BlockEventData(new BlockPos(x.value(), y.value(), z.value()), block, a.value(), b.value()));
		}
		return events;
	}

	static List<BlockEventData> replacementOrder(List<BlockEventData> original, ChunkPos chunk, List<BlockEventData> incoming) {
		var keys = new HashSet<BlockEventData>();
		for (var event : incoming) {
			if (!inChunk(event.pos(), chunk.x(), chunk.z())) {
				throw new IllegalArgumentException("block event outside destination chunk");
			}
			if (!keys.add(event)) throw new IllegalArgumentException("duplicate captured block event");
		}
		var expected = new ArrayList<BlockEventData>();
		for (var event : original) {
			if (!inChunk(event.pos(), chunk.x(), chunk.z())) expected.add(event);
		}
		expected.addAll(incoming);
		return expected;
	}

	static void write(Iterable<BlockEventData> events, int chunkX, int chunkZ,
					  Function<BlockEventData, String> blockId, CanonicalWriter writer) {
		// The cap is enforced at capture as well: a queue this large would produce a snapshot no destination may
		// install, so the capture declines with the same reason the install refuses, before anything is written.
		int rows = 0;
		for (BlockEventData event : events) {
			if (inChunk(event.pos(), chunkX, chunkZ) && ++rows > MAX_EVENTS) {
				throw new IllegalArgumentException("too many boundary block events: over " + MAX_EVENTS);
			}
		}
		writer.beginList("block_events");
		for (BlockEventData event : events) {
			if (!inChunk(event.pos(), chunkX, chunkZ)) continue;
			String id = blockId.apply(event);
			if (id == null) throw new IllegalStateException("block event block not registered");
			writeEntry(writer, event.pos().getX(), event.pos().getY(), event.pos().getZ(),
				id, event.paramA(), event.paramB());
		}
		writer.end();
	}

	static void writeEntry(CanonicalWriter writer, int x, int y, int z, String block,
						   int paramA, int paramB) {
		writer.addCompound();
		writer.putInt("x", x)
			.putInt("y", y)
			.putInt("z", z)
			.putString("block", block)
			.putInt("param_a", paramA)
			.putInt("param_b", paramB);
		writer.end();
	}

	static boolean inChunk(BlockPos pos, int chunkX, int chunkZ) {
		return (pos.getX() >> 4) == chunkX && (pos.getZ() >> 4) == chunkZ;
	}

	private static String blockId(Block block) {
		return BuiltInRegistries.BLOCK.getResourceKey(block)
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
