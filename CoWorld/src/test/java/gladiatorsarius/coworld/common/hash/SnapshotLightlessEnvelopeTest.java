package gladiatorsarius.coworld.common.hash;

import java.util.Set;

import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * The envelope checks a capture taken without the published light is read through.
 *
 * <p>A produce tail and the delta replay it feeds cannot read the light: that read takes the engine's publication gate,
 * which a produce tail may not wait on. Their captures therefore carry no light section, and the ordinary envelope
 * check refuses exactly that. These are the two checks that excuse it, and they excuse nothing else: the strict check
 * still refuses a capture without the light, the light-less one refuses a capture that carries it, and the unit check
 * still requires one shared sub-tick counter.
 */
class SnapshotLightlessEnvelopeTest {
	private static final Identifier DIMENSION = Identifier.parse("minecraft:overworld");
	private static final ChunkPos CHUNK = new ChunkPos(3, -4);
	private static final ChunkPos OTHER = new ChunkPos(4, -4);
	private static final CanonicalReader.Limits LIMITS = CanonicalReader.SNAPSHOT_LIMITS;
	private static final TransferUnit UNIT = new TransferUnit(DIMENSION, Set.of(CHUNK));

	@Test
	void aCaptureWithoutTheLightIsReadByTheLightlessEnvelopeOnly() {
		CompoundTag root = root(false);
		assertThrows(IllegalArgumentException.class, () -> SnapshotAdapter.validateRootEnvelope(root, DIMENSION, CHUNK),
			"the strict envelope has to require the light section");
		assertDoesNotThrow(() -> SnapshotAdapter.validateRootEnvelopeWithoutPublishedLight(root, DIMENSION, CHUNK));

		byte[] bytes = encode(root);
		assertThrows(IllegalArgumentException.class, () -> SnapshotAdapter.decodeRoot(bytes, LIMITS, DIMENSION, CHUNK));
		CompoundTag decoded = SnapshotAdapter.decodeRootWithoutPublishedLight(bytes, LIMITS, DIMENSION, CHUNK);
		assertNotNull(decoded, "the light-less decode has to answer the root it read, not nothing");
	}

	@Test
	void aCaptureThatCarriesTheLightIsRefusedByTheLightlessEnvelope() {
		CompoundTag root = root(true);
		assertDoesNotThrow(() -> SnapshotAdapter.validateRootEnvelope(root, DIMENSION, CHUNK));
		assertThrows(IllegalArgumentException.class,
			() -> SnapshotAdapter.validateRootEnvelopeWithoutPublishedLight(root, DIMENSION, CHUNK),
			"a caller asking for the light-less check states that its capture could not read the light");
	}

	@Test
	void aLightlessUnitIsStagedAndStillChecksItsSharedSubTickCounter() {
		CompoundTag root = root(false);
		var envelope = new SnapshotEnvelopeBatch.Envelope(CHUNK, 7L, 3L, 1L, root);
		assertThrows(IllegalArgumentException.class, () -> SnapshotEnvelopeBatch.stage(UNIT, java.util.List.of(envelope)));
		assertDoesNotThrow(() -> SnapshotEnvelopeBatch.stageWithoutPublishedLight(UNIT, java.util.List.of(envelope)));

		// The second member names its own chunk, so the envelope matches and only the counter can refuse the unit.
		var other = root(false, OTHER);
		other.getCompound("extra").orElseThrow().putLong("sub_tick_count", 8L);
		var second = new SnapshotEnvelopeBatch.Envelope(OTHER, 7L, 3L, 1L, other);
		var two = new TransferUnit(DIMENSION, Set.of(CHUNK, OTHER));
		assertThrows(IllegalArgumentException.class,
			() -> SnapshotEnvelopeBatch.stageWithoutPublishedLight(two, java.util.List.of(envelope, second)),
			"a unit's chunks share one sub-tick counter");
	}

	private static CompoundTag root(boolean publishedLight) {
		return root(publishedLight, CHUNK);
	}

	private static CompoundTag root(boolean publishedLight, ChunkPos chunk) {
		var root = new CompoundTag();
		root.putInt("hash_format", ChunkSnapshotCapture.HASH_FORMAT);
		root.putString("dimension", DIMENSION.toString());
		root.putInt("chunk_x", chunk.x());
		root.putInt("chunk_z", chunk.z());
		root.put("blocks", new ListTag());
		root.put("block_entities", new ListTag());
		root.put("entities", new ListTag());
		root.put("block_ticks", new ListTag());
		root.put("fluid_ticks", new ListTag());
		root.put("redstone", new CompoundTag());
		root.put("mod_data", new CompoundTag());
		root.put("random", random());
		var extra = new CompoundTag();
		extra.putString("chunk_status", "minecraft:full");
		extra.putLong("inhabited_time", 0L);
		extra.putByte("light_correct", (byte) 1);
		extra.putLong("sub_tick_count", 7L);
		extra.put("block_events", new ListTag());
		extra.put("biomes", new ListTag());
		extra.put("heightmaps", new ListTag());
		if (publishedLight) extra.put("light", new ListTag());
		root.put("extra", extra);
		return root;
	}

	private static CompoundTag random() {
		var random = new CompoundTag();
		random.putString("kind", RngCapture.State.LEGACY);
		random.putLong("seed", 42L);
		random.putByte("have_next_next_gaussian", (byte) 0);
		random.putDouble("next_next_gaussian", 0.0);
		random.putInt("position_state", 0);
		return random;
	}

	private static byte[] encode(CompoundTag root) {
		var writer = new CanonicalWriter().rootCompound();
		CanonicalNbt.putAll(root, writer);
		return writer.end().toByteArray();
	}
}
