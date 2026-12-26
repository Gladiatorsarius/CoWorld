package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.sync.ChunkCatchUp;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/** Verifies and installs the supported terrain differences of one paused resident chunk. */
public final class ResidentChunkTerrainInstall {
	private ResidentChunkTerrainInstall() {}

	/** A write or its readback failed, and the original logical root was verified again. */
	public static final class RolledBack extends IllegalStateException {
		private RolledBack(RuntimeException cause) {
			super("native terrain install failed and was rolled back", cause);
		}
	}

	/** A write failed and rollback was not confirmed. Do not resume the destination. */
	public static final class RecoveryRequired extends IllegalStateException {
		private RecoveryRequired(RuntimeException cause) {
			super("native terrain rollback failed; keep the destination paused", cause);
		}
	}

	/**
	 * The caller establishes the active attempt and producer, full entity/RNG inputs, actual completed simulation
	 * tail, exclusive destination pause, bounds on both roots, and exclusion of saves, relevant dispatcher, border,
	 * neighbor and queued work. Hold that boundary until the enclosing operation completes or recovers. Native
	 * capture tries the light publication gate independently for each read. This does not drain lighting work.
	 *
	 * <p>Only interior stone/andesite exchanges that do not grow a native palette, registered biome cells and
	 * corrections to already present packed heightmaps are supported. Published light (including {@code light_correct}) and every non-terrain field must
	 * already match exactly. No client or neighbor notifications, dirty marking, receiver publication or tick grant.
	 * Returns true only if supported differences were written and the full native readback matched.
	 */
	public static boolean installAtPausedTickTail(ServerLevel level, LevelChunk target, SnapshotEnvelopeBatch batch,
			ChunkCatchUp.Scope expectedScope, ChunkCatchUp.Boundary expectedBoundary, CanonicalReader.Limits limits,
			List<? extends Entity> entities, RngCapture.Partitions partitions) {
		var position = target.getPos();
		var dimension = level.dimension().identifier();
		if (target.getClass() != LevelChunk.class) throw new IllegalArgumentException("not an exact native LevelChunk");
		if (!expectedScope.dimension().equals(dimension) || !expectedScope.position().equals(position)
			|| !batch.unit().dimension().equals(dimension) || !batch.unit().chunks().equals(Set.of(position))) {
			throw new IllegalArgumentException("native terrain install requires the exact singleton unit");
		}
		var source = batch.copyRecord(position).orElseThrow();
		long tick = expectedBoundary.completedTick();
		if (source.generation() != expectedScope.generation() || source.completedTick() != tick
			|| source.version() != expectedBoundary.version()) {
			throw new IllegalArgumentException("native terrain source boundary mismatch");
		}
		var nativeEntities = List.copyOf(entities);
		boolean unsaved = target.isUnsaved();
		var beforeBytes = ChunkSnapshotCapture.captureAtTickTail(level, target, tick, nativeEntities, partitions);
		var before = SnapshotAdapter.decodeRoot(beforeBytes, limits, dimension, position);
		var wanted = source.root();
		var wantedExtra = wanted.getCompound("extra").orElseThrow();
		if (!Arrays.equals(encodeFixedFields(before), encodeFixedFields(wanted))) {
			throw new IllegalArgumentException("native terrain source differs outside supported fields");
		}

		var sections = ChunkSectionRestore.stage(wanted.getList("blocks").orElseThrow(),
			wantedExtra.getList("biomes").orElseThrow(), target, level.registryAccess().lookupOrThrow(Registries.BIOME));
		var maps = ChunkHeightmapRestore.stage(wantedExtra.getList("heightmaps").orElseThrow(), target);
		ChunkTerrainRestore.requireFullHeightmaps(maps);
		var mutations = new ArrayList<Mutation>();
		stageSections(level, target, sections, mutations);
		stageHeightmaps(target, sections, maps, mutations);
		var wantedWriter = new CanonicalWriter().rootCompound();
		CanonicalNbt.putAll(wanted, wantedWriter);
		var wantedBytes = wantedWriter.end().toByteArray();
		if (wantedBytes.length > limits.bytes()) throw new IllegalArgumentException("native terrain source exceeds byte limit");
		if (mutations.isEmpty()) {
			if (!Arrays.equals(beforeBytes, wantedBytes)) throw new IllegalArgumentException("native terrain no-op differs");
			return false;
		}
		applyVerified(mutations,
			() -> requireReadback(level, target, tick, nativeEntities, partitions, wantedBytes, unsaved),
			() -> requireReadback(level, target, tick, nativeEntities, partitions, beforeBytes, unsaved));
		return true;
	}

