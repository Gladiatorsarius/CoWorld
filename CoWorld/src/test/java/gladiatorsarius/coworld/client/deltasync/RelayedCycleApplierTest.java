package gladiatorsarius.coworld.client.deltasync;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Boundary;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Change;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Frontier;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Group;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Target;
import gladiatorsarius.coworld.common.hash.PlainSlotState;
import gladiatorsarius.coworld.common.hash.ResidentChangeRecord;
import gladiatorsarius.coworld.common.protocol.CyclePackets.Cycle;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RelayedCycleApplierTest {
	private static final String OVERWORLD = "minecraft:overworld";
	private static final Chunk CHUNK = new Chunk(OVERWORLD, 2, 3);
	private static final UUID HISTORY = new UUID(0L, 5L);
	private static final UUID GROUP = new UUID(0L, 9L);
	private static final BlockPos POSITION = new BlockPos(2 * 16 + 1, 70, 3 * 16 + 2);
	private static final String DIGEST = "a".repeat(64);

	private static byte[] payload() {
		return ResidentChangeRecord.encode(new ResidentChangeRecord.Payload(POSITION,
			new PlainSlotState("minecraft:stone"), new PlainSlotState("minecraft:andesite"), DIGEST));
	}

	private static Cycle cycle(long sequence, long version, Map<Target, Change> records) {
		return new Cycle(sequence, Map.of(new History(OVERWORLD, HISTORY),
			new Frontier(0, 4, Map.of(CHUNK, new Boundary(version, 0)), Set.of(GROUP))), records);
	}

	private static Change change(long baseVersion) {
		return new Change(CHUNK, 0, 4, baseVersion, payload());
	}

	private static final class Slots implements RelayedCycleApplier.Slots {
		private int writes;
		private boolean refuse;
		private int refuseAfter = -1;

		@Override
		public boolean write(Chunk chunk, BlockPos position, PlainSlotState from, PlainSlotState to) {
			if (refuse || writes == refuseAfter) return false;
			writes++;
			return true;
		}
	}

	private static byte[] payload(BlockPos... positions) {
		var slots = new java.util.ArrayList<ResidentChangeRecord.Slot>();
		for (var position : positions) {
			slots.add(new ResidentChangeRecord.Slot(position, new PlainSlotState("minecraft:stone"),
				new PlainSlotState("minecraft:andesite")));
		}
		return ResidentChangeRecord.encode(new ResidentChangeRecord.Payload(slots, DIGEST));
	}

	@Test
	void aRecordWritesEverySlotItCarries() {
		var second = POSITION.offset(1, 0, 0);
		var applier = new RelayedCycleApplier();
		var slots = new Slots();

		var applied = applier.apply(cycle(1, 4, Map.of(CHUNK,
			new Change(CHUNK, 0, 4, 0, payload(POSITION, second)))), slots);

		assertEquals(1, applied.records());
		assertEquals(2, slots.writes, "a record with two slots writes both of them");
	}

	@Test
	void aRecordWhoseSecondSlotIsRefusedIsDroppedWholeAndHoldsItsVersion() {
		var applier = new RelayedCycleApplier();
		var slots = new Slots();
		slots.refuseAfter = 1;

		var applied = applier.apply(cycle(1, 4, Map.of(CHUNK,
			new Change(CHUNK, 0, 4, 0, payload(POSITION, POSITION.offset(1, 0, 0))))), slots);

		assertEquals(0, applied.records());
		assertEquals(1, applied.dropped());
		assertTrue(applier.appliedVersions().isEmpty(),
			"a chunk that took only part of the record must not be recorded as agreeing with that version");
	}

	@Test
	void aRelayedRecordIsAppliedOnceAndThenHeldOffByItsVersion() {
		var applier = new RelayedCycleApplier();
		var slots = new Slots();

		assertEquals(new RelayedCycleApplier.Applied(1, 0), applier.apply(cycle(1, 5, Map.of(CHUNK, change(4))), slots));
		assertEquals(new RelayedCycleApplier.Applied(0, 1),
			applier.apply(cycle(2, 5, Map.of(CHUNK, change(4))), slots), "the same version is stale");
		assertEquals(new RelayedCycleApplier.Applied(0, 1),
			applier.apply(cycle(3, 4, Map.of(CHUNK, change(3))), slots), "an older version is stale");
		assertEquals(1, slots.writes);
		assertEquals(Map.of(CHUNK, 5L), applier.appliedVersions());
	}

	@Test
	void aNewerVersionIsAppliedOnTopOfTheOneBefore() {
		var applier = new RelayedCycleApplier();
		var slots = new Slots();
		applier.apply(cycle(1, 5, Map.of(CHUNK, change(4))), slots);

		var applied = applier.apply(cycle(2, 6, Map.of(CHUNK, change(5))), slots);

		assertEquals(new RelayedCycleApplier.Applied(1, 0), applied);
		assertEquals(Map.of(CHUNK, 6L), applier.appliedVersions());
	}

	@Test
	void aSlotThisClientDoesNotHoldIsDropped() {
		var applier = new RelayedCycleApplier();
		var slots = new Slots();
		slots.refuse = true;

		var applied = applier.apply(cycle(1, 5, Map.of(CHUNK, change(4))), slots);

		assertEquals(new RelayedCycleApplier.Applied(0, 1), applied);
		assertTrue(applier.appliedVersions().isEmpty(), "a refused write does not advance the version");
	}

	@Test
	void anUndecodablePayloadOrAGroupRecordIsDropped() {
		var applier = new RelayedCycleApplier();
		var slots = new Slots();
		var group = new Group(OVERWORLD, GROUP);
		var records = new java.util.LinkedHashMap<Target, Change>();
		records.put(CHUNK, new Change(CHUNK, 0, 4, 4, new byte[] {1, 2, 3}));
		records.put(group, Change.group(group, 0, 4, new byte[] {4}));

		var applied = applier.apply(cycle(1, 5, records), slots);

		assertEquals(new RelayedCycleApplier.Applied(0, 2), applied);
		assertEquals(0, slots.writes);
	}

	@Test
	void aVersionOfZeroIsApplied() {
		var applier = new RelayedCycleApplier();
		var slots = new Slots();

		var applied = applier.apply(cycle(1, 0, Map.of(CHUNK, new Change(CHUNK, 0, 4, 0, payload()))), slots);

		assertEquals(new RelayedCycleApplier.Applied(1, 0), applied, "version zero is a version, not a missing one");
		assertEquals(Map.of(CHUNK, 0L), applier.appliedVersions());
	}

	@Test
	void clearingForgetsEveryAppliedVersion() {
		var applier = new RelayedCycleApplier();
		applier.apply(cycle(1, 5, Map.of(CHUNK, change(4))), new Slots());

		applier.clear();

		assertTrue(applier.appliedVersions().isEmpty());
	}
}
