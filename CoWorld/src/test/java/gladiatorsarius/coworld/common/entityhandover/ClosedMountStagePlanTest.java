package gladiatorsarius.coworld.common.entityhandover;

import gladiatorsarius.coworld.common.entityhandover.ClosedMountStagePlan.Attempt;
import gladiatorsarius.coworld.common.entityhandover.ClosedMountStagePlan.Evidence;
import gladiatorsarius.coworld.common.entityhandover.ClosedMountStagePlan.MemberEvidence;
import gladiatorsarius.coworld.common.entityhandover.ClosedMountStagePlan.Position;
import gladiatorsarius.coworld.common.entityhandover.ClosedMountStagePlan.Scope;
import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.common.hash.SnapshotEntityGraph;
import gladiatorsarius.coworld.common.hash.SnapshotEnvelopeBatch;
import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClosedMountStagePlanTest {
	private static final Identifier OVERWORLD = Identifier.parse("minecraft:overworld");
	private static final Identifier BOAT = Identifier.parse("minecraft:oak_boat");
	private static final Identifier STAND = Identifier.parse("minecraft:armor_stand");
	private static final ChunkPos ROOT = new ChunkPos(-1, 0);
	private static final ChunkPos TRAILING = new ChunkPos(-2, 0);
	private static final UUID ATTEMPT_ID = new UUID(0, 1);
	private static final UUID FIRST = new UUID(0, 2);
	private static final UUID SECOND = new UUID(0, 3);
	private static final UUID LEAD = new UUID(0, 4);
	private static final TransferUnit UNIT = new TransferUnit(OVERWORLD, Set.of(ROOT));
	private static final Attempt<String> ATTEMPT = new Attempt<>(ATTEMPT_ID, UNIT, ROOT, LEAD, "destination", 20, 3);
	private static final Position LEAD_POS = new Position(-16, 64, 0);
	private static final Position RIDER_POS = new Position(Math.nextDown(-16.0), 65, 0);
	private static final MemberEvidence<String> VEHICLE = member(LEAD, BOAT, LEAD_POS, Scope.CLOSED_MOUNT);
	private static final MemberEvidence<String> RIDER = member(FIRST, STAND, RIDER_POS, Scope.CLOSED_MOUNT);
	private static final Map<ChunkPos, String> OWNERS = Map.of(ROOT, "destination", TRAILING, "other");

	@Test
	void stagesTheMountedPairUnderTheLeadEvenAcrossAnExactNegativeEdge() {
		var plan = ClosedMountStagePlan.stage(pair(), ATTEMPT, view(VEHICLE, RIDER));
		assertEquals(ATTEMPT, plan.attempt());
		assertEquals(List.of(LEAD, FIRST), ids(plan));
		assertEquals(ROOT, plan.members().getFirst().physicalChunk());
		assertEquals(TRAILING, plan.members().getLast().physicalChunk());
		assertEquals(List.of(FIRST), plan.members().getFirst().member().passengers());
		assertEquals(LEAD, plan.members().getLast().member().vehicle().orElseThrow());
		assertEquals(Map.of(LEAD, "source", FIRST, "source"), plan.incomingFrom());
	}

	@Test
	void keepsPassengerOrderRatherThanRowOrderAndKeepsStateDetached() {
		var group = graph(UNIT, ROOT, list(row(FIRST, STAND, RIDER_POS, LEAD), row(SECOND, STAND, RIDER_POS, LEAD),
			row(LEAD, BOAT, LEAD_POS, null, SECOND, FIRST)));
		var rows = new ArrayList<>(List.of(RIDER, VEHICLE,
			new MemberEvidence<>(SECOND, STAND, RIDER_POS, "destination", Scope.CLOSED_MOUNT)));
		var owners = new HashMap<>(OWNERS);
		var evidence = new Evidence<>(ATTEMPT, true, rows, owners);
		rows.clear();
		owners.clear();
		var plan = ClosedMountStagePlan.stage(group, ATTEMPT, evidence);
		assertEquals(List.of(LEAD, SECOND, FIRST), ids(plan));
		assertEquals(Map.of(LEAD, "source", FIRST, "source"), plan.incomingFrom());
		assertThrows(UnsupportedOperationException.class, () -> plan.members().clear());
		assertThrows(UnsupportedOperationException.class, () -> plan.incomingFrom().clear());
		plan.members().getFirst().copyData().remove("passengers");
		assertTrue(plan.members().getFirst().copyData().contains("passengers"));
	}

	@Test
	void walksNestedVehiclesBeforeTheirPassengers() {
		var group = graph(UNIT, ROOT, list(row(FIRST, STAND, RIDER_POS, LEAD, SECOND),
			row(SECOND, STAND, RIDER_POS, FIRST), row(LEAD, BOAT, LEAD_POS, null, FIRST)));
		var plan = ClosedMountStagePlan.stage(group, ATTEMPT,
			view(RIDER, member(SECOND, STAND, RIDER_POS, Scope.CLOSED_MOUNT), VEHICLE));
		assertEquals(List.of(LEAD, FIRST, SECOND), ids(plan));
		assertEquals(List.of(SECOND), plan.members().get(1).member().passengers());
		assertEquals(FIRST, plan.members().getLast().member().vehicle().orElseThrow());
	}

	@Test
	void ignoresUnrelatedRowsInTheSameSnapshotRoot() {
		var group = graph(UNIT, ROOT, list(row(FIRST, STAND, RIDER_POS, LEAD), row(SECOND, STAND, LEAD_POS, null),
			row(LEAD, BOAT, LEAD_POS, null, FIRST)));
		assertEquals(List.of(LEAD, FIRST), ids(ClosedMountStagePlan.stage(group, ATTEMPT, view(VEHICLE, RIDER))));
	}

	@Test
	void refusesAnIncompleteViewEvenWhenAllSuppliedRowsMatch() {
		declines(pair(), ATTEMPT, new Evidence<>(ATTEMPT, false, List.of(VEHICLE, RIDER), OWNERS));
	}

	@Test
	void refusesMissingExtraAndDuplicateMembership() {
		declines(pair(), ATTEMPT, view(VEHICLE));
		declines(pair(), ATTEMPT, view(VEHICLE, RIDER, member(SECOND, STAND, RIDER_POS, Scope.CLOSED_MOUNT)));
		declines(pair(), ATTEMPT, view(VEHICLE, RIDER, RIDER));
		declines(pair(), ATTEMPT, view(VEHICLE, member(SECOND, STAND, RIDER_POS, Scope.CLOSED_MOUNT)));
	}

	@Test
	void refusesWhenOnlyTheTrailingChunkBelongsToDestination() {
		var wrong = Map.of(ROOT, "other", TRAILING, "destination");
		declines(pair(), ATTEMPT, new Evidence<>(ATTEMPT, true, List.of(VEHICLE, RIDER), wrong));
	}

	@Test
	void refusesMissingPhysicalChunkOwnershipEvenForTheRider() {
		declines(pair(), ATTEMPT, new Evidence<>(ATTEMPT, true, List.of(VEHICLE, RIDER), Map.of(ROOT, "destination")));
	}

	@Test
	void refusesWrongAttemptIdOrBoundaryWithOtherwiseIdenticalViews() {
		var stale = new Attempt<>(new UUID(0, 9), UNIT, ROOT, LEAD, "destination", 20, 3);
		var oldTick = new Attempt<>(ATTEMPT_ID, UNIT, ROOT, LEAD, "destination", 19, 3);
		var oldGeneration = new Attempt<>(ATTEMPT_ID, UNIT, ROOT, LEAD, "destination", 20, 2);
		declines(pair(), stale, view(VEHICLE, RIDER));
		declines(pair(), oldTick, view(VEHICLE, RIDER));
		declines(pair(), oldGeneration, view(VEHICLE, RIDER));
	}

	@Test
	void refusesWrongDimensionLeadAndCapturedRoot() {
		var nether = new TransferUnit(Identifier.parse("minecraft:the_nether"), Set.of(ROOT));
		declines(pair(), new Attempt<>(ATTEMPT_ID, nether, ROOT, LEAD, "destination", 20, 3));
		declines(pair(), new Attempt<>(ATTEMPT_ID, UNIT, ROOT, FIRST, "destination", 20, 3));
		var both = new TransferUnit(OVERWORLD, Set.of(ROOT, TRAILING));
		var pairUnderWrongRoot = graph(both, TRAILING, pairRows());
		declines(pairUnderWrongRoot, new Attempt<>(ATTEMPT_ID, both, ROOT, LEAD, "destination", 20, 3));
		declines(pairUnderWrongRoot, new Attempt<>(ATTEMPT_ID, both, TRAILING, LEAD, "other", 20, 3));
	}

	@Test
	void refusesSingletonOrMissingLeadRows() {
		declines(graph(UNIT, ROOT, list(row(LEAD, BOAT, LEAD_POS, null))), ATTEMPT, view(VEHICLE));
		declines(graph(UNIT, ROOT, list()), ATTEMPT, view(VEHICLE, RIDER));
	}

	@Test
	void refusesMismatchedTypeAndExactPositionEvenWithinTheSameChunk() {
		declines(pair(), ATTEMPT, view(VEHICLE, member(FIRST, BOAT, RIDER_POS, Scope.CLOSED_MOUNT)));
		declines(pair(), ATTEMPT,
			view(VEHICLE, member(FIRST, STAND, new Position(-17, 65, 0), Scope.CLOSED_MOUNT)));
		declines(pair(), ATTEMPT,
			view(VEHICLE, member(FIRST, STAND, new Position(RIDER_POS.x(), 64, 0), Scope.CLOSED_MOUNT)));
	}

	@ParameterizedTest
	@ValueSource(doubles = {Double.NaN, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY})
	void refusesNonFinitePayloadAndViewPositionsEvenOnARider(double coordinate) {
		var invalid = new Position(RIDER_POS.x(), coordinate, 0);
		var group = graph(UNIT, ROOT, list(row(FIRST, STAND, invalid, LEAD), row(LEAD, BOAT, LEAD_POS, null, FIRST)));
		declines(group, ATTEMPT, view(VEHICLE, member(FIRST, STAND, invalid, Scope.CLOSED_MOUNT)));
		declines(pair(), ATTEMPT, view(VEHICLE, member(FIRST, STAND, invalid, Scope.CLOSED_MOUNT)));
	}

	@ParameterizedTest
	@EnumSource(value = Scope.class, names = "CLOSED_MOUNT", mode = EnumSource.Mode.EXCLUDE)
	void refusesNonMountScopeReportedByTheAuthorityView(Scope scope) {
		declines(pair(), ATTEMPT, view(VEHICLE, member(FIRST, STAND, RIDER_POS, scope)));
	}

	@Test
	void refusesModdedTypeEvenWhenTheViewMatchesIt() {
		var modded = Identifier.parse("test:mount");
		var group = graph(UNIT, ROOT, list(row(FIRST, modded, RIDER_POS, LEAD), row(LEAD, BOAT, LEAD_POS, null, FIRST)));
		declines(group, ATTEMPT, view(VEHICLE, member(FIRST, modded, RIDER_POS, Scope.CLOSED_MOUNT)));
	}

	@ParameterizedTest
	@ValueSource(strings = {"leash", "Leash", "target", "Team"})
	void refusesKnownOutOfScopePayloadFieldsEvenWithMatchingScopeEvidence(String key) {
		var rider = row(FIRST, STAND, RIDER_POS, LEAD);
		rider.getCompound("data").orElseThrow().putString(key, "out of scope");
		var group = graph(UNIT, ROOT, list(rider, row(LEAD, BOAT, LEAD_POS, null, FIRST)));
		declines(group, ATTEMPT, view(VEHICLE, RIDER));
	}

	private static List<UUID> ids(ClosedMountStagePlan<String> plan) {
		return plan.members().stream().map(member -> member.member().uuid()).toList();
	}

	private static void declines(SnapshotEntityGraph graph, Attempt<String> attempt) {
		declines(graph, attempt, new Evidence<>(attempt, true, List.of(VEHICLE, RIDER), OWNERS));
	}

	private static void declines(SnapshotEntityGraph graph, Attempt<String> attempt, Evidence<String> evidence) {
		assertThrows(IllegalArgumentException.class, () -> ClosedMountStagePlan.stage(graph, attempt, evidence));
	}

	@SafeVarargs
	private static Evidence<String> view(MemberEvidence<String>... rows) {
		return new Evidence<>(ATTEMPT, true, List.of(rows), OWNERS);
	}

	private static MemberEvidence<String> member(UUID id, Identifier type, Position position, Scope scope) {
		return new MemberEvidence<>(id, type, position, "source", scope);
	}

	private static SnapshotEntityGraph pair() {
		return graph(UNIT, ROOT, pairRows());
	}

	private static ListTag pairRows() {
		return list(row(FIRST, STAND, RIDER_POS, LEAD), row(LEAD, BOAT, LEAD_POS, null, FIRST));
	}

	private static SnapshotEntityGraph graph(TransferUnit unit, ChunkPos capturedIn, ListTag rows) {
		return SnapshotEntityGraph.stage(SnapshotEnvelopeBatch.stage(unit, unit.chunks().stream()
			.map(chunk -> new SnapshotEnvelopeBatch.Envelope(chunk, 20, 1, 2,
				root(unit.dimension(), chunk, chunk.equals(capturedIn) ? rows : list())))
			.toList()));
	}

	private static CompoundTag root(Identifier dimension, ChunkPos chunk, ListTag rows) {
		var root = new CompoundTag();
		root.putInt("hash_format", 1);
		root.putString("dimension", dimension.toString());
		root.putInt("chunk_x", chunk.x());
		root.putInt("chunk_z", chunk.z());
		for (String section : List.of("blocks", "block_entities", "block_ticks", "fluid_ticks")) root.put(section, list());
		root.put("entities", rows);
		root.put("redstone", new CompoundTag());
		root.put("mod_data", new CompoundTag());
		var random = new CompoundTag();
		new RngCapture.PartitionState(new RngCapture.State("legacy", 1, false, 0), 0).writeTo(random);
		root.put("random", random);
		var extra = new CompoundTag();
		extra.putString("chunk_status", "minecraft:full");
		extra.putLong("inhabited_time", 0);
		extra.putBoolean("light_correct", true);
		extra.putLong("sub_tick_count", 0);
		for (String section : List.of("block_events", "biomes", "light", "heightmaps")) extra.put(section, list());
		root.put("extra", extra);
		return root;
	}

	@SuppressWarnings("removal") // Preserve raw doubles, including negative zero.
	private static CompoundTag row(UUID id, Identifier type, Position pos, UUID vehicle, UUID... passengers) {
		var data = new CompoundTag();
		data.putString("id", type.toString());
		data.putIntArray("UUID", new int[] {0, 0, 0, (int) id.getLeastSignificantBits()});
		var coordinates = new ListTag();
		coordinates.add(new DoubleTag(pos.x()));
		coordinates.add(new DoubleTag(pos.y()));
		coordinates.add(new DoubleTag(pos.z()));
		data.put("Pos", coordinates);
		if (vehicle != null) data.put("vehicle", uuid(vehicle));
		if (passengers.length != 0) {
			var order = new ListTag();
			for (UUID passenger : passengers) order.add(uuid(passenger));
			data.put("passengers", order);
		}
		var row = new CompoundTag();
		row.put("uuid", uuid(id));
		row.put("data", data);
		return row;
	}

	private static ByteArrayTag uuid(UUID id) {
		return new ByteArrayTag(ByteBuffer.allocate(16).putLong(id.getMostSignificantBits()).putLong(id.getLeastSignificantBits()).array());
	}

	private static ListTag list(CompoundTag... rows) {
		var list = new ListTag();
		for (var row : rows) list.add(row);
		return list;
	}
}