	// Compare exact canonical values (including raw floating-point bits) without encoding the large terrain lists twice.
	private static byte[] encodeFixedFields(CompoundTag root) {
		var writer = new CanonicalWriter().rootCompound();
		for (String key : root.keySet()) {
			if (!key.equals("blocks") && !key.equals("extra")) CanonicalNbt.put(key, root.get(key), writer);
		}
		var extra = root.getCompound("extra").orElseThrow();
		writer.beginCompound("extra");
		for (String key : extra.keySet()) {
			if (!key.equals("biomes") && !key.equals("heightmaps")) CanonicalNbt.put(key, extra.get(key), writer);
		}
		return writer.end().end().toByteArray();
	}

	private static void requireReadback(ServerLevel level, LevelChunk target, long tick, List<? extends Entity> entities,
			RngCapture.Partitions partitions, byte[] expected, boolean unsaved) {
		var actual = ChunkSnapshotCapture.captureAtTickTail(level, target, tick, entities, partitions);
		if (target.isUnsaved() != unsaved || !Arrays.equals(expected, actual)) {
			throw new IllegalStateException("native terrain readback differs");
		}
	}

	private static void stageSections(ServerLevel level, LevelChunk target, List<LevelChunkSection> sections,
			List<Mutation> mutations) {
		if (target.getSections().length != sections.size()) throw new IllegalStateException("native section inventory differs");
		var chunk = target.getPos();
		int qx = QuartPos.fromBlock(chunk.getMinBlockX()), qz = QuartPos.fromBlock(chunk.getMinBlockZ());
		for (int index = 0; index < sections.size(); index++) {
			var live = target.getSection(index);
			var wanted = sections.get(index);
			if (live.getClass() != LevelChunkSection.class) throw new IllegalStateException("unsupported native section");
			int bottom = target.getMinY() + 16 * index;
			var blockChanges = new ArrayList<BlockChange>();
			for (int cell = 0; cell < 4096; cell++) {
				int x = cell & 15, y = cell >>> 8, z = (cell >>> 4) & 15;
				var before = live.getBlockState(x, y, z);
				var after = wanted.getBlockState(x, y, z);
				if (before == after) continue;
				var pos = new BlockPos(chunk.getMinBlockX() + x, bottom + y, chunk.getMinBlockZ() + z);
				if (x < 2 || x > 13 || z < 2 || z > 13 || !supportedBlockPair(level, pos, before, after)
					|| target.getBlockEntities().containsKey(pos) || target.getBlockEntityNbt(pos) != null) {
					throw new IllegalArgumentException("unsupported native terrain block difference");
				}
				// Rollback must not leave a new palette entry, changed bit width, or changed maybeHas result.
				if (!live.getStates().maybeHas(state -> state == after)) {
					throw new IllegalArgumentException("native terrain block difference would grow the palette");
				}
				blockChanges.add(new BlockChange(cell, after));
			}
			if (!blockChanges.isEmpty()) {
				// Every admitted pair is equivalent for all section counters. Undo the entire local encoding,
				// including duplicate palette aliases that a reverse setBlockState would not preserve.
				var palette = live.getStates();
				var original = paletteBytes(palette::write);
				mutations.add(new Mutation(() -> {
					for (var change : blockChanges) {
						int cell = change.cell();
						live.setBlockState(cell & 15, cell >>> 8, (cell >>> 4) & 15, change.state());
					}
				}, () -> restorePalette(palette::read, palette::write, original)));
			}
			var before = live.getBiomes();
			var after = wanted.getBiomes();
			int qy = QuartPos.fromBlock(bottom);
			for (int cell = 0; cell < 64; cell++) {
				int x = cell & 3, y = cell >>> 4, z = (cell >>> 2) & 3;
				if (before.get(x, y, z) == after.get(x, y, z)) continue;
				var originalPalette = paletteBytes(before::write);
				mutations.add(new Mutation(
					() -> live.fillBiomesFromNoise((a, b, c) -> after.get(a - qx, b - qy, c - qz), qx, qy, qz),
					() -> restorePalette(live::readBiomes, buffer -> live.getBiomes().write(buffer), originalPalette)));
				break;
			}
		}
	}

	private record BlockChange(int cell, BlockState state) {}

	private static byte[] paletteBytes(Consumer<FriendlyByteBuf> write) {
		var buffer = new FriendlyByteBuf(Unpooled.buffer());
		try {
			write.accept(buffer);
			var bytes = new byte[buffer.readableBytes()];
			buffer.readBytes(bytes);
			return bytes;
		} finally {
			buffer.release();
		}
	}

