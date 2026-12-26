package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** A detached mount graph for the closed non-player subset of one exact transfer unit. */
public final class SnapshotEntityGraph {
	private static final Identifier PLAYER = Identifier.withDefaultNamespace("player");

	public record Member(UUID uuid, ChunkPos capturedIn, Identifier type, Optional<UUID> vehicle, List<UUID> passengers) {
		public Member {
			passengers = List.copyOf(passengers);
		}
	}

	private record Row(Member member, CompoundTag data) {}

	private final TransferUnit unit;
	private final Map<UUID, Row> rows;
	private final Map<ChunkPos, List<Member>> byChunk;

	private SnapshotEntityGraph(TransferUnit unit, Map<UUID, Row> rows, Map<ChunkPos, List<Member>> byChunk) {
		this.unit = unit;
		this.rows = Map.copyOf(rows);
		this.byChunk = Map.copyOf(byChunk);
	}

	/**
	 * Checks identity and native passenger order without constructing any entities. The batch already owns
	 * bounded, envelope-checked roots. Captured chunk assignment is passed through, not recomputed from Pos:
	 * neither the complete entity set, native save fields, nor external references (for example AI targets)
	 * are validated by this graph. Player rows and mount references outside this closed subset decline.
	 * No destination state or ownership is changed.
	 */
	public static SnapshotEntityGraph stage(SnapshotEnvelopeBatch batch) {
		var members = new HashMap<ChunkPos, ListTag>();
		for (ChunkPos position : batch.unit().chunks()) members.put(position, batch.entityRowsCopy(position));
		return stageOwnedRows(batch.unit(), members);
	}

	/** Takes ownership of the detached lists and their private compounds. */
	private static SnapshotEntityGraph stageOwnedRows(TransferUnit unit, Map<ChunkPos, ListTag> members) {
		var rows = new HashMap<UUID, Row>();
		var byChunk = new HashMap<ChunkPos, List<Member>>();
		var claimedVehicle = new HashMap<UUID, UUID>();
		for (var chunk : members.entrySet()) {
			UUID previous = null;
			var ordered = new ArrayList<Member>(chunk.getValue().size());
			for (Tag element : chunk.getValue()) {
				if (!(element instanceof CompoundTag row) || row.size() != 2 || !(row.get("data") instanceof CompoundTag data)) {
					throw new IllegalArgumentException("invalid snapshot entity row");
				}
				UUID uuid = uuid(row.get("uuid"));
				if (previous != null && EntityCapture.UNSIGNED_UUID.compare(previous, uuid) >= 0) {
					throw new IllegalArgumentException("snapshot entity rows not strictly ordered");
				}
				previous = uuid;
				if (!uuid.equals(nativeUuid(data.get("UUID"))) || data.contains("Passengers")) {
					throw new IllegalArgumentException("snapshot entity native UUID mismatch or nested passengers");
				}
				if (!(data.get("id") instanceof StringTag id)) throw new IllegalArgumentException("invalid snapshot entity type ID");
				var type = Identifier.tryParse(id.value());
				if (type == null || !type.toString().equals(id.value())) {
					throw new IllegalArgumentException("invalid snapshot entity type ID");
				}
				if (type.equals(PLAYER)) {
					throw new IllegalArgumentException("snapshot player state requires its separate authority path");
				}
				var vehicle = data.contains("vehicle") ? Optional.of(uuid(data.get("vehicle"))) : Optional.<UUID>empty();
				var passengers = new ArrayList<UUID>();
				if (data.contains("passengers")) {
					if (!(data.get("passengers") instanceof ListTag list) || list.isEmpty()) {
						throw new IllegalArgumentException("invalid snapshot passenger list");
					}
					for (Tag passenger : list) {
						UUID rider = uuid(passenger);
						if (claimedVehicle.putIfAbsent(rider, uuid) != null) {
							throw new IllegalArgumentException("snapshot rider claimed more than once");
						}
						passengers.add(rider);
					}
				}
				var member = new Member(uuid, chunk.getKey(), type, vehicle, passengers);
				if (rows.putIfAbsent(uuid, new Row(member, data)) != null) {
					throw new IllegalArgumentException("duplicate snapshot entity across chunks");
				}
				ordered.add(member);
			}
			byChunk.put(chunk.getKey(), List.copyOf(ordered));
		}
		for (var claim : claimedVehicle.entrySet()) {
			var rider = rows.get(claim.getKey());
			if (rider == null) throw new IllegalArgumentException("snapshot passenger outside transfer unit");
			if (!rider.member().capturedIn().equals(rows.get(claim.getValue()).member().capturedIn())) {
				throw new IllegalArgumentException("snapshot mount members split across root rows");
			}
		}
		var pending = new ArrayDeque<Member>();
		for (Row row : rows.values()) {
			var member = row.member();
			if (!member.vehicle().equals(Optional.ofNullable(claimedVehicle.get(member.uuid())))) {
				throw new IllegalArgumentException("snapshot vehicle claim is not reciprocal");
			}
			if (member.vehicle().isEmpty()) pending.addLast(member);
		}
		int visited = 0;
		while (!pending.isEmpty()) {
			for (UUID passenger : pending.removeFirst().passengers()) pending.addLast(rows.get(passenger).member());
			visited++;
		}
		if (visited != rows.size()) throw new IllegalArgumentException("cycle in snapshot passenger graph");
		return new SnapshotEntityGraph(unit, rows, byChunk);
	}

	public TransferUnit unit() {
		return unit;
	}

	public Optional<Member> member(UUID uuid) {
		return Optional.ofNullable(rows.get(uuid)).map(Row::member);
	}

	/** Returns captured row order, not a spawn or tick order. */
	public List<Member> members(ChunkPos position) {
		return byChunk.getOrDefault(position, List.of());
	}

	public Optional<CompoundTag> copyData(UUID uuid) {
		return Optional.ofNullable(rows.get(uuid)).map(row -> row.data().copy());
	}

	private static UUID uuid(Tag value) {
		if (!(value instanceof ByteArrayTag encoded) || encoded.getAsByteArray().length != 16) {
			throw new IllegalArgumentException("invalid snapshot entity UUID");
		}
		var bytes = ByteBuffer.wrap(encoded.getAsByteArray());
		return new UUID(bytes.getLong(), bytes.getLong());
	}

	private static UUID nativeUuid(Tag value) {
		if (!(value instanceof IntArrayTag encoded) || encoded.getAsIntArray().length != 4) {
			throw new IllegalArgumentException("invalid vanilla UUID in snapshot entity data");
		}
		int[] ints = encoded.getAsIntArray();
		return new UUID(((long) ints[0] << 32) | Integer.toUnsignedLong(ints[1]),
			((long) ints[2] << 32) | Integer.toUnsignedLong(ints[3]));
	}
}
