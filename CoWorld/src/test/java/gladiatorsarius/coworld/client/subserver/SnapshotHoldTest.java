package gladiatorsarius.coworld.client.subserver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import gladiatorsarius.coworld.common.protocol.SnapshotPackets;
import org.junit.jupiter.api.Test;

class SnapshotHoldTest {
	private static final net.minecraft.resources.Identifier WORLD =
		net.minecraft.resources.Identifier.withDefaultNamespace("overworld");
	private static final java.util.UUID SESSION = java.util.UUID.fromString("00000000-0000-0000-0000-0000000000cc");

	@Test
	void clearingDropsWhatAnotherSessionHeld() {
		var hold = new SnapshotHold(4);
		hold.hold(snapshot(1, 1, 10));
		hold.hold(snapshot(2, 2, 11));

		hold.clear();

		assertEquals(0, hold.size(), "a new session starts with nothing held for the previous one");
		assertTrue(hold.take(4).isEmpty());
	}

	@Test
	void clearingKeepsTheUnitBeingPreparedFirst() {
		var hold = new SnapshotHold(8);
		hold.hold(snapshot(0, 0, 1));
		hold.prefer(WORLD, List.of(new net.minecraft.world.level.ChunkPos(9, -9)));
		// The offer that named the unit arrived before the session was accepted, and nothing names it again after.
		hold.clear();
		hold.hold(snapshot(0, 0, 1));
		hold.hold(snapshot(9, -9, 1));

		var taken = hold.take(1);
		assertEquals(1, taken.size());
		assertEquals(9, taken.getFirst().x(),
			"a cleared hold keeps the unit it was told to prepare first, or the unit queues behind the view square");
	}

	@Test
	void theHoldSaysWhenTheUnitBeingPreparedIsStillWaitingHere() {
		// The client owes that one a send even when the room it was given is spent: the child's intake makes room for
		// an offered chunk, and a unit snapshot that never leaves this hold is a preparation that cannot finish.
		var hold = new SnapshotHold(8);
		hold.prefer(WORLD, List.of(new net.minecraft.world.level.ChunkPos(9, -9)));
		hold.hold(snapshot(0, 0, 1));

		assertFalse(hold.holdsPreferred(), "a hold with only view chunks owes the unit nothing");
		hold.hold(snapshot(9, -9, 1));
		assertTrue(hold.holdsPreferred(), "the unit being prepared is waiting here");
		hold.take(8);
		assertFalse(hold.holdsPreferred(), "and it is not waiting once it has been taken");
	}

	@Test
	void aNewerSnapshotForTheSameChunkReplacesTheOlderOne() {
		var hold = new SnapshotHold(4);

		assertTrue(hold.hold(snapshot(1, 1, 10)));
		assertTrue(hold.hold(snapshot(1, 1, 11)));

		assertEquals(1, hold.size(), "one chunk is one entry however many snapshots it was sent");
		var taken = hold.take(4);
		assertEquals(1, taken.size());
		assertEquals(11, taken.getFirst().version(), "the newest snapshot for the chunk is the one held");
	}

	@Test
	void theUnitBeingPreparedIsTakenBeforeTheViewSquare() {
		var hold = new SnapshotHold(8);
		hold.hold(snapshot(0, 0, 1));
		hold.hold(snapshot(1, 0, 1));
		hold.hold(snapshot(9, -9, 1));
		hold.prefer(WORLD, List.of(new net.minecraft.world.level.ChunkPos(9, -9)));

		var taken = hold.take(1);
		assertEquals(1, taken.size());
		assertEquals(9, taken.getFirst().x(), "the unit the child is preparing comes first, whatever arrived first");
	}

	@Test
	void aClearedPreferenceGoesBackToArrivalOrder() {
		var hold = new SnapshotHold(8);
		hold.hold(snapshot(0, 0, 1));
		hold.hold(snapshot(9, -9, 1));
		hold.prefer(WORLD, List.of(new net.minecraft.world.level.ChunkPos(9, -9)));
		hold.clearPreferred();

		assertEquals(0, hold.take(1).getFirst().x(), "with nothing being prepared the oldest snapshot goes first");
	}

	@Test
	void theHoldRefusesANewChunkWhenItIsFullAndKeepsWhatItHas() {
		var hold = new SnapshotHold(2);
		assertTrue(hold.hold(snapshot(0, 0, 1)));
		assertTrue(hold.hold(snapshot(1, 0, 1)));

		assertFalse(hold.hold(snapshot(2, 0, 1)), "a third chunk does not fit in a hold of two");
		assertTrue(hold.hold(snapshot(0, 0, 2)), "a snapshot for a chunk already held always fits");

		assertEquals(2, hold.size());
	}

	@Test
	void takeReturnsTheOldestFirstAndForgetsThem() {
		var hold = new SnapshotHold(4);
		hold.hold(snapshot(0, 0, 1));
		hold.hold(snapshot(1, 0, 1));
		hold.hold(snapshot(2, 0, 1));

		var first = hold.take(2);
		assertEquals(List.of(0, 1), first.stream().map(SnapshotPackets.Snapshot::x).toList());
		assertEquals(1, hold.size(), "a taken snapshot is not held any more");

		assertEquals(1, hold.take(0).size() + hold.size(), "a take of zero takes nothing");
	}

	@Test
	void aHoldNeedsAPositiveCapacity() {
		org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () -> new SnapshotHold(0));
	}

	@Test
	void aNewPreferenceReplacesTheOldOne() {
		var hold = new SnapshotHold(8);
		hold.prefer(WORLD, List.of(new net.minecraft.world.level.ChunkPos(1, 1)));
		hold.prefer(WORLD, List.of(new net.minecraft.world.level.ChunkPos(2, 2)));
		hold.hold(snapshot(1, 1, 1));

		assertFalse(hold.holdsPreferred(), "the first preference is gone once a second one names the unit");
	}

	@Test
	void takeStopsExactlyAtItsLimit() {
		var hold = new SnapshotHold(8);
		hold.prefer(WORLD, List.of(new net.minecraft.world.level.ChunkPos(1, 1),
			new net.minecraft.world.level.ChunkPos(2, 2)));
		hold.hold(snapshot(1, 1, 1));
		hold.hold(snapshot(2, 2, 2));
		hold.hold(snapshot(3, 3, 3));

		assertEquals(1, hold.take(1).size(), "the preferred pass stops at the limit");
		assertEquals(2, hold.take(2).size(), "the arrival pass stops at the limit");
	}

	@Test
	void aTakeReportsWhatItHeldWhenDebugIsOn() {
		var hold = new SnapshotHold(4);
		hold.hold(snapshot(1, 1, 1));
		gladiatorsarius.coworld.client.log.CoWorldLog.configure("debug");
		try (var log = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldClient")) {
			hold.take(4);

			assertEquals("INFO", log.only("[subserver] hold take"));
			// A take of nothing returns before it looks at the hold, so it says nothing.
			assertTrue(hold.take(0).isEmpty());
			assertEquals(1, log.lines().size(), log.lines().toString());
		} finally {
			gladiatorsarius.coworld.client.log.CoWorldLog.configure("info");
		}
	}

	private static SnapshotPackets.Snapshot snapshot(int x, int z, long version) {
		return new SnapshotPackets.Snapshot(SESSION, WORLD, x, z, 0L, version, 0L, new byte[] {1});
	}
}