	private static void restorePalette(Consumer<FriendlyByteBuf> read, Consumer<FriendlyByteBuf> write, byte[] original) {
		// Only locally captured native bytes reach this decoder, never source/peer data.
		var buffer = new FriendlyByteBuf(Unpooled.wrappedBuffer(original));
		try {
			read.accept(buffer);
			if (buffer.isReadable() || !Arrays.equals(original, paletteBytes(write))) {
				throw new IllegalStateException("native terrain palette did not roll back exactly");
			}
		} finally {
			buffer.release();
		}
	}

	private static boolean supportedBlockPair(ServerLevel level, BlockPos pos, BlockState before, BlockState after) {
		var stone = Blocks.STONE.defaultBlockState();
		var andesite = Blocks.ANDESITE.defaultBlockState();
		if (!(before == stone && after == andesite || before == andesite && after == stone)) return false;
		for (var state : List.of(before, after)) {
			if (state.getBlock().getClass() != Block.class || state.isAir() || state.isRandomlyTicking()
				|| !state.getFluidState().isEmpty() || state.hasBlockEntity() || state.isSignalSource()
				|| state.hasAnalogOutputSignal() || state.getBlock().hasDynamicShape() || !state.isSolidRender()
				|| !Block.isShapeFullBlock(state.getOcclusionShape()) || !state.isCollisionShapeFullBlock(level, pos)) return false;
		}
		if (before.getLightEmission() != after.getLightEmission() || before.getLightDampening() != after.getLightDampening()
			|| before.propagatesSkylightDown() != after.propagatesSkylightDown()
			|| before.isLightPermeable() != after.isLightPermeable()
			|| before.useShapeForLightOcclusion() != after.useShapeForLightOcclusion()
			|| before.getMapColor(level, pos) != after.getMapColor(level, pos)
			|| before.instrument() != after.instrument()
			|| before.isRedstoneConductor(level, pos) != after.isRedstoneConductor(level, pos)) return false;
		for (var kind : Heightmap.Types.values()) {
			if (kind.isOpaque().test(before) != kind.isOpaque().test(after)) return false;
		}
		return true;
	}

	private static void stageHeightmaps(LevelChunk target, List<LevelChunkSection> sections,
			List<ChunkHeightmapRestore.Layer> maps, List<Mutation> mutations) {
		var live = new EnumMap<Heightmap.Types, Heightmap>(Heightmap.Types.class);
		for (var entry : target.getHeightmaps()) live.put(entry.getKey(), entry.getValue());
		if (live.size() != maps.size()) throw new IllegalArgumentException("native terrain heightmap inventory differs");
		for (var map : maps) {
			var current = live.get(map.type());
			var after = map.cells().getRaw();
			if (current == null || current.getRawData().length != after.length) {
				throw new IllegalArgumentException("native terrain heightmap inventory or packing differs");
			}
			var words = current.getRawData();
			if (Arrays.equals(words, after)) continue;
			var opaque = map.type().isOpaque();
			for (int cell = 0; cell < 256; cell++) {
				int relativeY = sections.size() * 16;
				while (relativeY > 0) {
					int blockY = relativeY - 1;
					if (opaque.test(sections.get(blockY >>> 4).getBlockState(cell & 15, blockY & 15, cell >>> 4))) break;
					relativeY--;
				}
				if (map.cells().get(cell) != relativeY) throw new IllegalArgumentException("terrain heightmap disagrees with blocks");
			}
			// The stage checked packing and inventory. Copy words into the existing object without priming or dirtying.
			var before = words.clone();
			mutations.add(new Mutation(() -> System.arraycopy(after, 0, words, 0, words.length),
				() -> System.arraycopy(before, 0, words, 0, words.length)));
		}
	}

	record Mutation(Runnable install, Runnable undo) {}

	static void applyVerified(List<Mutation> mutations, Runnable verifyInstall, Runnable verifyRollback) {
		int started = 0;
		try {
			for (var mutation : mutations) {
				started++; // A setter may throw after it writes.
				mutation.install().run();
			}
			verifyInstall.run();
		} catch (RuntimeException failure) {
			boolean recovered = true;
			for (int i = started - 1; i >= 0; i--) {
				try {
					mutations.get(i).undo().run();
				} catch (RuntimeException rollback) {
					if (rollback != failure) failure.addSuppressed(rollback);
					recovered = false;
				}
			}
			try {
				verifyRollback.run();
			} catch (RuntimeException rollback) {
				if (rollback != failure) failure.addSuppressed(rollback);
				recovered = false;
			}
			if (!recovered) throw new RecoveryRequired(failure);
			throw new RolledBack(failure);
		}
	}
}
