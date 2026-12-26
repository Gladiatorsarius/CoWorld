package gladiatorsarius.coworld.common.hash;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueOutput;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlockEntityCaptureTest {
	private static CompoundTag source() {
		CompoundTag tag = new CompoundTag();
		tag.putString("id", "minecraft:chest");
		tag.putString("CustomName", "X");
		tag.putInt("x", 1);
		tag.putInt("y", -2);
		tag.putInt("z", 3);
		return tag;
	}

	private static byte[] encode(CompoundTag tag) {
		CanonicalWriter writer = new CanonicalWriter();
		writer.rootCompound();
		CanonicalNbt.put("data", tag, writer);
		writer.end();
		return writer.toByteArray();
	}

	@Test
	void acceptsNativeOutputWithNoEncodeProblems() {
		var problems = new ProblemReporter.Collector();
		var out = TagValueOutput.createWithoutContext(problems);
		out.store("valid", Codec.intRange(0, 1), 1);

		assertEquals(1, BlockEntityCapture.checkedSaveResult(out, problems).getInt("valid").orElseThrow().intValue());
	}

	@Test
	void refusesPartialNativeOutputAfterARealCodecEncodeProblem() {
		var problems = new ProblemReporter.Collector();
		var out = TagValueOutput.createWithoutContext(problems);
		out.putInt("already_encoded", 11);
		out.store("invalid", Codec.intRange(0, 1), 42);

		assertThrows(IllegalStateException.class, () -> BlockEntityCapture.checkedSaveResult(out, problems));
	}

	@Test
	void removesKeepPacked() {
		CompoundTag tag = source();
		tag.putBoolean("keepPacked", true);

		assertFalse(BlockEntityCapture.normalize(tag).contains("keepPacked"));
	}

	@Test
	void removesCoordinates() {
		CompoundTag normalized = BlockEntityCapture.normalize(source());

		assertFalse(normalized.contains("x") || normalized.contains("y") || normalized.contains("z"));
	}

	@Test
	void keepsOtherKeys() {
		CompoundTag normalized = BlockEntityCapture.normalize(source());

		assertEquals("minecraft:chest", normalized.getStringOr("id", ""));
		assertEquals("X", normalized.getStringOr("CustomName", ""));
	}

	@Test
	void doesNotMutateSource() {
		CompoundTag tag = source();
		tag.putBoolean("keepPacked", true);
		CompoundTag normalized = BlockEntityCapture.normalize(tag);

		assertNotSame(tag, normalized);
		assertTrue(tag.contains("x"));
		assertTrue(tag.contains("keepPacked"));
	}

	@Test
	void normalizesLiveAndPendingToSameData() {
		CompoundTag live = source();
		live.putBoolean("keepPacked", false);
		CompoundTag pending = source();
		pending.putBoolean("keepPacked", true);

		assertArrayEquals(encode(BlockEntityCapture.normalize(live)),
			encode(BlockEntityCapture.normalize(pending)));
	}

	@Test
	void detectsPendingPiston() {
		CompoundTag data = new CompoundTag();
		data.putString("id", "minecraft:piston");

		assertTrue(BlockEntityCapture.isPiston(data));
	}

	@Test
	void writesPistonOverlayValues() {
		CompoundTag data = new CompoundTag();

		BlockEntityCapture.writePistonOverlay(data,
			new BlockEntityCapture.PistonState(0.5F, 0.25F, 42L, 3));

		assertEquals(0.5F, data.getFloatOr("progress", -1.0F));
		assertEquals(0.25F, data.getFloatOr("progress_o", -1.0F));
		assertEquals(42L, data.getLongOr("last_ticked", -1L));
		assertEquals(3, data.getIntOr("death_ticks", -1));
	}

	@Test
	void replacesSavedProgressWithLiveValue() {
		CompoundTag data = new CompoundTag();
		data.putFloat("progress", 0.1F);

		BlockEntityCapture.writePistonOverlay(data,
			new BlockEntityCapture.PistonState(0.5F, 0.25F, 42L, 3));

		assertEquals(0.5F, data.getFloatOr("progress", -1.0F));
	}

	@Test
	void readsPistonOverlayValues() {
		CompoundTag data = new CompoundTag();
		data.putFloat("progress", 0.5F);
		data.putFloat("progress_o", 0.25F);
		data.putLong("last_ticked", 42L);
		data.putInt("death_ticks", 3);

		assertEquals(new BlockEntityCapture.PistonState(0.5F, 0.25F, 42L, 3),
			BlockEntityCapture.readPistonOverlay(data));
	}

	@Test
	void rejectsMissingPistonOverlayValue() {
		CompoundTag data = new CompoundTag();
		data.putFloat("progress", 0.5F);

		assertThrows(IllegalStateException.class,
			() -> BlockEntityCapture.readPistonOverlay(data));
	}

	@Test
	void writesEntryGoldenBytes() {
		CanonicalWriter writer = new CanonicalWriter();
		writer.rootCompound().beginList("block_entities");
		BlockEntityCapture.writeEntry(writer, 1, -2, 3, source());
		writer.end().end();

		assertArrayEquals(HexFormat.of().parseHex(
			"0a000000010000000e626c6f636b5f656e74697469657309000000010a0000000400000004646174610a000000020000000a437573746f6d4e616d65080000000158000000026964080000000f6d696e6563726166743a636865737400000001780300000001000000017903fffffffe000000017a0300000003"),
			writer.toByteArray());
	}

	@Test
	void sortsByYThenZThenX() {
		List<BlockPos> positions = new ArrayList<>(List.of(
			new BlockPos(2, 0, 0),
			new BlockPos(0, 1, 0),
			new BlockPos(0, 0, 1),
			new BlockPos(1, 0, 1),
			new BlockPos(0, 0, 0)));

		positions.sort(BlockEntityCapture.BY_YZX);

		assertEquals(List.of(
			new BlockPos(0, 0, 0),
			new BlockPos(2, 0, 0),
			new BlockPos(0, 0, 1),
			new BlockPos(1, 0, 1),
			new BlockPos(0, 1, 0)), positions);
	}
}
