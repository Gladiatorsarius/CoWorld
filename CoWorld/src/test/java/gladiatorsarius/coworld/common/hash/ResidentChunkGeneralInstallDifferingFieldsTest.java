package gladiatorsarius.coworld.common.hash;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * The refusal message names the drift, and the install tail does not name the light it cannot have proved yet: the
 * install queues the light rows and the engine publishes them later, so a light-only difference at the install tail is
 * not a difference, while a root field the snapshot lacks is named at both tails.
 */
class ResidentChunkGeneralInstallDifferingFieldsTest {
	private static final CanonicalReader.Limits LIMITS = new CanonicalReader.Limits(1 << 20, 64, 1 << 20);

	private static byte[] snapshot(byte[] light, boolean lightCorrect, boolean withModData) {
		var writer = new CanonicalWriter().rootCompound();
		writer.putInt("chunk_x", 4);
		writer.putInt("chunk_z", 5);
		writer.putInt("hash_format", ChunkSnapshotCapture.HASH_FORMAT);
		if (withModData) writer.putByteArray("mod_data", new byte[] {1, 2});
		writer.beginCompound("extra");
		writer.putByteArray("light", light);
		writer.putByte("light_correct", (byte) (lightCorrect ? 1 : 0));
		writer.putLong("sub_tick_count", 0L);
		writer.end();
		return writer.end().toByteArray();
	}

	@Test
	void aLightOnlyDifferenceIsNotNamedAtTheInstallTail() {
		var wanted = snapshot(new byte[] {1, 2, 3}, true, true);
		var after = snapshot(new byte[] {9, 9, 9}, false, true);
		assertEquals(List.of(), ResidentChunkGeneralInstall.differingFields(after, wanted,
			Set.of("light", "light_correct"), LIMITS), "the install tail compared light it has not published yet");
		assertTrue(ResidentChunkGeneralInstall.differingFields(after, wanted, Set.of(), LIMITS)
			.contains("extra.light"), "the verdict tail did not name the light that differs");
	}

	@Test
	void rowsThatNameThemselvesAreMatchedByIdRatherThanByPosition() {
		// An entity's attributes are a set: the rows carry their own id, so a reordered list is the same list. Only
		// a list whose rows do not name themselves falls back to comparing position by position.
		var wanted = new net.minecraft.nbt.ListTag();
		var after = new net.minecraft.nbt.ListTag();
		wanted.add(namedRow("minecraft:generic.max_health", 20));
		wanted.add(namedRow("minecraft:generic.movement_speed", 5));
		after.add(namedRow("minecraft:generic.movement_speed", 5));
		after.add(namedRow("minecraft:generic.max_health", 20));

		var named = ResidentChunkGeneralInstall.differingPaths("attributes", wanted, after, 8);

		assertEquals(List.of(), named, "a reordered set of self-naming rows was named as a difference: " + named);
	}

	@Test
	void rowsThatDoNotNameThemselvesAreComparedByPosition() {
		// The id-matched comparison is only for lists whose every row names itself. A row without an id falls back
		// to comparing the list position by position, where the difference is named.
		var wanted = new net.minecraft.nbt.ListTag();
		var after = new net.minecraft.nbt.ListTag();
		var wantRow = new net.minecraft.nbt.CompoundTag();
		wantRow.putInt("value", 1);
		var haveRow = new net.minecraft.nbt.CompoundTag();
		haveRow.putInt("value", 2);
		wanted.add(wantRow);
		after.add(haveRow);

		var named = ResidentChunkGeneralInstall.differingPaths("attributes", wanted, after, 8);

		assertEquals(1, named.size(), "a list whose rows do not name themselves was not compared by position: " + named);
	}

	private static net.minecraft.nbt.CompoundTag namedRow(String id, int value) {
		var row = new net.minecraft.nbt.CompoundTag();
		row.putString("id", id);
		row.putInt("value", value);
		return row;
	}

	@Test
	void theDifferingPathsStopAtTheLimit() {
		// The line that names a difference has room for a fixed number of them, and the walk stops as soon as it
		// has that many rather than one past it.
		var wanted = new net.minecraft.nbt.CompoundTag();
		var after = new net.minecraft.nbt.CompoundTag();
		for (int key = 0; key < 5; key++) {
			wanted.putInt("k" + key, key);
			after.putInt("k" + key, key + 1);
		}

		var named = ResidentChunkGeneralInstall.differingPaths("extra", wanted, after, 3);

		assertEquals(3, named.size(), "the walk did not stop at the limit: " + named);
	}

	@Test
	void aLimitOfZeroNamesNoDifference() {
		// A caller that has no room names nothing at all rather than one entry.
		var named = ResidentChunkGeneralInstall.differingPaths("extra",
			new net.minecraft.nbt.IntTag(1), new net.minecraft.nbt.IntTag(2), 0);

		assertEquals(List.of(), named, "a walk with no room still named a difference: " + named);
	}

	@Test
	void aValueThatRendersToTheBriefBoundIsNamedInFull() {
		// A refusal names a differing value as a bounded fragment: whole up to 160 characters of its own rendering,
		// cut after that. A StringTag renders with its quotes, so 158 characters render to exactly 160 - the case
		// that sits on the bound, and it has to come through whole.
		var payload = "x".repeat(158);
		var named = ResidentChunkGeneralInstall.differingPaths("extra.note",
			new net.minecraft.nbt.StringTag(payload), new net.minecraft.nbt.StringTag("y".repeat(158)), 8);

		assertEquals(1, named.size());
		assertTrue(named.getFirst().contains(payload),
			"the refusal cut a value that renders to the brief bound: " + named);
	}

	@Test
	void aRootTheDecoderCannotReadIsNamedUndecodable() {
		// A capture the decoder throws on is a difference the refusal has to state, not an empty list that reads as
		// "nothing differs".
		var named = ResidentChunkGeneralInstall.differingFields(new byte[] {(byte) 0xFF, 0, 0, 0},
			snapshot(new byte[] {1, 2, 3}, true, true), LIMITS);

		assertEquals(List.of("undecodable"), named, "a root the decoder cannot read was not named: " + named);
	}

	@Test
	void anExtraSectionOnOneSideOnlyIsNamed() {
		// A root that carries the extra compound on one side and not the other is a difference in its own right, not
		// an empty comparison of two absent sections.
		var withExtra = snapshot(new byte[] {1, 2, 3}, true, true);

		var named = ResidentChunkGeneralInstall.differingFields(rootWithoutExtra(), withExtra, LIMITS);

		assertTrue(named.contains("extra on one side only"),
			"an extra section on one side only was not named: " + named);
	}

	private static byte[] rootWithoutExtra() {
		var writer = new CanonicalWriter().rootCompound();
		writer.putInt("chunk_x", 4);
		writer.putInt("chunk_z", 5);
		writer.putInt("hash_format", ChunkSnapshotCapture.HASH_FORMAT);
		return writer.end().toByteArray();
	}

	@Test
	void aRootKeyTheSnapshotLacksIsNamed() {
		var wanted = snapshot(new byte[] {1}, true, false);
		var after = snapshot(new byte[] {1}, true, true);
		var named = ResidentChunkGeneralInstall.differingFields(after, wanted, LIMITS);
		assertTrue(named.stream().anyMatch(field -> field.startsWith("root fields") && field.contains("mod_data")),
			"the refusal did not name the root field the snapshot lacks: " + named);
	}
}
