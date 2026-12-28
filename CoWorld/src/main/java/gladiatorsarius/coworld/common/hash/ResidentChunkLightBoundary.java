package gladiatorsarius.coworld.common.hash;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ThreadedLevelLightEngine;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.lighting.DataLayerStorageMap;
import net.minecraft.world.level.lighting.LayerLightEventListener.DummyLightLayerEventListener;
import net.minecraft.world.level.lighting.LayerLightSectionStorage;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.lighting.LightEngine;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

/** Restores only the resident light-correct flag when the complete native light is already published. */
public final class ResidentChunkLightBoundary {
	private static volatile Access access;

	private ResidentChunkLightBoundary() {}

	static synchronized void verify() throws AdapterAccessor.Mismatch {
		if (access != null) return;
		int site = ExtraCapture.SITE;
		access = new Access(
			AdapterAccessor.field(site, LightEngine.class, "storage", LayerLightSectionStorage.class),
			AdapterAccessor.field(site, LayerLightSectionStorage.class, "visibleSectionData", DataLayerStorageMap.class),
			AdapterAccessor.field(site, LayerLightSectionStorage.class, "queuedSections", Long2ObjectMap.class));
	}

	/**
	 * The caller owns the true completed tail, current attempt, matching terrain, and an exclusive destination light
	 * boundary. In particular there must be no relevant dispatcher or border work that can arrive before install
	 * finishes. This checks native storage, not dispatcher quiescence: the exclusion must also cover reconciliation of
	 * the shared light storage queues for other columns, because that removes queued entries without holding the
	 * storage monitor and can hide a queued target row from the check. Queued rows nothing is reconciling are
	 * supported. No layer is queued or propagated by this call.
	 */
	public static void restoreFlagAtPausedTickTail(ServerLevel level, LevelChunk target, SnapshotEnvelopeBatch batch) {
		var pos = target.getPos();
		if (!level.getServer().isSameThread() || level.isHandlingTick() || target.getLevel() != level
			|| level.getChunkSource().getChunkNow(pos.x(), pos.z()) != target) {
			throw new IllegalStateException("not the resident destination chunk at its paused light boundary");
		}
		if (!batch.unit().dimension().equals(level.dimension().identifier()) || !batch.unit().chunks().equals(Set.of(pos))) {
			throw new IllegalArgumentException("native light flag restore requires the exact singleton unit");
		}
		var snapshot = batch.copyLightRows(pos);
		if (snapshot.completedTick() != level.getGameTime()) throw new IllegalArgumentException("native light flag restore tick mismatch");
		if (SnapshotAdapter.load().isEmpty()) throw new IllegalStateException("snapshot adapter unavailable");
		var engine = level.getLightEngine();
		var layers = ChunkLightRestore.stage(snapshot.layers(), engine);
		var views = publication(engine);
		requirePublishedLayers(engine, pos, layers, views);
		boolean previous = target.isLightCorrect();
		if (previous == snapshot.correct()) return;
		try {
			// Vanilla also marks the chunk unsaved when setting this flag.
			target.setLightCorrect(snapshot.correct());
			requirePublishedLayers(engine, pos, layers, views);
			if (target.isLightCorrect() != snapshot.correct()) throw new IllegalStateException("native light flag did not match");
		} catch (RuntimeException failure) {
			try {
				if (target.isLightCorrect() != previous) target.setLightCorrect(previous);
				if (target.isLightCorrect() != previous) throw new IllegalStateException("native light flag did not roll back");
			} catch (RuntimeException rollback) {
				if (rollback != failure) failure.addSuppressed(rollback);
				throw new IllegalStateException("native light flag rollback failed; keep the destination paused", failure);
			}
			throw new IllegalStateException("native light flag replacement failed and was rolled back", failure);
		}
	}

	/**
	 * Writes only the currently published native rows; a queued target row invalidates the whole root. The threaded
	 * server engine's gate excludes the combined native update pass while these rows are read. The caller still
	 * excludes relevant work not covered by the gate, including target dispatcher and border work.
	 */
	static void capturePublishedLayers(LevelLightEngine engine, ChunkPos pos, CanonicalWriter writer) {
		if (engine.getClass() == ThreadedLevelLightEngine.class) {
			if (!(engine instanceof PublishedLightGate.Access guarded)) {
				throw new IllegalStateException("native light publication gate unavailable");
			}
			guarded.coworld$lightPublicationGate().read(() -> {
				writePublishedLayers(engine, pos, writer);
				return null;
			});
			return;
		}
		if (engine.getClass() != LevelLightEngine.class) throw new IllegalStateException("unsupported native light engine");
		writePublishedLayers(engine, pos, writer);
	}

