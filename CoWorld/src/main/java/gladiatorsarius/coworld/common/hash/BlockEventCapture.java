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

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/**
 * Capture of {@code extra.block_events}, per adapter.md. Site category 3 reads the boundary
 * queues. A non-empty reschedule queue is a boundary violation and fails closed.
 */
public final class BlockEventCapture {
	public static final int SITE = 3;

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
		List<BlockEventData> reschedule = (List<BlockEventData>) blockEventsToReschedule.get(server);
		if (!reschedule.isEmpty()) throw new IllegalStateException("block events to reschedule");
		write((Set<BlockEventData>) blockEvents.get(server), chunk.x(), chunk.z(),
			event -> blockId(event.block()), writer);
	}

	/** Installs a decoded chunk queue at a completed simulation boundary. */
	@SuppressWarnings("unchecked")
	public static void restore(ServerLevel level, ChunkPos chunk, List<BlockEventData> snapshot) {
		ensureVerified();
		List<BlockEventData> reschedule = (List<BlockEventData>) blockEventsToReschedule.get(level);
		if (!reschedule.isEmpty()) throw new IllegalStateException("block events to reschedule");
		for (BlockEventData event : snapshot) {
			if (event.block() == null || blockId(event.block()) == null) {
				throw new IllegalArgumentException("block event block not registered");
			}
		}
		replaceChunkEvents((Set<BlockEventData>) blockEvents.get(level), chunk, snapshot);
	}

	public static void restore(ServerLevel level, ChunkPos chunk, ListTag snapshot) {
		restore(level, chunk, decode(snapshot, id -> BuiltInRegistries.BLOCK.getOptional(id).orElse(null)));
	}

	static List<BlockEventData> decode(ListTag snapshot, Function<Identifier, Block> resolve) {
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

	static void replaceChunkEvents(Set<BlockEventData> queue, ChunkPos chunk, List<BlockEventData> snapshot) {
		for (BlockEventData event : snapshot) {
			if (!inChunk(event.pos(), chunk.x(), chunk.z())) {
				throw new IllegalArgumentException("block event outside destination chunk");
			}
		}
		queue.removeIf(event -> inChunk(event.pos(), chunk.x(), chunk.z()));
		queue.addAll(snapshot);
	}

	static void write(Iterable<BlockEventData> events, int chunkX, int chunkZ,
					  Function<BlockEventData, String> blockId, CanonicalWriter writer) {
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
