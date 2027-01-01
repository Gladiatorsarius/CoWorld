package gladiatorsarius.coworld.common.hash;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import org.junit.jupiter.api.Test;

/**
 * The entity refusal names the member that moved, and within a member the entry that moved: a shortened prefix of a
 * compound is not a diagnosis. Run 53022309661 printed the same prefix for both sides of a zombie's `attributes`, so
 * the attribute that differed was never named.
 */
class ResidentChunkGeneralInstallDifferingEntityTest {
	private static CompoundTag attribute(String id, double base) {
		var tag = new CompoundTag();
		tag.putString("id", id);
		tag.putDouble("base", base);
		return tag;
	}

	private static ListTag attributes(double followRange, double maxHealth) {
		var list = new ListTag();
		list.add(attribute("minecraft:follow_range", followRange));
		list.add(attribute("minecraft:generic.max_health", maxHealth));
		return list;
	}

	private static CompoundTag entity(String uuid, ListTag attributes) {
		var data = new CompoundTag();
		data.putString("id", "minecraft:zombie");
		data.put("attributes", attributes);
		var row = new CompoundTag();
		row.putString("uuid", uuid);
		row.put("data", data);
		return row;
	}

	@Test
	void aRowThatIsNotACompoundIsNamedAsSuch() {
		// A row the capture cannot read is named by its position rather than reported as a differing entity, because
		// there is nothing to compare in it.
		var wanted = new ListTag();
		wanted.add(new net.minecraft.nbt.StringTag("not a row"));
		var after = new ListTag();
		after.add(new net.minecraft.nbt.StringTag("not a row either"));

		String detail = ResidentChunkGeneralInstall.differingEntity(wanted, after);

		assertEquals("row 0 is not a compound", detail, "a row that is not a compound was not named: " + detail);
	}

	@Test
	void aRowWithoutItsDataCompoundIsNamedByItsUuid() {
		var wanted = new ListTag();
		var row = new CompoundTag();
		row.putString("uuid", "a");
		wanted.add(row);
		var after = new ListTag();
		var other = new CompoundTag();
		other.putString("uuid", "b");
		after.add(other);

		String detail = ResidentChunkGeneralInstall.differingEntity(wanted, after);

		assertTrue(detail.contains("has no data compound"), "a row without its data compound was not named: " + detail);
	}

	@Test
	void matchingRowsAreNotReportedAsADifferingRow() {
		// Every row is compared and the walk stops at the last one. One step past it would read a row that is not
		// there and report that instead of saying the two sides agree.
		String detail = ResidentChunkGeneralInstall.differingEntity(rows(entity("a", attributes(35.0d, 20.0d))),
			rows(entity("a", attributes(35.0d, 20.0d))));

		assertEquals("no differing row", detail, "a matching capture was reported as a differing row: " + detail);
	}

	@Test
	void theRefusalNamesNoMorePathsThanTheBudgetAllows() {
		// One refusal names at most DIFFERING_PATHS paths, and what the first key spends is what the next key no
		// longer has. Here the first key names four, so the second may name two.
		String detail = ResidentChunkGeneralInstall.differingEntity(rows(budgeted(1)), rows(budgeted(2)));

		assertEquals(6, detail.split("expected=", -1).length - 1,
			"the refusal did not stop at the path budget: " + detail);
	}

	private static CompoundTag budgeted(int value) {
		var first = new CompoundTag();
		for (int key = 0; key < 4; key++) first.putInt("a" + key, value);
		var second = new CompoundTag();
		for (int key = 0; key < 5; key++) second.putInt("b" + key, value);
		var data = new CompoundTag();
		data.putString("id", "minecraft:zombie");
		data.put("first", first);
		data.put("second", second);
		var row = new CompoundTag();
		row.putString("uuid", "a");
		row.put("data", data);
		return row;
	}

	private static ListTag rows(CompoundTag row) {
		var list = new ListTag();
		list.add(row);
		return list;
	}

	@Test
	void theAttributeThatMovedIsNamedRatherThanAShortenedPrefix() {
		String detail = ResidentChunkGeneralInstall.differingEntity(rows(entity("a", attributes(35.0d, 20.0d))),
			rows(entity("a", attributes(35.0d, 19.0d))));

		assertTrue(detail.contains("attributes[minecraft:generic.max_health]"), detail);
		assertTrue(detail.contains("expected="), detail);
		assertTrue(detail.contains("captured="), detail);
		assertTrue(!detail.contains("attributes[minecraft:follow_range]"), "an attribute that did not move is not named: "
			+ detail);
	}

	@Test
	void anAttributeOnOneSideOnlyIsNamedAtItsOwnPath() {
		var expected = new ListTag();
		expected.add(attribute("minecraft:follow_range", 35.0d));
		var captured = new ListTag();
		captured.add(attribute("minecraft:follow_range", 35.0d));
		captured.add(attribute("minecraft:generic.max_health", 20.0d));

		String detail = ResidentChunkGeneralInstall.differingEntity(rows(entity("a", expected)),
			rows(entity("a", captured)));

		assertTrue(detail.contains("attributes[minecraft:generic.max_health]"), detail);
		assertTrue(detail.contains("absent"), "the side that does not state it says so: " + detail);
	}

	@Test
	void aCountRefusalStillNamesBothSides() {
		String detail = ResidentChunkGeneralInstall.differingEntity(rows(entity("a", attributes(35.0d, 20.0d))),
			new ListTag());

		assertTrue(detail.contains("count expected=1 captured=0"), detail);
	}

	@Test
	void thePathsAreBounded() {
		var want = new CompoundTag();
		var have = new CompoundTag();
		for (int index = 0; index < 40; index++) {
			want.putDouble("k" + index, index);
			have.putDouble("k" + index, index + 1);
		}

		List<String> paths = ResidentChunkGeneralInstall.differingPaths("member", want, have, 6);

		assertTrue(paths.size() <= 6, "a refusal stays one log line: " + paths);
		assertTrue(paths.getFirst().startsWith("member.k"), paths.toString());
	}
}
