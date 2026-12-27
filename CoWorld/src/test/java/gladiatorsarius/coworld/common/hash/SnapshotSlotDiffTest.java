package gladiatorsarius.coworld.common.hash;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SnapshotSlotDiffTest {
	/** The overworld: lowest section at -64, so a negative Y is ordinary here. */
	private static final LevelHeightAccessor LEVEL = LevelHeightAccessor.create(-64, 384);
	private static final ChunkPos CHUNK = new ChunkPos(-2, 3);
	/** The block list is ordered Y first: one Y level holds 256 slots, one 16-high section 4096. */
	private static final int SLOTS_PER_LEVEL = 256;
	private static final int SLOTS_PER_SECTION = 4096;
	private static final int SECTIONS = 24;

	@Test
	void theCornersOfTheLowestLevelIndexWhereTheyShould() {
		assertEquals(0, ResidentChunkSnapshotInstall.blockIndex(LEVEL, slot(0, 0, 0)));
		assertEquals(255, ResidentChunkSnapshotInstall.blockIndex(LEVEL, slot(15, 0, 15)));
		assertEquals(SLOTS_PER_LEVEL, ResidentChunkSnapshotInstall.blockIndex(LEVEL, slot(0, 1, 0)),
			"one Y level up is 256 slots along");
	}

	@Test
	void everySectionBoundaryRoundTripsAtBothCorners() {
		for (int section = 0; section < SECTIONS; section++) {
			int base = section * 16;
			assertEquals(section * SLOTS_PER_SECTION, ResidentChunkSnapshotInstall.blockIndex(LEVEL, slot(0, base, 0)),
				"section " + section + " starts at its own multiple of 4096");
			for (int corner : new int[] {0, 15}) {
				var slot = slot(corner, base + corner, corner);
				assertEquals(slot, ResidentChunkSnapshotInstall.slotOf(LEVEL, CHUNK,
					ResidentChunkSnapshotInstall.blockIndex(LEVEL, slot)), "section " + section + " corner " + corner);
			}
		}
	}

	@Test
	void aNegativeLowestSectionStartsAtZeroAndRoundTrips() {
		assertEquals(-64, slot(0, 0, 0).getY());
		assertEquals(slot(0, 0, 0), ResidentChunkSnapshotInstall.slotOf(LEVEL, CHUNK, 0));
	}

	@Test
	void bothChunkEdgesRoundTrip() {
		var west = slot(0, 40, 0);
		var east = slot(15, 40, 15);

		assertEquals(west, ResidentChunkSnapshotInstall.slotOf(LEVEL, CHUNK,
			ResidentChunkSnapshotInstall.blockIndex(LEVEL, west)));
		assertEquals(east, ResidentChunkSnapshotInstall.slotOf(LEVEL, CHUNK,
			ResidentChunkSnapshotInstall.blockIndex(LEVEL, east)));
		assertEquals(CHUNK.getMinBlockX(), west.getX());
		assertEquals(CHUNK.getMaxBlockX(), east.getX());
		assertEquals(CHUNK.getMinBlockZ(), west.getZ());
		assertEquals(CHUNK.getMaxBlockZ(), east.getZ());
	}

	@Test
	void identicalListsDifferNowhere() {
		var result = SnapshotSlotDiff.between(LEVEL, CHUNK, blocks(2), blocks(2));

		assertTrue(result.none());
		assertFalse(result.tooMany());
		assertTrue(result.only().isEmpty());
	}

	@Test
	void oneDifferingSlotIsNamedAtItsOwnIndex() {
		var before = blocks(2);
		var wanted = blocks(2);
		var differing = slot(15, 1, 15);
		int index = ResidentChunkSnapshotInstall.blockIndex(LEVEL, differing);
		wanted.set(index, IntTag.valueOf(7));

		var only = SnapshotSlotDiff.between(LEVEL, CHUNK, before, wanted).only().orElseThrow();

		assertEquals(index, only.index());
		assertEquals(differing, only.slot());
	}

	@Test
	void twoDifferingSlotsAreTooMany() {
		var before = blocks(2);
		var wanted = blocks(2);
		wanted.set(0, IntTag.valueOf(7));
		wanted.set(1, IntTag.valueOf(7));

		var result = SnapshotSlotDiff.between(LEVEL, CHUNK, before, wanted);

		assertTrue(result.tooMany());
		assertTrue(result.only().isEmpty());
		assertEquals(SnapshotSlotDiff.REPORTED_LIMIT, result.differing().size());
	}

	@Test
	void aSizeMismatchIsNeverOneSlot() {
		var result = SnapshotSlotDiff.between(LEVEL, CHUNK, blocks(2), blocks(3));

		assertTrue(result.tooMany());
		assertTrue(result.only().isEmpty());
	}

	@Test
	void aDifferenceInALaterSectionIsStillFound() {
		var before = blocks(SECTIONS);
		var wanted = blocks(SECTIONS);
		var differing = slot(0, 5 * 16, 0);
		wanted.set(ResidentChunkSnapshotInstall.blockIndex(LEVEL, differing), IntTag.valueOf(7));

		var only = SnapshotSlotDiff.between(LEVEL, CHUNK, before, wanted).only().orElseThrow();

		assertEquals(differing, only.slot());
		assertEquals(-64 + 5 * 16, only.slot().getY());
	}

	private static BlockPos slot(int x, int yOffset, int z) {
		return new BlockPos(CHUNK.getMinBlockX() + x, LEVEL.getMinY() + yOffset, CHUNK.getMinBlockZ() + z);
	}

	private static ListTag blocks(int sections) {
		var list = new ListTag();
		for (int index = 0; index < sections * SLOTS_PER_SECTION; index++) {
			list.add(IntTag.valueOf(0));
		}
		return list;
	}
}
