package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.hash.AdapterAccessor.FieldAccessor;
import net.minecraft.core.Holder;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainerRO;
import net.minecraft.world.level.levelgen.Heightmap;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Capture of the {@code extra} compound, per adapter.md. Chunk metadata, biomes, lighting and
 * heightmaps are read at snapshot time only. Site category 2 supplies the level-global
 * {@code subTickCount}.
 */
public final class ExtraCapture {
	public static final int SITE = 2;
	private static final String FULL_STATUS = "minecraft:full";
	private static final Comparator<String> UTF8_ORDER = Comparator.comparing(
		(String value) -> value.getBytes(StandardCharsets.UTF_8), Arrays::compareUnsigned);

	private static FieldAccessor subTickCount;
	private static volatile boolean verified;

	private ExtraCapture() {
	}

	public static synchronized void verify() throws AdapterAccessor.Mismatch {
		if (verified) return;
		subTickCount = AdapterAccessor.field(SITE, Level.class, "subTickCount", long.class);
		verified = true;
	}

	public static void capture(LevelChunk chunk, CanonicalWriter writer) {
		capture(chunk, writer, true);
	}

	/**
	 * The same capture without the light section. The published-light read is the one part of a capture that can meet
	 * the engine's publication gate, and a caller that compares everything but the light - the install tail, which
	 * owns the light through a later tail - does not need it and must not turn a queued section into a refusal.
	 *
	 * <p>What this writes is not a snapshot: it has no light rows, so it cannot be installed as one. A caller that
	 * compares two of these captures - the produce tail does, and so does the delta replay it feeds - compares them
	 * with the light absent on both sides, and a caller that compares one against a snapshot has to leave the light
	 * out for the same reason.
	 */
	public static void captureWithoutPublishedLight(LevelChunk chunk, CanonicalWriter writer) {
		capture(chunk, writer, false);
	}

	private static void capture(LevelChunk chunk, CanonicalWriter writer, boolean publishedLight) {
		ensureVerified();
		requireNoUpgradeData(chunk.getUpgradeData().isEmpty());
		requireNoBlendingData(chunk.getBlendingData() != null);
		writer.beginCompound("extra");
		writeMetadata(writer, chunk.getPersistedStatus().getName(), chunk.getInhabitedTime(),
			chunk.isLightCorrect(), (long) subTickCount.get(chunk.getLevel()));
		BlockEventCapture.capture(chunk.getLevel(), chunk.getPos(), writer);
		captureBiomes(chunk, writer);
		if (publishedLight) {
			ResidentChunkLightBoundary.capturePublishedLayers(chunk.getLevel().getLightEngine(), chunk.getPos(),
				writer);
		}
		captureHeightmaps(chunk, writer);
		writer.end();
	}

	static void requireNoUpgradeData(boolean empty) {
		if (!empty) throw new IllegalStateException("chunk upgrade data");
	}

	static void requireNoBlendingData(boolean present) {
		if (present) throw new IllegalStateException("chunk blending data");
	}

	static void validateMetadataEnvelope(CompoundTag extra) {
		validateMetadataEnvelope(extra, true);
	}

	/**
	 * The same check for a capture taken without the published light. That capture writes seven keys instead of eight:
	 * every one of them is readable without the engine's publication gate, and the light rows are the one part that is
	 * not. A root that does carry light is refused here, because a caller asking for this check is stating that its
	 * capture could not take the gate and the light it might carry would not be the section it claims.
	 */
	static void validateMetadataEnvelopeWithoutPublishedLight(CompoundTag extra) {
		validateMetadataEnvelope(extra, false);
	}

	private static void validateMetadataEnvelope(CompoundTag extra, boolean publishedLight) {
		if (extra.size() != (publishedLight ? 8 : 7) || !StringTag.valueOf(FULL_STATUS).equals(extra.get("chunk_status"))
			|| !(extra.get("inhabited_time") instanceof LongTag)
			|| !(extra.get("light_correct") instanceof ByteTag flag) || (flag.value() != 0 && flag.value() != 1)
			|| !(extra.get("block_events") instanceof ListTag)
			|| !(extra.get("biomes") instanceof ListTag)
			|| publishedLight != (extra.get("light") instanceof ListTag)
			|| !(extra.get("heightmaps") instanceof ListTag)) {
			throw new IllegalArgumentException("invalid snapshot extra metadata");
		}
		if (readSubTickCount(extra) == Long.MAX_VALUE) {
			throw new IllegalArgumentException("exhausted sub tick count");
		}
	}

	/** Restores the validated transfer unit's shared counter before scheduling its ticks. */
	public static void restoreSubTickCount(Level level, List<CompoundTag> chunkExtras) {
		ensureVerified();
		long current = (long) subTickCount.get(level);
		long restored = restoredSubTickCount(current, chunkExtras);
		if (restored != current) subTickCount.set(level, restored);
	}

