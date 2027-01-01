package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SnapshotEntityGraphTest {
	private static final Identifier DIMENSION = Identifier.parse("minecraft:overworld");
	private static final ChunkPos WEST = new ChunkPos(-1, 2);
	private static final ChunkPos EAST = new ChunkPos(0, 2);
	private static final UUID V = new UUID(Long.MAX_VALUE, -1L);
	private static final UUID A = new UUID(Long.MIN_VALUE, -1L);
	private static final UUID B = new UUID(-1L, 0);

	@Test
	void preservesNativePassengerOrderAcrossUnsignedRowBoundaries() {
		var vehicle = row(V, null, B, A);
		var a = row(A, V);
		var result = stage(list(vehicle, a, row(B, V)), list());
		assertEquals(List.of(V, A, B), result.members(WEST).stream().map(SnapshotEntityGraph.Member::uuid).toList());
		assertEquals(List.of(B, A), result.members(WEST).getFirst().passengers());
		assertEquals(V, result.members(WEST).get(2).vehicle().orElseThrow());
		assertEquals(WEST, result.members(WEST).get(2).capturedIn());
		assertEquals(Identifier.parse("minecraft:oak_boat"), result.members(WEST).getFirst().type());
		vehicle.getCompound("data").orElseThrow().remove("id");
		result.copyData(V).orElseThrow().remove("passengers");
		assertEquals("minecraft:oak_boat", result.copyData(V).orElseThrow().getString("id").orElseThrow());
		assertTrue(result.copyData(V).orElseThrow().contains("passengers"));
	}

	@Test
	void rejectsMissingRiderAndNonreciprocalVehicle() {
		declines("snapshot passenger outside transfer unit", list(row(V, null, A)), list());
		declines("snapshot vehicle claim is not reciprocal", list(row(V, null, A), row(A, B)), list());
		declines("snapshot vehicle claim is not reciprocal", list(), list(row(A, V)));
	}

	@Test
	void declinesMountGroupSplitAcrossRootsAndPlayerRows() {
		declines("snapshot mount members split across root rows", list(row(V, null, A)), list(row(A, V)));
		var player = row(A, null);
		player.getCompound("data").orElseThrow().putString("id", "minecraft:player");
		declines("snapshot player state requires its separate authority path", list(player), list());
	}

	@Test
	void rejectsRepeatedEdgesAndTwoVehicleClaims() {
		declines("snapshot rider claimed more than once", list(row(V, null, A, A)), list(row(A, V)));
		declines("snapshot rider claimed more than once", list(row(V, null, A)), list(row(A, V), row(B, null, A)));
	}

	@Test
	void rejectsReciprocalCyclesAndSelfRiding() {
		declines("cycle in snapshot passenger graph", list(row(V, A, A), row(A, V, V)), list());
		declines("cycle in snapshot passenger graph", list(row(V, V, V)), list());
	}

	@Test
	void rejectsReorderedRowsAndDuplicateIdsAcrossChunks() {
		declines("snapshot entity rows not strictly ordered", list(row(A, null), row(V, null)), list());
		declines("duplicate snapshot entity across chunks", list(row(V, null)), list(row(V, null)));
	}

	@Test
	void declinesNestedPassengersAndNativeUuidDisagreement() {
		var nested = row(V, null);
		nested.getCompound("data").orElseThrow().put("Passengers", list());
		declines("snapshot entity native UUID mismatch or nested passengers", list(nested), list());
		var mismatch = row(V, null);
		mismatch.getCompound("data").orElseThrow().putIntArray("UUID", new int[4]);
		declines("snapshot entity native UUID mismatch or nested passengers", list(mismatch), list());
	}

	@Test
	void emptyUnitMembersDoNotNeedEntities() {
		var result = stage(list(), list());
		assertTrue(result.members(EAST).isEmpty());
		assertTrue(result.copyData(A).isEmpty());
	}

	private static void declines(String reason, ListTag west, ListTag east) {
		assertEquals(reason, assertThrows(IllegalArgumentException.class, () -> stage(west, east)).getMessage());
	}

	private static SnapshotEntityGraph stage(ListTag west, ListTag east) {
		return SnapshotEntityGraph.stage(SnapshotEnvelopeBatch.stage(new TransferUnit(DIMENSION, Set.of(WEST, EAST)),
			List.of(new SnapshotEnvelopeBatch.Envelope(EAST, 2, 0, 0, root(EAST, east)),
				new SnapshotEnvelopeBatch.Envelope(WEST, 2, 0, 0, root(WEST, west)))));
	}

	private static CompoundTag root(ChunkPos pos, ListTag rows) {
		var root = new CompoundTag();
		root.putInt("hash_format", ChunkSnapshotCapture.HASH_FORMAT);
		root.putString("dimension", DIMENSION.toString());
		root.putInt("chunk_x", pos.x());
		root.putInt("chunk_z", pos.z());
		for (String section : List.of("blocks", "block_entities", "block_ticks", "fluid_ticks")) root.put(section, list());
		root.put("entities", rows);
		root.put("redstone", new CompoundTag());
		root.put("mod_data", new CompoundTag());
		var random = new CompoundTag();
		new RngCapture.PartitionState(new RngCapture.State("legacy", 1, false, 0), 0).writeTo(random);
		root.put("random", random);
		var extra = new CompoundTag();
		extra.putString("chunk_status", "minecraft:full");
		extra.putLong("inhabited_time", 20);
		extra.putBoolean("light_correct", true);
		extra.putLong("sub_tick_count", 32);
		for (String section : List.of("block_events", "biomes", "light", "heightmaps")) extra.put(section, list());
		root.put("extra", extra);
		return root;
	}

	private static CompoundTag row(UUID id, UUID vehicle, UUID... passengers) {
		var row = new CompoundTag();
		row.put("uuid", EntityCapture.uuidTag(id));
		var data = new CompoundTag();
		data.putString("id", id.equals(V) ? "minecraft:oak_boat" : "minecraft:armor_stand");
		data.putIntArray("UUID", new int[] {(int) (id.getMostSignificantBits() >>> 32), (int) id.getMostSignificantBits(),
			(int) (id.getLeastSignificantBits() >>> 32), (int) id.getLeastSignificantBits()});
		if (vehicle != null) data.put("vehicle", EntityCapture.uuidTag(vehicle));
		if (passengers.length != 0) {
			var list = new ListTag();
			for (UUID passenger : passengers) list.add(EntityCapture.uuidTag(passenger));
			data.put("passengers", list);
		}
		row.put("data", data);
		return row;
	}

	private static ListTag list(CompoundTag... entries) {
		var list = new ListTag();
		for (var entry : entries) list.add(entry);
		return list;
	}
}
