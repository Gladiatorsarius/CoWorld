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
		private final java.util.List<String> fields = new java.util.ArrayList<>();
		private final java.util.List<String> calls = new java.util.ArrayList<>();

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
			fields.add(field);
			calls.add(field + ":" + id);
		}
	}

	@Test
	void theInstallRuleCarriesMembersAndStayingDestinationEntitiesOnly() {
		assertTrue(SnapshotReferencePrune.carried(MEMBER, Set.of(MEMBER), false, false, false), "a unit member");
		assertTrue(SnapshotReferencePrune.carried(OUTSIDE, Set.of(MEMBER), true, false, false),
			"a destination entity in another chunk stays");
		assertFalse(SnapshotReferencePrune.carried(OUTSIDE, Set.of(MEMBER), false, false, false),
			"an identity the level does not hold is not carried");
		assertFalse(SnapshotReferencePrune.carried(OUTSIDE, Set.of(MEMBER), true, true, false),
			"a removed entity is not carried");
		assertFalse(SnapshotReferencePrune.carried(OUTSIDE, Set.of(MEMBER), true, false, true),
			"a destination entity in the chunk being installed is a copy this install removes");
	}

	@Test
	void aRootWithNoEntityRowsOrARowWithoutItsPartsPrunesNothing() {
		var root = new CompoundTag();
		assertFalse(SnapshotReferencePrune.pruneRoot(root, new ChunkPos(0, 0), context(Set.of(MEMBER))),
			"a root with no entities list has nothing to prune");

		var noData = new CompoundTag();
		noData.put("uuid", EntityCapture.uuidTag(OUTSIDE));
		var noIdentity = new CompoundTag();
		noIdentity.put("data", new CompoundTag());
		var list = new ListTag();
		list.add(noData);
		list.add(noIdentity);
		root.put("entities", list);
		assertFalse(SnapshotReferencePrune.pruneRoot(root, new ChunkPos(0, 0), context(Set.of(MEMBER))),
			"a row missing its data or its identity is left alone rather than throwing");
	}

	@Test
	void aTrackerWhoseValueCompoundNamesAnEntityIsTakenOutWholeAndOneThatDoesNotIsKept() {
		var row = row(MEMBER, MEMBER);
		var data = row.getCompound("data").orElseThrow();
		var brain = new CompoundTag();
		brain.put("look_target", envelope(entityValue(OUTSIDE)));
		brain.put("walk_target", envelope(positionValue()));
		brain.put("empty", new CompoundTag());
		data.put("brain_overlay", brain);
		var root = root(row);

		assertTrue(SnapshotReferencePrune.pruneRoot(root, new ChunkPos(0, 0), context(Set.of(MEMBER))));
		var after = row.getCompound("data").orElseThrow().getCompound("brain_overlay").orElseThrow();
		assertNull(after.get("look_target"), "a tracker naming an entity the handover cannot carry goes whole");
		assertTrue(after.contains("walk_target"), "a tracker naming a position is not a reference and stays");
		assertTrue(after.contains("empty"), "a compound that is not an envelope is left as it is");
	}

	@Test
	void aListOfReferencesLosesTheEntriesThatNameAnIdentityTheHandoverCannotCarry() {
		var row = row(MEMBER, MEMBER);
		var data = row.getCompound("data").orElseThrow();
		var brain = new CompoundTag();
		var nearby = new ListTag();
		nearby.add(EntityCapture.uuidTag(OUTSIDE));
		nearby.add(EntityCapture.uuidTag(MEMBER));
		var cached = new CompoundTag();
		cached.put("uuid", EntityCapture.uuidTag(OUTSIDE));
		cached.putBoolean("visible", true);
		var kept = new CompoundTag();
		kept.put("uuid", EntityCapture.uuidTag(MEMBER));
		var cache = new ListTag();
		cache.add(cached);
		cache.add(kept);
		var visibility = new CompoundTag();
		visibility.put("nearby", nearby);
		visibility.put("cached", cache);
		brain.put("visible_mobs", envelope(visibility));
		data.put("brain_overlay", brain);
		var root = root(row);

		assertTrue(SnapshotReferencePrune.pruneRoot(root, new ChunkPos(0, 0), context(Set.of(MEMBER))));
		var after = row.getCompound("data").orElseThrow().getCompound("brain_overlay").orElseThrow()
			.getCompound("visible_mobs").orElseThrow().getCompound("value").orElseThrow();
		assertEquals(1, after.getList("nearby").orElseThrow().size(), "the outside identity leaves the list");
		assertEquals(1, after.getList("cached").orElseThrow().size(), "and its cache entry goes with it");
	}

	private static CompoundTag envelope(CompoundTag value) {
		var envelope = new CompoundTag();
		envelope.put("value", value);
		envelope.putLong("ttl", 3L);
		return envelope;
	}

	private static CompoundTag entityValue(UUID identity) {
		var value = new CompoundTag();
		value.put("entity", EntityCapture.uuidTag(identity));
		return value;
	}

	private static CompoundTag positionValue() {
		var value = new CompoundTag();
		value.putDouble("x", 1.0);
		return value;
	}

	@Test
	void theUnitMembersAreNormalisedOnceSoANullListNeverReachesTheRule() {
		assertEquals(Set.of(), SnapshotReferencePrune.members(null), "a sender that named none answers empty");
		assertEquals(Set.of(MEMBER), SnapshotReferencePrune.members(Set.of(MEMBER)), "and a named set is kept");
	}

	@Test
	void aReferenceInsideAListEntryIsPrunedAndTheFieldNameCarriesItsPath() {
		var row = row(MEMBER, MEMBER);
		var data = row.getCompound("data").orElseThrow();
		var brain = new CompoundTag();
		var inner = new CompoundTag();
		inner.put("target", EntityCapture.uuidTag(OUTSIDE));
		var entries = new ListTag();
		entries.add(inner);
		brain.put("behaviors", entries);
		data.put("brain_overlay", brain);
		var root = root(row);
		var context = context(Set.of(MEMBER));

		assertTrue(SnapshotReferencePrune.pruneRoot(root, new ChunkPos(0, 0), context));
		assertTrue(context.fields.contains("brain_overlay.behaviors.target"),
			"the line names where the reference was, so the path is part of the field: " + context.fields);
		assertFalse(inner.contains("target"), "a reference inside a list entry is pruned, not only the entries themselves");
	}

	/**
	 * Every arm of the list walk in one list: a bare reference to an identity the handover cannot carry, a bare
	 * reference to one it can, a compound entry whose uuid names one it cannot, and a compound entry whose uuid names
	 * one it can. The contents afterwards and the exact callbacks are both asserted, because a walk that removed the
	 * right entries but never reported them would leave the install silent about what it dropped.
	 */
	@Test
	void everyArmOfTheListWalkIsStated() {
		var carried = new UUID(0L, 0x44);
		var dropped = new UUID(0L, 0x55);
		var row = row(MEMBER, MEMBER);
		var data = row.getCompound("data").orElseThrow();
		var entries = new ListTag();
		entries.add(EntityCapture.uuidTag(dropped));
		entries.add(EntityCapture.uuidTag(carried));
		var droppedEntry = new CompoundTag();
		droppedEntry.put("uuid", EntityCapture.uuidTag(dropped));
		var carriedEntry = new CompoundTag();
		carriedEntry.put("uuid", EntityCapture.uuidTag(carried));
		entries.add(droppedEntry);
		entries.add(carriedEntry);
		var brain = new CompoundTag();
		var listEnvelope = new CompoundTag();
		listEnvelope.put("value", entries);
		listEnvelope.putLong("ttl", 2L);
		brain.put("visible_mobs", listEnvelope);
		data.put("brain_overlay", brain);
		var root = root(row);
		var context = context(Set.of(MEMBER, carried));

		assertTrue(SnapshotReferencePrune.pruneRoot(root, new ChunkPos(0, 0), context));
		var after = row.getCompound("data").orElseThrow().getCompound("brain_overlay").orElseThrow()
			.getCompound("visible_mobs").orElseThrow();
		var kept = (ListTag) after.get("value");
		assertEquals(2, kept.size(), "the two entries naming an identity the handover cannot carry are gone");
		assertEquals(EntityCapture.uuidTag(carried), kept.get(0), "a bare reference to a carried identity stays");
		assertEquals(carriedEntry, kept.get(1), "and so does a compound entry naming one");
		assertEquals(java.util.List.of("brain_overlay.visible_mobs:" + dropped, "brain_overlay.visible_mobs:" + dropped),
			context.calls, "each removal is reported, with the field it was found under");
	}
}
