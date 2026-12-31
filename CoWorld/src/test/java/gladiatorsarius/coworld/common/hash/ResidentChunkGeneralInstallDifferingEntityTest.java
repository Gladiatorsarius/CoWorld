package gladiatorsarius.coworld.common.hash;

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