	static long currentSubTickCount(Level level) {
		ensureVerified();
		return (long) subTickCount.get(level);
	}

	static void setSubTickCount(Level level, long value) {
		ensureVerified();
		subTickCount.set(level, value);
	}

	static long restoredSubTickCount(long current, List<CompoundTag> chunkExtras) {
		if (chunkExtras.isEmpty()) throw new IllegalArgumentException("empty transfer unit");
		long captured = readSubTickCount(chunkExtras.getFirst());
		for (CompoundTag extra : chunkExtras) {
			if (readSubTickCount(extra) != captured) {
				throw new IllegalArgumentException("inconsistent sub tick count");
			}
		}
		long restored = Math.max(current, captured);
		if (restored == Long.MAX_VALUE) throw new IllegalArgumentException("exhausted sub tick count");
		return restored;
	}

	private static long readSubTickCount(CompoundTag extra) {
		if (extra.get("sub_tick_count") instanceof LongTag tickCount) return tickCount.value();
		throw new IllegalArgumentException("invalid sub tick count");
	}

	static void writeMetadata(CanonicalWriter writer, String status, long inhabitedTime,
							  boolean lightCorrect, long subTickCount) {
		if (!FULL_STATUS.equals(status)) throw new IllegalStateException("chunk status " + status);
		if (subTickCount == Long.MAX_VALUE) throw new IllegalStateException("exhausted sub tick count");
		writer.putString("chunk_status", status)
			.putLong("inhabited_time", inhabitedTime)
			.putByte("light_correct", (byte) (lightCorrect ? 1 : 0))
			.putLong("sub_tick_count", subTickCount);
	}

	static void writeBiomeSection(CanonicalWriter writer, int y, String[] cells) {
		if (cells.length != 64) throw new IllegalArgumentException("biome cell count " + cells.length);
		String[] palette = Arrays.stream(cells).distinct().sorted(UTF8_ORDER).toArray(String[]::new);
		int[] indexes = new int[64];
		for (int i = 0; i < indexes.length; i++) {
			indexes[i] = Arrays.binarySearch(palette, cells[i], UTF8_ORDER);
		}
		writer.addCompound();
		writer.putInt("y", y);
		writer.beginList("palette");
		for (String key : palette) writer.addString(key);
		writer.end();
		writer.putIntArray("data", indexes);
		writer.end();
	}

	static void writeLightLayer(CanonicalWriter writer, int y, String layer, DataLayer data) {
		writeLightLayer(writer, y, layer,
			(data.isDefinitelyHomogenous() ? data.copy() : data).getData());
	}

	static void writeLightLayer(CanonicalWriter writer, int y, String layer, byte[] data) {
		writer.addCompound();
		writer.putInt("y", y);
		writer.putString("layer", layer);
		writer.putByteArray("data", data);
		writer.end();
	}

	static void writeHeightmap(CanonicalWriter writer, String type, long[] data) {
		writer.addCompound();
		writer.putString("type", type);
		writer.putLongArray("data", data);
		writer.end();
	}

	private static void captureBiomes(LevelChunk chunk, CanonicalWriter writer) {
		LevelChunkSection[] sections = chunk.getSections();
		int minY = chunk.getMinY();
		String[] cells = new String[64];
		writer.beginList("biomes");
		for (int index = 0; index < sections.length; index++) {
			collectBiomeCells(sections[index].getBiomes(), cells);
			writeBiomeSection(writer, minY + index * 16, cells);
		}
		writer.end();
	}

	static void collectBiomeCells(PalettedContainerRO<Holder<Biome>> biomes, String[] cells) {
		if (cells.length != 64) throw new IllegalArgumentException("biome cell count " + cells.length);
		int cell = 0;
		for (int y = 0; y < 4; y++) {
			for (int z = 0; z < 4; z++) {
				for (int x = 0; x < 4; x++) {
					cells[cell++] = biomeKey(biomes.get(x, y, z));
				}
			}
		}
	}

	private static void captureHeightmaps(LevelChunk chunk, CanonicalWriter writer) {
		List<Map.Entry<Heightmap.Types, Heightmap>> entries = new ArrayList<>(chunk.getHeightmaps());
		entries.sort(Comparator.comparing(entry -> entry.getKey().getSerializationKey(), UTF8_ORDER));
		writer.beginList("heightmaps");
		for (Map.Entry<Heightmap.Types, Heightmap> entry : entries) {
			writeHeightmap(writer, entry.getKey().getSerializationKey(), entry.getValue().getRawData());
		}
		writer.end();
	}

	private static String biomeKey(Holder<Biome> biome) {
		return biome.unwrapKey()
			.orElseThrow(() -> new IllegalStateException("biome without registry key"))
			.identifier().toString();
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
