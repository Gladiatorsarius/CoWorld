package gladiatorsarius.coworld.common.hash;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderOwner;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.PalettedContainerRO;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.HexFormat;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExtraCaptureTest {
	@Test
	void keepsNewerDestinationTickCounter() {
		assertEquals(200L, ExtraCapture.restoredSubTickCount(200, List.of(tickCounter(100))));
	}

	@Test
	void advancesDestinationToAgreedCapturedTickCounter() {
		assertEquals(100L, ExtraCapture.restoredSubTickCount(80, List.of(tickCounter(100), tickCounter(100))));
	}

	@Test
	void rejectsDisagreeingCapturedTickCounters() {
		assertThrows(IllegalArgumentException.class, () ->
			ExtraCapture.restoredSubTickCount(80, List.of(tickCounter(100), tickCounter(101))));
	}

	@Test
	void rejectsExhaustedScheduledTickCounter() {
		assertThrows(IllegalArgumentException.class, () ->
			ExtraCapture.restoredSubTickCount(80, List.of(tickCounter(Long.MAX_VALUE))));
	}

	private static CompoundTag tickCounter(long value) {
		CompoundTag extra = new CompoundTag();
		extra.putLong("sub_tick_count", value);
		return extra;
	}

	@Test
	void refusesToCaptureExhaustedScheduledTickCounter() {
		var writer = new CanonicalWriter().rootCompound();
		assertThrows(IllegalStateException.class,
			() -> ExtraCapture.writeMetadata(writer, "minecraft:full", 0, true, Long.MAX_VALUE));
	}

	@Test
	void writesMetadataGoldenBytes() {
		CanonicalWriter writer = new CanonicalWriter();
		writer.rootCompound().beginCompound("extra");
		ExtraCapture.writeMetadata(writer, "minecraft:full", 42L, true, 99L);
		writer.end().end();

		assertArrayEquals(HexFormat.of().parseHex(
			"0a000000010000000565787472610a000000040000000c6368756e6b5f737461747573080000000e6d696e6563726166743a66756c6c0000000e696e686162697465645f74696d6504000000000000002a0000000d6c696768745f636f727265637401010000000e7375625f7469636b5f636f756e74040000000000000063"),
			writer.toByteArray());
	}

	@Test
	void rejectsNonFullChunkStatus() {
		CanonicalWriter writer = new CanonicalWriter();
		writer.rootCompound();

		assertThrows(IllegalStateException.class,
			() -> ExtraCapture.writeMetadata(writer, "minecraft:terrain", 0L, true, 0L));
	}

	@Test
	void rejectsPendingChunkUpgradeData() {
		assertThrows(IllegalStateException.class, () -> ExtraCapture.requireNoUpgradeData(false));
	}

	@Test
	void rejectsChunkBlendingData() {
		assertThrows(IllegalStateException.class, () -> ExtraCapture.requireNoBlendingData(true));
	}

	@Test
	void writesBiomeSectionWithSortedPalette() {
		String[] cells = biomeCells();
		CanonicalWriter writer = new CanonicalWriter();
		writer.rootCompound().beginList("biomes");
		ExtraCapture.writeBiomeSection(writer, 3, cells);
		writer.end().end();

		assertArrayEquals(HexFormat.of().parseHex(
			"0a000000010000000662696f6d657309000000010a0000000300000004646174610b00000040000000020000000200000002000000020000000200000002000000020000000200000002000000020000000200000002000000020000000200000002000000020000000200000002000000020000000200000002000000020000000200000002000000020000000200000002000000020000000200000002000000020000000200000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000010000000100000001000000010000000100000001000000010000000100000001000000010000000100000001000000010000000100000001000000010000000770616c65747465090000000308000000106d696e6563726166743a64657365727408000000106d696e6563726166743a666f7265737408000000106d696e6563726166743a706c61696e7300000001790300000003"),
			writer.toByteArray());
	}

	@Test
	void rejectsBiomeSectionWithWrongCellCount() {
		CanonicalWriter writer = new CanonicalWriter();
		writer.rootCompound().beginList("biomes");

		assertThrows(IllegalArgumentException.class,
			() -> ExtraCapture.writeBiomeSection(writer, 0, new String[63]));
	}

	@Test
	void samplesBiomesAtQuartCoordinates() {
		Holder<Biome>[] holders = biomeHolders();
		PalettedContainerRO<Holder<Biome>> biomes = fakeBiomes(holders);
		String[] cells = new String[64];

		ExtraCapture.collectBiomeCells(biomes, cells);

		assertEquals("coworld:q0", cells[0]);
		assertEquals("coworld:q1", cells[1]);
		assertEquals("coworld:q4", cells[4]);
		assertEquals("coworld:q16", cells[16]);
		assertEquals("coworld:q63", cells[63]);
	}

	@Test
	void writesLightLayerGoldenBytes() {
		CanonicalWriter writer = new CanonicalWriter();
		writer.rootCompound().beginList("light");
		ExtraCapture.writeLightLayer(writer, -4, "block", new byte[] {0x12, 0x34});
		writer.end().end();

		assertArrayEquals(HexFormat.of().parseHex(
			"0a00000001000000056c6967687409000000010a00000003000000046461746107000000021234000000056c617965720800000005626c6f636b000000017903fffffffc"),
			writer.toByteArray());
	}

	@Test
	void capturesHomogeneousLightWithoutExpandingLiveLayer() {
		DataLayer source = new DataLayer(7);
		CanonicalWriter writer = new CanonicalWriter();
		writer.rootCompound().beginList("light");

		ExtraCapture.writeLightLayer(writer, -16, "sky", source);

		assertTrue(source.isDefinitelyHomogenous());
	}

	@Test
	void writesHeightmapGoldenBytes() {
		CanonicalWriter writer = new CanonicalWriter();
		writer.rootCompound().beginList("heightmaps");
		ExtraCapture.writeHeightmap(writer, "WORLD_SURFACE", new long[] {1L, -2L});
		writer.end().end();

		assertArrayEquals(HexFormat.of().parseHex(
			"0a000000010000000a6865696768746d61707309000000010a0000000200000004646174610c000000020000000000000001fffffffffffffffe0000000474797065080000000d574f524c445f53555246414345"),
			writer.toByteArray());
	}

	private static String[] biomeCells() {
		String[] cells = new String[64];
		for (int i = 0; i < 32; i++) cells[i] = "minecraft:plains";
		for (int i = 32; i < 48; i++) cells[i] = "minecraft:desert";
		for (int i = 48; i < 64; i++) cells[i] = "minecraft:forest";
		return cells;
	}

	@SuppressWarnings("unchecked")
	private static Holder<Biome>[] biomeHolders() {
		Holder<Biome>[] holders = new Holder[64];
		HolderOwner<Biome> owner = new HolderOwner<>() {};
		for (int i = 0; i < holders.length; i++) {
			ResourceKey<Biome> key = ResourceKey.create(Registries.BIOME,
				Identifier.fromNamespaceAndPath("coworld", "q" + i));
			holders[i] = Holder.Reference.createStandAlone(owner, key);
		}
		return holders;
	}

	@SuppressWarnings("unchecked")
	private static PalettedContainerRO<Holder<Biome>> fakeBiomes(Holder<Biome>[] holders) {
		return (PalettedContainerRO<Holder<Biome>>) Proxy.newProxyInstance(
			PalettedContainerRO.class.getClassLoader(), new Class<?>[] {PalettedContainerRO.class},
			(proxy, method, args) -> {
				if (method.getName().equals("get")) {
					int x = (Integer) args[0];
					int y = (Integer) args[1];
					int z = (Integer) args[2];
					return holders[(y * 4 + z) * 4 + x];
				}
				if (method.getName().equals("toString")) return "fakeBiomes";
				throw new UnsupportedOperationException(method.getName());
			});
	}
}
