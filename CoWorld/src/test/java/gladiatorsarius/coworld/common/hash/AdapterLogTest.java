package gladiatorsarius.coworld.common.hash;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

class AdapterLogTest {
	/** A root that carries only some of the lists is counted with zeros for the rest, in the documented order. */
	@Test
	void countsTheListsAnIncomingRootCarries() {
		var root = new CompoundTag();
		root.put("blocks", listOf(3));
		root.put("entities", listOf(1));

		assertArrayEquals(new int[]{3, 0, 1, 0, 0}, AdapterLog.countsOf(root));
	}

	@Test
	void countsAnEmptyRootAsNoListsAtAll() {
		assertArrayEquals(new int[]{0, 0, 0, 0, 0}, AdapterLog.countsOf(new CompoundTag()));
	}

	private static ListTag listOf(int size) {
		var list = new ListTag();
		for (int i = 0; i < size; i++) {
			list.add(new CompoundTag());
		}
		return list;
	}
}
