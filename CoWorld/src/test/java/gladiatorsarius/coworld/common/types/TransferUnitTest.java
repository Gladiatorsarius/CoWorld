package gladiatorsarius.coworld.common.types;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TransferUnitTest {
	private static final Identifier OVERWORLD = Identifier.withDefaultNamespace("overworld");
	private static final ChunkPos WEST = new ChunkPos(-1, 2);
	private static final ChunkPos EAST = new ChunkPos(0, 2);

	@Test
	void comparesMembersWithoutInputOrder() {
		var westFirst = new LinkedHashSet<>(List.of(WEST, EAST));
		var eastFirst = new LinkedHashSet<>(List.of(EAST, WEST));

		assertEquals(new TransferUnit(OVERWORLD, westFirst), new TransferUnit(OVERWORLD, eastFirst));
	}

	@Test
	void includesDimensionInIdentity() {
		var nether = Identifier.withDefaultNamespace("the_nether");

		assertNotEquals(new TransferUnit(OVERWORLD, Set.of(WEST)), new TransferUnit(nether, Set.of(WEST)));
	}

	@Test
	void copiesMembershipAtConstruction() {
		var supplied = new LinkedHashSet<>(List.of(WEST, EAST));
		var unit = new TransferUnit(OVERWORLD, supplied);

		supplied.remove(EAST);

		assertEquals(Set.of(WEST, EAST), unit.chunks());
	}

	@Test
	void doesNotExposeWritableMembership() {
		var unit = new TransferUnit(OVERWORLD, new LinkedHashSet<>(List.of(WEST, EAST)));

		assertThrows(UnsupportedOperationException.class, () -> unit.chunks().remove(EAST));
	}

	@Test
	void rejectsEmptyUnit() {
		assertThrows(IllegalArgumentException.class, () -> new TransferUnit(OVERWORLD, Set.of()));
	}
}