	private static void writePublishedLayers(LevelLightEngine engine, ChunkPos pos, CanonicalWriter writer) {
		var views = publication(engine);
		writer.beginList("light");
		int maxSection = engine.getMaxLightSection();
		for (int y = engine.getMinLightSection(); y < maxSection; y++) {
			long key = SectionPos.of(pos, y).asLong();
			for (var view : views) {
				DataLayer live = publishedLayer(view, key);
				if (live != null) ExtraCapture.writeLightLayer(writer, y * 16,
					view.light() == LightLayer.BLOCK ? "block" : "sky", live);
			}
		}
		requireCurrentPublication(views);
		writer.end();
	}

	/**
	 * Whether the snapshot's own light layers are in the engine's published storage yet. The engine publishes on its
	 * own worker after {@code queueSectionData}, so a caller that has just queued them gets false until it has run.
	 */
	public static boolean layersPublished(net.minecraft.server.level.ServerLevel level, ChunkPos pos, ListTag rows) {
		var engine = level.getLightEngine();
		var layers = ChunkLightRestore.stage(rows, engine);
		try {
			requirePublishedLayers(engine, pos, layers);
			return true;
		} catch (IllegalStateException notYetPublished) {
			return false;
		}
	}

	static void requirePublishedLayers(LevelLightEngine engine, ChunkPos pos, List<ChunkLightRestore.Layer> layers) {
		requirePublishedLayers(engine, pos, layers, publication(engine));
	}

	private static void requirePublishedLayers(LevelLightEngine engine, ChunkPos pos, List<ChunkLightRestore.Layer> layers,
			List<View> views) {
		int i = 0;
		for (int y = engine.getMinLightSection(); y < engine.getMaxLightSection(); y++) {
			long key = SectionPos.of(pos, y).asLong();
			for (var view : views) {
				var expected = i < layers.size() ? layers.get(i) : null;
				DataLayer live = publishedLayer(view, key);
				if (expected == null || expected.light() != view.light() || expected.sectionY() != y) {
					if (live != null) throw new IllegalStateException("published native light inventory differs from snapshot");
					continue;
				}
				if (live == null) throw new IllegalStateException("published native light inventory differs from snapshot");
				var actual = live.isDefinitelyHomogenous() ? live.copy().getData() : live.getData();
				if (!Arrays.equals(actual, expected.data().getData())) throw new IllegalStateException("published native light bytes differ from snapshot");
				i++;
			}
		}
		if (i != layers.size()) throw new IllegalStateException("published native light inventory differs from snapshot");
		requireCurrentPublication(views);
	}

	private static DataLayer publishedLayer(View view, long key) {
		if (view.queued().containsKey(key)) throw new IllegalStateException("native target light still has queued layers");
		return view.published().getLayer(key);
	}

	private static void requireCurrentPublication(List<View> views) {
		for (var view : views) {
			if (access.visible().get(view.storage()) != view.published()) throw new IllegalStateException("native light publication changed during verification");
		}
	}

	private static List<View> publication(LevelLightEngine engine) {
		try {
			verify();
		} catch (AdapterAccessor.Mismatch mismatch) {
			throw new IllegalStateException("published native light access unavailable", mismatch);
		}
		var views = new ArrayList<View>(2);
		for (LightLayer layer : List.of(LightLayer.BLOCK, LightLayer.SKY)) {
			var listener = engine.getLayerListener(layer);
			if (listener == DummyLightLayerEventListener.INSTANCE) continue;
			if (!(listener instanceof LightEngine<?, ?>)) throw new IllegalStateException("unsupported native light listener");
			var storage = (LayerLightSectionStorage<?>) access.storage().get(listener);
			var visible = (DataLayerStorageMap<?>) access.visible().get(storage);
			var queued = (Long2ObjectMap<?>) access.queued().get(storage);
			views.add(new View(layer, storage, visible, queued));
		}
		if (views.isEmpty()) throw new IllegalStateException("no native published light storage");
		return views;
	}

	private record View(LightLayer light, LayerLightSectionStorage<?> storage, DataLayerStorageMap<?> published,
			Long2ObjectMap<?> queued) {}

	private record Access(AdapterAccessor.FieldAccessor storage, AdapterAccessor.FieldAccessor visible,
			AdapterAccessor.FieldAccessor queued) {}
}
