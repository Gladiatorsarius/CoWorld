package gladiatorsarius.coworld.common.hash;

import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.lighting.LayerLightEventListener.DummyLightLayerEventListener;
import net.minecraft.world.level.lighting.LevelLightEngine;

import java.util.ArrayList;
import java.util.List;

/** Stages only present light layers. Does not queue data, mark light correct, or tick the engine. */
public final class ChunkLightRestore {
	private ChunkLightRestore() {
	}

	public record Layer(int sectionY, LightLayer light, DataLayer data) {
	}

	/** Uses the destination engine's padded section range and actual layer support, not the snapshot's. */
	public static List<Layer> stage(ListTag rows, LevelLightEngine engine) {
		return read(rows, engine.getMinLightSection(), engine.getMaxLightSection(),
			engine.getLayerListener(LightLayer.BLOCK) != DummyLightLayerEventListener.INSTANCE,
			engine.getLayerListener(LightLayer.SKY) != DummyLightLayerEventListener.INSTANCE);
	}

	static List<Layer> read(ListTag rows, int minSection, int maxSection, boolean block, boolean sky) {
		long available = ((long) maxSection - minSection) * ((block ? 1 : 0) + (sky ? 1 : 0));
		if (maxSection < minSection || rows.size() > available) {
			throw new IllegalArgumentException("invalid snapshot light layer count");
		}
		var staged = new ArrayList<Layer>(rows.size());
		long previous = Long.MIN_VALUE;
		for (var entry : rows) {
			if (!(entry instanceof CompoundTag row) || row.size() != 3
				|| !(row.get("y") instanceof IntTag y) || (y.value() & 15) != 0
				|| !(row.get("layer") instanceof StringTag layer)
				|| !(row.get("data") instanceof ByteArrayTag data) || data.size() != DataLayer.SIZE) {
				throw new IllegalArgumentException("invalid snapshot light row");
			}
			int section = y.value() >> 4;
			LightLayer light = switch (layer.value()) {
				case "block" -> block ? LightLayer.BLOCK : null;
				case "sky" -> sky ? LightLayer.SKY : null;
				default -> null;
			};
			if (light == null || section < minSection || section >= maxSection) {
				throw new IllegalArgumentException("snapshot light row outside destination support");
			}
			long order = 2L * section + (light == LightLayer.SKY ? 1 : 0);
			if (order <= previous) throw new IllegalArgumentException("duplicate or unordered snapshot light row");
			staged.add(new Layer(section, light, new DataLayer(data.getAsByteArray().clone())));
			previous = order;
		}
		return List.copyOf(staged);
	}
}
