package gladiatorsarius.coworld.common.hash;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import gladiatorsarius.coworld.common.protocol.SnapshotPackets;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SnapshotReferencePruneTest {
	private static final UUID MEMBER = new UUID(0L, 0x11);
	private static final UUID INSIDE = new UUID(0L, 0x22);
	private static final UUID OUTSIDE = new UUID(0L, 0x33);

	@Test
	void aSnapshotThatNamesNoMembersNormalisesToAnEmptyList() {
		var snapshot = new SnapshotPackets.Snapshot(new UUID(0L, 1), net.minecraft.resources.Identifier.parse("minecraft:overworld"),
			0, 0, 1, 1, 0, new byte[] {1}, null);

		assertEquals(List.of(), snapshot.unitMembers(), "a null list is an empty list, not a failure");
	}

	@Test
	void aSnapshotNamingMoreMembersThanTheBoundIsRefusedRatherThanTruncated() {
		var tooMany = new java.util.ArrayList<UUID>();
		for (int index = 0; index <= SnapshotPackets.MAX_UNIT_MEMBERS; index++) tooMany.add(new UUID(0L, index));

		assertThrows(IllegalArgumentException.class, () -> new SnapshotPackets.Snapshot(new UUID(0L, 1),
			net.minecraft.resources.Identifier.parse("minecraft:overworld"), 0, 0, 1, 1, 0, new byte[] {1}, tooMany),
			"a truncated member list would make the destination drop references to members it was never told about");
	}

	@Test
	void aReferenceTheHandoverCannotCarryIsTakenOutAndOneItCanKeepsItsTarget() {
		var carried = row(MEMBER, MEMBER);
		var pruned = row(OUTSIDE, OUTSIDE);
		var root = root(carried, pruned);
		var context = context(Set.of(MEMBER));

		assertTrue(SnapshotReferencePrune.pruneRoot(root, new ChunkPos(0, 0), context), "something was pruned");
		assertTrue(carried.getCompound("data").orElseThrow().contains("target"), "a member's target stays");
		assertFalse(pruned.getCompound("data").orElseThrow().contains("target"), "the outside target is gone");
		assertTrue(context.reported.contains(OUTSIDE), "the identity was named");
	}

	@Test
	void aMemoryEnvelopeNamingAnIdentityTheHandoverCannotCarryIsTakenOutWhole() {
		var row = row(MEMBER, MEMBER);
		var data = row.getCompound("data").orElseThrow();
		var brain = new CompoundTag();
		var envelope = new CompoundTag();
		envelope.put("value", EntityCapture.uuidTag(OUTSIDE));
		envelope.putLong("ttl", 5L);
		brain.put("attack_target", envelope);
		data.put("brain_overlay", brain);
		var root = root(row);

		assertTrue(SnapshotReferencePrune.pruneRoot(root, new ChunkPos(0, 0), context(Set.of(MEMBER))));
		var after = row.getCompound("data").orElseThrow().getCompound("brain_overlay").orElseThrow();
		assertNull(after.get("attack_target"),
			"a memory whose value names an identity the handover cannot carry is absent, which is what a mob without "
				+ "that memory writes and what its recapture reads back");
	}

	private static CompoundTag root(CompoundTag... rows) {
		var list = new ListTag();
		for (var row : rows) list.add(row);
		var root = new CompoundTag();
		root.put("entities", list);
		return root;
	}

	private static CompoundTag row(UUID identity, UUID target) {
		var data = new CompoundTag();
		data.putString("id", "minecraft:zombie");
		data.put("target", EntityCapture.uuidTag(target));
		var row = new CompoundTag();
		row.put("uuid", EntityCapture.uuidTag(identity));
		row.put("data", data);
		return row;
	}

	private static Recorder context(Set<UUID> members) {
		return new Recorder(members);
	}

	/** A context that carries the named identities and remembers what it was told about. */
	private static final class Recorder implements SnapshotReferencePrune.Context {
		private final Set<UUID> members;
		private final java.util.List<UUID> reported = new java.util.ArrayList<>();

		private Recorder(Set<UUID> members) {
			this.members = members;
		}

		@Override
		public boolean carried(UUID id) {
			return members.contains(id);
		}

		@Override
		public void notCarried(ChunkPos chunk, UUID member, String type, String field, UUID id) {
			reported.add(id);
		}
	}
}
