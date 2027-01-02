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
import java.util.Objects;
import java.util.Set;

/** Restores only the resident light-correct flag when the complete native light is already published. */
public final class ResidentChunkLightBoundary {
	private static volatile Access access;

	private ResidentChunkLightBoundary() {}

	/** Clears the resolved accessors so the next check resolves them again. */
	static void reset() {
		access = null;
	}

	static synchronized void verify() throws AdapterAccessor.Mismatch {
		if (access != null) return;
		int site = ExtraCapture.SITE;
		access = new Access(
			AdapterAccessor.field(site, LightEngine.class, "storage", LayerLightSectionStorage.class),
			AdapterAccessor.field(site, LayerLightSectionStorage.class, "visibleSectionData", DataLayerStorageMap.class),
			AdapterAccessor.field(site, LayerLightSectionStorage.class, "queuedSections", Long2ObjectMap.class),
			AdapterAccessor.field(site, LayerLightSectionStorage.class, "updatingSectionData", DataLayerStorageMap.class));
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
		var views = publicationOf(engine);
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
			throw afterRollback(failure);
		}
	}

	/**
	 * One line naming why a queued light row has not published, for a destination whose verification keeps reading
	 * QUEUED. A queued row is published only for a section the engine's storage holds a layer for: the update pass
	 * publishes what it stores and leaves every other row in the queue, neither published nor removed. So a section the
	 * engine never initialized reads QUEUED at every tail and no later tail changes it, which is indistinguishable from a
	 * row the engine has simply not run yet. This says which of the two it is, and whether the engine holds any light
	 * work at all: no layer for a section means the engine cannot publish that row until something tells it the section
	 * has data; a layer for every section with no light work means the queued rows are not in the engine's queue at all.
	 *
	 * @return a short account, or null when the native storage cannot be read
	 */
	public static String describeQueuedSections(LevelLightEngine engine, ChunkPos pos,
			List<ChunkLightRestore.Layer> layers) {
		try {
			var views = publicationOf(engine);
			var stored = new StringBuilder();
			for (var layer : layers) {
				if (stored.length() > 0) stored.append(',');
				stored.append(layer.light() == LightLayer.BLOCK ? "block:" : "sky:")
					.append(layer.sectionY()).append('=').append(stores(view(views, layer.light()),
						SectionPos.of(pos, layer.sectionY())));
			}
			return "stored=" + stored + " work=" + engine.hasLightWork();
		} catch (RuntimeException unreadable) {
			return null;
		}
	}

	private static View view(List<View> views, LightLayer light) {
		for (var view : views) {
			if (view.light() == light) return view;
		}
		throw new IllegalStateException("no native light storage for " + light);
	}

	private static boolean stores(View view, SectionPos section) {
		var updating = (DataLayerStorageMap<?>) access.updating().get(view.storage());
		return updating.getLayer(section.asLong()) != null;
	}

	/**
	 * What the restore answers once the flag is back where it was. A publication that moved is the failure itself: a
	 * later tail reads it, and the caller answers it as a wait. Anything else is wrapped, because a flag that was
	 * replaced and rolled back leaves the chunk's light unsettled in a way no later tail is expected to fix.
	 */
	static RuntimeException afterRollback(RuntimeException failure) {
		if (failure instanceof PublicationMoved moved) return moved;
		return new IllegalStateException("native light flag replacement failed and was rolled back", failure);
	}

	/**
	 * Writes only the currently published native rows; a queued target row invalidates the whole root. The threaded
	 * server engine's gate excludes the combined native update pass while these rows are read. The caller still
	 * excludes relevant work not covered by the gate, including target dispatcher and border work.
	 */
	static void capturePublishedLayers(LevelLightEngine engine, ChunkPos pos, CanonicalWriter writer) {
		if (throughGate(engine, pos, writer)) return;
		if (engine.getClass() != LevelLightEngine.class) throw new IllegalStateException("unsupported native light engine");
		writePublishedLayers(engine, pos, writer);
	}

	/**
	 * Reads the rows through the threaded server engine's own publication gate and answers true, or answers false for
	 * any other engine. The threaded engine cannot be built in a unit test, so the gate read and the class test that
	 * reaches it are excluded by name; the plain path beside them stays gated.
	 */
	private static boolean throughGate(LevelLightEngine engine, ChunkPos pos, CanonicalWriter writer) {
		if (engine.getClass() != ThreadedLevelLightEngine.class) return false;
		if (!(engine instanceof PublishedLightGate.Access guarded)) {
			throw new IllegalStateException("native light publication gate unavailable");
		}
		guarded.coworld$lightPublicationGate().read(() -> {
			writePublishedLayers(engine, pos, writer);
			return null;
		});
		return true;
	}

	private static void writePublishedLayers(LevelLightEngine engine, ChunkPos pos, CanonicalWriter writer) {
		var views = publicationOf(engine);
		writer.beginList("light");
		int maxSection = engine.getMaxLightSection();
		for (int y = engine.getMinLightSection(); insideLightRange(y, maxSection); y++) {
			long key = SectionPos.of(pos, y).asLong();
			for (var view : views) {
				DataLayer live = publishedLayer(view, key);
				if (live != null) ExtraCapture.writeLightLayer(writer, y * 16,
					view.light() == LightLayer.BLOCK ? "block" : "sky", live);
			}
		}
		if (publicationSwapped(views)) throw PublishedLightGate.Busy.moved("native light publication changed during verification");
		writer.end();
	}

	/**
	 * Whether a light section lies inside the engine's own light range. The range's last section has no published
	 * layer to write, so the boundary cannot be told from the original by a unit test.
	 */
	private static boolean insideLightRange(int y, int maxSection) {
		return y < maxSection;
	}

	/**
	 * Drops the engine's queued rows for the sections an install is about to write, so nothing the destination queued
	 * earlier can be published over the snapshot's rows.
	 *
	 * <p>A block written before the install dirties the sections it touches and queues them for the engine's worker.
	 * That work is not the install's: when it lands after the install has queued the snapshot's rows, the engine
	 * publishes the destination's own computation of those sections instead, and the verification then refuses a
	 * correct install with {@link Publication#BYTES_DIFFER}. The rows are dropped under the storage's own monitor,
	 * which is the lock vanilla takes for these maps, and only for the sections the snapshot carries, so work for the
	 * rest of the chunk is left alone. The caller queues the snapshot's rows straight after this call, so for those
	 * sections the engine has nothing of its own left to publish.
	 *
	 * @return how many queued rows were dropped
	 */
	public static int discardQueued(LevelLightEngine engine, ChunkPos pos, List<ChunkLightRestore.Layer> layers) {
		Objects.requireNonNull(engine, "engine");
		Objects.requireNonNull(pos, "pos");
		Objects.requireNonNull(layers, "layers");
		int dropped = 0;
		for (var view : publicationOf(engine)) {
			synchronized (view.storage()) {
				for (var layer : layers) {
					if (layer.light() != view.light()) continue;
					if (view.queued().remove(SectionPos.of(pos, layer.sectionY()).asLong()) != null) dropped++;
				}
			}
		}
		return dropped;
	}

	/**
	 * The layer and section a {@link Publication#MISSING} verdict is about, and which of the two absences it is, for the
	 * refusal's own line.
	 *
	 * <p>A MISSING verdict has two causes that are different bugs and read identically in a log: the engine has no view
	 * at all for a light type the snapshot carries, or it has the view and no published layer for that section with
	 * nothing queued for it. Both are permanent - no later tail produces either - so a run that names the cause names
	 * the bug. Called only on the refusal path, so it costs nothing when light is in order.
	 */
	public static String missingDetail(LevelLightEngine engine, ChunkPos pos, List<ChunkLightRestore.Layer> layers) {
		Objects.requireNonNull(engine, "engine");
		Objects.requireNonNull(pos, "pos");
		Objects.requireNonNull(layers, "layers");
		var views = publicationOf(engine);
		for (var layer : layers) {
			var light = layer.light() == LightLayer.BLOCK ? "block" : "sky";
			View view = null;
			for (var candidate : views) {
				if (candidate.light() == layer.light()) view = candidate;
			}
			if (view == null) return "light=" + light + " section=" + layer.sectionY() + " branch=no-view";
			long key = SectionPos.of(pos, layer.sectionY()).asLong();
			if (view.queued().containsKey(key)) continue;
			if (view.published().getLayer(key) == null) {
				return "light=" + light + " section=" + layer.sectionY() + " branch=no-section";
			}
		}
		return "none";
	}

	/** What the engine's published light says about one snapshot's rows at one paused tail. */
	public enum Publication {
		/** Every layer the snapshot carries is published, with the snapshot's bytes. */
		PUBLISHED,
		/** A layer the snapshot carries is still queued for this chunk, so the engine has not published it yet. */
		QUEUED,
		/** A layer the snapshot carries is published with other bytes, which no later tail will change by waiting. */
		BYTES_DIFFER,
		/** A layer the snapshot carries is neither queued nor published, so it was dropped rather than published. */
		MISSING
	}

	/**
	 * What the snapshot's own light layers are doing in the engine. The engine publishes on its own worker after
	 * {@code queueSectionData}, so a caller that has just queued them reads {@link Publication#QUEUED} until it has
	 * run; a mismatch is not a wait, and the caller refuses at once instead of spending its attempt bound on it.
	 *
	 * <p>Only the sections the snapshot carries are compared. A layer the destination publishes for a section the
	 * snapshot has no row for is the destination's own computation of light the source never published, not a stale
	 * copy of anything the snapshot owns, and requiring its absence is a condition a live destination can never meet.
	 */
	public static Publication publication(net.minecraft.server.level.ServerLevel level, ChunkPos pos, ListTag rows) {
		return publicationOf(level.getLightEngine(), pos, rows);
	}

	/** One read of the engine's publication for a snapshot's own rows: the verdict, and the layers it was read for. */
	public record Reading(Publication publication, List<ChunkLightRestore.Layer> layers) {}

	/**
	 * The verdict for these rows, with the layers it was read for, so a caller that wants to say why it read QUEUED
	 * does not stage the same rows a second time.
	 */
	public static Reading reading(LevelLightEngine engine, ChunkPos pos, ListTag rows) {
		var layers = ChunkLightRestore.stage(rows, engine);
		return new Reading(compare(engine, pos, layers, publicationOf(engine)), layers);
	}

	static Publication publicationOf(LevelLightEngine engine, ChunkPos pos, ListTag rows) {
		var layers = ChunkLightRestore.stage(rows, engine);
		return compare(engine, pos, layers, publicationOf(engine));
	}

	static void requirePublishedLayers(LevelLightEngine engine, ChunkPos pos, List<ChunkLightRestore.Layer> layers) {
		requirePublishedLayers(engine, pos, layers, publicationOf(engine));
	}

	private static void requirePublishedLayers(LevelLightEngine engine, ChunkPos pos, List<ChunkLightRestore.Layer> layers,
			List<View> views) {
		Publication state = compare(engine, pos, layers, views);
		if (state != Publication.PUBLISHED) throw notPublished(state);
	}

	/**
	 * The refusal for a publication that is not the snapshot's. A layer that is still queued is not a verdict: the
	 * engine has not published it yet, and a later tail can read it again. It answers with its own type so a caller
	 * that can wait tells it apart from the states no later tail changes.
	 */
	static RuntimeException notPublished(Publication state) {
		if (state == Publication.QUEUED) {
			return new PublicationMoved("published native light is not the snapshot's yet: " + state);
		}
		return new IllegalStateException("published native light is not the snapshot's: " + state);
	}

	/**
	 * A layer the snapshot carries is queued rather than published: the engine published, or queued, between the
	 * caller's own read and this one. A caller that can wait answers it as a tail to try again.
	 */
	public static final class PublicationMoved extends IllegalStateException {
		public PublicationMoved(String message) {
			super(message);
		}
	}

	private static Publication compare(LevelLightEngine engine, ChunkPos pos,
			List<ChunkLightRestore.Layer> layers, List<View> views) {
		boolean queued = false;
		for (var layer : layers) {
			View view = null;
			for (var candidate : views) {
				if (candidate.light() == layer.light()) view = candidate;
			}
			if (view == null) return Publication.MISSING;
			long key = SectionPos.of(pos, layer.sectionY()).asLong();
			if (view.queued().containsKey(key)) {
				// Still queued for this chunk, ours or the destination's: the engine has not published it yet.
				queued = true;
				continue;
			}
			var live = view.published().getLayer(key);
			// Vanilla clears a section's entries and then swaps the visible map, so a section this read does not carry
			// can be one the engine has since published: the same freshness check a difference gets, before a null
			// read is called a layer the engine never queued.
			if (live == null) return settledOrQueued(views, Publication.MISSING);
			// A difference counts only if the publication it was read from is still the engine's: the views are a
			// snapshot of it, and the worker publishes on its own thread. The same check that makes an equal answer
			// trustworthy makes a differing one trustworthy; a difference read from a publication the engine has since
			// replaced is a read to take again at a later tail.
			if (!Arrays.equals(layerBytes(live), layer.data().getData())) {
				return settledOrQueued(views, Publication.BYTES_DIFFER);
			}
		}
		if (queued) return Publication.QUEUED;
		return settledOrQueued(views, Publication.PUBLISHED);
	}

	/**
	 * The bytes a published layer holds, whichever form the engine kept it in. A homogeneous layer is copied first so
	 * the read is of a snapshot; both forms answer the same bytes.
	 */
	private static byte[] layerBytes(DataLayer live) {
		return live.isDefinitelyHomogenous() ? live.copy().getData() : live.getData();
	}

	/**
	 * The verdict this read supports, unless the engine swapped its publication while it was read: then the next tail
	 * reads a settled one. The swap happens only inside the engine's own update pass, so no unit test can put one
	 * between the read and this check; both the check and the answer behind it are named here.
	 */
	private static Publication settledOrQueued(List<View> views, Publication verdict) {
		return publicationSwapped(views) ? Publication.QUEUED : verdict;
	}

	/**
	 * True when the engine swapped its publication since the views were read. Only the engine's own update pass makes
	 * that swap, so the true arm needs a live engine and this helper is excluded by name.
	 */
	private static boolean publicationSwapped(List<View> views) {
		try {
			requireCurrentPublication(views);
			return false;
		} catch (IllegalStateException changed) {
			return true;
		}
	}

	private static DataLayer publishedLayer(View view, long key) {
		if (view.queued().containsKey(key)) {
			// A section this column queued has not been published yet: the read is worth another tail, not a failure.
			throw PublishedLightGate.Busy.queuedColumn("native target light still has queued layers");
		}
		return view.published().getLayer(key);
	}

	private static void requireCurrentPublication(List<View> views) {
		for (var view : views) {
			if (access.visible().get(view.storage()) != view.published()) {
				// The engine swapped its publication while this was read; the next tail reads a settled one. compare()
				// already reads this as a queue, and a capture now reads it as a tail that cannot be read.
				throw PublishedLightGate.Busy.moved("native light publication changed during verification");
			}
		}
	}

	private static List<View> publicationOf(LevelLightEngine engine) {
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
			AdapterAccessor.FieldAccessor queued, AdapterAccessor.FieldAccessor updating) {}
}
