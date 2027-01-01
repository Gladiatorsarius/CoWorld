package gladiatorsarius.coworld.common.hash;

import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.LightChunk;
import net.minecraft.world.level.chunk.LightChunkGetter;
import net.minecraft.world.level.lighting.LevelLightEngine;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;

class ResidentChunkLightBoundaryTest {
	@Test
	void aQueuedPublicationIsRetryable() {
		assertInstanceOf(ResidentChunkLightBoundary.PublicationMoved.class,
			ResidentChunkLightBoundary.notPublished(ResidentChunkLightBoundary.Publication.QUEUED),
			"a layer the engine has not published yet is a tail to read again");
	}

	@Test
	void everyOtherPublicationStateIsARefusal() {
		for (var state : new ResidentChunkLightBoundary.Publication[] {
				ResidentChunkLightBoundary.Publication.BYTES_DIFFER,
				ResidentChunkLightBoundary.Publication.MISSING}) {
			var refusal = ResidentChunkLightBoundary.notPublished(state);
			assertInstanceOf(IllegalStateException.class, refusal);
			assertFalse(refusal instanceof ResidentChunkLightBoundary.PublicationMoved,
				state + " is not a publication that moved: no later tail changes it");
		}
	}

	@Test
	void aRolledBackPublicationThatMovedStaysRetryable() {
		var moved = new ResidentChunkLightBoundary.PublicationMoved("queued under the flag restore");

		var rethrown = ResidentChunkLightBoundary.afterRollback(moved);

		assertSame(moved, rethrown, "the install has to see the retryable type, not a wrapped refusal");
	}

	@Test
	void aRolledBackRefusalIsWrapped() {
		var refusal = new IllegalStateException("native light flag did not match");

		var rethrown = ResidentChunkLightBoundary.afterRollback(refusal);

		assertFalse(rethrown instanceof ResidentChunkLightBoundary.PublicationMoved,
			"a refusal the rollback could not fix is not a tail to read again");
		assertSame(refusal, rethrown.getCause());
	}

	@Test
	void aQueuedRowForASectionTheEngineDoesNotStoreCanNeverPublish() {
		var engine = engine();
		var chunk = new ChunkPos(3, -4);
		var section = SectionPos.of(chunk, engine.getMinLightSection());
		var data = new DataLayer();
		data.set(1, 2, 3, 12);
		var layers = List.of(new ChunkLightRestore.Layer(section.y(), LightLayer.BLOCK, data));

		engine.queueSectionData(LightLayer.BLOCK, section, data);
		engine.runLightUpdates();

		assertEquals("stored=block:" + section.y() + "=false work=false",
			ResidentChunkLightBoundary.describeQueuedSections(engine, chunk, layers),
			"the engine holds the row but no layer to publish it into: the pass ran, took its own work flag with it,"
				+ " and left the row queued, so no later tail publishes it");
	}

	@Test
	void tellingTheEngineTheSectionHasDataIsWhatMakesThatRowPublish() {
		var engine = engine();
		var chunk = new ChunkPos(3, -4);
		var section = SectionPos.of(chunk, engine.getMinLightSection());
		var data = new DataLayer();
		data.set(1, 2, 3, 12);
		var layers = List.of(new ChunkLightRestore.Layer(section.y(), LightLayer.BLOCK, data));

		engine.updateSectionStatus(section, false);
		engine.queueSectionData(LightLayer.BLOCK, section, data);
		engine.runLightUpdates();

		assertEquals(ResidentChunkLightBoundary.Publication.PUBLISHED,
			ResidentChunkLightBoundary.publication(engine, chunk, rows(section, LightLayer.BLOCK, data)),
			"a section the engine stores publishes the row it queued");
		assertEquals("stored=block:" + section.y() + "=true work=false",
			ResidentChunkLightBoundary.describeQueuedSections(engine, chunk, layers),
			"and the account agrees that nothing is left to run");
	}

	@Test
	void aSkyRowIsAccountedForAsWell() {
		var engine = engine(true);
		var chunk = new ChunkPos(-1, 2);
		var section = SectionPos.of(chunk, engine.getMinLightSection());
		var layers = List.of(new ChunkLightRestore.Layer(section.y(), LightLayer.SKY, new DataLayer()));

		assertEquals("stored=sky:" + section.y() + "=false work=false",
			ResidentChunkLightBoundary.describeQueuedSections(engine, chunk, layers));
	}

	@Test
	void twoLayersAreBothAccountedForInOneLine() {
		var engine = engine(true);
		var chunk = new ChunkPos(-1, 2);
		var section = SectionPos.of(chunk, engine.getMinLightSection());
		var data = new DataLayer();
		var layers = List.of(new ChunkLightRestore.Layer(section.y(), LightLayer.BLOCK, data),
			new ChunkLightRestore.Layer(section.y(), LightLayer.SKY, data));

		engine.updateSectionStatus(section, false);
		engine.queueSectionData(LightLayer.BLOCK, section, data);
		engine.queueSectionData(LightLayer.SKY, section, data);
		engine.runLightUpdates();

		assertEquals("stored=block:" + section.y() + "=true,sky:" + section.y() + "=true work=false",
			ResidentChunkLightBoundary.describeQueuedSections(engine, chunk, layers));
	}

	@Test
	void theAccountIsUnavailableWhenTheEngineHasNoStorageForTheLayer() {
		var engine = engine(false);
		var chunk = new ChunkPos(0, 0);
		var section = SectionPos.of(chunk, engine.getMinLightSection());
		var layers = List.of(new ChunkLightRestore.Layer(section.y(), LightLayer.SKY, new DataLayer()));

		assertNull(ResidentChunkLightBoundary.describeQueuedSections(engine, chunk, layers),
			"a layer this engine does not store light for is an account it cannot give, not a false reading");
	}

	private static ListTag rows(SectionPos section, LightLayer layer, DataLayer data) {
		var row = new CompoundTag();
		row.putInt("y", section.y() * 16);
		row.putString("layer", layer == LightLayer.BLOCK ? "block" : "sky");
		row.putByteArray("data", data.getData());
		var rows = new ListTag();
		rows.add(row);
		return rows;
	}

	private static LevelLightEngine engine() {
		return engine(false);
	}

	private static LevelLightEngine engine(boolean skyLight) {
		return new LevelLightEngine(new LightChunkGetter() {
			@Override
			public LightChunk getChunkForLighting(int x, int z) {
				return null;
			}

			@Override
			public EmptyBlockGetter getLevel() {
				return EmptyBlockGetter.INSTANCE;
			}
		}, true, skyLight);
	}
}
