package gladiatorsarius.coworld.server.deltasync;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Boundary;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Change;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Frontier;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Group;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Header;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Target;
import gladiatorsarius.coworld.common.hash.PlainSlotState;
import gladiatorsarius.coworld.common.hash.ResidentChangeRecord;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ServerChunkInstallTest {
	private static final String OVERWORLD = "minecraft:overworld";
	private static final Chunk CHUNK = new Chunk(OVERWORLD, 3, -4);
	private static final Chunk NEIGHBOUR = new Chunk(OVERWORLD, 4, -4);
	private static final UUID HISTORY = new UUID(0L, 7L);
	private static final UUID GROUP = new UUID(0L, 9L);
	private static final BlockPos INSIDE = new BlockPos(3 * 16 + 2, 70, -4 * 16 + 3);
	private static final String DIGEST = "a".repeat(64);

	private static Change change(Chunk chunk, BlockPos position) {
		var payload = new ResidentChangeRecord.Payload(position, new PlainSlotState("minecraft:stone"),
			new PlainSlotState("minecraft:andesite"), DIGEST);
		return new Change(chunk, 0, 11, 5, ResidentChangeRecord.encode(payload));
	}

	private static Header header(Map<Chunk, Boundary> chunks, Set<UUID> groups, Set<Target> inventory) {
		var frontier = new Frontier(0, 11, chunks, groups);
		return new Header(1, Map.of(new CompletedCycles.History(OVERWORLD, HISTORY), frontier), inventory, 64);
	}

	@Test
	void aRecordBecomesOneWriteInItsOwnChunk() {
		var records = Map.<Target, Change>of(CHUNK, change(CHUNK, INSIDE));

		var plan = ServerChunkInstall.plan(header(Map.of(CHUNK, new Boundary(6, 0)), Set.of(), records.keySet()), records);

		assertEquals(1, plan.writes().size());
		var write = plan.writes().getFirst();
		assertEquals(CHUNK, write.chunk());
		assertEquals(INSIDE, write.position());
		assertEquals(new PlainSlotState("minecraft:stone"), write.from());
		assertEquals(new PlainSlotState("minecraft:andesite"), write.to());
	}

	private static Change change(Chunk chunk, java.util.List<BlockPos> positions) {
		var slots = new java.util.ArrayList<ResidentChangeRecord.Slot>();
		for (var position : positions) {
			slots.add(new ResidentChangeRecord.Slot(position, new PlainSlotState("minecraft:stone"),
				new PlainSlotState("minecraft:andesite")));
		}
		return new Change(chunk, 0, 11, 5, ResidentChangeRecord.encode(new ResidentChangeRecord.Payload(slots, DIGEST)));
	}

	@Test
	void aRecordWithSeveralSlotsBecomesOneWritePerSlotInItsOwnChunk() {
		var second = INSIDE.offset(1, 0, 0);
		var third = INSIDE.offset(0, 1, 0);
		var records = Map.<Target, Change>of(CHUNK, change(CHUNK, java.util.List.of(INSIDE, second, third)));

		var plan = ServerChunkInstall.plan(header(Map.of(CHUNK, new Boundary(6, 0)), Set.of(), records.keySet()), records);

		assertEquals(java.util.List.of(INSIDE, second, third),
			plan.writes().stream().map(ServerChunkInstall.Write::position).toList(),
			"a tick that moved three slots travels as one record and installs three writes");
		assertEquals(Set.of(CHUNK), plan.writes().stream().map(ServerChunkInstall.Write::chunk)
			.collect(java.util.stream.Collectors.toSet()));
	}

	@Test
	void aRecordWhoseSecondSlotIsInAnotherChunkIsRefusedWhole() {
		var records = Map.<Target, Change>of(CHUNK,
			change(CHUNK, java.util.List.of(INSIDE, INSIDE.offset(16, 0, 0))));

		var refused = assertThrows(ServerChunkInstall.Refused.class,
			() -> ServerChunkInstall.plan(header(Map.of(CHUNK, new Boundary(6, 0)), Set.of(), records.keySet()), records));

		assertEquals(ServerChunkInstall.Refusal.OUTSIDE_CHUNK, refused.refusal(),
			"one slot outside the chunk refuses the whole record rather than installing the rest");
	}

	@Test
	void everyFrontierChunkIsAnchoredAtItsOwnBoundary() {
		var chunks = new LinkedHashMap<Chunk, Boundary>();
		chunks.put(CHUNK, new Boundary(6, 0));
		chunks.put(NEIGHBOUR, new Boundary(1, 0));
		var records = Map.<Target, Change>of(CHUNK, change(CHUNK, INSIDE));

		var plan = ServerChunkInstall.plan(header(chunks, Set.of(), records.keySet()), records);

		assertEquals(Set.of(new ServerChunkInstall.Anchor(CHUNK, 11, 6),
			new ServerChunkInstall.Anchor(NEIGHBOUR, 11, 1)), Set.copyOf(plan.anchors()),
			"a quiet chunk keeps its version and moves its tick; a changed one carries the cycle's");
	}

	@Test
	void aPayloadThisServerCannotDecodeRefusesTheWholeCycle() {
		var records = Map.<Target, Change>of(CHUNK, new Change(CHUNK, 0, 11, 5, new byte[] {1, 2, 3}));

		var refused = assertThrows(ServerChunkInstall.Refused.class,
			() -> ServerChunkInstall.plan(header(Map.of(CHUNK, new Boundary(6, 0)), Set.of(), records.keySet()), records));

		assertEquals(ServerChunkInstall.Refusal.UNDECODABLE_RECORD, refused.refusal());
	}

	@Test
	void aRecordWhosePositionIsInAnotherChunkIsRefused() {
		var records = Map.<Target, Change>of(CHUNK, change(CHUNK, INSIDE.offset(16, 0, 0)));

		var refused = assertThrows(ServerChunkInstall.Refused.class,
			() -> ServerChunkInstall.plan(header(Map.of(CHUNK, new Boundary(6, 0)), Set.of(), records.keySet()), records));

		assertEquals(ServerChunkInstall.Refusal.OUTSIDE_CHUNK, refused.refusal(),
			"a record may only write inside the chunk it names");
	}

	@Test
	void aGroupRecordIsRefusedBecauseTheBlockPathDoesNotCarryIt() {
		var group = new Group(OVERWORLD, GROUP);
		var records = Map.<Target, Change>of(group, Change.group(group, 0, 11, new byte[] {1}));

		var refused = assertThrows(ServerChunkInstall.Refused.class,
			() -> ServerChunkInstall.plan(header(Map.of(CHUNK, new Boundary(6, 0)), Set.of(GROUP), records.keySet()),
				records));

		assertEquals(ServerChunkInstall.Refusal.GROUP_RECORD, refused.refusal());
	}

	@Test
	void aFrontierThatNamesEntityGroupsIsRefused() {
		var records = Map.<Target, Change>of(CHUNK, change(CHUNK, INSIDE));

		var refused = assertThrows(ServerChunkInstall.Refused.class,
			() -> ServerChunkInstall.plan(header(Map.of(CHUNK, new Boundary(6, 0)), Set.of(GROUP), records.keySet()),
				records));

		assertEquals(ServerChunkInstall.Refusal.ENTITY_GROUPS_UNSUPPORTED, refused.refusal());
	}

	@Test
	void aCycleWritesEveryRecordAndAnchorsEveryChunk() {
		var chunks = new LinkedHashMap<Chunk, Boundary>();
		chunks.put(CHUNK, new Boundary(6, 0));
		chunks.put(NEIGHBOUR, new Boundary(1, 0));
		var records = Map.<Target, Change>of(CHUNK, change(CHUNK, INSIDE));
		var plan = ServerChunkInstall.plan(header(chunks, Set.of(), records.keySet()), records);
		var slots = new FakeSlots();
		var versions = new gladiatorsarius.coworld.server.sync.ServerChunkVersions();

		new ServerChunkInstall(slots, versions).apply(plan);

		assertEquals(java.util.List.of(plan.writes().getFirst()), slots.written);
		assertEquals(Set.of(new gladiatorsarius.coworld.server.sync.ServerChunkVersions.Boundary(11, 6),
			new gladiatorsarius.coworld.server.sync.ServerChunkVersions.Boundary(11, 1)),
			Set.of(versions.boundary(key(CHUNK)).orElseThrow(), versions.boundary(key(NEIGHBOUR)).orElseThrow()));
	}

	@Test
	void aWriteThatFailsAfterAnotherWroteUndoesTheWholeCycle() {
		var chunks = new LinkedHashMap<Chunk, Boundary>();
		chunks.put(CHUNK, new Boundary(6, 0));
		chunks.put(NEIGHBOUR, new Boundary(1, 0));
		var first = change(CHUNK, INSIDE);
		var second = change(NEIGHBOUR, INSIDE.offset(16, 0, 0));
		var records = new LinkedHashMap<Target, Change>();
		records.put(CHUNK, first);
		records.put(NEIGHBOUR, second);
		var plan = ServerChunkInstall.plan(header(chunks, Set.of(), records.keySet()), records);
		var slots = new FakeSlots();
		slots.refuseSecondWrite = true;
		var versions = new gladiatorsarius.coworld.server.sync.ServerChunkVersions();

		var refused = assertThrows(ServerChunkInstall.Refused.class,
			() -> new ServerChunkInstall(slots, versions).apply(plan));

		assertEquals(ServerChunkInstall.Refusal.STATE_MISMATCH, refused.refusal());
		assertEquals(java.util.List.of(plan.writes().getFirst()), slots.restored, "the first write was undone");
		assertTrue(versions.chunks().isEmpty(), "no boundary was anchored for a cycle that failed");
	}

	@Test
	void aBoundaryThatWouldNotMoveForwardUndoesTheWrites() {
		var records = Map.<Target, Change>of(CHUNK, change(CHUNK, INSIDE));
		var plan = ServerChunkInstall.plan(header(Map.of(CHUNK, new Boundary(6, 0)), Set.of(), records.keySet()), records);
		var slots = new FakeSlots();
		var versions = new gladiatorsarius.coworld.server.sync.ServerChunkVersions();
		assertTrue(versions.anchor(key(CHUNK), 12, 7), "the server already stands behind a later boundary");

		var refused = assertThrows(ServerChunkInstall.Refused.class,
			() -> new ServerChunkInstall(slots, versions).apply(plan));

		assertEquals(ServerChunkInstall.Refusal.VERSION_REFUSED, refused.refusal());
		assertEquals(java.util.List.of(plan.writes().getFirst()), slots.restored);
	}

	@Test
	void aRollbackThatItselfFailsReportsThatInstead() {
		var records = Map.<Target, Change>of(CHUNK, change(CHUNK, INSIDE));
		var plan = ServerChunkInstall.plan(header(Map.of(CHUNK, new Boundary(6, 0)), Set.of(), records.keySet()), records);
		var slots = new FakeSlots();
		slots.refuseRestore = true;
		var versions = new gladiatorsarius.coworld.server.sync.ServerChunkVersions();
		assertTrue(versions.anchor(key(CHUNK), 12, 7), "the server already stands behind a later boundary");

		var refused = assertThrows(ServerChunkInstall.Refused.class,
			() -> new ServerChunkInstall(slots, versions).apply(plan));

		assertEquals(ServerChunkInstall.Refusal.ROLLBACK_FAILED, refused.refusal());
		assertEquals(1, refused.getSuppressed().length, "the failed undo is kept on the refusal");
	}

	private static gladiatorsarius.coworld.server.rejoin.ChunkHashComparer.ChunkKey key(Chunk chunk) {
		return new gladiatorsarius.coworld.server.rejoin.ChunkHashComparer.ChunkKey(
			Identifier.parse(chunk.dimension()), new net.minecraft.world.level.ChunkPos(chunk.x(), chunk.z()));
	}

	/** A slot store that writes nothing and records what it was asked to do. */
	private static final class FakeSlots implements ServerChunkInstall.Slots {
		private final java.util.List<ServerChunkInstall.Write> written = new java.util.ArrayList<>();
		private final java.util.List<ServerChunkInstall.Write> restored = new java.util.ArrayList<>();
		private boolean refuseSecondWrite;
		private boolean refuseRestore;

		@Override
		public void write(ServerChunkInstall.Write write) {
			if (refuseSecondWrite && !written.isEmpty()) {
				throw new ServerChunkInstall.Refused(ServerChunkInstall.Refusal.STATE_MISMATCH, "second write");
			}
			written.add(write);
		}

		@Override
		public void restore(ServerChunkInstall.Write write) {
			if (refuseRestore) throw new IllegalStateException("restore failed");
			restored.add(write);
		}
	}
}
